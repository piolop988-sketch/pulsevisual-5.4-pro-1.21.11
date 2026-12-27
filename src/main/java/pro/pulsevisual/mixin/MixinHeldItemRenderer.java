package pro.pulsevisual.mixin;

import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Arm;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pro.pulsevisual.config.PulseConfig;

@Mixin(HeldItemRenderer.class)
public class MixinHeldItemRenderer {

    @Inject(method = "applySwingOffset", at = @At("HEAD"), cancellable = true)
    private void pulsevisual$onApplySwingOffset(MatrixStack matrices, Arm arm, float swingProgress, CallbackInfo ci) {
        PulseConfig cfg = PulseConfig.INSTANCE;
        String style = cfg.getSwingStyle();
        if ("Off".equalsIgnoreCase(style)) return;

        if (cfg.viewModelX != 0f || cfg.viewModelY != 0f || cfg.viewModelZ != 0f) {
            matrices.translate(cfg.viewModelX, cfg.viewModelY, cfg.viewModelZ);
        }

        float progress = Math.min(1.0f, swingProgress * cfg.getSwingSpeed());
        int i = (arm == Arm.RIGHT) ? 1 : -1;
        float anim = (float) Math.sin(progress * Math.PI);
        float power = cfg.swingPower * 10.0f;

        if (style.startsWith("Mode")) {
            boolean isMode5 = "Mode5".equals(style);
            matrices.translate(i * (isMode5 ? 0.5f : 0.72f), -0.5f, isMode5 ? -0.72f : -1.0f);
            if (!isMode5) {
                matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-cfg.swingTilt));
            }
            switch (style) {
                case "Mode1" -> {
                    matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(i * 90));
                    matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(i * (-70)));
                    matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-cfg.swingAngle - (power * anim)));
                }
                case "Mode2" -> {
                    matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(i * 90));
                    matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(i * (-65)));
                    matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-65.0f + (power * anim)));
                }
                case "Mode3" -> {
                    matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(i * (-90)));
                    matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(i * 60));
                    matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(30.0f));
                    matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(i * power * anim));
                }
                case "Mode4" -> {
                    matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(i * 90));
                    matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(i * (-75)));
                    matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-45.0f - (power * anim)));
                    matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(i * power * anim * 0.5f));
                }
                case "Mode5" -> {
                    float strength = power / 80.0f;
                    float swing = anim * anim;
                    float twist = (float) Math.sin((progress * progress) * Math.PI);
                    matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(i * (45.0f + (twist * (-20.0f) * strength))));
                    matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(i * swing * (-22.0f) * strength));
                    matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(swing * (-85.0f) * strength));
                    matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(i * (-45.0f)));
                }
            }
            ci.cancel();
            return;
        }

        float f = MathHelper.sin(progress * progress * (float) Math.PI);
        float f1 = MathHelper.sin(MathHelper.sqrt(progress) * (float) Math.PI);

        if ("1.7".equalsIgnoreCase(style)) {
            matrices.translate((float) i * -0.15F * f1, 0.08F * f, 0.05F * f1);
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees((float) i * (45.0F + f * -20.0F)));
            matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees((float) i * f1 * -20.0F));
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(f1 * -80.0F));
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees((float) i * -45.0F));
        } else if ("Smooth".equalsIgnoreCase(style)) {
            matrices.translate((float) i * -0.1F * f1, 0.04F * f, -0.05F * f1);
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees((float) i * (45.0F + f * -25.0F)));
            matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees((float) i * f1 * -25.0F));
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(f1 * -75.0F));
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees((float) i * -45.0F));
        } else if ("Sigma".equalsIgnoreCase(style)) {
            matrices.translate((float) i * -0.15F * f1, -0.05F * f, 0.1F * f1);
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees((float) i * (45.0F + f * -30.0F)));
            matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees((float) i * f1 * -35.0F));
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(f1 * -65.0F));
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees((float) i * -45.0F));
        } else if ("Spin".equalsIgnoreCase(style)) {
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees((float) i * 45.0F));
            matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees((float) i * progress * 360.0F));
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(f1 * -50.0F));
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees((float) i * -45.0F));
        } else if ("Push".equalsIgnoreCase(style)) {
            matrices.translate((float) i * -0.05F * f, 0.0F, -0.3F * f);
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees((float) i * (45.0F + f * -15.0F)));
            matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees((float) i * f1 * -10.0F));
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(f1 * -50.0F));
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees((float) i * -45.0F));
        } else if ("Down".equalsIgnoreCase(style)) {
            matrices.translate(0.0F, -0.18F * f1, 0.0F);
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees((float) i * 45.0F));
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(f1 * -90.0F));
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees((float) i * -45.0F));
        }
        ci.cancel();
    }
}
