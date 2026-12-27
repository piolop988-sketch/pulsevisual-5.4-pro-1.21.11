package pro.pulsevisual.combat;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.util.math.MathHelper;
import pro.pulsevisual.config.PulseConfig;

import java.util.Random;

public final class ExtraModules {
    private static final Random RANDOM = new Random();
    private static int afkTick = 0;

    private ExtraModules() {}

    public static void reset() {
        afkTick = 0;
    }

    public static void onClientTick(MinecraftClient client) {
        if (client.player == null || client.world == null) return;
        PulseConfig cfg = PulseConfig.INSTANCE;

        // 1. Removals (tick-safe)
        if (cfg.removals) {
            if (cfg.remNausea && client.player.hasStatusEffect(StatusEffects.NAUSEA)) client.player.removeStatusEffect(StatusEffects.NAUSEA);
            if (cfg.remBlindness && client.player.hasStatusEffect(StatusEffects.BLINDNESS)) client.player.removeStatusEffect(StatusEffects.BLINDNESS);
            if (cfg.remDarkness && client.player.hasStatusEffect(StatusEffects.DARKNESS)) client.player.removeStatusEffect(StatusEffects.DARKNESS);
        }

        // 2. AntiAFK
        if (cfg.antiAfk) {
            afkTick++;
            if (afkTick >= Math.max(20, cfg.antiAfkInterval)) {
                afkTick = 0;
                float yaw = client.player.getYaw() + (RANDOM.nextFloat() - 0.5f) * 4.0f;
                float pitch = MathHelper.clamp(client.player.getPitch() + (RANDOM.nextFloat() - 0.5f) * 2.0f, -90f, 90f);
                client.player.setYaw(yaw);
                client.player.setPitch(pitch);
                if (client.player.isOnGround() && RANDOM.nextBoolean()) {
                    client.player.jump();
                }
            }
        } else {
            afkTick = 0;
        }
    }
}
