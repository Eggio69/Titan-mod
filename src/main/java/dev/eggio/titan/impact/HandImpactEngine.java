package dev.eggio.titan.impact;

import dev.eggio.titan.config.TitanConfig;
import dev.eggio.titan.vr.VrPoseReader.VrPoseSnapshot;
import net.minecraft.block.BlockState;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Server-authoritative impact processing. Both controllers are evaluated
 * independently so a two-handed movement cannot silently discard one hand.
 */
public final class HandImpactEngine {
    private static final Map<UUID, HandSample> LAST_SAMPLES = new HashMap<>();
    private static final Map<UUID, HandCooldown> COOLDOWNS = new HashMap<>();
    private static final Map<UUID, HammerSwingState> HAMMER_SWINGS = new HashMap<>();
    private static final Map<UUID, TriggerState> TRIGGERS = new HashMap<>();
    private static final Map<UUID, GrabState> GRABS = new HashMap<>();
    private static final Map<UUID, String> PLAYER_MODES = new HashMap<>();
    private static final Map<UUID, String> PLAYER_ABILITIES = new HashMap<>();
    private static final Map<UUID, String> SHIELD_MODES = new HashMap<>();
    private static final Map<UUID, java.util.List<SlashWave>> SLASH_WAVES = new HashMap<>();

    private HandImpactEngine() {
    }

    public static void tick(ServerPlayerEntity player, VrPoseSnapshot pose, TitanConfig config) {
        UUID id = player.getUuid();
        if (!player.isAlive() || player.isSpectator()) {
            forget(id);
            return;
        }

        HandSample previous = LAST_SAMPLES.put(id,
                new HandSample(pose.leftHandPosition(), pose.rightHandPosition()));
        if (previous == null) return;
        advanceWaves(player, config);

        String activeMode = PLAYER_MODES.getOrDefault(id, "normal");
        if ("normal".equals(activeMode)) return;

        String selectedWeapon = PLAYER_ABILITIES.getOrDefault(id, config.activeAbility);
        if ("sniper".equals(selectedWeapon)) {
            TriggerState trigger = TRIGGERS.get(id);
            if (trigger != null) {
                if (trigger.leftJustPressed) fireSniper(player, pose.leftHandPosition(), pose.leftHandDirection(), config);
                if (trigger.rightJustPressed) fireSniper(player, pose.rightHandPosition(), pose.rightHandDirection(), config);
                trigger.leftJustPressed = false;
                trigger.rightJustPressed = false;
            }
            return;
        }

        if ("classic".equals(activeMode)) {
            updateGrab(player, pose);
            return;
        }

        HandCooldown cooldown = COOLDOWNS.computeIfAbsent(id, ignored -> new HandCooldown());
        cooldown.tick();

        // Hammer is a two-phase gesture: first raise/prepare the controller,
        // then make a fast downward swing. Merely lowering a stationary hand
        // or making a slow movement never produces an impact.
        if ("hammer".equals(selectedWeapon)) {
            HammerSwingState swing = HAMMER_SWINGS.computeIfAbsent(id, ignored -> new HammerSwingState());
            double scale = Math.max(0.5, Math.min(8.0, config.avatarScale));
            double windupHeight = 0.85 * Math.min(1.5, scale);
            updateHammerHand(player, previous.left(), pose.leftHandPosition(), true,
                    swing, cooldown, config, windupHeight);
            updateHammerHand(player, previous.right(), pose.rightHandPosition(), false,
                    swing, cooldown, config, windupHeight);
            if (cooldown.left == 0 && cooldown.right == 0) COOLDOWNS.remove(id);
            return;
        }
        Vec3d leftDelta = pose.leftHandPosition().subtract(previous.left());
        Vec3d rightDelta = pose.rightHandPosition().subtract(previous.right());
        double leftSpeed = leftDelta.length() * 20.0;
        double rightSpeed = rightDelta.length() * 20.0;
        // Vive tracking noise commonly produces small per-tick deltas. Require
        // a deliberate displacement and speed before any technique can fire.
        double requiredSpeed = Math.max(config.impactThreshold, 5.0);

        if (leftDelta.length() >= 0.22 && leftSpeed >= requiredSpeed && cooldown.left == 0) {
            performGesture(player, previous.left(), pose.leftHandPosition(), leftDelta, leftSpeed, config);
            cooldown.left = config.impactCooldownTicks;
        }
        if (rightDelta.length() >= 0.22 && rightSpeed >= requiredSpeed && cooldown.right == 0) {
            performGesture(player, previous.right(), pose.rightHandPosition(), rightDelta, rightSpeed, config);
            cooldown.right = config.impactCooldownTicks;
        }

        if (cooldown.left == 0 && cooldown.right == 0) COOLDOWNS.remove(id);
    }

