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

        double leftSpeed = pose.leftHandPosition().distanceTo(previous.left()) * 20.0;
        double rightSpeed = pose.rightHandPosition().distanceTo(previous.right()) * 20.0;

        if (leftSpeed >= config.impactThreshold && cooldown.left == 0) {
            applyImpact(player, pose.leftHandPosition(), leftSpeed, config);
            cooldown.left = config.impactCooldownTicks;
        }
        if (rightSpeed >= config.impactThreshold && cooldown.right == 0) {
            applyImpact(player, pose.rightHandPosition(), rightSpeed, config);
            cooldown.right = config.impactCooldownTicks;
        }

        if (cooldown.left == 0 && cooldown.right == 0) COOLDOWNS.remove(id);
    }

    public static void forget(UUID player) {
        LAST_SAMPLES.remove(player);
        COOLDOWNS.remove(player);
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
            if ("drill".equals(ability)) radius = Math.min(8, Math.max(1, config.blockRadius));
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
