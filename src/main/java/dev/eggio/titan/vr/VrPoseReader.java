package dev.eggio.titan.vr;

import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.Vec3d;

import java.lang.reflect.Method;

/**
 * Optional Vivecraft server integration.
 *
 * All Vivecraft access is reflective so a dedicated server can load Titan even
 * when Vivecraft is not installed. VR mechanics simply remain inactive until
 * Vivecraft's server API is available and the player is recognized as a VR user.
 */
public final class VrPoseReader {
    private static final String API_CLASS = "org.vivecraft.api.VRAPI";

    private VrPoseReader() {
    }

    public static VrPoseSnapshot read(ServerPlayerEntity player) {
        try {
            Class<?> apiClass = Class.forName(API_CLASS, false, VrPoseReader.class.getClassLoader());
            Object api = invokeStatic(apiClass, "instance");
            if (api == null || !Boolean.TRUE.equals(invoke(api, "isVRPlayer", player))) return null;

            Object pose = invoke(api, "getVRPose", player);
            if (pose == null) return null;

            Object head = invoke(pose, "getHead");
            Object offHand = invoke(pose, "getOffHand");
            Object mainHand = invoke(pose, "getMainHand");
            if (head == null || offHand == null || mainHand == null) return null;

            Vec3d headPos = vector(invoke(head, "getPos"));
            Vec3d headDir = vector(invoke(head, "getDir"));
            Vec3d offPos = vector(invoke(offHand, "getPos"));
            Vec3d mainPos = vector(invoke(mainHand, "getPos"));
            Vec3d offDir = vector(invoke(offHand, "getDir"));
            Vec3d mainDir = vector(invoke(mainHand, "getDir"));
            if (headPos == null || headDir == null || offPos == null || mainPos == null
                    || offDir == null || mainDir == null) return null;

            boolean leftHanded = Boolean.TRUE.equals(invoke(pose, "isLeftHanded"));
            boolean seated = Boolean.TRUE.equals(invoke(pose, "isSeated"));
            Vec3d leftPos = leftHanded ? mainPos : offPos;
            Vec3d rightPos = leftHanded ? offPos : mainPos;
            Vec3d leftDir = leftHanded ? mainDir : offDir;
            Vec3d rightDir = leftHanded ? offDir : mainDir;

            return new VrPoseSnapshot(headPos, headDir, leftPos, leftDir,
                    rightPos, rightDir, seated, leftHanded);
        } catch (ClassNotFoundException ignored) {
            // Vivecraft is an optional integration, not a hard dependency.
            return null;
        } catch (ReflectiveOperationException | LinkageError ignored) {
            // Covers Vivecraft API differences and partial initialization safely.
            return null;
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    private static Vec3d vector(Object value) {
        return value instanceof Vec3d vec ? vec : null;
    }

    private static Object invokeStatic(Class<?> owner, String name) throws ReflectiveOperationException {
        Method method = owner.getMethod(name);
        return method.invoke(null);
    }

    private static Object invoke(Object target, String name, Object... args) throws ReflectiveOperationException {
        if (target == null) return null;
        for (Method method : target.getClass().getMethods()) {
            if (!method.getName().equals(name) || method.getParameterCount() != args.length) continue;
            Class<?>[] types = method.getParameterTypes();
            boolean matches = true;
            for (int i = 0; i < types.length; i++) {
                if (args[i] != null && !types[i].isAssignableFrom(args[i].getClass())) {
                    matches = false;
                    break;
                }
            }
            if (matches) return method.invoke(target, args);
        }
        throw new NoSuchMethodException(target.getClass().getName() + "#" + name);
    }

    public record VrPoseSnapshot(
            Vec3d headPosition, Vec3d headDirection,
            Vec3d leftHandPosition, Vec3d leftHandDirection,
            Vec3d rightHandPosition, Vec3d rightHandDirection,
            boolean seated, boolean leftHanded
    ) {
    }
}
