package dev.eggio.titan.mixin.client;

import dev.eggio.titan.client.TitanClientSettings;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.vivecraft.client.extensions.EntityRenderStateExtension;
import org.vivecraft.client.render.VRPlayerModel;

/** Scales the head and hat while leaving Vivecraft's original player skin texture untouched. */
@Mixin(VRPlayerModel.class)
public abstract class VRPlayerModelMixin {
    @Shadow @Final public ModelPart head;
    @Shadow @Final public ModelPart hat;

    @Inject(method = "setAngles", at = @At("TAIL"))
    private void titan$scaleVrHead(PlayerEntityRenderState state, CallbackInfo ci) {
        if (((EntityRenderStateExtension) state).vivecraft$getRotInfo() == null) return;
        float scale = TitanClientSettings.getHeadScale();
        head.xScale = scale;
        head.yScale = scale;
        head.zScale = scale;
        hat.xScale = scale;
        hat.yScale = scale;
        hat.zScale = scale;
    }
}