package dev.eggio.titan;

import dev.eggio.titan.config.TitanConfig;
import dev.eggio.titan.impact.HandImpactEngine;
import dev.eggio.titan.vr.VrPoseReader;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.Items;
import net.minecraft.command.permission.Permission;
import net.minecraft.command.permission.PermissionLevel;

public final class TitanServer {
    private TitanServer() {
    }

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(TitanServer::tick);
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
            if (!(entity instanceof ServerPlayerEntity player)) return true;
            if (HandImpactEngine.blocksDamage(player)) return false;
            if ("mace".equals(HandImpactEngine.getShieldMode(player))
                    && source.getAttacker() instanceof LivingEntity attacker
                    && (attacker.getMainHandStack().isOf(Items.MACE)
                    || attacker.getOffHandStack().isOf(Items.MACE))) return false;
            return true;
        });
    }

    private static void tick(MinecraftServer server) {
        TitanConfig config = TitanConfig.get();
        if (!config.enabled) {
            for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
                HandImpactEngine.forget(player.getUuid());
            }
            return;
        }

        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
            if (!player.getPermissions().hasPermission(new Permission.Level(PermissionLevel.fromLevel(config.permissionLevel)))) {
                HandImpactEngine.forget(player.getUuid());
                continue;
            }

            VrPoseReader.VrPoseSnapshot pose = VrPoseReader.read(player);
            if (pose == null) {
                HandImpactEngine.forget(player.getUuid());
                continue;
            }
            HandImpactEngine.tick(player, pose, config);
        }
    }
}
