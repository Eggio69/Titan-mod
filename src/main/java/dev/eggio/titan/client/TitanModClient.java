package dev.eggio.titan.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.Vec3d;
import org.vivecraft.api.data.VRBodyPart;
import org.vivecraft.api.data.VRPose;
import org.vivecraft.client_vr.VRState;
import org.vivecraft.client_vr.provider.ControllerType;
import org.vivecraft.client_vr.provider.MCVR;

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
        if (client.player == null || client.world == null || !VRState.VR_RUNNING) {
            wasOpeningGesture = false;
            wasLeftTrigger = false; wasRightTrigger = false;
            return;
        }

        // First-time onboarding is shown once when a player enters a Vivecraft session.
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
            VRPose pose = org.vivecraft.api.client.VRRenderingAPI.instance()
                    .getWorldRenderPose(client.player);
            if (pose == null) return;

            var left = pose.getBodyPartData(VRBodyPart.LEFT_HAND);
            var right = pose.getBodyPartData(VRBodyPart.RIGHT_HAND);
            if (left == null || right == null) return;

            Vec3d leftPos = left.getPos();
            Vec3d rightPos = right.getPos();
            boolean handsTouch = leftPos.distanceTo(rightPos) <= MENU_TOUCH_DISTANCE;

            // Vivecraft actions are controller-profile agnostic: SteamVR maps Pico inputs
            // to this action when the headset is connected through a supported PC-VR runtime.
            MCVR vr = MCVR.get();
            var attack = vr == null ? null : vr.getInputAction("vivecraft.key.attack");
            boolean attackPressed = attack != null && attack.isButtonPressed();
            boolean leftPressed = attackPressed && attack.getCurrentHand() == ControllerType.LEFT;
            boolean rightPressed = attackPressed && attack.getCurrentHand() == ControllerType.RIGHT;
            if (leftPressed != wasLeftTrigger) {
                client.getNetworkHandler().sendChatCommand("titan trigger left " + leftPressed);
                wasLeftTrigger = leftPressed;
            }
            if (rightPressed != wasRightTrigger) {
                client.getNetworkHandler().sendChatCommand("titan trigger right " + rightPressed);
                wasRightTrigger = rightPressed;
            }
            var action = vr == null ? null : vr.getInputAction("vivecraft.key.vrinteract");
            boolean rightTrigger = action != null && action.isButtonPressed()
                    && action.getCurrentHand() == ControllerType.RIGHT;
            boolean gesture = handsTouch && rightTrigger;

            if (gesture && !wasOpeningGesture) client.setScreen(new TitanMenuScreen());
            wasOpeningGesture = gesture;
        } catch (Throwable ignored) {
            // Vivecraft may be between VR initialization and tracking frames.
        }
    }
}