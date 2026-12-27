package pro.pulsevisual.combat;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.util.math.Vec3d;
import pro.pulsevisual.config.PulseConfig;
import pro.pulsevisual.config.Theme;
import pro.pulsevisual.render.RenderUtil;
import pro.pulsevisual.gui.NotificationManager;
import pro.pulsevisual.util.PulseSounds;

import java.util.*;

public final class CombatEffects {
    private static final Random RANDOM = new Random();
    private static final int[] FIREWORK_COLORS = {0xFFFF4D6D, 0xFFFFD166, 0xFF7AD7FF, 0xFF3EF5A2, 0xFFE6F7FF};

    public static final class CustomParticle {
        public double x, y, z;
        public double vx, vy, vz;
        public float life, maxLife, size;
        public float spin;
        public int color;
        public boolean gravity;
        public String shapeOverride;

        public CustomParticle(double x, double y, double z, double vx, double vy, double vz,
                              float maxLife, float size, int color, boolean gravity, String shapeOverride) {
            this.x = x; this.y = y; this.z = z;
            this.vx = vx; this.vy = vy; this.vz = vz;
            this.life = maxLife; this.maxLife = maxLife;
            this.size = size; this.color = color;
            this.gravity = gravity; this.shapeOverride = shapeOverride;
            this.spin = RANDOM.nextFloat() * 6.28f;
        }
    }

    public static final class JumpCircle {
        public final double x, y, z;
        public final long createdAt;
        public JumpCircle(double x, double y, double z) {
            this.x = x; this.y = y; this.z = z;
            this.createdAt = System.currentTimeMillis();
        }
    }

    public static final class SlashArc {
        public final Vec3d origin, forward, right;
        public final long createdAt;
        public SlashArc(Vec3d origin, Vec3d forward, Vec3d right) {
            this.origin = origin; this.forward = forward; this.right = right;
            this.createdAt = System.currentTimeMillis();
        }
    }

    public static final class DamagePopup {
        public final String text;
        public final int color;
        public final long createdAt;
        public final float offsetX, driftX;
        public final long lifetimeMs;
        public DamagePopup(String text, int color, float offsetX, float driftX, long lifetimeMs) {
            this.text = text; this.color = color;
            this.createdAt = System.currentTimeMillis();
            this.offsetX = offsetX; this.driftX = driftX;
            this.lifetimeMs = lifetimeMs;
        }
    }

    public static final List<CustomParticle> CUSTOM_PARTICLES = new ArrayList<>(512);
    public static final List<JumpCircle> JUMP_CIRCLES = new ArrayList<>(10);
    public static final List<SlashArc> SLASHES = new ArrayList<>(8);
    public static final List<DamagePopup> POPUPS = new ArrayList<>(24);

    public static LivingEntity lastTarget = null;
    public static long lastTargetTimeMs = 0L;
    private static float lastTargetHealth = -1f;

    private static final Map<Integer, Float> ENTITY_LAST_HP = new HashMap<>();
    public static final Map<Integer, Long> ENTITY_HIT_TIMES = new HashMap<>();

    public static float readyFlashAnim = 0f;
    private static boolean wasAttackReady = false;
    public static long lastHitmarkerMs = 0L;
    public static int comboHits = 0;
    public static long lastComboMs = 0L;
    private static boolean wasOnGround = true;

    private static final Deque<Long> LMB_CLICKS = new ArrayDeque<>();
    private static final Deque<Long> RMB_CLICKS = new ArrayDeque<>();
    private static boolean wasLmbDown = false;
    private static boolean wasRmbDown = false;

    private CombatEffects() {}

    public static int getLmbCps() { trimClicks(LMB_CLICKS); return LMB_CLICKS.size(); }
    public static int getRmbCps() { trimClicks(RMB_CLICKS); return RMB_CLICKS.size(); }

    private static void trimClicks(Deque<Long> d) {
        long cutoff = System.currentTimeMillis() - 1000L;
        while (!d.isEmpty() && d.peekFirst() < cutoff) d.pollFirst();
    }

    public static void addCustomParticle(CustomParticle p) {
        int cap = PulseConfig.INSTANCE.getMaxParticles();
        while (CUSTOM_PARTICLES.size() >= cap) {
            CUSTOM_PARTICLES.remove(0);
        }
        CUSTOM_PARTICLES.add(p);
    }

