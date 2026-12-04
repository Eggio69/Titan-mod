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
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * Server-authoritative impact processing. A hand impact is inferred from the
 * distance travelled between consecutive server-received Vivecraft poses.
 */
public final class HandImpactEngine {
    private static final Map<UUID, HandSample> LAST_SAMPLES = new HashMap<>();
    private static final Map<UUID, Integer> COOLDOWNS = new HashMap<>();

    private HandImpactEngine() {
    }

    public static void tick(ServerPlayerEntity player, VrPoseSnapshot pose, TitanConfig config) {
        UUID id = player.getUuid();
        if (!player.isAlive() || player.isSpectator()) {
            LAST_SAMPLES.remove(id);
            return;
        }

        HandSample previous = LAST_SAMPLES.put(id,
                new HandSample(pose.leftHandPosition(), pose.rightHandPosition()));
        if (previous == null) return;

        if (COOLDOWNS.getOrDefault(id, 0) > 0) return;

        double leftSpeed = pose.leftHandPosition().distanceTo(previous.left()) * 20.0;
        double rightSpeed = pose.rightHandPosition().distanceTo(previous.right()) * 20.0;

        boolean leftHit = leftSpeed >= config.impactThreshold;
        boolean rightHit = rightSpeed >= config.impactThreshold;
        if (!leftHit && !rightHit) return;

        Vec3d impactPoint;
        double speed;
        if (leftSpeed >= rightSpeed) {
            impactPoint = pose.leftHandPosition();
            speed = leftSpeed;
        } else {
            impactPoint = pose.rightHandPosition();
            speed = rightSpeed;
        }

        applyImpact(player, impactPoint, speed, config);
        COOLDOWNS.put(id, config.impactCooldownTicks);
    }

    public static void tickCooldowns() {
        Iterator<Map.Entry<UUID, Integer>> iterator = COOLDOWNS.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<UUID, Integer> entry = iterator.next();
            int next = entry.getValue() - 1;
            if (next <= 0) iterator.remove();
            else entry.setValue(next);
        }
    }

    public static void forget(UUID player) {
        LAST_SAMPLES.remove(player);
        COOLDOWNS.remove(player);
    }

    private static void applyImpact(ServerPlayerEntity source, Vec3d center,
                                    double handSpeed, TitanConfig config) {
        ServerWorld world = source.getServerWorld();
        double strength = Math.min(config.knockbackStrength, config.knockbackStrength
                * Math.max(0.35, handSpeed / Math.max(0.01, config.impactThreshold)));

        if (config.launchPlayers) {
            double radius = Math.max(1.0, config.blockRadius + 1.5);
            Box area = new Box(center.x - radius, center.y - radius, center.z - radius,
                    center.x + radius, center.y + radius, center.z + radius);
            for (ServerPlayerEntity target : world.getEntitiesByClass(
                    ServerPlayerEntity.class, area,
                    candidate -> candidate != source && candidate.isAlive() && !candidate.isSpectator())) {
                Vec3d delta = target.getPos().subtract(center);
                double distance = Math.max(0.35, delta.length());
                if (distance > radius) continue;
                Vec3d direction = delta.normalize();
                double falloff = 1.0 - Math.min(1.0, distance / radius);
                Vec3d impulse = direction.multiply(strength * (0.35 + falloff));
                target.addVelocity(impulse.x, Math.max(config.verticalKnockback, impulse.y + config.verticalKnockback),
                        impulse.z);
                target.velocityModified = true;
            }
        }

        if (config.breakBlocks && config.blockRadius > 0) {
            breakBlocks(world, source, center, config.blockRadius, config.protectBlockEntities);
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
}
