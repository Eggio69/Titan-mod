package dev.eggio.titan.vr;

import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.Vec3d;
import org.vivecraft.api.VRAPI;
import org.vivecraft.api.data.VRPose;

/**
 * Adapter between Vivecraft's server API and Titan's internal pose representation.
 * Vivecraft documents body-part positions as Minecraft world-space coordinates.
 */
public final class VrPoseReader {
    private VrPoseReader() {
    }

    public static VrPoseSnapshot read(ServerPlayerEntity player) {
        VRAPI api = VRAPI.instance();
        if (api == null || !api.isVRPlayer(player)) return null;

        VRPose pose = api.getVRPose(player);
        if (pose == null || pose.getHead() == null
                || pose.getOffHand() == null || pose.getMainHand() == null) {
            return null;
        }

        return new VrPoseSnapshot(
                pose.getHead().getPos(), pose.getHead().getDir(),
                pose.getOffHand().getPos(), pose.getOffHand().getDir(),
                pose.getMainHand().getPos(), pose.getMainHand().getDir(),
                pose.isSeated(), pose.isLeftHanded()
        );
    }

    public record VrPoseSnapshot(
            Vec3d headPosition, Vec3d headDirection,
            Vec3d leftHandPosition, Vec3d leftHandDirection,
            Vec3d rightHandPosition, Vec3d rightHandDirection,
            boolean seated, boolean leftHanded
    ) {
    }
}
