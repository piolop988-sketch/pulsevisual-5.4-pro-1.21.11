package pro.pulsevisual.util;

import net.minecraft.client.MinecraftClient;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;
import pro.pulsevisual.config.PulseConfig;

import java.util.Random;

public final class PulseSounds {
    private static final Random RANDOM = new Random();

    public static final SoundEvent ENABLE = SoundEvent.of(Identifier.of("pulsevisual", "enable"));
    public static final SoundEvent DISABLE = SoundEvent.of(Identifier.of("pulsevisual", "disable"));
    public static final SoundEvent SETTINGS_OPEN = SoundEvent.of(Identifier.of("pulsevisual", "settings_open"));
    public static final SoundEvent SETTINGS_CLOSE = SoundEvent.of(Identifier.of("pulsevisual", "settings_close"));
    public static final SoundEvent SWITCH_LEFT = SoundEvent.of(Identifier.of("pulsevisual", "switch_left"));
    public static final SoundEvent SWITCH_RIGHT = SoundEvent.of(Identifier.of("pulsevisual", "switch_right"));
    public static final SoundEvent CONFIG_SAVE = SoundEvent.of(Identifier.of("pulsevisual", "config_save"));
    public static final SoundEvent CONFIG_LOAD = SoundEvent.of(Identifier.of("pulsevisual", "config_load"));
    public static final SoundEvent NO_SETTINGS = SoundEvent.of(Identifier.of("pulsevisual", "no_settings"));
    public static final SoundEvent[] KILLS = {
            SoundEvent.of(Identifier.of("pulsevisual", "kill1")),
            SoundEvent.of(Identifier.of("pulsevisual", "kill2")),
            SoundEvent.of(Identifier.of("pulsevisual", "kill3")),
            SoundEvent.of(Identifier.of("pulsevisual", "kill4")),
            SoundEvent.of(Identifier.of("pulsevisual", "kill5")),
            SoundEvent.of(Identifier.of("pulsevisual", "kill6"))
    };

    private PulseSounds() {}

    public static void playUi(SoundEvent event, float volume) {
        if (!PulseConfig.INSTANCE.uiSounds) return;
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player != null) {
            client.player.playSound(event, volume, 1.0f);
        }
    }

    public static void playToggle(boolean enabled) {
        playUi(enabled ? ENABLE : DISABLE, 0.55f);
    }

    public static void playKill() {
        if (!PulseConfig.INSTANCE.hitSounds) return;
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player != null) {
            client.player.playSound(KILLS[RANDOM.nextInt(KILLS.length)], 0.65f, 1.0f);
        }
    }
}