    private static int pickParticleColor(PulseConfig cfg, Theme theme, int index, boolean isCrit) {
        String mode = cfg.getParticleColorMode();
        if ("WinterMix".equals(mode) || (cfg.winterMode && isCrit && "Theme".equals(mode))) {
            return FIREWORK_COLORS[index % FIREWORK_COLORS.length];
        }
        if ("Rainbow".equals(mode)) {
            return RenderUtil.rainbow(index * 160L, false);
        }
        if ("WhiteIce".equals(mode)) {
            return index % 2 == 0 ? 0xFFFFFFFF : 0xFF9BE7FF;
        }
        return index % 2 == 0 ? theme.primary : theme.secondary;
    }

    public static void updateVisuals(float dt, long nowMs) {
        float circleLife = 860f / Math.max(0.5f, PulseConfig.INSTANCE.circleSpeed);
        Iterator<CustomParticle> it = CUSTOM_PARTICLES.iterator();
        while (it.hasNext()) {
            CustomParticle p = it.next();
            p.life -= dt;
            if (p.life <= 0f) { it.remove(); continue; }
            p.x += p.vx * dt;
            p.y += p.vy * dt;
            p.z += p.vz * dt;
            p.spin += dt * 2.2f;
            float drag = p.gravity ? 0.96f : 0.99f;
            p.vx *= drag;
            p.vz *= drag;
            if (p.gravity) p.vy -= 2.8 * dt;
        }
        JUMP_CIRCLES.removeIf(c -> nowMs - c.createdAt > (long) circleLife);
        SLASHES.removeIf(s -> nowMs - s.createdAt > 280L);
    }

    public static void onPlayerAttack(MinecraftClient client, Entity target) {
        if (client.player == null || client.world == null || !(target instanceof LivingEntity living)) return;
        long now = System.currentTimeMillis();
        lastTarget = living;
        lastTargetTimeMs = now;
        lastTargetHealth = living.getHealth();
        lastHitmarkerMs = now;
        ENTITY_HIT_TIMES.put(living.getId(), now);

        comboHits = (now - lastComboMs < 3500L) ? comboHits + 1 : 1;
        lastComboMs = now;

        boolean isCrit = client.player.fallDistance > 0.0f
                && !client.player.isOnGround()
                && !client.player.isClimbing()
                && !client.player.isTouchingWater()
                && !client.player.isSprinting();

        PulseConfig cfg = PulseConfig.INSTANCE;
        Theme theme = cfg.getTheme();

        if (cfg.hitParticles) spawnHitBurst(living, theme, isCrit, cfg);
        if (cfg.swordSlash) {
            Vec3d fwd = client.player.getRotationVec(1.0f);
            Vec3d right = fwd.crossProduct(new Vec3d(0, 1, 0)).normalize();
            Vec3d origin = client.player.getEyePos().add(fwd.multiply(1.3)).subtract(0, 0.2, 0);
            SLASHES.add(new SlashArc(origin, fwd, right));
        }
        if (cfg.hitSounds) playHitSound(client, cfg.getHitSoundName(), comboHits, cfg.winterMode);
        if (cfg.damagePopups) {
            String label = isCrit ? (cfg.winterMode ? "* CRIT *" : "CRIT") : "HIT";
            int color = isCrit ? 0xFFFFD166 : theme.secondary;
            POPUPS.add(new DamagePopup(label, color, (RANDOM.nextFloat() - 0.5f) * 32f, (RANDOM.nextFloat() - 0.5f) * 14f, 920L));
        }
    }

    private static void playHitSound(MinecraftClient client, String mode, int combo, boolean winter) {
        if (client.player == null) return;
        float pitch = (winter ? 1.15f : 1.0f) + Math.min(6, combo - 1) * 0.08f;
        SoundEvent event;
        switch (mode) {
            case "Bell", "Ding" -> event = SoundEvents.BLOCK_NOTE_BLOCK_BELL.value();
            case "Skeet" -> { event = SoundEvents.UI_BUTTON_CLICK.value(); pitch = 1.8f; }
            case "Pop" -> event = SoundEvents.ENTITY_ITEM_PICKUP;
            case "Crit" -> event = SoundEvents.ENTITY_PLAYER_ATTACK_CRIT;
            case "Anvil" -> { event = SoundEvents.BLOCK_ANVIL_LAND; pitch = 1.5f; }
            default -> event = SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP;
        }
        client.player.playSound(event, 0.55f, Math.min(2.0f, pitch));
    }

