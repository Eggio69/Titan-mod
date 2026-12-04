package dev.eggio.titan.mixin.client;

import dev.eggio.titan.client.TitanClientSettings;
import net.minecraft.client.model.ModelPart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.lang.reflect.Method;

/** Soft-targeted optional scaling for Vivecraft's separate tracked hands. */
@Pseudo
@Mixin(targets = "org.vivecraft.client.render.VRPlayerModel_WithArms", remap = false)
public abstract class VRPlayerArmsMixin {
    @Shadow(remap = false) public ModelPart leftHand;
    @Shadow(remap = false) public ModelPart rightHand;

    @Inject(method = "setAngles", at = @At("TAIL"), require = 0, remap = false)
    private void titan$scaleVrHands(@Coerce Object state, CallbackInfo ci) {
        try {
            Method getter = state.getClass().getMethod("vivecraft$getRotInfo");
            if (getter.invoke(state) == null) return;
            float scale = TitanClientSettings.getHandScale();
            titan$scale(leftHand, scale);
            titan$scale(rightHand, scale);
        } catch (Throwable ignored) {
            // If Vivecraft changes this renderer, vanilla hands remain visible.
        }
    }

    private static void titan$scale(ModelPart part, float scale) {
        if (part == null) return;
        part.xScale = scale;
        part.yScale = scale;
        part.zScale = scale;
    }
}
