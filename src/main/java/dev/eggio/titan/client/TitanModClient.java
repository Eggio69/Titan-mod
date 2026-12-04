package dev.eggio.titan.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.GameMenuScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import dev.eggio.titan.mixin.client.ScreenAccessor;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.ParticleTypes;
import dev.eggio.titan.TitanMod;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import java.lang.reflect.Method;

/**
 * Optional client integration. Vivecraft classes are resolved only at runtime,
 * so installing Titan on a non-VR client does not cause class-loading failures.
 */
public final class TitanModClient implements ClientModInitializer {
    private static final double MENU_TOUCH_DISTANCE = 0.28;
    private static boolean wasMenuGesture;
    private static boolean reportedClientApiError;
    private static boolean wasLeftTrigger;
    private static boolean wasRightTrigger;
    private static boolean wasScopeButton;
    private static boolean scopeActive;
    private static Integer previousFov;
    private static int auraTick;
    private static final Set<UUID> locallyGlowing = new HashSet<>();

    @Override
    public void onInitializeClient() {
        TitanClientSettings.load();
        TitanMod.LOGGER.info("Titan client initialized; VR menu input listener registered.");
        ClientTickEvents.END_CLIENT_TICK.register(TitanModClient::tickMenuGesture);
        // Reliable non-gesture entry point: add a normal clickable button to the pause menu.
        ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
            if (screen instanceof GameMenuScreen) {
                ((ScreenAccessor) screen).titan$addDrawableChild(ButtonWidget.builder(Text.literal("Titan Menu"), button ->
                                client.setScreen(new TitanMenuScreen()))
                        .dimensions(Math.max(4, scaledWidth - 112), 8, 108, 20)
                        .build());
            }
        });
    }

    private static void tickMenuGesture(MinecraftClient client) {
        tickPlayerHighlights(client);
        if (client.player == null || client.world == null || !isVrActive()) {
            setScope(client, false);
            wasScopeButton = false;
            wasMenuGesture = false;
            wasLeftTrigger = false;
            wasRightTrigger = false;
            return;
        }

        if (client.currentScreen == null && TitanClientSettings.areHintsEnabled()
                && !TitanClientSettings.isTutorialCompleted()) {
            TitanClientSettings.setTutorialCompleted(true);
            client.setScreen(new TitanTutorialScreen());
            wasMenuGesture = false;
            return;
        }

        try {
            // Local-player poses belong to VRClientAPI, not VRRenderingAPI.
            Object clientApi = invokeStatic(
                    "org.vivecraft.api.client.VRClientAPI", "instance");
            Object pose = invoke(clientApi, "getWorldRenderPose");
            if (pose == null) pose = invoke(clientApi, "getPostTickWorldPose");
            if (pose == null) {
                if (!reportedClientApiError) {
                    TitanMod.LOGGER.warn("Titan VR menu: Vivecraft returned no local VR pose yet.");
                    reportedClientApiError = true;
                }
                return;
            }
            reportedClientApiError = false;

            Object offHand = invoke(pose, "getOffHand");
            Object mainHand = invoke(pose, "getMainHand");
            if (offHand == null || mainHand == null) return;

            boolean leftHanded = Boolean.TRUE.equals(invoke(pose, "isLeftHanded"));
            Vec3d leftPos = vector(invoke(leftHanded ? mainHand : offHand, "getPos"));
            Vec3d rightPos = vector(invoke(leftHanded ? offHand : mainHand, "getPos"));
            if (leftPos == null || rightPos == null) return;

            Object vr = invokeStatic("org.vivecraft.client_vr.provider.MCVR", "get");
            // Vivecraft 1.21.11-1.3.15 does not expose "vivecraft.key.attack"
            // or "vivecraft.key.use" as OpenVR actions. Controller triggers are
            // mapped to "vivecraft.key.vrinteract" in its Oculus bindings.
            Object interactAction = invoke(vr, "getInputAction", "vivecraft.key.vrinteract");
            boolean interactPressed = Boolean.TRUE.equals(invoke(interactAction, "isButtonPressed"));
            String interactHand = handName(invoke(interactAction, "getCurrentHand"));
            boolean leftPressed = interactPressed && "LEFT".equals(interactHand);
            boolean rightPressed = interactPressed && "RIGHT".equals(interactHand);

            boolean handsTouching = leftPos.distanceTo(rightPos) <= MENU_TOUCH_DISTANCE;
            boolean menuGesture = handsTouching && interactPressed;

            // Bring the controller hands together and squeeze either trigger
            // (Vivecraft vrinteract action) to open or close the floating panel.
            if (menuGesture && !wasMenuGesture) {
                if (client.currentScreen instanceof TitanMenuScreen) {
                    client.setScreen(null);
                } else if (client.currentScreen == null) {
                    client.setScreen(new TitanMenuScreen());
                }
            }
            wasMenuGesture = menuGesture;

            // Do not pass the menu gesture into gameplay or process gameplay
            // triggers while a GUI is open.
            if (client.currentScreen != null || menuGesture) {
                wasLeftTrigger = leftPressed;
                wasRightTrigger = rightPressed;
                wasScopeButton = false;
                return;
            }

            if (leftPressed != wasLeftTrigger) {
                sendCommand(client, "titan trigger left " + leftPressed);
                wasLeftTrigger = leftPressed;
            }
            if (rightPressed != wasRightTrigger) {
                sendCommand(client, "titan trigger right " + rightPressed);
                wasRightTrigger = rightPressed;
            }

            boolean sniperSelected = "sniper".equals(TitanClientSettings.getActiveAbility());
            Object scopeAction = invoke(vr, "getInputAction", "vivecraft.key.sprint");
            boolean scopePressed = sniperSelected && Boolean.TRUE.equals(invoke(scopeAction, "isButtonPressed"));
            if (scopePressed && !wasScopeButton) {
                setScope(client, !scopeActive);
                TitanClientSettings.setSniperScopeEnabled(scopeActive);
            }
            wasScopeButton = scopePressed;
            if (!sniperSelected) setScope(client, false);
        } catch (Throwable error) {
            if (!reportedClientApiError) {
                TitanMod.LOGGER.error("Titan VR menu input failed; check Vivecraft API/action compatibility.", error);
                reportedClientApiError = true;
            }
        }
    }

    private static boolean isActionPressed(Object vr, String actionName) {
        try {
            Object action = invoke(vr, "getInputAction", actionName);
            return Boolean.TRUE.equals(invoke(action, "isButtonPressed"));
        } catch (Throwable ignored) {
            // Some Vivecraft builds may not expose every optional action.
            return false;
        }
    }

    private static void tickPlayerHighlights(MinecraftClient client) {
        if (client.world == null || client.player == null) return;
        boolean enabled = TitanClientSettings.arePlayerHighlightsEnabled();
        Set<UUID> visibleNow = new HashSet<>();
        auraTick++;
        for (PlayerEntity target : client.world.getPlayers()) {
            if (target == client.player || !target.isAlive()) continue;
            if (enabled) {
                visibleNow.add(target.getUuid());
                if (!target.isGlowing()) {
                    target.setGlowing(true);
                    locallyGlowing.add(target.getUuid());
                }
                if (auraTick % 4 == 0) {
                    double y = target.getY() + 0.15 + Math.random() * Math.max(0.5, target.getHeight());
                    double angle = (auraTick * 0.22) + target.getId();
                    double radius = Math.max(0.28, target.getWidth() * 0.72);
                    client.particleManager.addParticle(ParticleTypes.WITCH,
                            target.getX() + Math.cos(angle) * radius, y,
                            target.getZ() + Math.sin(angle) * radius, 0.0, 0.025, 0.0);
                    client.particleManager.addParticle(ParticleTypes.END_ROD,
                            target.getX() - Math.cos(angle) * radius, y,
                            target.getZ() - Math.sin(angle) * radius, 0.0, 0.012, 0.0);
                }
            }
        }
        locallyGlowing.removeIf(id -> {
            if (visibleNow.contains(id)) return false;
            PlayerEntity old = client.world.getPlayers().stream()
                    .filter(player -> player.getUuid().equals(id)).findFirst().orElse(null);
            if (old != null) old.setGlowing(false);
            return true;
        });
        if (!enabled) {
            for (PlayerEntity target : client.world.getPlayers()) {
                if (locallyGlowing.remove(target.getUuid())) target.setGlowing(false);
            }
        }
    }

    private static void setScope(MinecraftClient client, boolean enabled) {
        if (scopeActive == enabled) return;
        scopeActive = enabled;
        try {
            Object fov = invoke(client.options, "getFov");
            if (fov == null) return;
            if (enabled) {
                Object value = invoke(fov, "getValue");
                if (value instanceof Integer number) previousFov = number;
                invoke(fov, "setValue", 25);
            } else if (previousFov != null) {
                invoke(fov, "setValue", previousFov);
                previousFov = null;
            }
        } catch (Throwable ignored) {
            // Keep the weapon usable if the optional zoom API changes.
        }
    }

    private static boolean isVrActive() {
        try {
            Object api = invokeStatic("org.vivecraft.api.client.VRClientAPI", "instance");
            return Boolean.TRUE.equals(invoke(api, "isVRActive"));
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