    public static void onClientTick(MinecraftClient client) {
        if (client.player == null || client.world == null) {
            lastTarget = null;
            POPUPS.clear();
            JUMP_CIRCLES.clear();
            CUSTOM_PARTICLES.clear();
            SLASHES.clear();
            ENTITY_LAST_HP.clear();
            ExtraModules.reset();
            return;
        }

        long now = System.currentTimeMillis();
        PulseConfig cfg = PulseConfig.INSTANCE;
        Theme theme = cfg.getTheme();

        if (cfg.customNight) client.world.getLevelProperties().setTimeOfDay(18000L);
        ExtraModules.onClientTick(client);
        NotificationManager.tick();

        // FullBright (Gamma or NightVision)
        if (cfg.fullbright && "NightVision".equals(cfg.getFullbrightMode())) {
            client.player.addStatusEffect(new StatusEffectInstance(StatusEffects.NIGHT_VISION, 240, 0, false, false, false));
        } else if (client.player.hasStatusEffect(StatusEffects.NIGHT_VISION)) {
            StatusEffectInstance nv = client.player.getStatusEffect(StatusEffects.NIGHT_VISION);
            if (nv != null && nv.getDuration() <= 245 && !nv.shouldShowIcon()) {
                client.player.removeStatusEffect(StatusEffects.NIGHT_VISION);
            }
        }
        if (cfg.fullbright && "Gamma".equals(cfg.getFullbrightMode())) {
            client.options.getGamma().setValue(Math.max(1.0, Math.min(8.0, cfg.fullbrightGamma)) / 8.0 * 0.5 + 0.5);
        }

        float cd = client.player.getAttackCooldownProgress(0f);
        boolean isReady = cd >= 0.99f;
        if (isReady && !wasAttackReady) readyFlashAnim = 1.0f;
        wasAttackReady = isReady;
        readyFlashAnim += (0.0f - readyFlashAnim) * 0.14f;

        boolean lmbDown = client.options.attackKey.isPressed();
        boolean rmbDown = client.options.useKey.isPressed();
        if (lmbDown && !wasLmbDown) LMB_CLICKS.addLast(now);
        if (rmbDown && !wasRmbDown) RMB_CLICKS.addLast(now);
        wasLmbDown = lmbDown;
        wasRmbDown = rmbDown;

        // Custom 3D Snowfall
        if (cfg.winterMode && cfg.worldSnow) {
            int spawnCount = Math.max(1, Math.min(4, cfg.qualityIndex + 1));
            float scale = cfg.getParticleScale();
            for (int i = 0; i < spawnCount; i++) {
                double sx = client.player.getX() + (RANDOM.nextDouble() - 0.5) * 18.0;
                double sy = client.player.getY() + 3.5 + RANDOM.nextDouble() * 5.0;
                double sz = client.player.getZ() + (RANDOM.nextDouble() - 0.5) * 18.0;
                addCustomParticle(new CustomParticle(
                        sx, sy, sz,
                        (RANDOM.nextDouble() - 0.5) * 0.55,
                        -1.15 - RANDOM.nextDouble() * 0.65,
                        (RANDOM.nextDouble() - 0.5) * 0.55,
                        3.5f, 0.11f * scale, 0xFFE6F7FF, false, "Snowflake"
                ));
            }
        }

        // Ambient floating fireflies
        if (cfg.fireflies && RANDOM.nextInt(Math.max(1, 5 - cfg.qualityIndex)) == 0) {
            double fx = client.player.getX() + (RANDOM.nextDouble() - 0.5) * 14.0;
            double fy = client.player.getY() + 0.4 + RANDOM.nextDouble() * 3.4;
            double fz = client.player.getZ() + (RANDOM.nextDouble() - 0.5) * 14.0;
            int col = pickParticleColor(cfg, theme, RANDOM.nextInt(10), false);
            addCustomParticle(new CustomParticle(
                    fx, fy, fz,
                    (RANDOM.nextDouble() - 0.5) * 0.35,
                    0.08 + RANDOM.nextDouble() * 0.25,
                    (RANDOM.nextDouble() - 0.5) * 0.35,
                    2.8f + RANDOM.nextFloat() * 1.4f,
                    0.09f * cfg.getParticleScale(),
                    col, false, "Orb"
            ));
        }

        // StarDust trail sparkles
        if (cfg.trails && "StarDust".equals(cfg.getTrailStyle()) && client.player.getVelocity().horizontalLengthSquared() > 0.002) {
            double tx = client.player.getX() + (RANDOM.nextDouble() - 0.5) * 0.35;
            double ty = client.player.getY() + 0.1 + RANDOM.nextDouble() * 0.35;
            double tz = client.player.getZ() + (RANDOM.nextDouble() - 0.5) * 0.35;
            addCustomParticle(new CustomParticle(
                    tx, ty, tz,
                    (RANDOM.nextDouble() - 0.5) * 0.25,
                    0.25 + RANDOM.nextDouble() * 0.25,
                    (RANDOM.nextDouble() - 0.5) * 0.25,
                    0.85f, 0.075f * cfg.getParticleScale(),
                    pickParticleColor(cfg, theme, RANDOM.nextInt(8), false),
                    false, null
            ));
        }

        if (cfg.smartSprint && client.options.forwardKey.isPressed() && !client.player.isSneaking()
                && !client.player.isUsingItem() && !client.player.horizontalCollision
                && client.player.getHungerManager().getFoodLevel() > 6) {
            client.player.setSprinting(true);
        }

        // JumpCircles & JumpParticles
        boolean onGround = client.player.isOnGround();
        if (wasOnGround && !onGround && client.player.getVelocity().y > 0.08) {
            if (cfg.jumpCircles) JUMP_CIRCLES.add(new JumpCircle(client.player.getX(), client.player.getY(), client.player.getZ()));
            if (cfg.jumpParticles) spawnJumpBurst(client.player.getX(), client.player.getY(), client.player.getZ(), theme, cfg);
        } else if (!wasOnGround && onGround && client.player.fallDistance > 0.6f) {
            if (cfg.jumpCircles) JUMP_CIRCLES.add(new JumpCircle(client.player.getX(), client.player.getY(), client.player.getZ()));
        }
        wasOnGround = onGround;

        if (cfg.hitColorFlash && lastTarget != null && lastTarget.isAlive()) {
            int id = lastTarget.getId();
            float hp = lastTarget.getHealth() + lastTarget.getAbsorptionAmount();
            Float prev = ENTITY_LAST_HP.get(id);
            if (prev != null && hp < prev - 0.05f) ENTITY_HIT_TIMES.put(id, now);
            ENTITY_LAST_HP.put(id, hp);
        }

        if (lastTarget != null) {
            if (!lastTarget.isAlive() || lastTarget.isRemoved()) {
                if (cfg.killEffect) spawnKillBurst(client, lastTarget, theme, cfg);
                PulseSounds.playKill();
                if (cfg.damagePopups) POPUPS.add(new DamagePopup(cfg.winterMode ? "HAPPY KILL *" : "KILL", 0xFFFFD166, 0f, 0f, 1250L));
                lastTarget = null;
                lastTargetHealth = -1f;
            } else {
                float curHp = lastTarget.getHealth();
                if (lastTargetHealth > 0f && curHp < lastTargetHealth - 0.05f && cfg.damagePopups) {
                    float dmg = lastTargetHealth - curHp;
                    POPUPS.add(new DamagePopup(String.format("-%.1f", dmg), dmg >= 6f ? 0xFFFF4D6D : 0xFFFFD166,
                            (RANDOM.nextFloat() - 0.5f) * 34f, (RANDOM.nextFloat() - 0.5f) * 16f, 1000L));
                } else if (lastTargetHealth > 0f && curHp > lastTargetHealth + 0.1f && cfg.damagePopups) {
                    POPUPS.add(new DamagePopup(String.format("+%.1f", curHp - lastTargetHealth), 0xFF3EF5A2, 0f, 0f, 950L));
                }
                lastTargetHealth = curHp;
            }
        }

        if (now - lastComboMs > 3500L) comboHits = 0;
        POPUPS.removeIf(p -> now - p.createdAt > 1350L);
    }

