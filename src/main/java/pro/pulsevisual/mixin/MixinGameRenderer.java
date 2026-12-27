package pro.pulsevisual.mixin;

import net.minecraft.client.render.GameRenderer;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pro.pulsevisual.config.PulseConfig;

@Mixin(GameRenderer.class)
public class MixinGameRenderer {

    @Inject(method = "getBasicProjectionMatrix", at = @At("RETURN"), cancellable = true)
    private void pulsevisual$applyAspectRatio(float fovDegrees, CallbackInfoReturnable<Matrix4f> cir) {
        PulseConfig cfg = PulseConfig.INSTANCE;
        if (!cfg.aspectRatio) return;
        float ratio = Math.max(0.5f, Math.min(3.5f, cfg.aspectRatioValue));
        Matrix4f mat = new Matrix4f(cir.getReturnValue());
        double fovRad = Math.toRadians(fovDegrees);
        float yScale = (float) (1.0 / Math.tan(fovRad * 0.5));
        mat.m00(yScale / ratio);
        cir.setReturnValue(mat);
    }
}
