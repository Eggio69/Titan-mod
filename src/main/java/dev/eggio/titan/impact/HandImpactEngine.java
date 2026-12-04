package dev.eggio.titan.impact;

import dev.eggio.titan.config.TitanConfig;
import dev.eggio.titan.vr.VrPoseReader.VrPoseSnapshot;
import net.minecraft.block.BlockState;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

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

        HandCooldown cooldown = COOLDOWNS.computeIfAbsent(id, ignored -> new HandCooldown());
        cooldown.tick();

        Vec3d leftDelta = pose.leftHandPosition().subtract(previous.left());
        Vec3d rightDelta = pose.rightHandPosition().subtract(previous.right());
        double leftSpeed = leftDelta.length() * 20.0;
        double rightSpeed = rightDelta.length() * 20.0;

        if (leftSpeed >= config.impactThreshold && cooldown.left == 0) {
            performGesture(player, previous.left(), pose.leftHandPosition(), leftDelta, leftSpeed, config);
            cooldown.left = config.impactCooldownTicks;
        }
        if (rightSpeed >= config.impactThreshold && cooldown.right == 0) {
            performGesture(player, previous.right(), pose.rightHandPosition(), rightDelta, rightSpeed, config);
            cooldown.right = config.impactCooldownTicks;
        }

        if (cooldown.left == 0 && cooldown.right == 0) COOLDOWNS.remove(id);
    }

    public static void forget(UUID player) {
        LAST_SAMPLES.remove(player);
        COOLDOWNS.remove(player);
    }

    /**
     * Gesture techniques: a fast downward sweep creates Cleave, a sideways
     * sweep creates Dismantle, and a forward thrust creates World Cut.
     * Each technique follows the controller's actual movement segment.
     */
    private static void performGesture(ServerPlayerEntity source, Vec3d from, Vec3d to,
                                       Vec3d delta, double speed, TitanConfig config) {
        String ability = config.activeAbility;
        Vec3d movement = delta.normalize();
        boolean downward = movement.y < -0.62;
        boolean sideways = Math.abs(movement.x) + Math.abs(movement.z) > 0.72
                && Math.abs(movement.y) < 0.55;
        boolean thrust = movement.dotProduct(source.getRotationVec(1.0F)) > 0.72;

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
        applyImpact(source, to, speed, config);
    }

    private static void launchAlongGesture(ServerPlayerEntity source, Vec3d start, Vec3d end,
                                            Vec3d direction, double speed, TitanConfig config,
                                            boolean vertical) {
        ServerWorld world = (ServerWorld) source.getEntityWorld();
        double intensity = Math.min(1.0, speed / Math.max(0.01, config.impactThreshold * 2.0));
        int samples = Math.max(1, (int) Math.ceil(start.distanceTo(end) * 3.0));
        double hitRadius = 0.85;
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

    private static void applyImpact(ServerPlayerEntity source, Vec3d center,
                                    double handSpeed, TitanConfig config) {
        ServerWorld world = (ServerWorld) source.getEntityWorld();
        double intensity = Math.min(1.0, handSpeed / Math.max(0.01, config.impactThreshold * 2.0));
        double strength = config.knockbackStrength * intensity;
        String ability = config.activeAbility;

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
