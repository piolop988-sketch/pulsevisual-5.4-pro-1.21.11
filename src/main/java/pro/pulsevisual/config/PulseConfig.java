package pro.pulsevisual.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;

public class PulseConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path CONFIG_PATH = FabricLoader.getInstance().getConfigDir().resolve("pulsevisual.json");

    public static final String[] PARTICLE_SHAPES = {
            "Star", "Star6", "Diamond", "Orb", "Snowflake", "Heart", "Crown", "Ring", "Spark"
    };
    public static final String[] PARTICLE_COLORS = {"Theme", "WinterMix", "Rainbow", "WhiteIce"};
    public static final String[] PARTICLE_MOTIONS = {"Burst", "Fountain", "Spiral", "PulseMix"};
    public static final String[] QUALITY_PRESETS = {"Low", "Medium", "High", "Ultra"};
    public static final int[] QUALITY_CAPS = {60, 150, 300, 500};
    public static final String[] CIRCLE_STYLES = {"Shockwave", "DoubleWave", "FrostRing", "PulseHex", "TripleRipple"};
    public static final String[] TRAIL_STYLES = {"Ribbon", "EnergyLine", "StarDust"};
    public static final String[] TRAIL_LENGTHS = {"Short", "Medium", "Long"};
    public static final long[] TRAIL_MS = {450L, 900L, 1550L};
    public static final String[] TARGET_ESP_STYLES = {"Brackets", "NeonOrbits", "Hybrid", "DiamondFrame", "Crystals", "CircleSkirt", "OrbitStars", "HaloRing", "DoubleRing"};
    public static final String[] BODY_HALO_STYLES = {"Classic", "NeonOrbits", "DiagonalX", "CrownRing"};
    public static final String[] TARGET_HUD_STYLES = {"SoftGlass", "NeonCard", "Compact"};
    public static final String[] AURORA_STYLES = {"Curtains", "Waves", "PolarMix"};
    public static final String[] MASCOT_CORNERS = {"BottomRight", "BottomLeft", "TopRight", "TopLeft"};
    public static final String[] GUI_STYLES = {"SoftGlass", "PulseGlass", "Solid"};
    public static final String[] HIT_SOUNDS = {"Bell", "Ding", "Skeet", "Pop", "Crit", "Anvil", "Orb"};
    public static final String[] SWING_STYLES = {"Off", "Mode1", "Mode2", "Mode3", "Mode4", "Mode5", "1.7", "Smooth", "Sigma", "Spin", "Push", "Down"};
    public static final String[] FULLBRIGHT_MODES = {"Gamma", "NightVision"};
    public static final float[] SWING_SPEEDS = {0.7f, 1.0f, 1.3f, 1.6f};
    public static final String[] JUMP_PATTERNS = {"Burst", "SpiralVortex", "RingBurst", "Fountain"};
    public static final float[] PARTICLE_SCALES = {0.65f, 0.85f, 1.0f, 1.25f, 1.55f};
    public static final String[] SCALE_LABELS = {"Tiny", "Small", "Normal", "Large", "Huge"};

    public static PulseConfig INSTANCE = new PulseConfig();

    // Optimization & Particles
    public int qualityIndex = 1;           // Medium (150 cap)
    public int particleShapeIndex = 0;     // Star
    public int particleColorModeIndex = 0; // Theme
    public int particleMotionIndex = 0;    // Burst
    public int particleScaleIndex = 2;     // Normal
    public int hitParticleCount = 18;      // 6..40
    public int jumpParticleCount = 16;     // 6..32
    public boolean particleGravity = true;

    // HUD
    public boolean watermark = true;
    public boolean targetHud = true;
    public boolean armorHud = true;
    public boolean effectsHud = true;
    public boolean keystrokes = true;
    public boolean arrayList = true;
    public boolean cooldownsHud = true;
    public boolean customCrosshair = true;
    public boolean attackVignette = true;
    public boolean damagePopups = true;
    public boolean rainbowHud = false;
    public boolean showCoords = true;
    public boolean showPing = true;

    // Combat FX (Real 3D GPU Geometry)
    public boolean hitParticles = true;
    public boolean critBurst = true;
    public boolean killEffect = true;
    public boolean hitSounds = true;
    public int hitSoundIndex = 0; // Bell
    public boolean swordSlash = true;
    public int slashLayers = 2;   // 1..2
    public boolean hitColorFlash = true;
    public boolean targetEsp = true;
    public int targetEspStyleIndex = 0; // Crystals

    // World 3D Geometry
    public boolean jumpCircles = true;
    public int circleStyleIndex = 3; // PulseHex
    public float circleSpeed = 1.0f; // 0.6..1.8
    public boolean jumpParticles = true;
    public int jumpPatternIndex = 0; // Burst
    public boolean trails = true;
    public int trailStyleIndex = 0;  // Ribbon
    public int trailLengthIndex = 1; // Medium
    public boolean trajectoryPreview = true;
    public boolean bodyGlow = true;
    public boolean chinaHat = false;
    public boolean fireflies = true;
    public boolean customNight = false;
    public boolean fullbright = false;
    public int fullbrightModeIndex = 0; // Gamma / NightVision
    public float fullbrightGamma = 4.0f;

    // EntityESP Nametags
    public boolean entityEsp = false;
    public boolean espPlayers = true;
    public boolean espMobs = false;
    public boolean espAnimals = false;
    public boolean espItems = false;
    public boolean espArmor = true;
    public boolean espEffects = true;


    public boolean smartSprint = true;
    public boolean zoomEnabled = true;
    public boolean aspectRatio = false;
    public float aspectRatioValue = 1.33f; // 4:3 stretched feel

    // PenisESP (ported from ThunderHack, rendered in smooth 3D)
    public boolean penisEsp = false;
    public boolean penisEspOnlyOwn = false;
    public float penisEspBallSize = 0.1f;
    public float penisEspSize = 1.5f;
    public float penisEspOtherSize = 0.5f;
    public int penisEspGradation = 18;
    public int penisEspColorPreset = 0; // 0=Classic, 1=NeonPink, 2=Theme, 3=Gold, 4=Ice
    public static final String[] PENIS_COLOR_PRESETS = {"Classic", "NeonPink", "Theme", "Gold", "Ice"};

    // Skeleton ESP
    public boolean skeletonEsp = false;
    public boolean skeletonShowSelf = false;
    public float skeletonWidth = 0.026f;
    public int skeletonColorPreset = 0; // 0=White, 1=Theme, 2=Red, 3=Cyan, 4=Rainbow
    public static final String[] SKELETON_COLORS = {"White", "Theme", "Red", "Cyan", "Rainbow"};

    // Tracers (ported from ThunderHack)
    public boolean tracers = false;
    public float tracersHeight = 0.0f; // 0.0..2.0
    public float tracersWidth = 0.014f;
    public int tracersColorPreset = 0; // 0=Red, 1=Theme, 2=Green, 3=White, 4=Rainbow
    public static final String[] TRACER_COLORS = {"Red", "Theme", "Green", "White", "Rainbow"};

    // Atmosphere (sky color, layered fog/mist & shooting stars)
    public boolean atmosphere = true;
    public boolean atmoSky = true;
    public int atmoPreset = 2; // 0=Sunset, 1=Sakura, 2=Midnight, 3=Aurora, 4=Crimson, 5=Theme
    public float atmoOpacity = 0.55f; // 0.2..0.9
    public boolean atmoFog = true;
    public float atmoFogDensity = 0.45f; // 0.1..1.0
    public boolean atmoShootingStars = true;
    public int atmoStarRate = 1; // 0=Low, 1=Normal, 2=Meteor
    public boolean atmoAurora = true;
    public int atmoAuroraStyle = 0; // 0=Curtains, 1=Waves, 2=PolarMix
    public boolean atmoStarfield = true;
    public boolean atmoMoonHalo = true;

    // WeatherFX (custom atmospheric world particles)
    public boolean weatherFx = true;
    public int weatherStyle = 0; // 0=Auto, 1=Sakura, 2=Embers, 3=NeonRain
    public int weatherDensity = 1; // 0=Low(45), 1=Med(75), 2=High(110)
    public static final String[] WEATHER_STYLES = {"Auto", "Sakura", "Embers", "NeonRain"};
    public static final String[] WEATHER_DENSITY = {"Low", "Med", "High"};
    public int bodyHaloStyle = 1; // 0=Classic, 1=NeonOrbits, 2=DiagonalX, 3=CrownRing
    public int targetHudStyle = 1; // 0=SoftGlass, 1=NeonCard, 2=Compact

    // HUD Editor custom offsets (-1 = default anchor)
    public int hudWatermarkX = -1, hudWatermarkY = -1;
    public int hudTargetX = -1, hudTargetY = -1;
    public int hudArmorX = -1, hudArmorY = -1;
    public int hudKeystrokesX = -1, hudKeystrokesY = -1;
    public int hudMascotX = -1, hudMascotY = -1;
    public static final String[] ATMO_PRESETS = {"Sunset", "Sakura", "Midnight", "Aurora", "Crimson", "Theme"};
    public static final String[] ATMO_STAR_RATES = {"Low", "Normal", "Meteor"};

    // SwingAnimations & ViewModel
    public int swingStyleIndex = 1; // Mode1
    public float swingAngle = 75.0f;   // 0..360 (Mode1)
    public float swingTilt = -20.0f;   // -90..90 (Modes 1-4)
    public float swingPower = 5.0f;    // 1..10
    public int swingSpeedIndex = 1; // 1.0x
    public float viewModelX = 0.0f;
    public float viewModelY = 0.0f;
    public float viewModelZ = 0.0f;

    // Winter & Atmosphere
    public boolean winterMode = true;
    public boolean worldSnow = true;
    public boolean hudSnow = true;
    public boolean garland = true;

    // Corner Festive Mascot
    public boolean cornerMascot = true;
    public int mascotCornerIndex = 0; // BottomRight
    public int mascotSize = 68;       // 44..116
    public boolean mascotFrame = true;
    public boolean mascotBob = true;

    // UI
    public int themeIndex = 0; // Winter Frost
    public boolean lightTheme = false;
    public boolean russianUi = true;
    public int guiStyleIndex = 0; // SoftGlass default
    public boolean uiSounds = true;
    public boolean notifications = true;
    public boolean environmentHud = true;

    // HandsGlow (safe 1.21.11 first-person aura)
    public boolean handsGlow = false;
    public float handsGlowOpacity = 0.45f;

    // Removals
    public boolean removals = false;
    public boolean remNausea = true;
    public boolean remBlindness = true;
    public boolean remDarkness = true;

    // AntiAFK
    public boolean antiAfk = false;
    public int antiAfkInterval = 60; // ticks




    // Aura (clean 1.21.11)
    public boolean aura = false;
    public float auraRange = 3.2f;
    public boolean auraPlayers = true;
    public boolean auraMobs = true;
    public boolean auraAnimals = false;
    public boolean auraOnlyCrits = true;
    public int auraPriorityIndex = 0;

    public Theme getTheme() { return Theme.byIndex(themeIndex); }
    public String getParticleShape() { return PARTICLE_SHAPES[Math.floorMod(particleShapeIndex, PARTICLE_SHAPES.length)]; }
    public String getParticleColorMode() { return PARTICLE_COLORS[Math.floorMod(particleColorModeIndex, PARTICLE_COLORS.length)]; }
    public String getParticleMotion() { return PARTICLE_MOTIONS[Math.floorMod(particleMotionIndex, PARTICLE_MOTIONS.length)]; }
    public String getQualityLabel() { return QUALITY_PRESETS[Math.floorMod(qualityIndex, QUALITY_PRESETS.length)]; }
    public int getMaxParticles() { return QUALITY_CAPS[Math.floorMod(qualityIndex, QUALITY_CAPS.length)]; }
    public float getParticleScale() { return PARTICLE_SCALES[Math.floorMod(particleScaleIndex, PARTICLE_SCALES.length)]; }
    public String getParticleScaleLabel() { return SCALE_LABELS[Math.floorMod(particleScaleIndex, SCALE_LABELS.length)]; }
    public String getCircleStyle() { return CIRCLE_STYLES[Math.floorMod(circleStyleIndex, CIRCLE_STYLES.length)]; }
    public String getTrailStyle() { return TRAIL_STYLES[Math.floorMod(trailStyleIndex, TRAIL_STYLES.length)]; }
    public String getTrailLengthLabel() { return TRAIL_LENGTHS[Math.floorMod(trailLengthIndex, TRAIL_LENGTHS.length)]; }
    public long getTrailDurationMs() { return TRAIL_MS[Math.floorMod(trailLengthIndex, TRAIL_MS.length)]; }
    public String getGuiStyle() { return GUI_STYLES[Math.floorMod(guiStyleIndex, GUI_STYLES.length)]; }
    public void stepGuiStyle(int d) { guiStyleIndex = Math.floorMod(guiStyleIndex + d, GUI_STYLES.length); save(); }
    public String getMascotCorner() { return MASCOT_CORNERS[Math.floorMod(mascotCornerIndex, MASCOT_CORNERS.length)]; }
    public void stepMascotCorner(int d) { mascotCornerIndex = Math.floorMod(mascotCornerIndex + d, MASCOT_CORNERS.length); save(); }
    public String getTargetEspStyle() { return TARGET_ESP_STYLES[Math.floorMod(targetEspStyleIndex, TARGET_ESP_STYLES.length)]; }
    public String getHitSoundName() { return HIT_SOUNDS[Math.floorMod(hitSoundIndex, HIT_SOUNDS.length)]; }
    public String getFullbrightMode() { return FULLBRIGHT_MODES[Math.floorMod(fullbrightModeIndex, FULLBRIGHT_MODES.length)]; }
    public void stepFullbrightMode(int d) { fullbrightModeIndex = Math.floorMod(fullbrightModeIndex + d, FULLBRIGHT_MODES.length); save(); }
    public String getSwingStyle() { return SWING_STYLES[Math.floorMod(swingStyleIndex, SWING_STYLES.length)]; }
    public float getSwingSpeed() { return SWING_SPEEDS[Math.floorMod(swingSpeedIndex, SWING_SPEEDS.length)]; }
    public String getJumpPattern() { return JUMP_PATTERNS[Math.floorMod(jumpPatternIndex, JUMP_PATTERNS.length)]; }

    public void stepTheme(int d) { themeIndex = Math.floorMod(themeIndex + d, Theme.values().length); save(); }
    public void stepParticleShape(int d) { particleShapeIndex = Math.floorMod(particleShapeIndex + d, PARTICLE_SHAPES.length); save(); }
    public void stepParticleColorMode(int d) { particleColorModeIndex = Math.floorMod(particleColorModeIndex + d, PARTICLE_COLORS.length); save(); }
    public void stepParticleMotion(int d) { particleMotionIndex = Math.floorMod(particleMotionIndex + d, PARTICLE_MOTIONS.length); save(); }
    public void stepQuality(int d) { qualityIndex = Math.floorMod(qualityIndex + d, QUALITY_PRESETS.length); save(); }
    public void stepParticleScale(int d) { particleScaleIndex = Math.floorMod(particleScaleIndex + d, SCALE_LABELS.length); save(); }
    public void stepCircleStyle(int d) { circleStyleIndex = Math.floorMod(circleStyleIndex + d, CIRCLE_STYLES.length); save(); }
    public void stepTrailStyle(int d) { trailStyleIndex = Math.floorMod(trailStyleIndex + d, TRAIL_STYLES.length); save(); }
    public void stepTrailLength(int d) { trailLengthIndex = Math.floorMod(trailLengthIndex + d, TRAIL_LENGTHS.length); save(); }
    public void stepTargetEspStyle(int d) { targetEspStyleIndex = Math.floorMod(targetEspStyleIndex + d, TARGET_ESP_STYLES.length); save(); }
    public void stepHitSound(int d) { hitSoundIndex = Math.floorMod(hitSoundIndex + d, HIT_SOUNDS.length); save(); }
    public void stepSwingStyle(int d) { swingStyleIndex = Math.floorMod(swingStyleIndex + d, SWING_STYLES.length); save(); }
    public void stepSwingSpeed(int d) { swingSpeedIndex = Math.floorMod(swingSpeedIndex + d, SWING_SPEEDS.length); save(); }
    public void stepJumpPattern(int d) { jumpPatternIndex = Math.floorMod(jumpPatternIndex + d, JUMP_PATTERNS.length); save(); }
    public String getPenisColorPreset() { return PENIS_COLOR_PRESETS[Math.floorMod(penisEspColorPreset, PENIS_COLOR_PRESETS.length)]; }
    public void stepPenisColorPreset(int d) { penisEspColorPreset = Math.floorMod(penisEspColorPreset + d, PENIS_COLOR_PRESETS.length); save(); }
    public String getSkeletonColorPreset() { return SKELETON_COLORS[Math.floorMod(skeletonColorPreset, SKELETON_COLORS.length)]; }
    public void stepSkeletonColorPreset(int d) { skeletonColorPreset = Math.floorMod(skeletonColorPreset + d, SKELETON_COLORS.length); save(); }
    public String getTracerColorPreset() { return TRACER_COLORS[Math.floorMod(tracersColorPreset, TRACER_COLORS.length)]; }
    public void stepTracerColorPreset(int d) { tracersColorPreset = Math.floorMod(tracersColorPreset + d, TRACER_COLORS.length); save(); }
    public String getAtmoPreset() { return ATMO_PRESETS[Math.floorMod(atmoPreset, ATMO_PRESETS.length)]; }
    public void stepAtmoPreset(int d) { atmoPreset = Math.floorMod(atmoPreset + d, ATMO_PRESETS.length); save(); }
    public String getAtmoStarRate() { return ATMO_STAR_RATES[Math.floorMod(atmoStarRate, ATMO_STAR_RATES.length)]; }
    public void stepAtmoStarRate(int d) { atmoStarRate = Math.floorMod(atmoStarRate + d, ATMO_STAR_RATES.length); save(); }
    public String getAuroraStyle() { return AURORA_STYLES[Math.floorMod(atmoAuroraStyle, AURORA_STYLES.length)]; }
    public void stepAuroraStyle(int d) { atmoAuroraStyle = Math.floorMod(atmoAuroraStyle + d, AURORA_STYLES.length); save(); }
    public String getWeatherStyle() { return WEATHER_STYLES[Math.floorMod(weatherStyle, WEATHER_STYLES.length)]; }
    public void stepWeatherStyle(int d) { weatherStyle = Math.floorMod(weatherStyle + d, WEATHER_STYLES.length); save(); }
    public String getWeatherDensityLabel() { return WEATHER_DENSITY[Math.floorMod(weatherDensity, WEATHER_DENSITY.length)]; }
    public void stepWeatherDensity(int d) { weatherDensity = Math.floorMod(weatherDensity + d, WEATHER_DENSITY.length); save(); }
    public int getWeatherCount() { return switch (Math.floorMod(weatherDensity, 3)) { case 0 -> 45; case 2 -> 110; default -> 75; }; }
    public String getBodyHaloStyle() { return BODY_HALO_STYLES[Math.floorMod(bodyHaloStyle, BODY_HALO_STYLES.length)]; }
    public void stepBodyHaloStyle(int d) { bodyHaloStyle = Math.floorMod(bodyHaloStyle + d, BODY_HALO_STYLES.length); save(); }
    public String getTargetHudStyle() { return TARGET_HUD_STYLES[Math.floorMod(targetHudStyle, TARGET_HUD_STYLES.length)]; }
    public void stepTargetHudStyle(int d) { targetHudStyle = Math.floorMod(targetHudStyle + d, TARGET_HUD_STYLES.length); save(); }
    public void resetHudPositions() {
        hudWatermarkX = -1; hudWatermarkY = -1;
        hudTargetX = -1; hudTargetY = -1;
        hudArmorX = -1; hudArmorY = -1;
        hudKeystrokesX = -1; hudKeystrokesY = -1;
        hudMascotX = -1; hudMascotY = -1;
        save();
    }

    public void nextTheme() { stepTheme(1); }
    public void nextParticleShape() { stepParticleShape(1); }
    public void nextQuality() { stepQuality(1); }
    public void nextParticleScale() { stepParticleScale(1); }
    public void nextCircleStyle() { stepCircleStyle(1); }
    public void nextTrailLength() { stepTrailLength(1); }
    public void nextHitSound() { stepHitSound(1); }
    public void nextSwingStyle() { stepSwingStyle(1); }
    public void nextSwingSpeed() { stepSwingSpeed(1); }
    public void nextJumpPattern() { stepJumpPattern(1); }

    public void resetDefaults() { INSTANCE = new PulseConfig(); save(); }

    public static void load() {
        if (!Files.exists(CONFIG_PATH)) { INSTANCE = new PulseConfig(); save(); return; }
        try (Reader reader = Files.newBufferedReader(CONFIG_PATH)) {
            PulseConfig loaded = GSON.fromJson(reader, PulseConfig.class);
            if (loaded != null) INSTANCE = loaded;
        } catch (Exception ignored) { INSTANCE = new PulseConfig(); }
    }

    public static void save() {
        try {
            Files.createDirectories(CONFIG_PATH.getParent());
            try (Writer writer = Files.newBufferedWriter(CONFIG_PATH)) { GSON.toJson(INSTANCE, writer); }
        } catch (Exception ignored) {}
    }
}
