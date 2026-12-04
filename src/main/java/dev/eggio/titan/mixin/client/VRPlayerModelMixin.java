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

/**
 * Optional, soft-targeted Vivecraft integration. No Vivecraft types are linked
 * from this class, and a missing/changed API simply skips the visual scaling.
 */
@Pseudo
@Mixin(targets = "org.vivecraft.client.render.VRPlayerModel", remap = false)
public abstract class VRPlayerModelMixin {
    @Shadow(remap = false) public ModelPart head;
    @Shadow(remap = false) public ModelPart hat;

    @Inject(method = "setAngles", at = @At("TAIL"), require = 0, remap = false)
    private void titan$scaleVrHead(@Coerce Object state, CallbackInfo ci) {
        try {
            Method getter = state.getClass().getMethod("vivecraft$getRotInfo");
            if (getter.invoke(state) == null) return;
            float scale = TitanClientSettings.getHeadScale();
            titan$scale(head, scale);
            titan$scale(hat, scale);
        } catch (Throwable ignored) {
            // Renderer/API mismatch must never prevent entering VR.
        }
    }

    private static void titan$scale(ModelPart part, float scale) {
        if (part == null) return;
        part.xScale = scale;
        part.yScale = scale;
        part.zScale = scale;
    }
}