    public static void setAbility(ServerPlayerEntity player, String ability) {
        if (java.util.Set.of("shockwave", "pull", "burst", "slam", "repulse", "drill", "quake", "crush",
                "cleave", "dismantle", "spiderweb", "world_cut", "sniper", "hammer").contains(ability)) {
            PLAYER_ABILITIES.put(player.getUuid(), ability);
            PLAYER_MODES.put(player.getUuid(), "sukuna");
        }
    }

    public static void setShieldMode(ServerPlayerEntity player, String mode) {
        if (!java.util.Set.of("off", "all", "mace").contains(mode)) return;
        if ("off".equals(mode)) SHIELD_MODES.remove(player.getUuid());
        else SHIELD_MODES.put(player.getUuid(), mode);
    }

    public static String getShieldMode(ServerPlayerEntity player) {
        return SHIELD_MODES.getOrDefault(player.getUuid(), "off");
    }

    public static boolean blocksDamage(ServerPlayerEntity player) {
        String mode = getShieldMode(player);
        return "all".equals(mode);
    }

    public static void setMode(ServerPlayerEntity player, String mode) {
        if (java.util.Set.of("normal", "classic", "sukuna").contains(mode)) {
            if ("normal".equals(mode)) {
                PLAYER_MODES.remove(player.getUuid());
                GRABS.remove(player.getUuid());
            } else PLAYER_MODES.put(player.getUuid(), mode);
        }
    }

    public static void setTrigger(ServerPlayerEntity player, boolean left, boolean pressed) {
        UUID id = player.getUuid();
        TriggerState state = TRIGGERS.computeIfAbsent(id, ignored -> new TriggerState());
        boolean wasPressed = left ? state.left : state.right;
        if (left) { state.left = pressed; state.leftJustPressed = pressed && !wasPressed; } else { state.right = pressed; state.rightJustPressed = pressed && !wasPressed; }
        if (!pressed && wasPressed) {
            GrabState grab = GRABS.get(id);
            if (grab != null && grab.left == left) {
                GRABS.remove(id);
                ServerPlayerEntity target = player.getEntityWorld() instanceof ServerWorld world
                        ? world.getServer().getPlayerManager().getPlayer(grab.target) : null;
                if (target != null) {
                    Vec3d throwVelocity = (left ? grab.lastLeft : grab.lastRight).multiply(1.35);
                    target.addVelocity(throwVelocity.x, throwVelocity.y + 0.25, throwVelocity.z);
                }
            }
        }
    }

    private static void updateGrab(ServerPlayerEntity player, VrPoseSnapshot pose) {
        UUID id = player.getUuid();
        TriggerState trigger = TRIGGERS.get(id);
        if (trigger == null) return;
        Vec3d left = pose.leftHandPosition();
        Vec3d right = pose.rightHandPosition();
        GrabState held = GRABS.get(id);
        if (held != null) {
            ServerPlayerEntity target = player.getEntityWorld() instanceof ServerWorld world
                    ? world.getServer().getPlayerManager().getPlayer(held.target) : null;
            if (target == null || !target.isAlive()) { GRABS.remove(id); return; }
            Vec3d hand = held.left ? left : right;
            Vec3d delta = hand.subtract(target.getEntityPos());
            Vec3d velocity = delta.multiply(0.55);
            target.addVelocity(velocity.x, velocity.y, velocity.z);
            held.lastLeft = left.subtract(held.previousLeft);
            held.lastRight = right.subtract(held.previousRight);
            held.previousLeft = left;
            held.previousRight = right;
            return;
        }
        if (trigger.leftJustPressed) tryGrabOrPunch(player, left, true, pose);
        if (trigger.rightJustPressed) tryGrabOrPunch(player, right, false, pose);
        trigger.leftJustPressed = false;
        trigger.rightJustPressed = false;
    }

