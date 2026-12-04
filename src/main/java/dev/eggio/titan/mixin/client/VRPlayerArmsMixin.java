package dev.eggio.titan.mixin.client;

import dev.eggio.titan.client.TitanClientSettings;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.vivecraft.client.extensions.EntityRenderStateExtension;
import org.vivecraft.client.render.VRPlayerModel_WithArms;

/** Enlarges both separate Vivecraft controller-tracked hands without replacing their skin UVs. */
@Mixin(VRPlayerModel_WithArms.class)
public abstract class VRPlayerArmsMixin {
    @Shadow public ModelPart leftHand;
    @Shadow public ModelPart rightHand;

    @Inject(method = "setAngles", at = @At("TAIL"))
    private void titan$scaleVrHands(PlayerEntityRenderState state, CallbackInfo ci) {
        if (((EntityRenderStateExtension) state).vivecraft$getRotInfo() == null) return;
        float scale = TitanClientSettings.getHandScale();
        titan$scale(leftHand, scale);
        titan$scale(rightHand, scale);
    }

    private static void titan$scale(ModelPart part, float scale) {
        if (part == null) return;
        part.xScale = scale;
        part.yScale = scale;
        part.zScale = scale;
    }
}