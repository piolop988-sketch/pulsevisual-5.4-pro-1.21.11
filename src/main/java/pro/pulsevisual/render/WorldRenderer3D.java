package pro.pulsevisual.render;

import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.ProjectileUtil;
import net.minecraft.item.*;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import pro.pulsevisual.combat.CombatEffects;
import pro.pulsevisual.config.PulseConfig;
import pro.pulsevisual.config.Theme;

import java.util.ArrayList;
import java.util.List;

/**
 * Custom GPU-rendered 3D visual engine for Minecraft 1.21.11 (RenderLayers.debugQuads()).
 * 9 custom billboard particle shapes, 5 JumpCircle styles, 3 Trail styles, TargetESP, ChinaHat, double SwordSlash.
 */
public final class WorldRenderer3D {
    private static final int CIRCLE_SEGMENTS = 32;
    private static final float[] CIRCLE_COS = new float[CIRCLE_SEGMENTS + 1];
    private static final float[] CIRCLE_SIN = new float[CIRCLE_SEGMENTS + 1];
    private static final int HAT_SEGS = 48;
    private static final float[] HAT_COS = new float[HAT_SEGS + 1];
    private static final float[] HAT_SIN = new float[HAT_SEGS + 1];
    private static final MatrixStack SCRATCH_MS = new MatrixStack();
    private static final Vector3f SCRATCH_RIGHT = new Vector3f();
    private static final Vector3f SCRATCH_UP = new Vector3f();
    private static final Vector3f SCRATCH_DIR = new Vector3f();
    private static final Quaternionf SCRATCH_QUAT = new Quaternionf();
    static {
        for (int i = 0; i <= CIRCLE_SEGMENTS; i++) {
            double a = (Math.PI * 2.0 * i) / CIRCLE_SEGMENTS;
            CIRCLE_COS[i] = (float) Math.cos(a);
            CIRCLE_SIN[i] = (float) Math.sin(a);
        }
        for (int i = 0; i <= HAT_SEGS; i++) {
            double a = (Math.PI * 2.0 * i) / HAT_SEGS;
            HAT_COS[i] = (float) Math.cos(a);
            HAT_SIN[i] = (float) Math.sin(a);
        }
    }
    private static final List<Vec3d> TRAIL_POS = new ArrayList<>(128);
    private static final List<Long> TRAIL_TIME = new ArrayList<>(128);
    private static long lastFrameNanos = System.nanoTime();

    // Fixed-pool zero-allocation shooting stars (Atmosphere)
    private static final int MAX_SHOOTING_STARS = 18;
    private static final float[] STAR_X = new float[MAX_SHOOTING_STARS];
    private static final float[] STAR_Y = new float[MAX_SHOOTING_STARS];
    private static final float[] STAR_Z = new float[MAX_SHOOTING_STARS];
    private static final float[] STAR_VX = new float[MAX_SHOOTING_STARS];
    private static final float[] STAR_VY = new float[MAX_SHOOTING_STARS];
    private static final float[] STAR_VZ = new float[MAX_SHOOTING_STARS];
    private static final float[] STAR_LIFE = new float[MAX_SHOOTING_STARS];
    private static final float[] STAR_MAX_LIFE = new float[MAX_SHOOTING_STARS];
    private static final float[] STAR_LEN = new float[MAX_SHOOTING_STARS];
    private static final boolean[] STAR_ACTIVE = new boolean[MAX_SHOOTING_STARS];
    private static final java.util.Random ATMO_RNG = new java.util.Random();
    private static float starSpawnTimer = 0.0f;

    // Precomputed 3D twinkling starfield (96 stars, zero runtime allocation)
    private static final int FIELD_STARS = 96;
    private static final float[] FS_X = new float[FIELD_STARS];
    private static final float[] FS_Y = new float[FIELD_STARS];
    private static final float[] FS_Z = new float[FIELD_STARS];
    private static final float[] FS_PHASE = new float[FIELD_STARS];
    private static final float[] FS_SIZE = new float[FIELD_STARS];

    // Fixed-pool ambient WeatherFX (Sakura petals / Embers / NeonRain)
    private static final int MAX_WEATHER = 110;
    private static final float[] WX = new float[MAX_WEATHER];
    private static final float[] WY = new float[MAX_WEATHER];
    private static final float[] WZ = new float[MAX_WEATHER];
    private static final float[] W_PHASE = new float[MAX_WEATHER];
    private static final float[] W_SPEED = new float[MAX_WEATHER];
    private static boolean weatherInitialized = false;

    static {
        java.util.Random r = new java.util.Random(20261227L);
        for (int i = 0; i < FIELD_STARS; i++) {
            float az = r.nextFloat() * (float) (Math.PI * 2.0);
            float el = (12.0f + r.nextFloat() * 76.0f) * MathHelper.RADIANS_PER_DEGREE;
            float d = 98.0f + r.nextFloat() * 11.0f;
            FS_X[i] = MathHelper.cos(az) * MathHelper.cos(el) * d;
            FS_Y[i] = MathHelper.sin(el) * d;
            FS_Z[i] = MathHelper.sin(az) * MathHelper.cos(el) * d;
            FS_PHASE[i] = r.nextFloat() * (float) (Math.PI * 2.0);
            FS_SIZE[i] = 0.28f + r.nextFloat() * 0.42f;
        }
    }

    private WorldRenderer3D() {}