    private static void tryGrabOrPunch(ServerPlayerEntity source, Vec3d hand, boolean left, VrPoseSnapshot pose) {
        ServerWorld world = (ServerWorld) source.getEntityWorld();
        Box area = new Box(hand.x - 1.35, hand.y - 1.35, hand.z - 1.35,
                hand.x + 1.35, hand.y + 1.35, hand.z + 1.35);
        ServerPlayerEntity target = world.getEntitiesByClass(ServerPlayerEntity.class, area,
                candidate -> candidate != source && candidate.isAlive() && !candidate.isSpectator())
                .stream().min(java.util.Comparator.comparingDouble(p -> p.getEntityPos().squaredDistanceTo(hand)))
                .orElse(null);
        if (target == null) return;
        Vec3d delta = target.getEntityPos().subtract(hand);
        if (delta.length() <= 1.15) {
            GRABS.put(source.getUuid(), new GrabState(target.getUuid(), left,
                    pose.leftHandPosition(), pose.rightHandPosition()));
        } else {
            Vec3d punch = delta.normalize().multiply(-1.15);
            target.addVelocity(punch.x, 0.35, punch.z);
        }
    }

    public static void forget(UUID player) {
        TRIGGERS.remove(player);
        GRABS.remove(player);
        PLAYER_MODES.remove(player);
        PLAYER_ABILITIES.remove(player);
        SHIELD_MODES.remove(player);
        LAST_SAMPLES.remove(player);
        COOLDOWNS.remove(player);
        HAMMER_SWINGS.remove(player);
        SLASH_WAVES.remove(player);
    }

    /**
     * Gesture techniques: a fast downward sweep creates Cleave, a sideways
     * sweep creates Dismantle, and a forward thrust creates World Cut.
     * Each technique follows the controller's actual movement segment.
     */
    private static void performGesture(ServerPlayerEntity source, Vec3d from, Vec3d to,
                                       Vec3d delta, double speed, TitanConfig config) {
        String ability = PLAYER_ABILITIES.getOrDefault(source.getUuid(), config.activeAbility);
        Vec3d movement = delta.normalize();
        boolean downward = movement.y < -0.62;
        boolean sideways = Math.abs(movement.x) + Math.abs(movement.z) > 0.72
                && Math.abs(movement.y) < 0.55;
        boolean thrust = movement.dotProduct(source.getRotationVec(1.0F)) > 0.72;

        if ("hammer".equals(ability) && downward) {
            hammerImpact(source, to, movement, speed, config);
            return;
        }
        if ("sniper".equals(ability)) return;
        if ("cleave".equals(ability) && downward) {
            launchAlongGesture(source, from, to, movement, speed, config, true);
            return;
        }
        if ("dismantle".equals(ability) && sideways) {
            launchAlongGesture(source, from, to, movement, speed, config, false);
            return;
        }
        if ("world_cut".equals(ability) && thrust) {
            Vec3d end = to.add(source.getRotationVec(1.0F).multiply(7.0));
            launchAlongGesture(source, to, end, source.getRotationVec(1.0F), speed, config, false);
            return;
        }
        if ("spiderweb".equals(ability) && speed >= config.impactThreshold * 1.4) {
            launchAlongGesture(source, from, to, movement, speed, config, false);
            return;
        }
        // Keep the legacy impact as a fallback for the original menu abilities.
        if (java.util.Set.of("cleave", "dismantle", "spiderweb", "world_cut").contains(ability)) return;
        applyImpact(source, to, speed, config);
    }

