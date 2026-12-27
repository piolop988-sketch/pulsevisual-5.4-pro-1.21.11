package pro.pulsevisual.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;

public final class ConfigManager {
    public static final String[] PROFILES = {"Default", "Winter", "PvP", "Minimal"};
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path PROFILES_DIR = FabricLoader.getInstance().getConfigDir().resolve("pulsevisual").resolve("profiles");

    public static int activeProfileIndex = 0;

    private ConfigManager() {}

    public static String getActiveName() {
        return PROFILES[Math.floorMod(activeProfileIndex, PROFILES.length)];
    }

    public static void stepProfile(int d) {
        activeProfileIndex = Math.floorMod(activeProfileIndex + d, PROFILES.length);
    }

    private static Path profilePath(String name) {
        return PROFILES_DIR.resolve(name.toLowerCase() + ".json");
    }

    public static boolean saveProfile(String name) {
        try {
            Files.createDirectories(PROFILES_DIR);
            try (Writer writer = Files.newBufferedWriter(profilePath(name))) {
                GSON.toJson(PulseConfig.INSTANCE, writer);
            }
            PulseConfig.save();
            return true;
        } catch (Exception ignored) {
            return false;
        }
    }

    public static boolean loadProfile(String name) {
        Path p = profilePath(name);
        if (!Files.exists(p)) {
            applyPreset(name);
            return saveProfile(name);
        }
        try (Reader reader = Files.newBufferedReader(p)) {
            PulseConfig loaded = GSON.fromJson(reader, PulseConfig.class);
            if (loaded != null) {
                PulseConfig.INSTANCE = loaded;
                PulseConfig.save();
                return true;
            }
        } catch (Exception ignored) {}
        return false;
    }

    private static void applyPreset(String name) {
        PulseConfig cfg = new PulseConfig();
        if ("PvP".equals(name)) {
            cfg.winterMode = false;
            cfg.worldSnow = false;
            cfg.hudSnow = false;
            cfg.garland = false;
            cfg.cornerMascot = false;
            cfg.targetEsp = true;
            cfg.targetEspStyleIndex = 0; // Crystals
            cfg.entityEsp = true;
            cfg.jumpCircles = true;
            cfg.qualityIndex = 1;
        } else if ("Minimal".equals(name)) {
            cfg.winterMode = false;
            cfg.worldSnow = false;
            cfg.hudSnow = false;
            cfg.garland = false;
            cfg.cornerMascot = false;
            cfg.keystrokes = false;
            cfg.arrayList = false;
            cfg.fireflies = false;
            cfg.bodyGlow = false;
            cfg.qualityIndex = 0;
        } else if ("Winter".equals(name)) {
            cfg.winterMode = true;
            cfg.worldSnow = true;
            cfg.hudSnow = true;
            cfg.garland = true;
            cfg.cornerMascot = true;
            cfg.themeIndex = 0;
            cfg.particleShapeIndex = 4; // Snowflake
        }
        PulseConfig.INSTANCE = cfg;
    }
}