    private static void spawnHitBurst(LivingEntity target, Theme theme, boolean isCrit, PulseConfig cfg) {
        double cx = target.getX(), cy = target.getY() + target.getHeight() * 0.55, cz = target.getZ();
        int count = isCrit && cfg.critBurst ? Math.min(48, cfg.hitParticleCount + 10) : cfg.hitParticleCount;
        float scale = cfg.getParticleScale();
        String motion = cfg.getParticleMotion();

        for (int i = 0; i < count; i++) {
            double theta = (Math.PI * 2.0 * i) / count + RANDOM.nextDouble() * 0.35;
            double speed = 1.6 + RANDOM.nextDouble() * 2.6;
            double vx, vy, vz;
            if ("Fountain".equals(motion)) {
                vx = Math.cos(theta) * (0.9 + RANDOM.nextDouble() * 1.1);
                vy = 2.6 + RANDOM.nextDouble() * 2.0;
                vz = Math.sin(theta) * (0.9 + RANDOM.nextDouble() * 1.1);
            } else if ("Spiral".equals(motion)) {
                vx = Math.cos(theta * 2) * speed * 0.85;
                vy = 0.8 + (i / (double) count) * 2.2;
                vz = Math.sin(theta * 2) * speed * 0.85;
            } else if ("PulseMix".equals(motion)) {
                double m = (i % 2 == 0) ? 1.45 : 0.72;
                vx = Math.cos(theta) * speed * m;
                vy = (i % 2 == 0 ? 1.8 : 0.6) + RANDOM.nextDouble() * 1.6;
                vz = Math.sin(theta) * speed * m;
            } else {
                vx = Math.cos(theta) * speed;
                vy = 1.0 + RANDOM.nextDouble() * 2.4;
                vz = Math.sin(theta) * speed;
            }

            int col = pickParticleColor(cfg, theme, i, isCrit);
            addCustomParticle(new CustomParticle(
                    cx, cy, cz, vx, vy, vz,
                    0.85f + RANDOM.nextFloat() * 0.4f,
                    (isCrit ? 0.19f : 0.135f) * scale,
                    col, cfg.particleGravity, null
            ));
        }
    }