    private static void launchAlongGesture(ServerPlayerEntity source, Vec3d start, Vec3d end,
                                            Vec3d direction, double speed, TitanConfig config,
                                            boolean vertical) {
        ServerWorld world = (ServerWorld) source.getEntityWorld();
        // A technique is a travelling slash wave, not an instant particle-only hit.
        Vec3d forward = source.getRotationVec(1.0F).normalize();
        double scale = Math.max(0.5, Math.min(8.0, config.avatarScale));
        SLASH_WAVES.computeIfAbsent(source.getUuid(), ignored -> new java.util.ArrayList<>())
                .add(new SlashWave(start, forward, vertical, 26.0 + scale * 5.0,
                        1.15 + scale * 0.08, Math.min(24.0, 5.0 + scale * 1.4), 1.45));
        for (int i = 0; i <= samples; i++) {
            Vec3d point = start.lerp(end, i / (double) samples);
            Box area = new Box(point.x - hitRadius, point.y - hitRadius, point.z - hitRadius,
                    point.x + hitRadius, point.y + hitRadius, point.z + hitRadius);
            for (ServerPlayerEntity target : world.getEntitiesByClass(ServerPlayerEntity.class, area,
                    candidate -> candidate != source && candidate.isAlive() && !candidate.isSpectator())) {
                Vec3d push = direction.multiply(config.knockbackStrength * (0.55 + intensity * 0.8));
                target.addVelocity(push.x, vertical ? Math.max(0.9, config.verticalKnockback * 2.0) : push.y,
                        push.z);
            }
            if (config.breakBlocks) {
                BlockPos pos = BlockPos.ofFloored(point);
                BlockState state = world.getBlockState(pos);
                if (!state.isAir() && state.getHardness(world, pos) >= 0
                        && (!config.protectBlockEntities || !state.hasBlockEntity())
                        && world.getWorldBorder().contains(pos)) {
                    world.breakBlock(pos, true, source);
                }
            }
        }
    }

    private static void updateHammerHand(ServerPlayerEntity player, Vec3d from, Vec3d to,
                                          boolean left, HammerSwingState swing,
                                          HandCooldown cooldown, TitanConfig config,
                                          double windupHeight) {
        Vec3d delta = to.subtract(from);
        double speed = delta.length() * 20.0;
        double minSwingSpeed = Math.max(config.impactThreshold, 5.0);
        // Arm only after the hand is clearly above shoulder/head level. Small
        // upward tracking jitter must never arm the hammer.
        boolean raised = to.y > player.getY() + Math.max(1.0, windupHeight);
        boolean armed = left ? swing.leftArmed : swing.rightArmed;
        if (raised) armed = true;

        double downwardRatio = delta.lengthSquared() < 1.0E-6
                ? 0.0 : -delta.y / delta.length();
        boolean decisiveDownSwing = delta.y < -0.22 && delta.length() >= 0.25
                && downwardRatio >= 0.70 && speed >= minSwingSpeed;

        int handCooldown = left ? cooldown.left : cooldown.right;
        if (armed && decisiveDownSwing && handCooldown == 0) {
            hammerImpact(player, to, delta.normalize(), speed, config);
            armed = false;
            if (left) cooldown.left = Math.max(4, config.impactCooldownTicks);
            else cooldown.right = Math.max(4, config.impactCooldownTicks);
        }

        if (left) swing.leftArmed = armed;
        else swing.rightArmed = armed;
    }

    private static void applyImpact(ServerPlayerEntity source, Vec3d center,
                                    double handSpeed, TitanConfig config) {
        ServerWorld world = (ServerWorld) source.getEntityWorld();
        double intensity = Math.min(1.0, handSpeed / Math.max(0.01, config.impactThreshold * 2.0));
        double strength = config.knockbackStrength * intensity;
        String ability = PLAYER_ABILITIES.getOrDefault(source.getUuid(), config.activeAbility);

        if (config.launchPlayers && strength > 0) {
            double radius = Math.max(1.0, config.blockRadius + 1.5);
            if ("burst".equals(ability)) radius *= 1.8;
            if ("pull".equals(ability)) strength *= 0.75;
            if ("slam".equals(ability)) strength *= 1.15;
            if ("repulse".equals(ability)) strength *= 1.8;
            if ("quake".equals(ability)) radius *= 1.35;
            if ("crush".equals(ability)) strength *= 1.45;
            Box area = new Box(center.x - radius, center.y - radius, center.z - radius,
                    center.x + radius, center.y + radius, center.z + radius);
            for (ServerPlayerEntity target : world.getEntitiesByClass(
                    ServerPlayerEntity.class, area,
                    candidate -> candidate != source && candidate.isAlive() && !candidate.isSpectator())) {
                Vec3d delta = target.getEntityPos().subtract(center);
                double distance = delta.length();
                if (distance > radius || distance < 0.001) continue;

                Vec3d direction = delta.normalize();
                if ("pull".equals(ability)) direction = direction.multiply(-1.0);
                double falloff = 1.0 - Math.min(1.0, distance / radius);
                Vec3d impulse = direction.multiply(strength * (0.35 + falloff));
                target.addVelocity(impulse.x,
                        Math.max((("slam".equals(ability) || "crush".equals(ability) || "quake".equals(ability)) ? config.verticalKnockback * 2.2 : config.verticalKnockback) * intensity,
                                impulse.y + config.verticalKnockback * intensity),
                        impulse.z);
            }
        }

        if (config.breakBlocks && config.blockRadius > 0) {
            int radius = config.blockRadius;
            if ("burst".equals(ability)) radius = Math.min(8, Math.max(1, config.blockRadius * 2));
            if ("quake".equals(ability)) radius = Math.min(8, config.blockRadius + 1);
            if ("drill".equals(ability)) radius = 1;
            if ("pull".equals(ability) || "repulse".equals(ability) || "crush".equals(ability)) radius = 0;
            breakBlocks(world, source, center, radius, config.protectBlockEntities);
        }
    }