    public static void render(WorldRenderContext context) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || client.world == null) {
            TRAIL_POS.clear();
            TRAIL_TIME.clear();
            return;
        }

        PulseConfig cfg = PulseConfig.INSTANCE;
        boolean anyEnabled = cfg.jumpCircles || cfg.trails || cfg.swordSlash
                || cfg.trajectoryPreview || cfg.bodyGlow || cfg.targetEsp || cfg.chinaHat
                || cfg.hitParticles || cfg.jumpParticles || cfg.killEffect
                || cfg.fireflies || cfg.penisEsp || cfg.skeletonEsp || cfg.tracers || cfg.atmosphere || cfg.weatherFx || (cfg.winterMode && cfg.worldSnow);
        if (!anyEnabled) return;

        MatrixStack matrices = context.matrices();
        VertexConsumerProvider consumers = context.consumers();
        if (matrices == null || consumers == null) return;

        long nowNanos = System.nanoTime();
        float dt = Math.min(0.05f, (nowNanos - lastFrameNanos) / 1_000_000_000.0f);
        lastFrameNanos = nowNanos;
        long nowMs = System.currentTimeMillis();

        float tickDelta = client.getRenderTickCounter().getTickProgress(false);
        Camera camera = client.gameRenderer.getCamera();
        Vec3d camPos = camera.getCameraPos();
        Quaternionf camRot = camera.getRotation();
        Theme theme = cfg.getTheme();

        CombatEffects.updateVisuals(dt, nowMs);

        if (cfg.trails) {
            updateTrail(client, nowMs, cfg.getTrailDurationMs());
        } else if (!TRAIL_POS.isEmpty()) {
            TRAIL_POS.clear();
            TRAIL_TIME.clear();
        }

        matrices.push();
        Matrix4f mat = matrices.peek().getPositionMatrix();
        VertexConsumer vc = consumers.getBuffer(RenderLayers.debugQuads());

        if (cfg.atmosphere) {
            renderAtmosphere(vc, mat, camRot, dt, nowMs, cfg, theme);
        }
        if (cfg.weatherFx) {
            renderWeatherFx(vc, mat, camRot, dt, nowMs, cfg, theme);
        }
        if (cfg.jumpCircles && !CombatEffects.JUMP_CIRCLES.isEmpty()) {
            renderJumpCircles(vc, mat, camPos, nowMs, cfg, theme);
        }
        if (cfg.trails && TRAIL_POS.size() >= 2) {
            renderTrailRibbon(vc, mat, camPos, nowMs, cfg, theme);
        }
        if (cfg.bodyGlow) {
            renderBodyHalo(vc, mat, client, camPos, tickDelta, nowMs, theme);
        }
        if (cfg.chinaHat && client.options.getPerspective() != Perspective.FIRST_PERSON) {
            renderChinaHat(vc, mat, client, camPos, tickDelta, nowMs, cfg, theme);
        }
        if (cfg.targetEsp && CombatEffects.lastTarget != null && CombatEffects.lastTarget.isAlive()
                && nowMs - CombatEffects.lastTargetTimeMs < 6000L) {
            renderTargetEsp(vc, mat, CombatEffects.lastTarget, camPos, camRot, tickDelta, nowMs, cfg, theme);
        }
        if (cfg.swordSlash && !CombatEffects.SLASHES.isEmpty()) {
            renderSwordSlashes(vc, mat, camPos, nowMs, cfg, theme);
        }
        if (cfg.trajectoryPreview) {
            renderTrajectory(vc, mat, client, camPos, cfg, theme);
        }
        if (cfg.penisEsp) {
            renderPenisEsp(vc, mat, client, camPos, tickDelta, cfg, theme);
        }
        if (cfg.skeletonEsp) {
            renderSkeletonEsp(vc, mat, client, camPos, tickDelta, nowMs, cfg, theme);
        }
        if (cfg.tracers) {
            renderTracers(vc, mat, client, camera, camPos, tickDelta, nowMs, cfg, theme);
        }
        if (!CombatEffects.CUSTOM_PARTICLES.isEmpty()) {
            renderCustomParticles(vc, mat, camPos, camRot, cfg);
        }

        matrices.pop();
    }

    private static void updateTrail(MinecraftClient client, long nowMs, long maxAgeMs) {
        Vec3d p = new Vec3d(client.player.getX(), client.player.getY() + 0.14, client.player.getZ());
        if (TRAIL_POS.isEmpty() || TRAIL_POS.get(TRAIL_POS.size() - 1).squaredDistanceTo(p) > 0.015) {
            TRAIL_POS.add(p);
            TRAIL_TIME.add(nowMs);
        }
        while (!TRAIL_TIME.isEmpty() && (nowMs - TRAIL_TIME.get(0) > maxAgeMs || TRAIL_POS.size() > 96)) {
            TRAIL_POS.remove(0);
            TRAIL_TIME.remove(0);
        }
    }

    private static void renderJumpCircles(VertexConsumer vc, Matrix4f mat, Vec3d cam, long nowMs, PulseConfig cfg, Theme theme) {
        String style = cfg.getCircleStyle();
        float lifeMs = 850f / Math.max(0.5f, cfg.circleSpeed);
        for (CombatEffects.JumpCircle c : CombatEffects.JUMP_CIRCLES) {
            float progress = Math.min(1f, (nowMs - c.createdAt) / lifeMs);
            float ease = (float) Math.sin(progress * Math.PI * 0.5);
            float alpha = Math.max(0f, 1f - progress);
            float maxR = "FrostRing".equals(style) ? 2.45f : 2.15f;
            float outerR = 0.24f + maxR * ease;
            float thick = "FrostRing".equals(style) ? 0.28f : 0.18f;

            float cx = (float) (c.x - cam.x);
            float cy = (float) (c.y - cam.y + 0.03);
            float cz = (float) (c.z - cam.z);

            int col = cfg.rainbowHud ? RenderUtil.rainbow(c.createdAt % 4000L, cfg.winterMode) : theme.primary;
            int col2 = theme.secondary;

            int segs = "PulseHex".equals(style) ? 6 : CIRCLE_SEGMENTS;
            float rot = "PulseHex".equals(style) ? progress * 1.6f : 0f;

            drawRingQuad(vc, mat, cx, cy, cz, Math.max(0.01f, outerR - thick), outerR, col, 0, (int) (alpha * 215), segs, rot);
            drawRingQuad(vc, mat, cx, cy, cz, outerR, outerR + thick * 0.7f, col2, (int) (alpha * 190), 0, segs, rot);

            if ("DoubleWave".equals(style) && progress > 0.25f) {
                float r2 = outerR * 0.58f;
                drawRingQuad(vc, mat, cx, cy + 0.02f, cz, Math.max(0.01f, r2 - thick * 0.65f), r2, col2, 0, (int) (alpha * 150), segs, -rot);
            } else if ("TripleRipple".equals(style)) {
                drawRingQuad(vc, mat, cx, cy + 0.015f, cz, Math.max(0.01f, outerR * 0.65f - 0.1f), outerR * 0.65f, col2, 0, (int) (alpha * 160), CIRCLE_SEGMENTS, 0f);
                drawRingQuad(vc, mat, cx, cy + 0.03f, cz, Math.max(0.01f, outerR * 0.35f - 0.07f), outerR * 0.35f, 0xFFFFFFFF, 0, (int) (alpha * 135), CIRCLE_SEGMENTS, 0f);
            } else if ("PulseHex".equals(style)) {
                drawRingQuad(vc, mat, cx, cy + 0.02f, cz, Math.max(0.01f, outerR * 0.68f - 0.10f), outerR * 0.68f, col2, 0, (int) (alpha * 175), 6, -rot * 1.2f + 0.52f);
            }
        }
    }

    private static void drawRingQuad(VertexConsumer vc, Matrix4f mat, float cx, float cy, float cz,
                                     float innerR, float outerR, int rgb, int innerA, int outerA, int segs, float rotOffset) {
        int r = (rgb >> 16) & 0xFF, g = (rgb >> 8) & 0xFF, b = rgb & 0xFF;
        boolean useLut = (segs == CIRCLE_SEGMENTS && rotOffset == 0f);
        double step = (Math.PI * 2.0) / segs;
        for (int i = 0; i < segs; i++) {
            float c0, s0, c1, s1;
            if (useLut) {
                c0 = CIRCLE_COS[i]; s0 = CIRCLE_SIN[i];
                c1 = CIRCLE_COS[i + 1]; s1 = CIRCLE_SIN[i + 1];
            } else {
                double a0 = i * step + rotOffset, a1 = (i + 1) * step + rotOffset;
                c0 = (float) Math.cos(a0); s0 = (float) Math.sin(a0);
                c1 = (float) Math.cos(a1); s1 = (float) Math.sin(a1);
            }
            vc.vertex(mat, cx + innerR * c0, cy, cz + innerR * s0).color(r, g, b, innerA);
            vc.vertex(mat, cx + outerR * c0, cy, cz + outerR * s0).color(r, g, b, outerA);
            vc.vertex(mat, cx + outerR * c1, cy, cz + outerR * s1).color(r, g, b, outerA);
            vc.vertex(mat, cx + innerR * c1, cy, cz + innerR * s1).color(r, g, b, innerA);
        }
    }

    private static void renderTrailRibbon(VertexConsumer vc, Matrix4f mat, Vec3d cam, long nowMs, PulseConfig cfg, Theme theme) {
        long maxAge = cfg.getTrailDurationMs();
        boolean energy = "EnergyLine".equals(cfg.getTrailStyle());
        int n = TRAIL_POS.size();
        for (int i = 0; i < n - 1; i++) {
            float age0 = 1f - Math.min(1f, (float) (nowMs - TRAIL_TIME.get(i)) / maxAge);
            float age1 = 1f - Math.min(1f, (float) (nowMs - TRAIL_TIME.get(i + 1)) / maxAge);
            if (age0 <= 0.02f && age1 <= 0.02f) continue;

            Vec3d p0 = TRAIL_POS.get(i);
            Vec3d p1 = TRAIL_POS.get(i + 1);
            int c0 = cfg.rainbowHud ? RenderUtil.rainbow(i * 90L, cfg.winterMode) : RenderUtil.lerpColor(theme.primary, theme.secondary, (float) i / n);
            int r = (c0 >> 16) & 0xFF, g = (c0 >> 8) & 0xFF, b = c0 & 0xFF;

            float x0 = (float) (p0.x - cam.x), y0 = (float) (p0.y - cam.y), z0 = (float) (p0.z - cam.z);
            float x1 = (float) (p1.x - cam.x), y1 = (float) (p1.y - cam.y), z1 = (float) (p1.z - cam.z);
            float h0 = (energy ? 0.12f : 0.36f) * age0;
            float h1 = (energy ? 0.12f : 0.36f) * age1;
            int a0 = (int) (age0 * (energy ? 225 : 175));
            int a1 = (int) (age1 * (energy ? 225 : 175));

            vc.vertex(mat, x0, y0, z0).color(r, g, b, a0);
            vc.vertex(mat, x0, y0 + h0, z0).color(r, g, b, energy ? a0 : 0);
            vc.vertex(mat, x1, y1 + h1, z1).color(r, g, b, energy ? a1 : 0);
            vc.vertex(mat, x1, y1, z1).color(r, g, b, a1);
        }
    }

    private static void renderBodyHalo(VertexConsumer vc, Matrix4f mat, MinecraftClient client, Vec3d cam, float tickDelta, long nowMs, Theme theme) {
        Vec3d lp = client.player.getLerpedPos(tickDelta);
        double phase = nowMs / 650.0;
        float cx = (float) (lp.x - cam.x);
        float cyBase = (float) (lp.y - cam.y);
        float cz = (float) (lp.z - cam.z);
        String style = PulseConfig.INSTANCE.getBodyHaloStyle();
        if ("NeonOrbits".equals(style)) {
            drawDiagonalNeonOrbits(vc, mat, cx, cyBase + 0.98f, cz, 0.78f, nowMs, 4, theme);
        } else if ("DiagonalX".equals(style)) {
            drawDiagonalNeonOrbits(vc, mat, cx, cyBase + 0.98f, cz, 0.82f, nowMs, 2, theme);
        } else if ("CrownRing".equals(style)) {
            float cy = cyBase + 1.96f + (float) Math.sin(phase * 1.4) * 0.05f;
            drawRingQuad(vc, mat, cx, cy, cz, 0.34f, 0.41f, theme.primary, 20, 205, CIRCLE_SEGMENTS, 0f);
            drawRingQuad(vc, mat, cx, cy + 0.05f, cz, 0.28f, 0.34f, theme.secondary, 175, 20, CIRCLE_SEGMENTS, 0f);
        } else {
            float cy = cyBase + 0.95f + (float) Math.sin(phase) * 0.55f;
            drawRingQuad(vc, mat, cx, cy, cz, 0.58f, 0.66f, theme.primary, 0, 145, CIRCLE_SEGMENTS, 0f);
            drawRingQuad(vc, mat, cx, cy, cz, 0.66f, 0.74f, theme.secondary, 145, 0, CIRCLE_SEGMENTS, 0f);
        }
    }

    private static void renderChinaHat(VertexConsumer vc, Matrix4f worldMat, MinecraftClient client, Vec3d cam, float tickDelta, long nowMs, PulseConfig cfg, Theme theme) {
        // Zero-jitter ChinaHat using getLerpedPos + getYaw/getPitch(tickDelta) and precomputed trig tables
        Vec3d lp = client.player.getLerpedPos(tickDelta);
        double radius = Math.max(0.50, client.player.getBoundingBox().maxX - client.player.getBoundingBox().minX);
        boolean hasHelmet = !client.player.getEquippedStack(EquipmentSlot.HEAD).isEmpty();
        float headPivotY = client.player.isSneaking() ? 1.28f : 1.44f;
        float verticalOffset = hasHelmet ? 0.48f : 0.45f;

        SCRATCH_MS.loadIdentity();
        SCRATCH_MS.peek().getPositionMatrix().set(worldMat);
        SCRATCH_MS.translate((float) (lp.x - cam.x), (float) (lp.y + headPivotY - cam.y), (float) (lp.z - cam.z));
        SCRATCH_MS.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-client.player.getYaw(tickDelta)));
        SCRATCH_MS.multiply(RotationAxis.POSITIVE_X.rotationDegrees(client.player.getPitch(tickDelta)));
        SCRATCH_MS.translate(0.0f, verticalOffset, 0.0f);

        Matrix4f mat = SCRATCH_MS.peek().getPositionMatrix();
        int darkPrimary = RenderUtil.lerpColor(theme.primary, 0xFF0A0D18, 0.5f);
        int topR = (theme.primary >> 16) & 0xFF, topG = (theme.primary >> 8) & 0xFF, topB = theme.primary & 0xFF;
        float radF = (float) radius;
        float rOuter = radF + 0.015f;
        float rInner = radF - 0.015f;
        double waveBase = nowMs / 320.0;

        for (int i = 0; i < HAT_SEGS; i++) {
            float wave = (float) (0.5 + 0.5 * Math.sin(waveBase + i * 0.35));
            int col = cfg.rainbowHud ? RenderUtil.rainbow(i * 90L, cfg.winterMode)
                    : RenderUtil.lerpColor(theme.primary, darkPrimary, wave);
            int r = (col >> 16) & 0xFF, g = (col >> 8) & 0xFF, b = col & 0xFF;

            float s0 = HAT_SIN[i], c0 = HAT_COS[i];
            float s1 = HAT_SIN[i + 1], c1 = HAT_COS[i + 1];

            // Cone face
            vc.vertex(mat, s0 * radF, 0.0f, c0 * radF).color(r, g, b, 195);
            vc.vertex(mat, s1 * radF, 0.0f, c1 * radF).color(r, g, b, 195);
            vc.vertex(mat, 0.0f, 0.30f, 0.0f).color(topR, topG, topB, 225);
            vc.vertex(mat, 0.0f, 0.30f, 0.0f).color(topR, topG, topB, 225);

            // Beveled bottom rim
            vc.vertex(mat, s0 * rInner, 0.005f, c0 * rInner).color(r, g, b, 235);
            vc.vertex(mat, s0 * rOuter, -0.01f, c0 * rOuter).color(r, g, b, 235);
            vc.vertex(mat, s1 * rOuter, -0.01f, c1 * rOuter).color(r, g, b, 235);
            vc.vertex(mat, s1 * rInner, 0.005f, c1 * rInner).color(r, g, b, 235);
        }
    }

    private static final Vector3f[] CRYSTAL_VERTS = {
            new Vector3f(0.0f, 1.5f, 0.0f), new Vector3f(0.0f, -1.5f, 0.0f),
            new Vector3f(1.0f, 0.0f, 0.0f), new Vector3f(-1.0f, 0.0f, 0.0f),
            new Vector3f(0.0f, 0.0f, 1.0f), new Vector3f(0.0f, 0.0f, -1.0f)
    };
    private static final int[][] CRYSTAL_FACES = {
            {0,4,2},{0,3,4},{0,5,3},{0,2,5},{1,2,4},{1,4,3},{1,3,5},{1,5,2}
    };
    private static final float[] CRYSTAL_SHADE = {1.0f, 0.8f, 0.6f, 0.9f, 0.7f, 0.5f, 0.4f, 0.6f};

    private static void renderTargetEsp(VertexConsumer vc, Matrix4f mat, LivingEntity target, Vec3d cam, Quaternionf camRot,
                                        float tickDelta, long nowMs, PulseConfig cfg, Theme theme) {
        String style = cfg.getTargetEspStyle();
        Vec3d tlp = target.getLerpedPos(tickDelta);
        float cx = (float) (tlp.x - cam.x);
        float cyBase = (float) (tlp.y - cam.y);
        float cz = (float) (tlp.z - cam.z);
        float h = target.getHeight();

        if ("Brackets".equals(style)) {
            drawTargetBrackets(vc, mat, cx, cyBase + h * 0.54f, cz, camRot, nowMs, target.getWidth() * 0.92f, 0xFF28E7FF, theme.secondary);
        } else if ("NeonOrbits".equals(style)) {
            drawDiagonalNeonOrbits(vc, mat, cx, cyBase + h * 0.52f, cz, target.getWidth() * 1.25f + 0.16f, nowMs, 4, theme);
        } else if ("Hybrid".equals(style)) {
            drawTargetBrackets(vc, mat, cx, cyBase + h * 0.54f, cz, camRot, nowMs, target.getWidth() * 0.88f, 0xFF28E7FF, theme.secondary);
            drawDiagonalNeonOrbits(vc, mat, cx, cyBase + h * 0.52f, cz, target.getWidth() * 1.25f + 0.18f, nowMs, 4, theme);
        } else if ("DiamondFrame".equals(style)) {
            drawTargetDiamondFrame(vc, mat, cx, cyBase + h * 0.54f, cz, camRot, nowMs, target.getWidth() * 1.05f, theme.primary, theme.secondary);
        } else if ("Crystals".equals(style)) {
            float moving = (nowMs % 360000L) / 2.5f;
            float ringR = target.getWidth() * 1.15f;
            int baseR = (theme.primary >> 16) & 0xFF, baseG = (theme.primary >> 8) & 0xFF, baseB = theme.primary & 0xFF;
            Vector3f right = new Vector3f(1, 0, 0).rotate(camRot);
            Vector3f up = new Vector3f(0, 1, 0).rotate(camRot);
            Vector3f targetCenter = new Vector3f(cx, cyBase + h * 0.5f, cz);

            MatrixStack m = new MatrixStack();
            for (int i = 0; i < 360; i += 20) {
                float angle = (float) Math.toRadians(i + moving * 0.3f);
                float ox = (float) Math.sin(angle) * ringR;
                float oz = (float) Math.cos(angle) * ringR;
                float oy = 0.1f + h * Math.abs((float) Math.sin(i));
                float px = cx + ox, py = cyBase + oy, pz = cz + oz;

                // Soft glow behind crystal
                drawDiamond(vc, mat, px, py, pz, right.x, right.y, right.z, up.x, up.y, up.z, 0.24f, 0.24f, baseR, baseG, baseB, 70);

                // Shaded octahedron crystal oriented toward target center
                m.push();
                m.peek().getPositionMatrix().set(mat);
                m.translate(px, py, pz);
                Vector3f dir = new Vector3f(targetCenter.x - px, targetCenter.y - py, targetCenter.z - pz);
                if (dir.lengthSquared() > 1e-4f) {
                    dir.normalize();
                    m.multiply(new Quaternionf().rotationTo(new Vector3f(0, 1, 0), dir));
                }
                m.scale(0.095f, 0.095f, 0.095f);
                Matrix4f cm = m.peek().getPositionMatrix();
                for (int f = 0; f < CRYSTAL_FACES.length; f++) {
                    int[] face = CRYSTAL_FACES[f];
                    float sh = CRYSTAL_SHADE[f];
                    int r = Math.min(255, (int) (baseR * sh));
                    int g = Math.min(255, (int) (baseG * sh));
                    int b = Math.min(255, (int) (baseB * sh));
                    Vector3f v0 = CRYSTAL_VERTS[face[0]], v1 = CRYSTAL_VERTS[face[1]], v2 = CRYSTAL_VERTS[face[2]];
                    vc.vertex(cm, v0.x, v0.y, v0.z).color(r, g, b, 235);
                    vc.vertex(cm, v1.x, v1.y, v1.z).color(r, g, b, 235);
                    vc.vertex(cm, v2.x, v2.y, v2.z).color(r, g, b, 235);
                    vc.vertex(cm, v2.x, v2.y, v2.z).color(r, g, b, 235);
                }
                m.pop();
            }
            return;
        }

        if ("CircleSkirt".equals(style)) {
            float height = h + 0.15f;
            float radius = target.getWidth() * 0.8f;
            double time = nowMs % 1750.0;
            boolean inverted = time > 875.0;
            double progress = time / 875.0;
            double p2 = inverted ? progress - 1.0 : 1.0 - progress;
            double ease = p2 < 0.5 ? 2.0 * p2 * p2 : 1.0 - Math.pow(-2.0 * p2 + 2.0, 2.0) / 2.0;
            float y = cyBase + (float) (height * ease);
            float skirtOff = (float) (height * 0.8 * Math.min(ease, 1.0 - ease) * (inverted ? -1.0 : 1.0));
            int r = (theme.primary >> 16) & 0xFF, g = (theme.primary >> 8) & 0xFF, b = theme.primary & 0xFF;

            int segs = 40;
            double step = (Math.PI * 2.0) / segs;
            for (int i = 0; i < segs; i++) {
                double a0 = i * step, a1 = (i + 1) * step;
                float x0 = cx + (float) Math.cos(a0) * radius, z0 = cz + (float) Math.sin(a0) * radius;
                float x1 = cx + (float) Math.cos(a1) * radius, z1 = cz + (float) Math.sin(a1) * radius;
                vc.vertex(mat, x0, y, z0).color(r, g, b, 150);
                vc.vertex(mat, x1, y, z1).color(r, g, b, 150);
                vc.vertex(mat, x1, y + skirtOff, z1).color(r, g, b, 0);
                vc.vertex(mat, x0, y + skirtOff, z0).color(r, g, b, 0);
            }
            drawRingQuad(vc, mat, cx, y, cz, radius - 0.04f, radius + 0.04f, theme.primary, 220, 220, segs, 0f);
            return;
        }

        double phase = nowMs / 520.0;
        float radius = Math.max(0.55f, target.getWidth() * 0.95f);
        float scanY = cyBase + (float) ((Math.sin(phase) * 0.5 + 0.5) * h);
        drawRingQuad(vc, mat, cx, scanY, cz, radius - 0.09f, radius, theme.primary, 0, 210, CIRCLE_SEGMENTS, 0f);
        drawRingQuad(vc, mat, cx, scanY, cz, radius, radius + 0.08f, theme.secondary, 210, 0, CIRCLE_SEGMENTS, 0f);

        if ("DoubleRing".equals(style)) {
            float scanY2 = cyBase + (float) ((Math.sin(phase + Math.PI) * 0.5 + 0.5) * h);
            drawRingQuad(vc, mat, cx, scanY2, cz, radius - 0.07f, radius + 0.05f, theme.secondary, 0, 170, CIRCLE_SEGMENTS, 0f);
        } else if ("OrbitStars".equals(style)) {
            Vector3f right = new Vector3f(1, 0, 0).rotate(camRot);
            Vector3f up = new Vector3f(0, 1, 0).rotate(camRot);
            for (int i = 0; i < 4; i++) {
                double ang = phase * 1.4 + i * (Math.PI * 0.5);
                float sx = cx + (float) Math.cos(ang) * (radius + 0.14f);
                float sz = cz + (float) Math.sin(ang) * (radius + 0.14f);
                float sy = cyBase + h * 0.5f + (float) Math.sin(phase * 1.6 + i * 1.5) * (h * 0.36f);
                int col = i % 2 == 0 ? theme.primary : theme.secondary;
                int r = (col >> 16) & 0xFF, g = (col >> 8) & 0xFF, b = col & 0xFF;
                drawDiamond(vc, mat, sx, sy, sz, right.x, right.y, right.z, up.x, up.y, up.z, 0.14f, 0.04f, r, g, b, 235);
                drawDiamond(vc, mat, sx, sy, sz, right.x, right.y, right.z, up.x, up.y, up.z, 0.04f, 0.14f, 255, 255, 255, 240);
            }
        }
    }

    private static void renderSwordSlashes(VertexConsumer vc, Matrix4f mat, Vec3d cam, long nowMs, PulseConfig cfg, Theme theme) {
        int layers = Math.max(1, Math.min(2, cfg.slashLayers));
        for (CombatEffects.SlashArc s : CombatEffects.SLASHES) {
            float progress = Math.min(1f, (nowMs - s.createdAt) / 270f);
            float alpha = (1f - progress);
            int a = (int) (alpha * 225);
            if (a <= 4) continue;

            int r1 = (theme.primary >> 16) & 0xFF, g1 = (theme.primary >> 8) & 0xFF, b1 = theme.primary & 0xFF;
            int r2 = (theme.secondary >> 16) & 0xFF, g2 = (theme.secondary >> 8) & 0xFF, b2 = theme.secondary & 0xFF;

            int segs = 16;
            double sweep = 2.0 + progress * 0.45;
            for (int layer = 0; layer < layers; layer++) {
                double width = layer == 0 ? 0.36 : 0.14;
                int cr = layer == 0 ? r2 : 255, cg = layer == 0 ? g2 : 255, cb = layer == 0 ? b2 : 255;
                for (int i = 0; i < segs; i++) {
                    double t0 = (double) i / segs - 0.5;
                    double t1 = (double) (i + 1) / segs - 0.5;
                    float edgeA0 = (float) Math.cos(t0 * Math.PI) * a;
                    float edgeA1 = (float) Math.cos(t1 * Math.PI) * a;

                    Vec3d inner0 = s.origin.add(s.right.multiply(t0 * sweep)).add(s.forward.multiply(Math.cos(t0 * Math.PI) * 0.35)).subtract(cam);
                    Vec3d outer0 = inner0.add(s.forward.multiply(width)).add(0, 0.06, 0);
                    Vec3d inner1 = s.origin.add(s.right.multiply(t1 * sweep)).add(s.forward.multiply(Math.cos(t1 * Math.PI) * 0.35)).subtract(cam);
                    Vec3d outer1 = inner1.add(s.forward.multiply(width)).add(0, 0.06, 0);

                    vc.vertex(mat, (float) inner0.x, (float) inner0.y, (float) inner0.z).color(r1, g1, b1, 0);
                    vc.vertex(mat, (float) outer0.x, (float) outer0.y, (float) outer0.z).color(cr, cg, cb, (int) edgeA0);
                    vc.vertex(mat, (float) outer1.x, (float) outer1.y, (float) outer1.z).color(cr, cg, cb, (int) edgeA1);
                    vc.vertex(mat, (float) inner1.x, (float) inner1.y, (float) inner1.z).color(r1, g1, b1, 0);
                }
            }
        }
    }

    private static boolean isThrowable(ItemStack stack) {
        if (stack.isEmpty()) return false;
        Item item = stack.getItem();
        return item instanceof EnderPearlItem || item instanceof BowItem || item instanceof CrossbowItem
                || item instanceof TridentItem || item instanceof SplashPotionItem
                || item instanceof LingeringPotionItem || item instanceof SnowballItem || item instanceof EggItem;
    }

    private static void renderTrajectory(VertexConsumer vc, Matrix4f mat, MinecraftClient client, Vec3d cam, PulseConfig cfg, Theme theme) {
        ItemStack stack = client.player.getMainHandStack();
        if (!isThrowable(stack)) {
            stack = client.player.getOffHandStack();
            if (!isThrowable(stack)) return;
        }
        Item item = stack.getItem();
        float yawRad = (float) Math.toRadians(client.player.getYaw());
        float pitchRad = (float) Math.toRadians(client.player.getPitch());

        double mx = -MathHelper.sin(yawRad) * MathHelper.cos(pitchRad);
        double my = -MathHelper.sin(pitchRad);
        double mz = MathHelper.cos(yawRad) * MathHelper.cos(pitchRad);
        double len = Math.sqrt(mx * mx + my * my + mz * mz);
        mx /= len; my /= len; mz /= len;

        float power = 1.5f, gravity = 0.03f, drag = 0.99f;
        if (item instanceof BowItem) {
            float pull = BowItem.getPullProgress(client.player.getItemUseTime());
            power = (pull <= 0.1f ? 1.0f : pull) * 3.0f;
            gravity = 0.05f;
        } else if (item instanceof CrossbowItem) { power = 3.15f; gravity = 0.05f; }
        else if (item instanceof TridentItem) { power = 2.5f; gravity = 0.05f; }
        else if (item instanceof SplashPotionItem || item instanceof LingeringPotionItem) { power = 0.5f; gravity = 0.05f; my += 0.1; }

        mx *= power; my *= power; mz *= power;
        Vec3d cur = client.player.getEyePos().subtract(0, 0.15, 0);
        HitResult hit = null;

        int col = cfg.winterMode ? 0xFF7AD7FF : theme.secondary;
        int r = (col >> 16) & 0xFF, g = (col >> 8) & 0xFF, b = col & 0xFF;

        for (int step = 0; step < 65; step++) {
            Vec3d next = cur.add(mx, my, mz);
            BlockHitResult blockHit = client.world.raycast(new RaycastContext(cur, next, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, client.player));
            if (blockHit.getType() != HitResult.Type.MISS) { hit = blockHit; next = blockHit.getPos(); }
            else {
                Box box = new Box(cur, next).expand(1.0);
                EntityHitResult entityHit = ProjectileUtil.raycast(client.player, cur, next, box, e -> !e.isSpectator() && e.isAlive() && e != client.player, 0.5);
                if (entityHit != null && entityHit.getType() != HitResult.Type.MISS) { hit = entityHit; next = entityHit.getPos(); }
            }

            if (step >= 1) {
                float a = (1f - step / 75f) * 210f;
                float x0 = (float) (cur.x - cam.x), y0 = (float) (cur.y - cam.y), z0 = (float) (cur.z - cam.z);
                float x1 = (float) (next.x - cam.x), y1 = (float) (next.y - cam.y), z1 = (float) (next.z - cam.z);
                float w = 0.025f;
                vc.vertex(mat, x0, y0 - w, z0).color(r, g, b, (int) a);
                vc.vertex(mat, x0, y0 + w, z0).color(r, g, b, (int) a);
                vc.vertex(mat, x1, y1 + w, z1).color(r, g, b, (int) a);
                vc.vertex(mat, x1, y1 - w, z1).color(r, g, b, (int) a);
            }

            if (hit != null) break;
            cur = next;
            mx *= drag; my *= drag; mz *= drag;
            my -= gravity;
        }

        if (hit != null && hit.getType() != HitResult.Type.MISS) {
            Vec3d hp = hit.getPos();
            drawRingQuad(vc, mat, (float) (hp.x - cam.x), (float) (hp.y - cam.y + 0.04), (float) (hp.z - cam.z), 0.22f, 0.34f, col, 220, 0, CIRCLE_SEGMENTS, 0f);
        }
    }

    /**
     * 9 custom camera-facing 3D billboard particle shapes:
     * Star, Star6, Diamond, Orb, Snowflake, Heart, Crown, Ring, Spark
     */
    private static void renderCustomParticles(VertexConsumer vc, Matrix4f mat, Vec3d cam, Quaternionf camRot, PulseConfig cfg) {
        Vector3f right = new Vector3f(1, 0, 0).rotate(camRot);
        Vector3f up = new Vector3f(0, 1, 0).rotate(camRot);
        float rx = right.x, ry = right.y, rz = right.z;
        float ux = up.x, uy = up.y, uz = up.z;
        String defaultShape = cfg.getParticleShape();

        for (CombatEffects.CustomParticle p : CombatEffects.CUSTOM_PARTICLES) {
            float lifeRatio = p.life / p.maxLife;
            if (lifeRatio <= 0.02f) continue;

            float cx = (float) (p.x - cam.x);
            float cy = (float) (p.y - cam.y);
            float cz = (float) (p.z - cam.z);
            float sz = p.size * (0.45f + 0.55f * lifeRatio);
            int r = (p.color >> 16) & 0xFF, g = (p.color >> 8) & 0xFF, b = p.color & 0xFF;
            int a = (int) (lifeRatio * 245);
            String shape = (p.shapeOverride != null) ? p.shapeOverride : defaultShape;

            switch (shape) {
                case "Star" -> {
                    drawDiamond(vc, mat, cx, cy, cz, rx, ry, rz, ux, uy, uz, sz * 1.38f, sz * 0.30f, r, g, b, a);
                    drawDiamond(vc, mat, cx, cy, cz, rx, ry, rz, ux, uy, uz, sz * 0.30f, sz * 1.38f, 255, 255, 255, a);
                }
                case "Star6" -> {
                    drawDiamond(vc, mat, cx, cy, cz, rx, ry, rz, ux, uy, uz, sz * 1.35f, sz * 0.22f, r, g, b, a);
                    drawDiamond(vc, mat, cx, cy, cz, rx, ry, rz, ux, uy, uz, sz * 0.22f, sz * 1.35f, 255, 255, 255, a);
                    float c = (float) Math.cos(p.spin), s = (float) Math.sin(p.spin);
                    float rrx = rx * c + ux * s, rry = ry * c + uy * s, rrz = rz * c + uz * s;
                    float uux = ux * c - rx * s, uuy = uy * c - ry * s, uuz = uz * c - rz * s;
                    drawDiamond(vc, mat, cx, cy, cz, rrx, rry, rrz, uux, uuy, uuz, sz * 1.0f, sz * 0.16f, r, g, b, (int) (a * 0.85f));
                }
                case "Snowflake" -> {
                    drawDiamond(vc, mat, cx, cy, cz, rx, ry, rz, ux, uy, uz, sz * 1.25f, sz * 0.18f, 255, 255, 255, a);
                    drawDiamond(vc, mat, cx, cy, cz, rx, ry, rz, ux, uy, uz, sz * 0.18f, sz * 1.25f, r, g, b, a);
                    float drx = (rx + ux) * 0.707f, dry = (ry + uy) * 0.707f, drz = (rz + uz) * 0.707f;
                    float dux = (ux - rx) * 0.707f, duy = (uy - ry) * 0.707f, duz = (uz - rz) * 0.707f;
                    drawDiamond(vc, mat, cx, cy, cz, drx, dry, drz, dux, duy, duz, sz * 0.92f, sz * 0.15f, r, g, b, (int) (a * 0.85f));
                    drawDiamond(vc, mat, cx, cy, cz, drx, dry, drz, dux, duy, duz, sz * 0.15f, sz * 0.92f, 255, 255, 255, (int) (a * 0.85f));
                }
                case "Orb" -> {
                    drawDiamond(vc, mat, cx, cy, cz, rx, ry, rz, ux, uy, uz, sz * 1.55f, sz * 1.55f, r, g, b, (int) (a * 0.24f));
                    drawDiamond(vc, mat, cx, cy, cz, rx, ry, rz, ux, uy, uz, sz * 1.0f, sz * 1.0f, r, g, b, (int) (a * 0.55f));
                    drawDiamond(vc, mat, cx, cy, cz, rx, ry, rz, ux, uy, uz, sz * 0.45f, sz * 0.45f, 255, 255, 255, a);
                }
                case "Heart" -> {
                    // Two upper lobes + bottom triangle tip
                    drawBillboardRect(vc, mat, cx - rx * sz * 0.34f + ux * sz * 0.22f, cy - ry * sz * 0.34f + uy * sz * 0.22f, cz - rz * sz * 0.34f + uz * sz * 0.22f,
                            rx, ry, rz, ux, uy, uz, sz * 0.42f, sz * 0.38f, r, g, b, a);
                    drawBillboardRect(vc, mat, cx + rx * sz * 0.34f + ux * sz * 0.22f, cy + ry * sz * 0.34f + uy * sz * 0.22f, cz + rz * sz * 0.34f + uz * sz * 0.22f,
                            rx, ry, rz, ux, uy, uz, sz * 0.42f, sz * 0.38f, r, g, b, a);
                    drawDiamond(vc, mat, cx, cy - uy * sz * 0.12f, cz, rx, ry, rz, ux, uy, uz, sz * 0.80f, sz * 0.65f, r, g, b, a);
                }
                case "Crown" -> {
                    // Base band + 3 jewel spikes
                    drawBillboardRect(vc, mat, cx - ux * sz * 0.35f, cy - uy * sz * 0.35f, cz - uz * sz * 0.35f,
                            rx, ry, rz, ux, uy, uz, sz * 0.90f, sz * 0.24f, r, g, b, a);
                    drawDiamond(vc, mat, cx - rx * sz * 0.62f + ux * sz * 0.18f, cy - ry * sz * 0.62f + uy * sz * 0.18f, cz - rz * sz * 0.62f + uz * sz * 0.18f,
                            rx, ry, rz, ux, uy, uz, sz * 0.25f, sz * 0.55f, r, g, b, a);
                    drawDiamond(vc, mat, cx + ux * sz * 0.28f, cy + uy * sz * 0.28f, cz + uz * sz * 0.28f,
                            rx, ry, rz, ux, uy, uz, sz * 0.28f, sz * 0.68f, 255, 255, 255, a);
                    drawDiamond(vc, mat, cx + rx * sz * 0.62f + ux * sz * 0.18f, cy + ry * sz * 0.62f + uy * sz * 0.18f, cz + rz * sz * 0.62f + uz * sz * 0.18f,
                            rx, ry, rz, ux, uy, uz, sz * 0.25f, sz * 0.55f, r, g, b, a);
                }
                case "Ring" -> {
                    int segs = 12;
                    float inR = sz * 0.62f, outR = sz * 1.05f;
                    double st = (Math.PI * 2.0) / segs;
                    for (int i = 0; i < segs; i++) {
                        double a0 = i * st, a1 = (i + 1) * st;
                        float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0);
                        float c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
                        vc.vertex(mat, cx + (rx * c0 + ux * s0) * inR, cy + (ry * c0 + uy * s0) * inR, cz + (rz * c0 + uz * s0) * inR).color(r, g, b, a);
                        vc.vertex(mat, cx + (rx * c0 + ux * s0) * outR, cy + (ry * c0 + uy * s0) * outR, cz + (rz * c0 + uz * s0) * outR).color(255, 255, 255, a);
                        vc.vertex(mat, cx + (rx * c1 + ux * s1) * outR, cy + (ry * c1 + uy * s1) * outR, cz + (rz * c1 + uz * s1) * outR).color(255, 255, 255, a);
                        vc.vertex(mat, cx + (rx * c1 + ux * s1) * inR, cy + (ry * c1 + uy * s1) * inR, cz + (rz * c1 + uz * s1) * inR).color(r, g, b, a);
                    }
                }
                case "Spark" -> {
                    float spd = (float) Math.sqrt(p.vx * p.vx + p.vy * p.vy + p.vz * p.vz);
                    float dx = spd > 0.05f ? (float) p.vx / spd : rx;
                    float dy = spd > 0.05f ? (float) p.vy / spd : ry;
                    float dz = spd > 0.05f ? (float) p.vz / spd : rz;
                    drawBillboardRect(vc, mat, cx, cy, cz, dx, dy, dz, ux, uy, uz, sz * 1.9f, sz * 0.22f, r, g, b, a);
                    drawBillboardRect(vc, mat, cx, cy, cz, dx, dy, dz, ux, uy, uz, sz * 1.1f, sz * 0.12f, 255, 255, 255, a);
                }
                default -> { // Diamond
                    drawDiamond(vc, mat, cx, cy, cz, rx, ry, rz, ux, uy, uz, sz * 0.80f, sz * 1.18f, r, g, b, a);
                    drawDiamond(vc, mat, cx, cy, cz, rx, ry, rz, ux, uy, uz, sz * 0.36f, sz * 0.56f, 255, 255, 255, a);
                }
            }
        }
    }

    private static void drawDiamond(VertexConsumer vc, Matrix4f mat, float cx, float cy, float cz,
                                    float rx, float ry, float rz, float ux, float uy, float uz,
                                    float halfW, float halfH, int r, int g, int b, int a) {
        vc.vertex(mat, cx + rx * halfW, cy + ry * halfW, cz + rz * halfW).color(r, g, b, a);
        vc.vertex(mat, cx + ux * halfH, cy + uy * halfH, cz + uz * halfH).color(r, g, b, a);
        vc.vertex(mat, cx - rx * halfW, cy - ry * halfW, cz - rz * halfW).color(r, g, b, a);
        vc.vertex(mat, cx - ux * halfH, cy - uy * halfH, cz - uz * halfH).color(r, g, b, a);
    }

    private static void drawBillboardRect(VertexConsumer vc, Matrix4f mat, float cx, float cy, float cz,
                                          float rx, float ry, float rz, float ux, float uy, float uz,
                                          float halfW, float halfH, int r, int g, int b, int a) {
        vc.vertex(mat, cx - rx * halfW - ux * halfH, cy - ry * halfW - uy * halfH, cz - rz * halfW - uz * halfH).color(r, g, b, a);
        vc.vertex(mat, cx + rx * halfW - ux * halfH, cy + ry * halfW - uy * halfH, cz + rz * halfW - uz * halfH).color(r, g, b, a);
        vc.vertex(mat, cx + rx * halfW + ux * halfH, cy + ry * halfW + uy * halfH, cz + rz * halfW + uz * halfH).color(r, g, b, a);
        vc.vertex(mat, cx - rx * halfW + ux * halfH, cy - ry * halfW + uy * halfH, cz - rz * halfW + uz * halfH).color(r, g, b, a);
    }

    private static void renderPenisEsp(VertexConsumer vc, Matrix4f mat, MinecraftClient client,
                                       Vec3d cam, float tickDelta, PulseConfig cfg, Theme theme) {
        if (client.world == null) return;
        int bodyColor, headColor;
        switch (Math.floorMod(cfg.penisEspColorPreset, PulseConfig.PENIS_COLOR_PRESETS.length)) {
            case 1 -> { bodyColor = 0xFFFF79C6; headColor = 0xFFFF2A85; }
            case 2 -> { bodyColor = theme.primary; headColor = theme.secondary; }
            case 3 -> { bodyColor = 0xFFFFD166; headColor = 0xFFFF9F1C; }
            case 4 -> { bodyColor = 0xFF7CE8FF; headColor = 0xFFFFFFFF; }
            default -> { bodyColor = 0xFFE7B47A; headColor = 0xFFF032B4; } // ThunderHack classic
        }
        int segs = Math.max(8, Math.min(32, cfg.penisEspGradation));
        float ballR = Math.max(0.1f, Math.min(0.5f, cfg.penisEspBallSize));
        float shaftR = 0.1f;

        for (PlayerEntity player : client.world.getPlayers()) {
            if (!player.isAlive() || player.isSpectator()) continue;
            if (cfg.penisEspOnlyOwn && player != client.player) continue;
            if (player == client.player && client.options.getPerspective() == Perspective.FIRST_PERSON) continue;
            if (player != client.player && player.squaredDistanceTo(cam) > 4096.0) continue;

            float size = (player == client.player) ? cfg.penisEspSize : cfg.penisEspOtherSize;
            Vec3d base = player.getLerpedPos(tickDelta);
            float yaw = player.getYaw(tickDelta);

            Vec3d fwdDir = Vec3d.fromPolar(0.0f, yaw);
            Vec3d leftDir = Vec3d.fromPolar(0.0f, yaw - 90.0f);
            Vec3d rightDir = Vec3d.fromPolar(0.0f, yaw + 90.0f);

            Vec3d origin = base.add(0.0, player.getHeight() / 2.4, 0.0).add(fwdDir.multiply(0.1));
            Vec3d leftPos = origin.add(leftDir.multiply(ballR));
            Vec3d rightPos = origin.add(rightDir.multiply(ballR));
            Vec3d shaftStart = origin.add(fwdDir.multiply(0.1));
            Vec3d shaftEnd = shaftStart.add(fwdDir.multiply(size));

            drawShadedSphere(vc, mat, (float) (leftPos.x - cam.x), (float) (leftPos.y - cam.y), (float) (leftPos.z - cam.z),
                    ballR, segs, bodyColor, 225);
            drawShadedSphere(vc, mat, (float) (rightPos.x - cam.x), (float) (rightPos.y - cam.y), (float) (rightPos.z - cam.z),
                    ballR, segs, bodyColor, 225);
            drawCylinderAlong(vc, mat,
                    (float) (shaftStart.x - cam.x), (float) (shaftStart.y - cam.y), (float) (shaftStart.z - cam.z),
                    (float) (shaftEnd.x - cam.x), (float) (shaftEnd.y - cam.y), (float) (shaftEnd.z - cam.z),
                    (float) leftDir.x, (float) leftDir.y, (float) leftDir.z,
                    shaftR, segs, bodyColor, 225);
            drawShadedSphere(vc, mat, (float) (shaftEnd.x - cam.x), (float) (shaftEnd.y - cam.y), (float) (shaftEnd.z - cam.z),
                    shaftR * 1.04f, segs, headColor, 235);
        }
    }

    private static void drawShadedSphere(VertexConsumer vc, Matrix4f mat, float cx, float cy, float cz,
                                         float radius, int segs, int argb, int alpha) {
        int br = (argb >> 16) & 0xFF, bg = (argb >> 8) & 0xFF, bb = argb & 0xFF;
        int rings = Math.max(6, segs / 2);
        for (int i = 0; i < rings; i++) {
            float phi0 = (float) (Math.PI * i / rings);
            float phi1 = (float) (Math.PI * (i + 1) / rings);
            float sp0 = MathHelper.sin(phi0), cp0 = MathHelper.cos(phi0);
            float sp1 = MathHelper.sin(phi1), cp1 = MathHelper.cos(phi1);
            float shade = 0.72f + 0.28f * ((cp0 + cp1) * 0.5f * 0.5f + 0.5f);
            int r = Math.min(255, (int) (br * shade));
            int g = Math.min(255, (int) (bg * shade));
            int b = Math.min(255, (int) (bb * shade));
            for (int j = 0; j < segs; j++) {
                float th0 = (float) (Math.PI * 2.0 * j / segs);
                float th1 = (float) (Math.PI * 2.0 * (j + 1) / segs);
                float ct0 = MathHelper.cos(th0), st0 = MathHelper.sin(th0);
                float ct1 = MathHelper.cos(th1), st1 = MathHelper.sin(th1);
                vc.vertex(mat, cx + radius * sp0 * ct0, cy + radius * cp0, cz + radius * sp0 * st0).color(r, g, b, alpha);
                vc.vertex(mat, cx + radius * sp1 * ct0, cy + radius * cp1, cz + radius * sp1 * st0).color(r, g, b, alpha);
                vc.vertex(mat, cx + radius * sp1 * ct1, cy + radius * cp1, cz + radius * sp1 * st1).color(r, g, b, alpha);
                vc.vertex(mat, cx + radius * sp0 * ct1, cy + radius * cp0, cz + radius * sp0 * st1).color(r, g, b, alpha);
            }
        }
    }

    private static void drawCylinderAlong(VertexConsumer vc, Matrix4f mat,
                                          float x0, float y0, float z0,
                                          float x1, float y1, float z1,
                                          float sx, float sy, float sz,
                                          float radius, int segs, int argb, int alpha) {
        int br = (argb >> 16) & 0xFF, bg = (argb >> 8) & 0xFF, bb = argb & 0xFF;
        // Side vector (sx, sy, sz) is horizontal unit vector perpendicular to shaft; up vector is (0, 1, 0)
        for (int j = 0; j < segs; j++) {
            float th0 = (float) (Math.PI * 2.0 * j / segs);
            float th1 = (float) (Math.PI * 2.0 * (j + 1) / segs);
            float c0 = MathHelper.cos(th0), s0 = MathHelper.sin(th0);
            float c1 = MathHelper.cos(th1), s1 = MathHelper.sin(th1);
            float shade = 0.74f + 0.26f * ((s0 + s1) * 0.25f + 0.5f);
            int r = Math.min(255, (int) (br * shade));
            int g = Math.min(255, (int) (bg * shade));
            int b = Math.min(255, (int) (bb * shade));
            float ox0 = sx * c0 * radius, oy0 = s0 * radius, oz0 = sz * c0 * radius;
            float ox1 = sx * c1 * radius, oy1 = s1 * radius, oz1 = sz * c1 * radius;
            vc.vertex(mat, x0 + ox0, y0 + oy0, z0 + oz0).color(r, g, b, alpha);
            vc.vertex(mat, x1 + ox0, y1 + oy0, z1 + oz0).color(r, g, b, alpha);
            vc.vertex(mat, x1 + ox1, y1 + oy1, z1 + oz1).color(r, g, b, alpha);
            vc.vertex(mat, x0 + ox1, y0 + oy1, z0 + oz1).color(r, g, b, alpha);
        }
    }


    private static int rainbowArgb(long nowMs, float offset) {
        float hue = ((nowMs % 4000L) / 4000.0f + offset) % 1.0f;
        float h = hue * 6.0f;
        int i = (int) Math.floor(h);
        float f = h - i;
        float q = 1.0f - f;
        float r, g, b;
        switch (i % 6) {
            case 0 -> { r = 1f; g = f; b = 0f; }
            case 1 -> { r = q; g = 1f; b = 0f; }
            case 2 -> { r = 0f; g = 1f; b = f; }
            case 3 -> { r = 0f; g = q; b = 1f; }
            case 4 -> { r = f; g = 0f; b = 1f; }
            default -> { r = 1f; g = 0f; b = q; }
        }
        return 0xFF000000 | ((int) (r * 255) << 16) | ((int) (g * 255) << 8) | (int) (b * 255);
    }

    private static void drawBoneBeam(VertexConsumer vc, Matrix4f mat,
                                     float x0, float y0, float z0,
                                     float x1, float y1, float z1,
                                     float halfW, int r, int g, int b, int a) {
        float dx = x1 - x0, dy = y1 - y0, dz = z1 - z0;
        float lenSq = dx * dx + dy * dy + dz * dz;
        if (lenSq < 1.0e-6f) return;
        float invLen = 1.0f / (float) Math.sqrt(lenSq);
        dx *= invLen; dy *= invLen; dz *= invLen;

        // Build two orthogonal side vectors around the bone direction
        float ux = 0f, uy = 1f, uz = 0f;
        if (Math.abs(dy) > 0.9f) { ux = 1f; uy = 0f; uz = 0f; }
        float s1x = dy * uz - dz * uy;
        float s1y = dz * ux - dx * uz;
        float s1z = dx * uy - dy * ux;
        float s1l = (float) Math.sqrt(s1x * s1x + s1y * s1y + s1z * s1z);
        if (s1l < 1.0e-6f) return;
        s1x = s1x / s1l * halfW; s1y = s1y / s1l * halfW; s1z = s1z / s1l * halfW;

        float s2x = (dy * s1z - dz * s1y) * invLen;
        float s2y = (dz * s1x - dx * s1z) * invLen;
        float s2z = (dx * s1y - dy * s1x) * invLen;
        float s2l = (float) Math.sqrt(s2x * s2x + s2y * s2y + s2z * s2z);
        if (s2l > 1.0e-6f) { s2x = s2x / s2l * halfW; s2y = s2y / s2l * halfW; s2z = s2z / s2l * halfW; }

        // Cross-quad prism (2 perpendicular ribbons) so bones are crisp from every angle
        vc.vertex(mat, x0 - s1x, y0 - s1y, z0 - s1z).color(r, g, b, a);
        vc.vertex(mat, x0 + s1x, y0 + s1y, z0 + s1z).color(r, g, b, a);
        vc.vertex(mat, x1 + s1x, y1 + s1y, z1 + s1z).color(r, g, b, a);
        vc.vertex(mat, x1 - s1x, y1 - s1y, z1 - s1z).color(r, g, b, a);

        vc.vertex(mat, x0 - s2x, y0 - s2y, z0 - s2z).color(r, g, b, a);
        vc.vertex(mat, x0 + s2x, y0 + s2y, z0 + s2z).color(r, g, b, a);
        vc.vertex(mat, x1 + s2x, y1 + s2y, z1 + s2z).color(r, g, b, a);
        vc.vertex(mat, x1 - s2x, y1 - s2y, z1 - s2z).color(r, g, b, a);
    }

    private static void renderSkeletonEsp(VertexConsumer vc, Matrix4f mat, MinecraftClient client,
                                          Vec3d cam, float tickDelta, long nowMs, PulseConfig cfg, Theme theme) {
        if (client.world == null) return;
        float halfW = Math.max(0.012f, Math.min(0.06f, cfg.skeletonWidth)) * 0.5f;

        for (PlayerEntity player : client.world.getPlayers()) {
            if (!player.isAlive() || player.isSpectator()) continue;
            if (player == client.player) {
                if (!cfg.skeletonShowSelf || client.options.getPerspective() == Perspective.FIRST_PERSON) continue;
            } else if (player.squaredDistanceTo(cam) > 9216.0) continue;

            int argb = switch (Math.floorMod(cfg.skeletonColorPreset, PulseConfig.SKELETON_COLORS.length)) {
                case 1 -> theme.primary;
                case 2 -> 0xFFFF4D6D;
                case 3 -> 0xFF5CE1FF;
                case 4 -> rainbowArgb(nowMs, (player.getId() * 0.13f) % 1.0f);
                default -> 0xFFFFFFFF;
            };
            int r = (argb >> 16) & 0xFF, g = (argb >> 8) & 0xFF, b = argb & 0xFF, a = 230;

            Vec3d base = player.getLerpedPos(tickDelta);
            float yaw = player.getYaw(tickDelta);
            float pitchRad = player.getPitch(tickDelta) * MathHelper.RADIANS_PER_DEGREE;
            boolean sneak = player.isSneaking();

            float fwdX = -MathHelper.sin(yaw * MathHelper.RADIANS_PER_DEGREE);
            float fwdZ = MathHelper.cos(yaw * MathHelper.RADIANS_PER_DEGREE);
            float rightX = -fwdZ;
            float rightZ = fwdX;

            // Smooth stride oscillation from player horizontal velocity
            Vec3d vel = player.getVelocity();
            float horizSpd = (float) Math.sqrt(vel.x * vel.x + vel.z * vel.z);
            float swingAmp = Math.min(1.0f, horizSpd * 5.0f) * 0.34f;
            float phase = (player.age + tickDelta) * 0.55f;
            float legSwing = MathHelper.sin(phase) * swingAmp;
            float armSwing = -MathHelper.sin(phase) * swingAmp * 0.9f;

            float bx = (float) (base.x - cam.x);
            float by = (float) (base.y - cam.y);
            float bz = (float) (base.z - cam.z);

            float crouchOffset = sneak ? -0.18f : 0.0f;
            float leanFwd = sneak ? 0.16f : 0.0f;

            // Core joints
            float hipY = by + 0.72f + crouchOffset;
            float hipX = bx, hipZ = bz;
            float shY = by + 1.38f + crouchOffset;
            float shX = bx + fwdX * leanFwd;
            float shZ = bz + fwdZ * leanFwd;
            float headBaseY = shY + 0.04f;
            float headTopY = headBaseY + 0.36f;
            float headFwdX = fwdX * MathHelper.cos(pitchRad) * 0.20f;
            float headFwdY = -MathHelper.sin(pitchRad) * 0.20f;
            float headFwdZ = fwdZ * MathHelper.cos(pitchRad) * 0.20f;

            // Spine & head
            drawBoneBeam(vc, mat, hipX, hipY, hipZ, shX, shY, shZ, halfW, r, g, b, a);
            drawBoneBeam(vc, mat, shX, shY, shZ, shX, headBaseY, shZ, halfW, r, g, b, a);
            drawBoneBeam(vc, mat, shX, headBaseY, shZ, shX, headTopY, shZ, halfW * 1.05f, r, g, b, a);
            drawBoneBeam(vc, mat, shX, headBaseY + 0.18f, shZ,
                    shX + headFwdX, headBaseY + 0.18f + headFwdY, shZ + headFwdZ, halfW * 0.85f, r, g, b, a);

            // Shoulders & hips bars
            float shSpan = 0.29f, hipSpan = 0.11f;
            float lsX = shX - rightX * shSpan, lsZ = shZ - rightZ * shSpan;
            float rsX = shX + rightX * shSpan, rsZ = shZ + rightZ * shSpan;
            float lhX = hipX - rightX * hipSpan, lhZ = hipZ - rightZ * hipSpan;
            float rhX = hipX + rightX * hipSpan, rhZ = hipZ + rightZ * hipSpan;
            drawBoneBeam(vc, mat, lsX, shY, lsZ, rsX, shY, rsZ, halfW, r, g, b, a);
            drawBoneBeam(vc, mat, lhX, hipY, lhZ, rhX, hipY, rhZ, halfW, r, g, b, a);

            // Arms
            float armLen = 0.62f;
            drawBoneBeam(vc, mat, lsX, shY, lsZ,
                    lsX + fwdX * armSwing, shY - armLen, lsZ + fwdZ * armSwing, halfW * 0.9f, r, g, b, a);
            drawBoneBeam(vc, mat, rsX, shY, rsZ,
                    rsX - fwdX * armSwing, shY - armLen, rsZ - fwdZ * armSwing, halfW * 0.9f, r, g, b, a);

            // Legs
            drawBoneBeam(vc, mat, lhX, hipY, lhZ,
                    lhX + fwdX * legSwing, by + 0.02f, lhZ + fwdZ * legSwing, halfW * 0.95f, r, g, b, a);
            drawBoneBeam(vc, mat, rhX, hipY, rhZ,
                    rhX - fwdX * legSwing, by + 0.02f, rhZ - fwdZ * legSwing, halfW * 0.95f, r, g, b, a);
        }
    }

    private static void renderTracers(VertexConsumer vc, Matrix4f mat, MinecraftClient client,
                                      Camera camera, Vec3d cam, float tickDelta, long nowMs, PulseConfig cfg, Theme theme) {
        if (client.world == null || client.player == null) return;
        float halfW = Math.max(0.006f, Math.min(0.04f, cfg.tracersWidth)) * 0.5f;

        // Zero-allocation camera basis vectors computed ONCE per frame
        float pitchRad = camera.getPitch() * MathHelper.RADIANS_PER_DEGREE;
        float yawRad = camera.getYaw() * MathHelper.RADIANS_PER_DEGREE;
        float cosP = MathHelper.cos(pitchRad);
        float sinP = MathHelper.sin(pitchRad);
        float sinY = MathHelper.sin(yawRad);
        float cosY = MathHelper.cos(yawRad);
        float fwdX = -sinY * cosP;
        float fwdY = -sinP;
        float fwdZ = cosY * cosP;
        // Start anchor 0.35 blocks ahead of camera lens
        float sx = fwdX * 0.35f;
        float sy = fwdY * 0.35f;
        float sz = fwdZ * 0.35f;
        // Camera horizontal right vector for crisp billboard line thickness (1 quad instead of 2)
        float rightX = cosY * halfW;
        float rightZ = sinY * halfW;

        int preset = Math.floorMod(cfg.tracersColorPreset, PulseConfig.TRACER_COLORS.length);
        boolean isRainbow = (preset == 4);
        int fixedArgb = switch (preset) {
            case 1 -> theme.primary;
            case 2 -> 0xFF17DE5D;
            case 3 -> 0xFFFFFFFF;
            default -> 0xFFFF2E4C;
        };
        int fr = (fixedArgb >> 16) & 0xFF, fg = (fixedArgb >> 8) & 0xFF, fb = fixedArgb & 0xFF;
        float heightOff = cfg.tracersHeight;
        double cx = cam.x, cy = cam.y, cz = cam.z;
        PlayerEntity self = client.player;
        List<? extends PlayerEntity> players = client.world.getPlayers();
        int count = players.size();

        for (int i = 0; i < count; i++) {
            PlayerEntity player = players.get(i);
            if (player == self || !player.isAlive() || player.isSpectator()) continue;

            int r = fr, g = fg, b = fb;
            if (isRainbow) {
                int argb = rainbowArgb(nowMs, (player.getId() * 0.17f) % 1.0f);
                r = (argb >> 16) & 0xFF;
                g = (argb >> 8) & 0xFF;
                b = argb & 0xFF;
            }

            Vec3d p = player.getLerpedPos(tickDelta);
            float tx = (float) (p.x - cx);
            float ty = (float) (p.y + heightOff - cy);
            float tz = (float) (p.z - cz);

            vc.vertex(mat, sx - rightX, sy, sz - rightZ).color(r, g, b, 210);
            vc.vertex(mat, sx + rightX, sy, sz + rightZ).color(r, g, b, 210);
            vc.vertex(mat, tx + rightX, ty, tz + rightZ).color(r, g, b, 170);
            vc.vertex(mat, tx - rightX, ty, tz - rightZ).color(r, g, b, 170);
        }
    }

    private static void renderAtmosphere(VertexConsumer vc, Matrix4f mat, Quaternionf camRot, float dt, long nowMs, PulseConfig cfg, Theme theme) {
        int topArgb, horizonArgb, starArgb;
        switch (Math.floorMod(cfg.atmoPreset, PulseConfig.ATMO_PRESETS.length)) {
            case 0 -> { topArgb = 0xFF2B1B54; horizonArgb = 0xFFFF884D; starArgb = 0xFFFFE5B4; } // Sunset
            case 1 -> { topArgb = 0xFF543C7B; horizonArgb = 0xFFFF9ECE; starArgb = 0xFFFFE3F1; } // Sakura
            case 3 -> { topArgb = 0xFF0A1D3B; horizonArgb = 0xFF2EF2B2; starArgb = 0xFFB8FFE8; } // Aurora
            case 4 -> { topArgb = 0xFF1F0A1B; horizonArgb = 0xFFD6294F; starArgb = 0xFFFFCCD6; } // Crimson
            case 5 -> { topArgb = theme.primary; horizonArgb = theme.secondary; starArgb = 0xFFFFFFFF; } // Theme
            default -> { topArgb = 0xFF090F2E; horizonArgb = 0xFF2E6BFF; starArgb = 0xFFBFD9FF; } // Midnight
        }

        int tr = (topArgb >> 16) & 0xFF, tg = (topArgb >> 8) & 0xFF, tb = topArgb & 0xFF;
        int hr = (horizonArgb >> 16) & 0xFF, hg = (horizonArgb >> 8) & 0xFF, hb = horizonArgb & 0xFF;
        int sr = (starArgb >> 16) & 0xFF, sg = (starArgb >> 8) & 0xFF, sb = starArgb & 0xFF;

        // 1. Gradient Sky Dome (4 smooth elevation bands around camera)
        if (cfg.atmoSky) {
            float radius = 112.0f;
            float baseAlpha = Math.max(0.15f, Math.min(0.95f, cfg.atmoOpacity));
            int aHorizon = Math.min(220, (int) (baseAlpha * 165));
            int aTop = Math.min(215, (int) (baseAlpha * 150));
            float[] elevDeg = {-6f, 18f, 44f, 68f, 89f};
            for (int band = 0; band < elevDeg.length - 1; band++) {
                float p0 = elevDeg[band] * MathHelper.RADIANS_PER_DEGREE;
                float p1 = elevDeg[band + 1] * MathHelper.RADIANS_PER_DEGREE;
                float y0 = MathHelper.sin(p0) * radius;
                float y1 = MathHelper.sin(p1) * radius;
                float r0 = MathHelper.cos(p0) * radius;
                float r1 = MathHelper.cos(p1) * radius;

                float t0 = band / (float) (elevDeg.length - 1);
                float t1 = (band + 1) / (float) (elevDeg.length - 1);
                int c0r = (int) (hr + (tr - hr) * t0);
                int c0g = (int) (hg + (tg - hg) * t0);
                int c0b = (int) (hb + (tb - hb) * t0);
                int c0a = (int) (aHorizon + (aTop - aHorizon) * t0);

                int c1r = (int) (hr + (tr - hr) * t1);
                int c1g = (int) (hg + (tg - hg) * t1);
                int c1b = (int) (hb + (tb - hb) * t1);
                int c1a = (int) (aHorizon + (aTop - aHorizon) * t1);

                for (int i = 0; i < CIRCLE_SEGMENTS; i++) {
                    float cos0 = CIRCLE_COS[i], sin0 = CIRCLE_SIN[i];
                    float cos1 = CIRCLE_COS[i + 1], sin1 = CIRCLE_SIN[i + 1];
                    vc.vertex(mat, cos0 * r0, y0, sin0 * r0).color(c0r, c0g, c0b, c0a);
                    vc.vertex(mat, cos1 * r0, y0, sin1 * r0).color(c0r, c0g, c0b, c0a);
                    vc.vertex(mat, cos1 * r1, y1, sin1 * r1).color(c1r, c1g, c1b, c1a);
                    vc.vertex(mat, cos0 * r1, y1, sin0 * r1).color(c1r, c1g, c1b, c1a);
                }
            }
        }

        // 2. Atmospherics-style layered low-lying mist / horizon fog rings
        if (cfg.atmoFog) {
            float dens = Math.max(0.1f, Math.min(1.0f, cfg.atmoFogDensity));
            float breathe = (nowMs % 16000L) / 16000.0f * (float) (Math.PI * 2.0);
            float[] radii = {28.0f, 52.0f, 80.0f};
            float[] heights = {5.5f + dens * 3.0f, 9.0f + dens * 5.0f, 15.0f + dens * 7.5f};
            float[] alphas = {34.0f * dens, 52.0f * dens, 78.0f * dens};

            for (int layer = 0; layer < 3; layer++) {
                float rad = radii[layer];
                float h = heights[layer];
                int baseA = Math.min(155, (int) alphas[layer]);
                float waveOffset = breathe + layer * 1.4f;
                for (int i = 0; i < CIRCLE_SEGMENTS; i++) {
                    float cos0 = CIRCLE_COS[i], sin0 = CIRCLE_SIN[i];
                    float cos1 = CIRCLE_COS[i + 1], sin1 = CIRCLE_SIN[i + 1];
                    float yOff0 = -2.0f + MathHelper.sin(waveOffset + i * 0.39f) * 1.15f;
                    float yOff1 = -2.0f + MathHelper.sin(waveOffset + (i + 1) * 0.39f) * 1.15f;
                    vc.vertex(mat, cos0 * rad, yOff0, sin0 * rad).color(hr, hg, hb, baseA);
                    vc.vertex(mat, cos1 * rad, yOff1, sin1 * rad).color(hr, hg, hb, baseA);
                    vc.vertex(mat, cos1 * rad, yOff1 + h, sin1 * rad).color(hr, hg, hb, 0);
                    vc.vertex(mat, cos0 * rad, yOff0 + h, sin0 * rad).color(hr, hg, hb, 0);
                }
            }
        }

        // 2.2 Twinkling 3D Starfield
        if (cfg.atmoStarfield) {
            renderStarfield(vc, mat, camRot, nowMs, sr, sg, sb);
        }

        // 2.3 Glowing Moon / Sun Atmospheric Halo
        if (cfg.atmoMoonHalo) {
            renderMoonHalo(vc, mat, camRot, nowMs, cfg, theme);
        }

        // 2.5 Realistic Aurora Borealis (Northern Lights)
        if (cfg.atmoAurora) {
            renderAuroraBorealis(vc, mat, nowMs, cfg, theme);
        }

        // 3. Shooting Stars (fixed-pool meteor streaks in the upper sky dome)
        if (cfg.atmoShootingStars) {
            float spawnInterval = switch (Math.floorMod(cfg.atmoStarRate, PulseConfig.ATMO_STAR_RATES.length)) {
                case 0 -> 2.1f; // Low
                case 2 -> 0.24f; // Meteor shower
                default -> 0.72f; // Normal
            };
            starSpawnTimer += dt;
            if (starSpawnTimer >= spawnInterval) {
                starSpawnTimer = 0.0f;
                spawnShootingStar();
            }

            for (int i = 0; i < MAX_SHOOTING_STARS; i++) {
                if (!STAR_ACTIVE[i]) continue;
                STAR_LIFE[i] += dt;
                if (STAR_LIFE[i] >= STAR_MAX_LIFE[i]) {
                    STAR_ACTIVE[i] = false;
                    continue;
                }
                STAR_X[i] += STAR_VX[i] * dt;
                STAR_Y[i] += STAR_VY[i] * dt;
                STAR_Z[i] += STAR_VZ[i] * dt;

                float progress = STAR_LIFE[i] / STAR_MAX_LIFE[i];
                float fade = MathHelper.sin(progress * (float) Math.PI);
                int headA = Math.min(255, (int) (fade * 255));
                if (headA < 6) continue;

                float hx = STAR_X[i], hy = STAR_Y[i], hz = STAR_Z[i];
                float len = STAR_LEN[i];
                float spdInv = 1.0f / (float) Math.sqrt(STAR_VX[i] * STAR_VX[i] + STAR_VY[i] * STAR_VY[i] + STAR_VZ[i] * STAR_VZ[i]);
                float dx = STAR_VX[i] * spdInv, dy = STAR_VY[i] * spdInv, dz = STAR_VZ[i] * spdInv;
                float tx = hx - dx * len;
                float ty = hy - dy * len;
                float tz = hz - dz * len;

                // Camera-facing ribbon thickness orthogonal to streak direction
                float px = -dz * 0.65f, pz = dx * 0.65f;
                float py = 0.28f;

                // Tapered glowing meteor tail (head bright white -> tail colored transparent)
                vc.vertex(mat, hx - px, hy - py, hz - pz).color(255, 255, 255, headA);
                vc.vertex(mat, hx + px, hy + py, hz + pz).color(255, 255, 255, headA);
                vc.vertex(mat, tx, ty, tz).color(sr, sg, sb, 0);
                vc.vertex(mat, tx, ty, tz).color(sr, sg, sb, 0);

                // Bright sparkling head core
                float hs = 1.15f;
                vc.vertex(mat, hx - px * hs, hy - py * hs, hz - pz * hs).color(255, 255, 255, headA);
                vc.vertex(mat, hx + px * hs, hy + py * hs, hz + pz * hs).color(255, 255, 255, headA);
                vc.vertex(mat, hx + dx * 2.2f, hy + dy * 2.2f, hz + dz * 2.2f).color(sr, sg, sb, headA / 2);
                vc.vertex(mat, hx - dx * 2.2f, hy - dy * 2.2f, hz - dz * 2.2f).color(sr, sg, sb, headA / 2);
            }
        }
    }

    private static void spawnShootingStar() {
        for (int i = 0; i < MAX_SHOOTING_STARS; i++) {
            if (STAR_ACTIVE[i]) continue;
            float angle = ATMO_RNG.nextFloat() * (float) (Math.PI * 2.0);
            float elev = (26.0f + ATMO_RNG.nextFloat() * 44.0f) * MathHelper.RADIANS_PER_DEGREE;
            float dist = 84.0f + ATMO_RNG.nextFloat() * 20.0f;
            STAR_X[i] = MathHelper.cos(angle) * MathHelper.cos(elev) * dist;
            STAR_Y[i] = MathHelper.sin(elev) * dist;
            STAR_Z[i] = MathHelper.sin(angle) * MathHelper.cos(elev) * dist;

            float dir = angle + (ATMO_RNG.nextBoolean() ? 1.35f : -1.35f) + (ATMO_RNG.nextFloat() - 0.5f) * 0.4f;
            float speed = 38.0f + ATMO_RNG.nextFloat() * 26.0f;
            STAR_VX[i] = MathHelper.cos(dir) * speed;
            STAR_VY[i] = -(14.0f + ATMO_RNG.nextFloat() * 14.0f);
            STAR_VZ[i] = MathHelper.sin(dir) * speed;
            STAR_LEN[i] = 10.0f + ATMO_RNG.nextFloat() * 12.0f;
            STAR_LIFE[i] = 0.0f;
            STAR_MAX_LIFE[i] = 0.85f + ATMO_RNG.nextFloat() * 0.9f;
            STAR_ACTIVE[i] = true;
            return;
        }
    }


    private static void drawTargetBrackets(VertexConsumer vc, Matrix4f mat, float cx, float cy, float cz,
                                           Quaternionf camRot, long nowMs, float baseRadius, int colorA, int colorB) {
        float t = (nowMs % 360000L) / 1000.0f;
        float pulse = 1.0f + MathHelper.sin(t * 4.2f) * 0.08f;
        float s = Math.max(0.42f, baseRadius * pulse);
        float arm = s * 0.44f;
        float thick = 0.042f;
        float rot = MathHelper.sin(t * 1.4f) * 0.18f; // Gentle tilt wobble like a smart lock-on
        float cR = MathHelper.cos(rot), sR = MathHelper.sin(rot);

        SCRATCH_RIGHT.set(cR, sR, 0f).rotate(camRot);
        SCRATCH_UP.set(-sR, cR, 0f).rotate(camRot);
        float rx = SCRATCH_RIGHT.x, ry = SCRATCH_RIGHT.y, rz = SCRATCH_RIGHT.z;
        float ux = SCRATCH_UP.x, uy = SCRATCH_UP.y, uz = SCRATCH_UP.z;

        int r1 = (colorA >> 16) & 0xFF, g1 = (colorA >> 8) & 0xFF, b1 = colorA & 0xFF;
        int r2 = (colorB >> 16) & 0xFF, g2 = (colorB >> 8) & 0xFF, b2 = colorB & 0xFF;

        // 4 neon L-shaped rounded-feeling corner brackets + white-hot core line
        int[][] corners = {{-1, 1}, {1, 1}, {1, -1}, {-1, -1}};
        for (int i = 0; i < 4; i++) {
            float sx = corners[i][0], sy = corners[i][1];
            float blend = (i % 2 == 0) ? 0f : 0.45f;
            int r = (int) (r1 + (r2 - r1) * blend);
            int g = (int) (g1 + (g2 - g1) * blend);
            int b = (int) (b1 + (b2 - b1) * blend);

            float cornerX = cx + rx * (sx * s) + ux * (sy * s);
            float cornerY = cy + ry * (sx * s) + uy * (sy * s);
            float cornerZ = cz + rz * (sx * s) + uz * (sy * s);

            // Outer glowing bracket bars
            drawBoneBeam(vc, mat,
                    cornerX, cornerY, cornerZ,
                    cornerX - rx * (sx * arm), cornerY - ry * (sx * arm), cornerZ - rz * (sx * arm),
                    thick * 1.45f, r, g, b, 155);
            drawBoneBeam(vc, mat,
                    cornerX, cornerY, cornerZ,
                    cornerX - ux * (sy * arm), cornerY - uy * (sy * arm), cornerZ - uz * (sy * arm),
                    thick * 1.45f, r, g, b, 155);
            // Bright crisp core
            drawBoneBeam(vc, mat,
                    cornerX, cornerY, cornerZ,
                    cornerX - rx * (sx * arm * 0.94f), cornerY - ry * (sx * arm * 0.94f), cornerZ - rz * (sx * arm * 0.94f),
                    thick * 0.55f, 235, 255, 255, 245);
            drawBoneBeam(vc, mat,
                    cornerX, cornerY, cornerZ,
                    cornerX - ux * (sy * arm * 0.94f), cornerY - uy * (sy * arm * 0.94f), cornerZ - uz * (sy * arm * 0.94f),
                    thick * 0.55f, 235, 255, 255, 245);
        }
    }

    private static void drawTargetDiamondFrame(VertexConsumer vc, Matrix4f mat, float cx, float cy, float cz,
                                               Quaternionf camRot, long nowMs, float radius, int colorA, int colorB) {
        float rot = ((nowMs % 6000L) / 6000.0f) * (float) (Math.PI * 2.0);
        float cR = MathHelper.cos(rot), sR = MathHelper.sin(rot);
        SCRATCH_RIGHT.set(cR, sR, 0f).rotate(camRot);
        SCRATCH_UP.set(-sR, cR, 0f).rotate(camRot);
        float rx = SCRATCH_RIGHT.x, ry = SCRATCH_RIGHT.y, rz = SCRATCH_RIGHT.z;
        float ux = SCRATCH_UP.x, uy = SCRATCH_UP.y, uz = SCRATCH_UP.z;
        float r = Math.max(0.45f, radius);
        int ra = (colorA >> 16) & 0xFF, ga = (colorA >> 8) & 0xFF, ba = colorA & 0xFF;
        int rb = (colorB >> 16) & 0xFF, gb = (colorB >> 8) & 0xFF, bb = colorB & 0xFF;

        float[] px = {cx + rx * r, cx + ux * r, cx - rx * r, cx - ux * r};
        float[] py = {cy + ry * r, cy + uy * r, cy - ry * r, cy - uy * r};
        float[] pz = {cz + rz * r, cz + uz * r, cz - rz * r, cz - uz * r};
        for (int i = 0; i < 4; i++) {
            int j = (i + 1) & 3;
            drawBoneBeam(vc, mat, px[i], py[i], pz[i], px[j], py[j], pz[j], 0.042f, ra, ga, ba, 185);
            drawBoneBeam(vc, mat, px[i], py[i], pz[i], px[j], py[j], pz[j], 0.018f, rb, gb, bb, 245);
        }
    }

    private static void drawDiagonalNeonOrbits(VertexConsumer vc, Matrix4f mat, float cx, float cy, float cz,
                                               float radius, long nowMs, int count, Theme theme) {
        // Multi-axis diagonally tilted glowing neon ribbons rotating in different directions!
        float[][] configs = {
                {42f, 0f, 1.0f, 0.0f},     // Diagonal +42 deg CW
                {-46f, 62f, -1.15f, 1.6f}, // Diagonal -46 deg CCW
                {68f, -35f, 0.92f, 3.1f},  // Steep diagonal
                {12f, 120f, -0.82f, 4.4f}  // Gentle tilted horizontal
        };
        float baseTime = (nowMs % 360000L) / 1000.0f;
        int trailSegs = 22;
        float arcSpan = 2.6f; // ~150 degree glowing comet ribbon

        for (int o = 0; o < Math.min(count, configs.length); o++) {
            float tiltX = configs[o][0] * MathHelper.RADIANS_PER_DEGREE;
            float tiltZ = configs[o][1] * MathHelper.RADIANS_PER_DEGREE;
            float speed = configs[o][2];
            float headAngle = baseTime * 2.4f * speed + configs[o][3];

            float cxTilt = MathHelper.cos(tiltX), sxTilt = MathHelper.sin(tiltX);
            float czTilt = MathHelper.cos(tiltZ), szTilt = MathHelper.sin(tiltZ);
            float rad = radius * (0.92f + o * 0.08f);

            int col = (o % 2 == 0) ? theme.primary : theme.secondary;
            int br = (col >> 16) & 0xFF, bg = (col >> 8) & 0xFF, bb = col & 0xFF;

            float prevX = 0f, prevY = 0f, prevZ = 0f;
            for (int s = 0; s <= trailSegs; s++) {
                float f = s / (float) trailSegs; // 0=tail, 1=bright head
                float ang = headAngle - (1.0f - f) * arcSpan * Math.signum(speed);
                float lx = MathHelper.cos(ang) * rad;
                float ly = MathHelper.sin(ang * 2.0f) * 0.06f;
                float lz = MathHelper.sin(ang) * rad;

                // Rotate X then Z for true diagonal 3D orbit planes
                float y1 = ly * cxTilt - lz * sxTilt;
                float z1 = ly * sxTilt + lz * cxTilt;
                float x2 = lx * czTilt - y1 * szTilt;
                float y2 = lx * szTilt + y1 * czTilt;

                float px = cx + x2, py = cy + y2, pz = cz + z1;
                if (s > 0) {
                    int alpha = (int) (f * f * 235);
                    float w = 0.012f + f * 0.032f;
                    int r = (int) (br + (255 - br) * f * 0.55f);
                    int g = (int) (bg + (255 - bg) * f * 0.55f);
                    int b = (int) (bb + (255 - bb) * f * 0.55f);
                    drawBoneBeam(vc, mat, prevX, prevY, prevZ, px, py, pz, w, r, g, b, alpha);
                }
                prevX = px; prevY = py; prevZ = pz;
            }
        }
    }

    private static void renderAuroraBorealis(VertexConsumer vc, Matrix4f mat, long nowMs, PulseConfig cfg, Theme theme) {
        String style = cfg.getAuroraStyle();
        float time = (nowMs % 120000L) / 1000.0f;

        // Aurora color palette matching Atmosphere preset
        int cBot1, cTop1, cBot2, cTop2;
        switch (Math.floorMod(cfg.atmoPreset, PulseConfig.ATMO_PRESETS.length)) {
            case 1 -> { cBot1 = 0xFFFF88CC; cTop1 = 0xFF7B4DFF; cBot2 = 0xFF66FFE0; cTop2 = 0xFF9E66FF; } // Sakura aurora
            case 0 -> { cBot1 = 0xFFFFAA55; cTop1 = 0xFFFF4D8D; cBot2 = 0xFF7A4DFF; cTop2 = 0xFF2E1A66; } // Sunset aurora
            case 4 -> { cBot1 = 0xFFFF4D6D; cTop1 = 0xFF7A144D; cBot2 = 0xFFFF9966; cTop2 = 0xFF4A0A2A; } // Crimson
            case 5 -> { cBot1 = theme.primary; cTop1 = theme.secondary; cBot2 = theme.secondary; cTop2 = theme.primary; } // Theme
            default -> { cBot1 = 0xFF2EF2A8; cTop1 = 0xFF6E3AFF; cBot2 = 0xFF28E7FF; cTop2 = 0xFFBB3AFF; } // Classic realistic polar aurora
        }

        boolean drawCurtains = "Curtains".equals(style) || "PolarMix".equals(style);
        boolean drawWaves = "Waves".equals(style) || "PolarMix".equals(style);

        if (drawCurtains) {
            int curtains = "PolarMix".equals(style) ? 3 : 2;
            int segs = 38;
            for (int c = 0; c < curtains; c++) {
                float baseR = 86.0f + c * 9.0f;
                float baseY = 26.0f + c * 7.0f;
                float curtainH = 30.0f + c * 6.0f;
                float startAz = c * 2.15f + time * (0.015f + c * 0.008f);
                float arcLen = 2.65f + (c % 2) * 0.7f;
                int cb = (c % 2 == 0) ? cBot1 : cBot2;
                int ct = (c % 2 == 0) ? cTop1 : cTop2;
                int br = (cb >> 16) & 0xFF, bg = (cb >> 8) & 0xFF, bb = cb & 0xFF;
                int tr = (ct >> 16) & 0xFF, tg = (ct >> 8) & 0xFF, tb = ct & 0xFF;

                for (int i = 0; i < segs; i++) {
                    float f0 = i / (float) segs;
                    float f1 = (i + 1) / (float) segs;
                    float env0 = MathHelper.sin(f0 * (float) Math.PI);
                    float env1 = MathHelper.sin(f1 * (float) Math.PI);

                    float a0 = startAz + f0 * arcLen;
                    float a1 = startAz + f1 * arcLen;
                    float w0 = MathHelper.sin(f0 * 9.0f + time * 0.65f + c * 1.9f) * 9.0f;
                    float w1 = MathHelper.sin(f1 * 9.0f + time * 0.65f + c * 1.9f) * 9.0f;
                    float ray0 = 0.65f + 0.35f * MathHelper.sin(f0 * 24.0f - time * 1.4f + c);
                    float ray1 = 0.65f + 0.35f * MathHelper.sin(f1 * 24.0f - time * 1.4f + c);

                    float r0 = baseR + w0, r1 = baseR + w1;
                    float x0 = MathHelper.cos(a0) * r0, z0 = MathHelper.sin(a0) * r0;
                    float x1 = MathHelper.cos(a1) * r1, z1 = MathHelper.sin(a1) * r1;
                    float yBot0 = baseY + MathHelper.sin(f0 * 6.0f + time * 0.5f) * 3.5f;
                    float yBot1 = baseY + MathHelper.sin(f1 * 6.0f + time * 0.5f) * 3.5f;
                    float yMid0 = yBot0 + curtainH * 0.42f;
                    float yMid1 = yBot1 + curtainH * 0.42f;
                    float yTop0 = yBot0 + curtainH * (0.85f + ray0 * 0.35f);
                    float yTop1 = yBot1 + curtainH * (0.85f + ray1 * 0.35f);

                    int aBot0 = Math.min(180, (int) (env0 * ray0 * 145));
                    int aBot1 = Math.min(180, (int) (env1 * ray1 * 145));
                    int aMid0 = Math.min(125, (int) (env0 * ray0 * 88));
                    int aMid1 = Math.min(125, (int) (env1 * ray1 * 88));

                    // Lower intense emerald/cyan luminous band
                    vc.vertex(mat, x0, yBot0, z0).color(br, bg, bb, aBot0);
                    vc.vertex(mat, x1, yBot1, z1).color(br, bg, bb, aBot1);
                    vc.vertex(mat, x1, yMid1, z1).color((br + tr) / 2, (bg + tg) / 2, (bb + tb) / 2, aMid1);
                    vc.vertex(mat, x0, yMid0, z0).color((br + tr) / 2, (bg + tg) / 2, (bb + tb) / 2, aMid0);

                    // Upper soft violet/magenta fading curtain rays
                    vc.vertex(mat, x0, yMid0, z0).color((br + tr) / 2, (bg + tg) / 2, (bb + tb) / 2, aMid0);
                    vc.vertex(mat, x1, yMid1, z1).color((br + tr) / 2, (bg + tg) / 2, (bb + tb) / 2, aMid1);
                    vc.vertex(mat, x1, yTop1, z1).color(tr, tg, tb, 0);
                    vc.vertex(mat, x0, yTop0, z0).color(tr, tg, tb, 0);
                }
            }
        }

        if (drawWaves) {
            int segs = 36;
            for (int w = 0; w < 2; w++) {
                float yBase = 62.0f + w * 9.0f;
                int cb = (w == 0) ? cBot1 : cBot2;
                int ct = (w == 0) ? cTop1 : cTop2;
                int br = (cb >> 16) & 0xFF, bg = (cb >> 8) & 0xFF, bb = cb & 0xFF;
                int tr = (ct >> 16) & 0xFF, tg = (ct >> 8) & 0xFF, tb = ct & 0xFF;
                float rot = w * 1.1f + time * 0.03f;
                float cr = MathHelper.cos(rot), sr = MathHelper.sin(rot);
                for (int i = 0; i < segs; i++) {
                    float f0 = (i / (float) segs) * 2.0f - 1.0f;
                    float f1 = ((i + 1) / (float) segs) * 2.0f - 1.0f;
                    float e0 = MathHelper.cos(f0 * 1.5707f);
                    float e1 = MathHelper.cos(f1 * 1.5707f);
                    float lx0 = f0 * 92.0f, lx1 = f1 * 92.0f;
                    float lz0 = MathHelper.sin(f0 * 4.5f + time * 0.55f + w * 2.1f) * 20.0f;
                    float lz1 = MathHelper.sin(f1 * 4.5f + time * 0.55f + w * 2.1f) * 20.0f;
                    float wx0 = lx0 * cr - lz0 * sr, wz0 = lx0 * sr + lz0 * cr;
                    float wx1 = lx1 * cr - lz1 * sr, wz1 = lx1 * sr + lz1 * cr;
                    float y0 = yBase + e0 * 14.0f, y1 = yBase + e1 * 14.0f;
                    float bw = 9.5f;
                    vc.vertex(mat, wx0, y0, wz0 - bw).color(br, bg, bb, 0);
                    vc.vertex(mat, wx1, y1, wz1 - bw).color(br, bg, bb, 0);
                    vc.vertex(mat, wx1, y1, wz1).color(br, bg, bb, (int) (e1 * 120));
                    vc.vertex(mat, wx0, y0, wz0).color(br, bg, bb, (int) (e0 * 120));

                    vc.vertex(mat, wx0, y0, wz0).color(br, bg, bb, (int) (e0 * 120));
                    vc.vertex(mat, wx1, y1, wz1).color(br, bg, bb, (int) (e1 * 120));
                    vc.vertex(mat, wx1, y1, wz1 + bw).color(tr, tg, tb, 0);
                    vc.vertex(mat, wx0, y0, wz0 + bw).color(tr, tg, tb, 0);
                }
            }
        }
    }


    private static void renderStarfield(VertexConsumer vc, Matrix4f mat, Quaternionf camRot, long nowMs, int sr, int sg, int sb) {
        SCRATCH_RIGHT.set(1f, 0f, 0f).rotate(camRot);
        SCRATCH_UP.set(0f, 1f, 0f).rotate(camRot);
        float rx = SCRATCH_RIGHT.x, ry = SCRATCH_RIGHT.y, rz = SCRATCH_RIGHT.z;
        float ux = SCRATCH_UP.x, uy = SCRATCH_UP.y, uz = SCRATCH_UP.z;
        float t = (nowMs % 120000L) / 1000.0f;

        for (int i = 0; i < FIELD_STARS; i++) {
            float twinkle = 0.35f + 0.65f * (0.5f + 0.5f * MathHelper.sin(t * (1.2f + (i % 5) * 0.35f) + FS_PHASE[i]));
            int a = Math.min(255, (int) (twinkle * 235));
            if (a < 18) continue;
            float sz = FS_SIZE[i] * (0.8f + twinkle * 0.4f);
            float cx = FS_X[i], cy = FS_Y[i], cz = FS_Z[i];
            int r = (i % 3 == 0) ? 255 : sr;
            int g = (i % 3 == 0) ? 255 : sg;
            int b = (i % 3 == 0) ? 255 : sb;
            drawDiamond(vc, mat, cx, cy, cz, rx, ry, rz, ux, uy, uz, sz, sz * 1.15f, r, g, b, a);
        }
    }

    private static void renderMoonHalo(VertexConsumer vc, Matrix4f mat, Quaternionf camRot, long nowMs, PulseConfig cfg, Theme theme) {
        int haloArgb;
        switch (Math.floorMod(cfg.atmoPreset, PulseConfig.ATMO_PRESETS.length)) {
            case 0 -> haloArgb = 0xFFFFB266; // Warm sunset sun halo
            case 1 -> haloArgb = 0xFFFFB8DE; // Sakura rose moon
            case 3 -> haloArgb = 0xFF7CFFE0; // Aurora teal halo
            case 4 -> haloArgb = 0xFFFF5975; // Blood moon crimson
            case 5 -> haloArgb = theme.primary;
            default -> haloArgb = 0xFFB8DAFF; // Midnight icy moon halo
        }
        int hr = (haloArgb >> 16) & 0xFF, hg = (haloArgb >> 8) & 0xFF, hb = haloArgb & 0xFF;

        // Position high in the sky dome (elevation ~42 deg)
        float dist = 96.0f;
        float cx = -42.0f, cy = 62.0f, cz = -60.0f;
        float breathe = 1.0f + MathHelper.sin((nowMs % 10000L) / 10000.0f * (float) (Math.PI * 2.0)) * 0.06f;

        SCRATCH_RIGHT.set(1f, 0f, 0f).rotate(camRot);
        SCRATCH_UP.set(0f, 1f, 0f).rotate(camRot);
        float rx = SCRATCH_RIGHT.x, ry = SCRATCH_RIGHT.y, rz = SCRATCH_RIGHT.z;
        float ux = SCRATCH_UP.x, uy = SCRATCH_UP.y, uz = SCRATCH_UP.z;

        // 3 concentric soft glowing corona rings + bright white core
        float[] radii = {3.2f, 6.8f * breathe, 13.5f * breathe, 21.0f * breathe};
        int[] alphas = {235, 115, 58, 22};
        for (int ring = 0; ring < radii.length; ring++) {
            float rad = radii[ring];
            int a = alphas[ring];
            int r = ring == 0 ? 255 : hr;
            int g = ring == 0 ? 255 : hg;
            int b = ring == 0 ? 255 : hb;
            float inR = ring == 0 ? 0f : radii[ring - 1] * 0.85f;
            int innerA = ring == 0 ? a : alphas[ring - 1];
            for (int i = 0; i < CIRCLE_SEGMENTS; i++) {
                float c0 = CIRCLE_COS[i], s0 = CIRCLE_SIN[i];
                float c1 = CIRCLE_COS[i + 1], s1 = CIRCLE_SIN[i + 1];
                vc.vertex(mat, cx + (rx * c0 + ux * s0) * inR, cy + (ry * c0 + uy * s0) * inR, cz + (rz * c0 + uz * s0) * inR).color(r, g, b, innerA);
                vc.vertex(mat, cx + (rx * c0 + ux * s0) * rad, cy + (ry * c0 + uy * s0) * rad, cz + (rz * c0 + uz * s0) * rad).color(r, g, b, ring == 0 ? a : 0);
                vc.vertex(mat, cx + (rx * c1 + ux * s1) * rad, cy + (ry * c1 + uy * s1) * rad, cz + (rz * c1 + uz * s1) * rad).color(r, g, b, ring == 0 ? a : 0);
                vc.vertex(mat, cx + (rx * c1 + ux * s1) * inR, cy + (ry * c1 + uy * s1) * inR, cz + (rz * c1 + uz * s1) * inR).color(r, g, b, innerA);
            }
        }
    }

    private static void renderWeatherFx(VertexConsumer vc, Matrix4f mat, Quaternionf camRot, float dt, long nowMs, PulseConfig cfg, Theme theme) {
        if (!weatherInitialized) {
            for (int i = 0; i < MAX_WEATHER; i++) {
                WX[i] = (ATMO_RNG.nextFloat() - 0.5f) * 34.0f;
                WY[i] = ATMO_RNG.nextFloat() * 22.0f - 5.0f;
                WZ[i] = (ATMO_RNG.nextFloat() - 0.5f) * 34.0f;
                W_PHASE[i] = ATMO_RNG.nextFloat() * (float) (Math.PI * 2.0);
                W_SPEED[i] = 0.75f + ATMO_RNG.nextFloat() * 0.65f;
            }
            weatherInitialized = true;
        }

        String mode = cfg.getWeatherStyle();
        if ("Auto".equals(mode)) {
            int p = Math.floorMod(cfg.atmoPreset, PulseConfig.ATMO_PRESETS.length);
            mode = switch (p) {
                case 1 -> "Sakura";
                case 0, 4 -> "Embers";
                default -> "NeonRain";
            };
        }

        int count = Math.min(MAX_WEATHER, cfg.getWeatherCount());
        float t = (nowMs % 120000L) / 1000.0f;
        SCRATCH_RIGHT.set(1f, 0f, 0f).rotate(camRot);
        SCRATCH_UP.set(0f, 1f, 0f).rotate(camRot);
        float rx = SCRATCH_RIGHT.x, ry = SCRATCH_RIGHT.y, rz = SCRATCH_RIGHT.z;
        float ux = SCRATCH_UP.x, uy = SCRATCH_UP.y, uz = SCRATCH_UP.z;

        for (int i = 0; i < count; i++) {
            float spd = W_SPEED[i];
            float ph = W_PHASE[i];

            if ("Sakura".equals(mode)) {
                WY[i] -= dt * 1.45f * spd;
                WX[i] += MathHelper.sin(t * 1.3f + ph) * dt * 0.9f;
                WZ[i] += MathHelper.cos(t * 1.0f + ph) * dt * 0.7f;
                if (WY[i] < -5.0f) WY[i] = 17.0f;
                float sz = 0.14f + (i % 3) * 0.03f;
                int r = 255, g = (i % 2 == 0) ? 168 : 210, b = (i % 2 == 0) ? 212 : 235;
                drawDiamond(vc, mat, WX[i], WY[i], WZ[i], rx, ry, rz, ux, uy, uz, sz * 1.35f, sz * 0.75f, r, g, b, 215);
            } else if ("Embers".equals(mode)) {
                WY[i] += dt * 1.9f * spd;
                WX[i] += MathHelper.sin(t * 1.8f + ph) * dt * 0.65f;
                WZ[i] += MathHelper.cos(t * 1.5f + ph) * dt * 0.65f;
                if (WY[i] > 17.0f) WY[i] = -5.0f;
                float sz = 0.08f + (i % 3) * 0.025f;
                int r = 255, g = (i % 2 == 0) ? 155 : 215, b = (i % 2 == 0) ? 55 : 100;
                int a = 155 + (int) (MathHelper.sin(t * 4.5f + ph) * 80);
                drawDiamond(vc, mat, WX[i], WY[i], WZ[i], rx, ry, rz, ux, uy, uz, sz, sz, r, g, b, Math.max(40, Math.min(255, a)));
            } else { // NeonRain
                WY[i] -= dt * 13.5f * spd;
                WX[i] -= dt * 1.6f;
                if (WY[i] < -5.0f) { WY[i] = 18.0f; WX[i] = (ATMO_RNG.nextFloat() - 0.5f) * 34.0f; }
                int col = (i % 3 == 0) ? theme.secondary : theme.primary;
                int r = (col >> 16) & 0xFF, g = (col >> 8) & 0xFF, b = col & 0xFF;
                float x = WX[i], y = WY[i], z = WZ[i];
                vc.vertex(mat, x - rx * 0.022f, y, z - rz * 0.022f).color(220, 250, 255, 195);
                vc.vertex(mat, x + rx * 0.022f, y, z + rz * 0.022f).color(220, 250, 255, 195);
                vc.vertex(mat, x + 0.14f + rx * 0.015f, y + 1.05f, z + rz * 0.015f).color(r, g, b, 0);
                vc.vertex(mat, x + 0.14f - rx * 0.015f, y + 1.05f, z - rz * 0.015f).color(r, g, b, 0);
            }
        }
    }

}