    private static void spawnJumpBurst(double x, double y, double z, Theme theme, PulseConfig cfg) {
        String pattern = cfg.getJumpPattern();
        float scale = cfg.getParticleScale();
        int n = cfg.jumpParticleCount;
        for (int i = 0; i < n; i++) {
            double angle = (Math.PI * 2.0 * i) / n;
            double spd = 1.9 + RANDOM.nextDouble() * 0.85;
            double vx, vy, vz;
            if ("SpiralVortex".equals(pattern)) {
                vx = Math.cos(angle + 0.35) * spd; vy = 1.3 + RANDOM.nextDouble() * 0.9; vz = Math.sin(angle + 0.35) * spd;
            } else if ("RingBurst".equals(pattern)) {
                vx = Math.cos(angle) * spd * 1.35; vy = 0.25; vz = Math.sin(angle) * spd * 1.35;
            } else if ("Fountain".equals(pattern)) {
                vx = Math.cos(angle) * spd * 0.65; vy = 2.6 + RANDOM.nextDouble() * 1.3; vz = Math.sin(angle) * spd * 0.65;
            } else {
                vx = Math.cos(angle) * spd; vy = 1.7 + RANDOM.nextDouble() * 1.2; vz = Math.sin(angle) * spd;
            }
            int col = pickParticleColor(cfg, theme, i, false);
            addCustomParticle(new CustomParticle(x, y + 0.12, z, vx, vy, vz, 0.8f, 0.125f * scale, col, cfg.particleGravity, null));
        }
    }

    private static void spawnKillBurst(MinecraftClient client, LivingEntity target, Theme theme, PulseConfig cfg) {
        double cx = target.getX(), cy = target.getY() + target.getHeight() * 0.65, cz = target.getZ();
        int count = Math.min(56, cfg.hitParticleCount * 2);
        float scale = cfg.getParticleScale();
        for (int i = 0; i < count; i++) {
            double phi = Math.acos(2.0 * RANDOM.nextDouble() - 1.0);
            double theta = RANDOM.nextDouble() * Math.PI * 2.0;
            double spd = 2.2 + RANDOM.nextDouble() * 3.4;
            int col = pickParticleColor(cfg, theme, i, true);
            addCustomParticle(new CustomParticle(cx, cy, cz,
                    Math.sin(phi) * Math.cos(theta) * spd,
                    Math.cos(phi) * spd + 1.4,
                    Math.sin(phi) * Math.sin(theta) * spd,
                    1.25f + RANDOM.nextFloat() * 0.45f, 0.20f * scale, col, cfg.particleGravity, null));
        }
        if (cfg.winterMode && client.player != null) {
            client.player.playSound(SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, 0.55f, 1.65f);
        }
    }
}