    private static void fireSniper(ServerPlayerEntity source, Vec3d origin, Vec3d aim,
                                   TitanConfig config) {
        Vec3d direction = aim.normalize();
        if (direction.lengthSquared() < 0.5) direction = source.getRotationVec(1.0F);
        double scale = Math.max(0.5, Math.min(8.0, config.avatarScale));
        SLASH_WAVES.computeIfAbsent(source.getUuid(), ignored -> new java.util.ArrayList<>())
                .add(new SlashWave(origin, direction, false, Math.min(160.0, 60.0 + 14.0 * scale),
                        Math.max(0.16, 0.12 * scale), Math.min(40.0, 7.0 * scale), 3.6));
    }

    private static void advanceWaves(ServerPlayerEntity source, TitanConfig config) {
        java.util.List<SlashWave> waves = SLASH_WAVES.get(source.getUuid());
        if (waves == null || waves.isEmpty()) return;
        ServerWorld world = (ServerWorld) source.getEntityWorld();
        waves.removeIf(wave -> {
            Vec3d next = wave.position.add(wave.direction.multiply(wave.speed));
            var hit = world.raycast(new RaycastContext(wave.position, next,
                    RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, source));
            if (hit.getType() == net.minecraft.util.hit.HitResult.Type.BLOCK) return true;
            wave.position = next;
            wave.travelled += wave.speed;
            wave.age++;
            world.spawnParticles(net.minecraft.particle.ParticleTypes.END_ROD,
                    next.x, next.y, next.z, 3, 0.035, 0.035, 0.035, 0.005);
            Vec3d side = wave.direction.crossProduct(new Vec3d(0, 1, 0));
            if (side.lengthSquared() < 0.001) side = new Vec3d(1, 0, 0);
            side = side.normalize();
            for (int i = -2; i <= 2; i++) {
                Vec3d p = next.add(side.multiply(i * wave.radius * 0.42));
                world.spawnParticles(net.minecraft.particle.ParticleTypes.CRIT,
                        p.x, p.y, p.z, 1, 0, 0, 0, 0);
            }
            Box hitBox = new Box(next.x - wave.radius, next.y - wave.radius, next.z - wave.radius,
                    next.x + wave.radius, next.y + wave.radius, next.z + wave.radius);
            for (ServerPlayerEntity target : world.getEntitiesByClass(ServerPlayerEntity.class, hitBox,
                    p -> p != source && p.isAlive() && !p.isSpectator() && !wave.hit.contains(p.getUuid()))) {
                wave.hit.add(target.getUuid());
                target.damage(world, world.getDamageSources().playerAttack(source), (float) wave.damage);
                Vec3d impulse = wave.direction.multiply(Math.min(2.8, 0.8 + wave.damage * 0.055));
                target.addVelocity(impulse.x, Math.max(0.12, impulse.y + 0.12), impulse.z);
            }
            return wave.travelled >= wave.range || wave.age > 100;
        });
        if (waves.isEmpty()) SLASH_WAVES.remove(source.getUuid());
    }

