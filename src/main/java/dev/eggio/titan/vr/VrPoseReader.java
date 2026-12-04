package dev.eggio.titan.vr;

import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.Vec3d;
import org.vivecraft.api.VRAPI;
import org.vivecraft.api.data.VRPose;

/**
 * Reads the authoritative server-side Vivecraft pose for a connected VR player.
 * Both hands are captured independently; handedness does not change their identity.
 */
public final class VrPoseReader {
    private VrPoseReader() {
    }

    public static VrPoseSnapshot read(ServerPlayerEntity player) {
        VRAPI api = VRAPI.instance();
        if (api == null || !api.isVRPlayer(player)) {
            return null;
        }

        VRPose pose = api.getVRPose(player);
        if (pose == null) {
            return null;
        }

        var head = pose.getHead();
        var leftHand = pose.getOffHand();
        var rightHand = pose.getMainHand();

        if (head == null || leftHand == null || rightHand == null) {
            return null;
        }

        return new VrPoseSnapshot(
                head.getPos(), head.getDir(),
                leftHand.getPos(), leftHand.getDir(),
                rightHand.getPos(), rightHand.getDir(),
                pose.isSeated(), pose.isLeftHanded()
        );
    }

    public record VrPoseSnapshot(
            Vec3d headPosition,
            Vec3d headDirection,
            Vec3d leftHandPosition,
            Vec3d leftHandDirection,
            Vec3d rightHandPosition,
            Vec3d rightHandDirection,
            boolean seated,
            boolean leftHanded
    ) {
    }
}
