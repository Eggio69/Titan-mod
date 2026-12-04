package dev.eggio.titan.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.Vec3d;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * Optional client integration. Vivecraft classes are resolved only at runtime,
 * so installing Titan on a non-VR client does not cause class-loading failures.
 */
public final class TitanModClient implements ClientModInitializer {
    private static final double MENU_TOUCH_DISTANCE = 0.20;
    private static boolean wasOpeningGesture;
    private static boolean wasLeftTrigger;
    private static boolean wasRightTrigger;

    @Override
    public void onInitializeClient() {
        TitanClientSettings.load();
        ClientTickEvents.END_CLIENT_TICK.register(TitanModClient::tickMenuGesture);
    }

    private static void tickMenuGesture(MinecraftClient client) {
        if (client.player == null || client.world == null || !isVrRunning()) {
            wasOpeningGesture = false;
            wasLeftTrigger = false;
            wasRightTrigger = false;
            return;
        }

        if (client.currentScreen == null && TitanClientSettings.areHintsEnabled()
                && !TitanClientSettings.isTutorialCompleted()) {
            TitanClientSettings.setTutorialCompleted(true);
            client.setScreen(new TitanTutorialScreen());
            wasOpeningGesture = false;
            return;
        }

        if (client.currentScreen != null) {
            wasOpeningGesture = false;
            return;
        }

        try {
            Object renderingApi = invokeStatic(
                    "org.vivecraft.api.client.VRRenderingAPI", "instance");
            Object pose = invoke(renderingApi, "getWorldRenderPose", client.player);
            if (pose == null) return;

            Object offHand = invoke(pose, "getOffHand");
            Object mainHand = invoke(pose, "getMainHand");
            if (offHand == null || mainHand == null) return;

            boolean leftHanded = Boolean.TRUE.equals(invoke(pose, "isLeftHanded"));
            Vec3d leftPos = vector(invoke(leftHanded ? mainHand : offHand, "getPos"));
            Vec3d rightPos = vector(invoke(leftHanded ? offHand : mainHand, "getPos"));
            if (leftPos == null || rightPos == null) return;

            Object vr = invokeStatic("org.vivecraft.client_vr.provider.MCVR", "get");
            Object attack = invoke(vr, "getInputAction", "vivecraft.key.attack");
            boolean attackPressed = Boolean.TRUE.equals(invoke(attack, "isButtonPressed"));
            boolean leftPressed = attackPressed && "LEFT".equals(handName(invoke(attack, "getCurrentHand")));
            boolean rightPressed = attackPressed && "RIGHT".equals(handName(invoke(attack, "getCurrentHand")));
            if (leftPressed != wasLeftTrigger) {
                sendCommand(client, "titan trigger left " + leftPressed);
                wasLeftTrigger = leftPressed;
            }
            if (rightPressed != wasRightTrigger) {
                sendCommand(client, "titan trigger right " + rightPressed);
                wasRightTrigger = rightPressed;
            }

            Object action = invoke(vr, "getInputAction", "vivecraft.key.vrinteract");
            boolean rightInteract = Boolean.TRUE.equals(invoke(action, "isButtonPressed"))
                    && "RIGHT".equals(handName(invoke(action, "getCurrentHand")));
            boolean gesture = leftPos.distanceTo(rightPos) <= MENU_TOUCH_DISTANCE && rightInteract;
            if (gesture && !wasOpeningGesture) client.setScreen(new TitanMenuScreen());
            wasOpeningGesture = gesture;
        } catch (Throwable ignored) {
            // Vivecraft is optional and may be absent or still initializing.
        }
    }

    private static boolean isVrRunning() {
        try {
            Class<?> state = Class.forName("org.vivecraft.client_vr.VRState");
            Field field = state.getField("VR_RUNNING");
            return field.getBoolean(null);
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static String handName(Object hand) {
        return hand == null ? "" : hand.toString();
    }

    private static Vec3d vector(Object value) {
        return value instanceof Vec3d vec ? vec : null;
    }

    private static Object invokeStatic(String className, String methodName, Object... args)
            throws ReflectiveOperationException {
        Class<?> type = Class.forName(className);
        return invokeMethod(null, type, methodName, args);
    }

    private static Object invoke(Object target, String methodName, Object... args)
            throws ReflectiveOperationException {
        if (target == null) return null;
        return invokeMethod(target, target.getClass(), methodName, args);
    }

    private static Object invokeMethod(Object target, Class<?> type, String methodName, Object... args)
            throws ReflectiveOperationException {
        for (Method method : type.getMethods()) {
            if (!method.getName().equals(methodName) || method.getParameterCount() != args.length) continue;
            Class<?>[] parameterTypes = method.getParameterTypes();
            boolean matches = true;
            for (int i = 0; i < parameterTypes.length; i++) {
                if (args[i] != null && !parameterTypes[i].isAssignableFrom(args[i].getClass())) {
                    matches = false;
                    break;
                }
            }
            if (matches) return method.invoke(target, args);
        }
        throw new NoSuchMethodException(type.getName() + "#" + methodName);
    }

    private static void sendCommand(MinecraftClient client, String command) {
        if (client.getNetworkHandler() != null) client.getNetworkHandler().sendChatCommand(command);
    }
}