    private static void legacyFireSniperUnused(ServerPlayerEntity source, Vec3d origin, Vec3d aim,
                                   TitanConfig config) {
        ServerWorld world = (ServerWorld) source.getEntityWorld();
        double scale = Math.max(0.5, Math.min(8.0, config.avatarScale));
        double range = Math.min(160.0, 24.0 * scale);
        double hitRadius = Math.max(0.18, 0.12 * scale);
        double damage = Math.min(40.0, 5.0 * scale);
        Vec3d direction = aim.normalize();
        if (direction.lengthSquared() < 0.5) direction = source.getRotationVec(1.0F);
        Vec3d end = origin.add(direction.multiply(range));
        Box search = new Box(origin, end).expand(hitRadius + 1.0);
        ServerPlayerEntity target = null;
        double bestAlong = Double.MAX_VALUE;
        for (ServerPlayerEntity candidate : world.getEntitiesByClass(ServerPlayerEntity.class, search,
                p -> p != source && p.isAlive() && !p.isSpectator())) {
            Vec3d toTarget = candidate.getEntityPos().add(0, candidate.getHeight() * 0.5, 0).subtract(origin);
            double along = toTarget.dotProduct(direction);
            if (along < 0 || along > range || along >= bestAlong) continue;
            double distance = toTarget.subtract(direction.multiply(along)).length();
            if (distance <= hitRadius + candidate.getWidth() * 0.35) {
                target = candidate;
                bestAlong = along;
            }
        }
        if (target != null) {
            target.damage(world, world.getDamageSources().playerAttack(source), (float) damage);
            Vec3d push = direction.multiply(Math.min(2.2, 0.35 + scale * 0.18));
            target.addVelocity(push.x, Math.max(0.08, push.y + 0.08), push.z);
            world.spawnParticles(net.minecraft.particle.ParticleTypes.CRIT,
                    target.getX(), target.getY() + target.getHeight() * 0.5, target.getZ(),
                    12, 0.18, 0.18, 0.18, 0.02);
        } else {
            world.spawnParticles(net.minecraft.particle.ParticleTypes.END_ROD,
                    end.x, end.y, end.z, 3, 0.04, 0.04, 0.04, 0.0);
        }
    }

    private static void hammerImpact(ServerPlayerEntity source, Vec3d center, Vec3d direction,
                                     double handSpeed, TitanConfig config) {
        ServerWorld world = (ServerWorld) source.getEntityWorld();
        double scale = Math.max(0.5, Math.min(8.0, config.avatarScale));
        double baseRadius = Math.min(12.0, 1.6 * scale);
        double minimumSpeed = Math.max(config.impactThreshold, 2.2);
        // Power grows with the actual swing velocity; very fast swings can
        // exceed the baseline hit strength, while remaining server-capped.
        double power = Math.max(0.15, Math.min(2.25,
                (handSpeed - minimumSpeed * 0.35) / Math.max(0.1, minimumSpeed * 0.9)));
        double radius = Math.min(14.0, baseRadius * (0.85 + power * 0.15));
        double damage = Math.min(48.0, 3.5 * scale * power);
        Box area = new Box(center.x - radius, center.y - radius, center.z - radius,
                center.x + radius, center.y + radius, center.z + radius);
        for (ServerPlayerEntity target : world.getEntitiesByClass(ServerPlayerEntity.class, area,
                p -> p != source && p.isAlive() && !p.isSpectator())) {
            Vec3d delta = target.getEntityPos().subtract(center);
            double distance = delta.length();
            if (distance > radius || distance < 0.001) continue;
            double falloff = 1.0 - distance / radius;
            target.damage(world, world.getDamageSources().playerAttack(source),
                    (float) (damage * (0.45 + 0.55 * falloff)));
            Vec3d push = delta.normalize().multiply((1.0 + scale * 0.32) * power);
            target.addVelocity(push.x, Math.max(0.45, push.y + 0.45 + scale * 0.08 * power), push.z);
        }
        int particles = Math.min(72, 8 + (int) (scale * 4 * power));
        world.spawnParticles(net.minecraft.particle.ParticleTypes.CLOUD,
                center.x, center.y, center.z, particles, radius * 0.28, 0.08 + power * 0.04, radius * 0.28, 0.025 + power * 0.015);
        world.spawnParticles(new BlockStateParticleEffect(net.minecraft.particle.ParticleTypes.BLOCK,
                        net.minecraft.block.Blocks.DEEPSLATE.getDefaultState()),
                center.x, center.y, center.z, particles / 2,
                radius * 0.2, 0.12, radius * 0.2, 0.08 + power * 0.025);
        if (config.breakBlocks && config.blockRadius > 0) {
            int blockRadius = Math.min(8, (int) Math.ceil(config.blockRadius * scale / 3.0));
            breakBlocks(world, source, center, blockRadius, config.protectBlockEntities);
        }
    }

    private static void spawnSlashVisual(ServerWorld world, Vec3d start, Vec3d end, boolean vertical) {
        // A capped, one-shot trail: at most 18 bright points plus a small impact cue.
        double length = start.distanceTo(end);
        int points = Math.max(2, Math.min(18, (int) Math.ceil(length * 2.2)));
        for (int i = 0; i <= points; i++) {
            Vec3d point = start.lerp(end, i / (double) points);
            world.spawnParticles(net.minecraft.particle.ParticleTypes.END_ROD,
                    point.x, point.y, point.z, 1, 0.0, 0.0, 0.0, 0.0);
            if ((i & 2) == 0) {
                world.spawnParticles(net.minecraft.particle.ParticleTypes.CRIT,
                        point.x, point.y, point.z, 1, 0.015, 0.015, 0.015, 0.0);
            }
        }
        world.spawnParticles(net.minecraft.particle.ParticleTypes.SWEEP_ATTACK,
                end.x, end.y, end.z, 1, 0.0, 0.0, 0.0, 0.0);
        world.spawnParticles(net.minecraft.particle.ParticleTypes.CLOUD,
                end.x, end.y, end.z, 5, 0.10, 0.08, 0.10, 0.015);
    }

    private static void breakBlocks(ServerWorld world, ServerPlayerEntity source,
                                    Vec3d center, int radius, boolean protectBlockEntities) {
        BlockPos origin = BlockPos.ofFloored(center);
        int radiusSquared = radius * radius;
        BlockPos.Mutable pos = new BlockPos.Mutable();

        for (int x = -radius; x <= radius; x++) {
            for (int y = -radius; y <= radius; y++) {
                for (int z = -radius; z <= radius; z++) {
                    if (x * x + y * y + z * z > radiusSquared) continue;
                    pos.set(origin.getX() + x, origin.getY() + y, origin.getZ() + z);
                    BlockState state = world.getBlockState(pos);
                    if (state.isAir() || state.getHardness(world, pos) < 0) continue;
                    if (protectBlockEntities && state.hasBlockEntity()) continue;
                    if (!world.getWorldBorder().contains(pos)) continue;
                    world.breakBlock(pos, true, source);
                }
            }
        }
    }

    private static final class SlashWave {
        private Vec3d position;
        private final Vec3d direction;
        private final boolean vertical;
        private final double range;
        private final double radius;
        private final double damage;
        private final double speed;
        private double travelled;
        private int age;
        private final java.util.Set<UUID> hit = new java.util.HashSet<>();
        private SlashWave(Vec3d position, Vec3d direction, boolean vertical, double range,
                          double radius, double damage, double speed) {
            this.position = position;
            this.direction = direction.normalize();
            this.vertical = vertical;
            this.range = range;
            this.radius = radius;
            this.damage = damage;
            this.speed = speed;
        }
    }

    private static final class HammerSwingState {
        private boolean leftArmed;
        private boolean rightArmed;
    }

    private static final class TriggerState {
        private boolean left;
        private boolean right;
        private boolean leftJustPressed;
        private boolean rightJustPressed;
    }
    private static final class GrabState {
        private final UUID target; private final boolean left;
        private Vec3d previousLeft; private Vec3d previousRight;
        private Vec3d lastLeft = Vec3d.ZERO; private Vec3d lastRight = Vec3d.ZERO;
        private GrabState(UUID target, boolean left, Vec3d previousLeft, Vec3d previousRight) {
            this.target = target; this.left = left;
            this.previousLeft = previousLeft; this.previousRight = previousRight;
        }
    }

    private record HandSample(Vec3d left, Vec3d right) {
    }

    private static final class HandCooldown {
        private int left;
        private int right;

        private void tick() {
            if (left > 0) left--;
            if (right > 0) right--;
        }
    }
}
