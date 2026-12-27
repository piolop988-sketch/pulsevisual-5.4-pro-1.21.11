package pro.pulsevisual.render;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.util.Identifier;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.mob.ShulkerEntity;
import net.minecraft.entity.passive.AnimalEntity;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.ArrowEntity;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.hit.EntityHitResult;
import pro.pulsevisual.combat.CombatEffects;
import pro.pulsevisual.config.PulseConfig;
import net.minecraft.client.option.Perspective;
import pro.pulsevisual.config.Theme;
import pro.pulsevisual.gui.NotificationManager;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

public final class HudRenderer {
    private static float smoothedHp = 20f;
    private static float targetAlpha = 0f;
    private static final Identifier MASCOT_TEX = Identifier.of("pulsevisual", "textures/gui/mascot_festive.png");
    private static final Item[] TRACKED_COOLDOWNS = {Items.ENDER_PEARL, Items.SHIELD, Items.CHORUS_FRUIT};

    private HudRenderer() {}

    public static void render(DrawContext ctx, RenderTickCounter tickCounter) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || client.world == null || client.options.hudHidden) return;

        PulseConfig cfg = PulseConfig.INSTANCE;
        Theme theme = cfg.getTheme();
        TextRenderer tr = client.textRenderer;
        int sw = client.getWindow().getScaledWidth();
        int sh = client.getWindow().getScaledHeight();

        if (cfg.entityEsp) renderEntityEsp(ctx, client, tr, theme, cfg, sw, sh);
        if (cfg.attackVignette) renderAttackVignette(ctx, client, cfg, sw, sh);
        if (cfg.watermark) renderWatermark(ctx, client, tr, theme, cfg);
        if (cfg.targetHud) renderTargetHud(ctx, client, tr, theme, cfg, sw, sh);
        if (cfg.armorHud) renderArmorHud(ctx, client, theme, sw, sh);
        if (cfg.effectsHud) renderEffectsHud(ctx, client, tr, theme, cfg, sw);
        if (cfg.arrayList) renderArrayList(ctx, client, tr, theme, cfg, sw);
        if (cfg.keystrokes) renderKeystrokes(ctx, client, tr, theme, sh);
        if (cfg.cooldownsHud) renderCooldownsHud(ctx, client, theme);
        if (cfg.customCrosshair) renderCustomCrosshair(ctx, client, theme, cfg, sw, sh);
        if (cfg.handsGlow && client.options.getPerspective() == Perspective.FIRST_PERSON) renderHandsGlow(ctx, theme, cfg, sw, sh);
        if (cfg.environmentHud) renderEnvironmentHud(ctx, client, tr, theme, sw, sh);
        if (cfg.notifications) renderNotifications(ctx, tr, theme, sw, sh);
        if (cfg.cornerMascot) renderCornerMascot(ctx, theme, cfg, sw, sh);
        if (cfg.damagePopups) renderDamagePopups(ctx, tr, theme, cfg, sw, sh);
    }

    private static void renderAttackVignette(DrawContext ctx, MinecraftClient client, PulseConfig cfg, int sw, int sh) {
        float progress = client.player.getAttackCooldownProgress(0f);
        int cStart = cfg.winterMode ? 0xFFFF4D6D : 0xFFFF3A3A;
        int cMid = cfg.winterMode ? 0xFFFFD166 : 0xFFFFD700;
        int cEnd = cfg.winterMode ? 0xFF3EF5A2 : 0xFF32FF7E;
        int baseColor = progress < 0.5f
                ? RenderUtil.lerpColor(cStart, cMid, progress * 2f)
                : RenderUtil.lerpColor(cMid, cEnd, (progress - 0.5f) * 2f);

        float alpha = 0.22f * (0.55f + (1.0f - progress) * 0.45f) + CombatEffects.readyFlashAnim * 0.24f;
        int alphaInt = Math.max(0, Math.min(180, (int) (alpha * 255)));
        if (alphaInt <= 3) return;

        int edge = RenderUtil.withAlpha(baseColor, alphaInt);
        int zero = RenderUtil.withAlpha(baseColor, 0);
        int size = 28;
        ctx.fillGradient(0, 0, sw, size, edge, zero);
        ctx.fillGradient(0, sh - size, sw, sh, zero, edge);
        ctx.fill(0, 0, 2, sh, edge);
        ctx.fill(sw - 2, 0, sw, sh, edge);
    }

    private static void renderWatermark(DrawContext ctx, MinecraftClient client, TextRenderer tr, Theme theme, PulseConfig cfg) {
        String title = cfg.winterMode ? "PULSE 5.4 *" : "PULSE 5.4";
        String fps = client.getCurrentFps() + " FPS";
        String ping = "";
        if (cfg.showPing && client.getNetworkHandler() != null) {
            PlayerListEntry entry = client.getNetworkHandler().getPlayerListEntry(client.player.getUuid());
            if (entry != null) ping = entry.getLatency() + " ms";
        }
        String coords = cfg.showCoords
                ? String.format("%d %d %d", (int) client.player.getX(), (int) client.player.getY(), (int) client.player.getZ())
                : "";

        StringBuilder sb = new StringBuilder(fps);
        if (!ping.isEmpty()) sb.append("  |  ").append(ping);
        if (!coords.isEmpty()) sb.append("  |  ").append(coords);
        String meta = sb.toString();

        int titleW = tr.getWidth(title), metaW = tr.getWidth(meta);
        int x = 10, y = 10, w = 18 + titleW + 10 + metaW + 10, h = 20;

        RenderUtil.drawGlassCard(ctx, x, y, w, h, 7, theme.cardBg, theme.borderGlow, theme.primary);
        if (cfg.winterMode && cfg.garland) RenderUtil.drawGarland(ctx, x, y + h - 1, w, 16);

        int dotColor = cfg.rainbowHud ? RenderUtil.rainbow(0, cfg.winterMode) : theme.primary;
        RenderUtil.fillRoundedRect(ctx, x + 6, y + 7, 6, 6, 3, dotColor);
        RenderUtil.fillRoundedRect(ctx, x + 7, y + 8, 4, 4, 2, theme.secondary);
        ctx.drawText(tr, title, x + 16, y + 6, cfg.rainbowHud ? dotColor : 0xFFFFFFFF, false);
        ctx.fill(x + 16 + titleW + 5, y + 5, x + 16 + titleW + 6, y + h - 5, 0x44FFFFFF);
        ctx.drawText(tr, meta, x + 16 + titleW + 10, y + 6, 0xFFDDE6F5, false);
    }

    private static void renderTargetHud(DrawContext ctx, MinecraftClient client, TextRenderer tr, Theme theme, PulseConfig cfg, int sw, int sh) {
        LivingEntity active = null;
        if (client.crosshairTarget instanceof EntityHitResult ehr && ehr.getEntity() instanceof LivingEntity looked) {
            active = looked;
        } else if (CombatEffects.lastTarget != null && CombatEffects.lastTarget.isAlive()
                && (System.currentTimeMillis() - CombatEffects.lastTargetTimeMs) < 3500L) {
            active = CombatEffects.lastTarget;
        }

        targetAlpha = RenderUtil.lerp(targetAlpha, active != null ? 1f : 0f, 0.14f);
        if (targetAlpha < 0.04f || active == null) return;

        int a = (int) (targetAlpha * 255);
        int w = 156, h = 46;
        int x = cfg.hudTargetX >= 0 ? cfg.hudTargetX : sw / 2 + 28;
        int y = cfg.hudTargetY >= 0 ? cfg.hudTargetY : sh / 2 + 12;

        int bg = RenderUtil.withAlpha(theme.cardBg, (int) (((theme.cardBg >> 24) & 0xFF) * targetAlpha));
        int border = RenderUtil.withAlpha(theme.borderGlow, (int) (((theme.borderGlow >> 24) & 0xFF) * targetAlpha));
        int glow = RenderUtil.withAlpha(theme.primary, (int) (85 * targetAlpha));
        String thStyle = cfg.getTargetHudStyle();
        if ("NeonCard".equals(thStyle)) {
            RenderUtil.fillRoundedRect(ctx, x, y, w, h, 4, RenderUtil.withAlpha(0xFF0A1424, (int) (215 * targetAlpha)));
            RenderUtil.drawRoundedBorder(ctx, x, y, w, h, 4, RenderUtil.withAlpha(0xFF28E7FF, (int) (240 * targetAlpha)));
            RenderUtil.fillRoundedGradientH(ctx, x + 1, y + 1, w - 2, 2, 1, RenderUtil.withAlpha(0xFF28E7FF, a), RenderUtil.withAlpha(theme.secondary, a));
        } else if ("Compact".equals(thStyle)) {
            RenderUtil.fillRoundedRect(ctx, x, y + 6, w - 12, h - 12, 7, RenderUtil.withAlpha(0xFF0B111E, (int) (190 * targetAlpha)));
            RenderUtil.drawRoundedBorder(ctx, x, y + 6, w - 12, h - 12, 7, border);
        } else {
            RenderUtil.drawSoftGlassCard(ctx, x, y, w, h, 10, cfg.lightTheme, theme.primary);
        }
        if (cfg.winterMode && cfg.garland && targetAlpha > 0.7f) RenderUtil.drawGarland(ctx, x, y, w, 18);

        String name = active.getName().getString();
        if (name.length() > 14) name = name.substring(0, 14) + "...";
        String initial = name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase();
        RenderUtil.fillRoundedGradientH(ctx, x + 7, y + 8, 30, 30, 7,
                RenderUtil.withAlpha(theme.primary, (int) (200 * targetAlpha)),
                RenderUtil.withAlpha(theme.secondary, (int) (200 * targetAlpha)));
        ctx.drawText(tr, initial, x + 7 + (30 - tr.getWidth(initial)) / 2, y + 19, RenderUtil.withAlpha(0xFFFFFFFF, a), false);

        ctx.drawText(tr, name, x + 43, y + 9, RenderUtil.withAlpha(0xFFFFFFFF, a), false);
        String distText = String.format("%.1fm", client.player.distanceTo(active));
        ctx.drawText(tr, distText, x + w - 8 - tr.getWidth(distText), y + 9, RenderUtil.withAlpha(0xFFCCE0F5, a), false);

        float maxHp = Math.max(1f, active.getMaxHealth());
        float hp = Math.max(0f, Math.min(maxHp, active.getHealth()));
        smoothedHp = RenderUtil.lerp(smoothedHp, hp, 0.16f);
        float hpRatio = Math.max(0f, Math.min(1f, smoothedHp / maxHp));

        ctx.drawText(tr, String.format("%.1f HP", hp), x + 43, y + 20, RenderUtil.withAlpha(theme.secondary, a), false);
        int armor = active.getArmor();
        if (armor > 0) {
            String armorStr = "AP " + armor;
            ctx.drawText(tr, armorStr, x + w - 8 - tr.getWidth(armorStr), y + 20, RenderUtil.withAlpha(0xFF9AC8FF, a), false);
        }

        int barX = x + 43, barY = y + 32, barW = w - 51, barH = 6;
        RenderUtil.fillRoundedRect(ctx, barX, barY, barW, barH, 3, RenderUtil.withAlpha(0xFF0A0A12, (int) (175 * targetAlpha)));
        int fillW = Math.max(hpRatio > 0.01f ? 6 : 0, Math.round(barW * hpRatio));
        if (fillW > 0) {
            RenderUtil.fillRoundedGradientH(ctx, barX, barY, fillW, barH, 3,
                    RenderUtil.withAlpha(theme.primary, a), RenderUtil.withAlpha(theme.secondary, a));
        }
    }

    private static void renderArmorHud(DrawContext ctx, MinecraftClient client, Theme theme, int sw, int sh) {
        EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        int count = 0; boolean lowDur = false;
        for (EquipmentSlot s : slots) {
            ItemStack st = client.player.getEquippedStack(s);
            if (!st.isEmpty()) {
                count++;
                if (st.isDamageable() && (1f - (float) st.getDamage() / Math.max(1, st.getMaxDamage())) < 0.25f) lowDur = true;
            }
        }
        if (count == 0) return;

        int slotW = 22, w = count * slotW + 8, h = 26;
        int x = PulseConfig.INSTANCE.hudArmorX >= 0 ? PulseConfig.INSTANCE.hudArmorX : sw / 2 + 102;
        int y = PulseConfig.INSTANCE.hudArmorY >= 0 ? PulseConfig.INSTANCE.hudArmorY : sh - 30;
        if (PulseConfig.INSTANCE.hudArmorX < 0 && x + w > sw - 6) { x = sw / 2 - w / 2; y = sh - 66; }

        RenderUtil.drawGlassCard(ctx, x, y, w, h, 7, theme.cardBg, lowDur ? 0xCCFF4D6D : theme.borderGlow, lowDur ? 0xFFFF4D6D : theme.primary);
        int drawX = x + 4;
        for (EquipmentSlot s : slots) {
            ItemStack stack = client.player.getEquippedStack(s);
            if (stack.isEmpty()) continue;
            ctx.drawItem(stack, drawX + 3, y + 3);
            if (stack.isDamageable()) {
                float pct = 1f - ((float) stack.getDamage() / Math.max(1, stack.getMaxDamage()));
                int durColor = pct > 0.5f ? 0xFF7AD7FF : (pct > 0.25f ? 0xFFFFD166 : 0xFFFF4D6D);
                ctx.fill(drawX + 3, y + 20, drawX + 19, y + 22, 0x88000000);
                ctx.fill(drawX + 3, y + 20, drawX + 3 + Math.round(16 * Math.max(0f, Math.min(1f, pct))), y + 22, durColor);
            }
            drawX += slotW;
        }
    }

    private static void renderEffectsHud(DrawContext ctx, MinecraftClient client, TextRenderer tr, Theme theme, PulseConfig cfg, int sw) {
        Collection<StatusEffectInstance> effects = client.player.getStatusEffects();
        if (effects.isEmpty()) return;
        int y = 10;
        for (StatusEffectInstance effect : effects) {
            String name = effect.getEffectType().value().getName().getString();
            int amp = effect.getAmplifier() + 1;
            if (amp > 1) name += " " + amp;
            int totalSec = Math.max(0, effect.getDuration() / 20);
            String time = effect.isInfinite() ? "inf" : String.format("%d:%02d", totalSec / 60, totalSec % 60);
            int w = tr.getWidth(name) + 8 + tr.getWidth(time) + 18, h = 18, x = sw - w - 10;
            RenderUtil.drawGlassCard(ctx, x, y, w, h, 6, theme.cardBg, theme.borderGlow, theme.primary);
            RenderUtil.fillRoundedRect(ctx, x + 5, y + 6, 4, 6, 2, cfg.winterMode ? 0xFFFFD166 : theme.primary);
            ctx.drawText(tr, name, x + 13, y + 5, 0xFFFFFFFF, false);
            ctx.drawText(tr, time, x + w - 7 - tr.getWidth(time), y + 5, theme.secondary, false);
            y += 22;
            if (y > 140) break;
        }
    }

    private static void renderArrayList(DrawContext ctx, MinecraftClient client, TextRenderer tr, Theme theme, PulseConfig cfg, int sw) {
        List<String> enabled = new ArrayList<>();
        if (cfg.winterMode) enabled.add("WinterMode");
        if (cfg.jumpCircles) enabled.add("Jump:" + cfg.getCircleStyle());
        if (cfg.hitParticles) enabled.add("FX:" + cfg.getParticleShape());
        if (cfg.trails) enabled.add("Trail:" + cfg.getTrailLengthLabel());
        if (cfg.swordSlash) enabled.add("SwordSlash");
        if (cfg.trajectoryPreview) enabled.add("Trajectory");
        if (!"Off".equalsIgnoreCase(cfg.getSwingStyle())) enabled.add("Swing:" + cfg.getSwingStyle());
        if (cfg.attackVignette) enabled.add("AttackVignette");
        if (cfg.killEffect) enabled.add("KillBurst");
        if (cfg.bodyGlow) enabled.add("BodyHalo");
        if (cfg.hitSounds) enabled.add("Sound:" + cfg.getHitSoundName());
        if (cfg.customNight) enabled.add("WinterNight");
        if (enabled.isEmpty()) return;

        enabled.sort((a, b) -> Integer.compare(tr.getWidth(b), tr.getWidth(a)));
        int y = client.player.getStatusEffects().isEmpty() ? 10 : 148;
        for (int i = 0; i < enabled.size(); i++) {
            String mod = enabled.get(i);
            int w = tr.getWidth(mod) + 10, x = sw - w - 10;
            float t = enabled.size() <= 1 ? 0f : (float) i / (enabled.size() - 1);
            int accent = cfg.rainbowHud ? RenderUtil.rainbow(i * 180L, cfg.winterMode) : RenderUtil.lerpColor(theme.primary, theme.secondary, t);
            ctx.fill(x, y, x + w, y + 12, RenderUtil.withAlpha(theme.cardBg, 180));
            ctx.fill(x + w - 2, y, x + w, y + 12, accent);
            ctx.drawText(tr, mod, x + 4, y + 2, cfg.rainbowHud ? accent : 0xFFF2F8FF, false);
            y += 13;
        }
    }

    private static void renderKeystrokes(DrawContext ctx, MinecraftClient client, TextRenderer tr, Theme theme, int sh) {
        int bx = PulseConfig.INSTANCE.hudKeystrokesX >= 0 ? PulseConfig.INSTANCE.hudKeystrokesX : 10, by = PulseConfig.INSTANCE.hudKeystrokesY >= 0 ? PulseConfig.INSTANCE.hudKeystrokesY : sh - 86, key = 20, gap = 3;
        drawKey(ctx, tr, theme, "W", bx + key + gap, by, key, key, client.options.forwardKey.isPressed());
        drawKey(ctx, tr, theme, "A", bx, by + key + gap, key, key, client.options.leftKey.isPressed());
        drawKey(ctx, tr, theme, "S", bx + key + gap, by + key + gap, key, key, client.options.backKey.isPressed());
        drawKey(ctx, tr, theme, "D", bx + (key + gap) * 2, by + key + gap, key, key, client.options.rightKey.isPressed());
        int wideW = key * 3 + gap * 2;
        drawKey(ctx, tr, theme, "SPACE", bx, by + (key + gap) * 2, wideW, 13, client.options.jumpKey.isPressed());
        int halfW = (wideW - gap) / 2;
        drawKey(ctx, tr, theme, "LMB " + CombatEffects.getLmbCps(), bx, by + (key + gap) * 2 + 16, halfW, 15, client.options.attackKey.isPressed());
        drawKey(ctx, tr, theme, "RMB " + CombatEffects.getRmbCps(), bx + halfW + gap, by + (key + gap) * 2 + 16, halfW, 15, client.options.useKey.isPressed());
    }

    private static void drawKey(DrawContext ctx, TextRenderer tr, Theme theme, String label, int x, int y, int w, int h, boolean pressed) {
        RenderUtil.fillRoundedRect(ctx, x, y, w, h, 4, pressed ? RenderUtil.withAlpha(theme.primary, 215) : RenderUtil.withAlpha(theme.cardBg, 195));
        RenderUtil.drawRoundedBorder(ctx, x, y, w, h, 4, pressed ? RenderUtil.withAlpha(theme.secondary, 235) : theme.borderGlow);
        ctx.drawText(tr, label, x + (w - tr.getWidth(label)) / 2, y + (h - 8) / 2, 0xFFFFFFFF, false);
    }

    private static void renderCooldownsHud(DrawContext ctx, MinecraftClient client, Theme theme) {
        int x = 10, y = 40;
        for (Item item : TRACKED_COOLDOWNS) {
            ItemStack stack = new ItemStack(item);
            float progress = client.player.getItemCooldownManager().getCooldownProgress(stack, 0f);
            if (progress <= 0.01f) continue;
            RenderUtil.drawGlassCard(ctx, x, y, 78, 20, 6, theme.cardBg, theme.borderGlow, theme.primary);
            ctx.drawItem(stack, x + 2, y + 2);
            RenderUtil.fillRoundedRect(ctx, x + 22, y + 7, 48, 5, 2, 0x88000000);
            RenderUtil.fillRoundedGradientH(ctx, x + 22, y + 7, Math.max(2, Math.round(48 * progress)), 5, 2, theme.primary, theme.secondary);
            y += 24;
        }
    }

    private static void renderCustomCrosshair(DrawContext ctx, MinecraftClient client, Theme theme, PulseConfig cfg, int sw, int sh) {
        int cx = sw / 2, cy = sh / 2;
        int gap = 3 + Math.round((1f - client.player.getAttackCooldownProgress(0f)) * 4f);
        int len = 4, col = RenderUtil.withAlpha(theme.secondary, 235);
        ctx.fill(cx, cy, cx + 1, cy + 1, cfg.winterMode ? 0xFFE6F9FF : 0xFFFFFFFF);
        ctx.fill(cx - gap - len, cy, cx - gap, cy + 1, col);
        ctx.fill(cx + gap + 1, cy, cx + gap + 1 + len, cy + 1, col);
        ctx.fill(cx, cy - gap - len, cx + 1, cy - gap, col);
        ctx.fill(cx, cy + gap + 1, cx + 1, cy + gap + 1 + len, col);

        long sinceHit = System.currentTimeMillis() - CombatEffects.lastHitmarkerMs;
        if (sinceHit < 220L) {
            int hmCol = RenderUtil.withAlpha(cfg.winterMode ? 0xFFFFD166 : 0xFFFF5C8A, (int) ((1f - sinceHit / 220f) * 255));
            for (int i = 3; i <= 6; i++) {
                ctx.fill(cx - i, cy - i, cx - i + 1, cy - i + 1, hmCol);
                ctx.fill(cx + i, cy - i, cx + i + 1, cy - i + 1, hmCol);
                ctx.fill(cx - i, cy + i, cx - i + 1, cy + i + 1, hmCol);
                ctx.fill(cx + i, cy + i, cx + i + 1, cy + i + 1, hmCol);
            }
        }
    }

    private static void renderDamagePopups(DrawContext ctx, TextRenderer tr, Theme theme, PulseConfig cfg, int sw, int sh) {
        long now = System.currentTimeMillis();
        int cx = sw / 2, cy = sh / 2 - 26;
        for (CombatEffects.DamagePopup p : CombatEffects.POPUPS) {
            float progress = (float) (now - p.createdAt) / p.lifetimeMs;
            if (progress < 0f || progress > 1f) continue;
            int alpha = Math.max(0, Math.min(255, (int) ((1f - progress * progress) * 255)));
            ctx.drawText(tr, p.text, Math.round(cx + p.offsetX + p.driftX * progress) - tr.getWidth(p.text) / 2,
                    Math.round(cy - progress * 34f), RenderUtil.withAlpha(p.color, alpha), true);
        }
        if (CombatEffects.comboHits >= 2) {
            String combo = CombatEffects.comboHits + (cfg.winterMode ? " * COMBO *" : " HIT COMBO");
            ctx.drawText(tr, combo, cx - tr.getWidth(combo) / 2, sh / 2 + 24, cfg.winterMode ? 0xFFFFD166 : theme.secondary, true);
        }
    }

    private static void renderEntityEsp(DrawContext ctx, MinecraftClient client, TextRenderer tr, Theme theme, PulseConfig cfg, int sw, int sh) {
        if (client.world == null || client.player == null) return;
        Camera camera = client.gameRenderer.getCamera();
        Vec3d camPos = camera.getCameraPos();
        Quaternionf invRot = new Quaternionf(camera.getRotation()).conjugate();
        double fovRad = Math.toRadians(client.options.getFov().getValue());
        double tanHalf = Math.tan(fovRad / 2.0);
        double aspect = (double) sw / Math.max(1, sh);

        for (Entity entity : client.world.getEntities()) {
            if (entity == client.player) continue;
            boolean isPlayer = entity instanceof PlayerEntity;
            boolean isMob = entity instanceof HostileEntity;
            boolean isAnimal = entity instanceof AnimalEntity || entity instanceof ShulkerEntity || entity instanceof VillagerEntity;
            boolean isItem = entity instanceof ItemEntity || entity instanceof ArrowEntity;

            if ((isPlayer && !cfg.espPlayers) || (isMob && !cfg.espMobs) || (isAnimal && !cfg.espAnimals) || (isItem && !cfg.espItems)) continue;
            if (!isPlayer && !isMob && !isAnimal && !isItem) continue;
            if (entity.squaredDistanceTo(client.player) > 64.0 * 64.0) continue;

            float[] pt = project(entity.getX(), entity.getY() + entity.getHeight() + 0.30, entity.getZ(), camPos, invRot, tanHalf, aspect, sw, sh);
            if (pt == null) continue;
            int sx = Math.round(pt[0]), sy = Math.round(pt[1]);

            if (isItem) {
                String label = (entity instanceof ItemEntity item)
                        ? item.getStack().getName().getString() + (item.getStack().getCount() > 1 ? " x" + item.getStack().getCount() : "")
                        : entity.getName().getString();
                int w = tr.getWidth(label) + 6;
                RenderUtil.fillRoundedRect(ctx, sx - w / 2, sy - 6, w, 12, 3, 0x99080D18);
                ctx.drawText(tr, label, sx - tr.getWidth(label) / 2, sy - 4, 0xFFE6F0FF, false);
                continue;
            }

            if (!(entity instanceof LivingEntity living)) continue;
            int hp = (int) Math.ceil(living.getHealth() + living.getAbsorptionAmount());
            int hpCol = hp >= 14 ? 0xFF3EF5A2 : (hp >= 7 ? 0xFFFFD166 : 0xFFFF4D6D);
            String name = entity.getName().getString();
            String hpTxt = " " + hp;
            int tw = tr.getWidth(name + hpTxt) + 8;

            RenderUtil.fillRoundedRect(ctx, sx - tw / 2, sy - 7, tw, 13, 3, 0xB8080D18);
            RenderUtil.drawRoundedBorder(ctx, sx - tw / 2, sy - 7, tw, 13, 3, RenderUtil.withAlpha(theme.primary, 120));
            ctx.drawText(tr, name, sx - tw / 2 + 4, sy - 4, 0xFFFFFFFF, false);
            ctx.drawText(tr, hpTxt, sx - tw / 2 + 4 + tr.getWidth(name), sy - 4, hpCol, false);

            // Overhead equipment icons
            if (cfg.espArmor && entity instanceof PlayerEntity p) {
                ItemStack[] stacks = {
                        p.getMainHandStack(), p.getEquippedStack(EquipmentSlot.HEAD),
                        p.getEquippedStack(EquipmentSlot.CHEST), p.getEquippedStack(EquipmentSlot.LEGS),
                        p.getEquippedStack(EquipmentSlot.FEET), p.getOffHandStack()
                };
                int count = 0;
                for (ItemStack st : stacks) if (!st.isEmpty()) count++;
                if (count > 0) {
                    int ix = sx - (count * 12) / 2;
                    int iy = sy - 21;
                    for (ItemStack st : stacks) {
                        if (st.isEmpty()) continue;
                        ctx.drawItem(st, ix, iy);
                        ix += 12;
                    }
                }
            }

            // Active status effects below feet
            if (cfg.espEffects && !living.getStatusEffects().isEmpty()) {
                float[] bot = project(entity.getX(), entity.getY() - 0.18, entity.getZ(), camPos, invRot, tanHalf, aspect, sw, sh);
                if (bot != null) {
                    int ey = Math.round(bot[1]);
                    int shown = 0;
                    for (StatusEffectInstance eff : living.getStatusEffects()) {
                        if (shown >= 3) break;
                        int secs = eff.getDuration() / 20;
                        String dur = eff.getDuration() > 1000000 ? "inf" : (secs / 60) + ":" + String.format("%02d", secs % 60);
                        String line = Text.translatable(eff.getEffectType().value().getTranslationKey()).getString() + " " + dur;
                        int ew = tr.getWidth(line) + 6;
                        RenderUtil.fillRoundedRect(ctx, Math.round(bot[0]) - ew / 2, ey, ew, 10, 2, 0x99080D18);
                        ctx.drawText(tr, line, Math.round(bot[0]) - tr.getWidth(line) / 2, ey + 1, 0xFF000000 | (eff.getEffectType().value().getColor() & 0xFFFFFF), false);
                        ey += 11;
                        shown++;
                    }
                }
            }
        }
    }

    private static float[] project(double wx, double wy, double wz, Vec3d cam, Quaternionf invRot, double tanHalf, double aspect, int sw, int sh) {
        Vector3f v = new Vector3f((float) (wx - cam.x), (float) (wy - cam.y), (float) (wz - cam.z));
        invRot.transform(v);
        if (v.z >= -0.1f) return null; // Behind camera
        double z = -v.z;
        double ndcX = (v.x / (z * tanHalf * aspect));
        double ndcY = (v.y / (z * tanHalf));
        if (ndcX < -1.15 || ndcX > 1.15 || ndcY < -1.15 || ndcY > 1.15) return null;
        return new float[]{(float) ((ndcX * 0.5 + 0.5) * sw), (float) ((0.5 - ndcY * 0.5) * sh)};
    }


    private static void renderHandsGlow(DrawContext ctx, Theme theme, PulseConfig cfg, int sw, int sh) {
        int a = Math.max(0, Math.min(140, (int) (cfg.handsGlowOpacity * 100f)));
        if (a <= 2) return;
        int col = RenderUtil.withAlpha(theme.primary, a);
        int zero = RenderUtil.withAlpha(theme.primary, 0);
        ctx.fillGradient(sw - 140, sh - 120, sw, sh, zero, col);
        ctx.fillGradient(0, sh - 100, 110, sh, zero, RenderUtil.withAlpha(theme.secondary, a / 2));
    }

    private static void renderEnvironmentHud(DrawContext ctx, MinecraftClient client, TextRenderer tr, Theme theme, int sw, int sh) {
        if (client.world == null) return;
        long tod = client.world.getTimeOfDay() % 24000L;
        int hours = (int) ((tod / 1000L + 6L) % 24L);
        int mins = (int) (((tod % 1000L) * 60L) / 1000L);
        String weather = client.world.isThundering() ? "Storm" : (client.world.isRaining() ? "Rain" : "Clear");
        String text = String.format("%02d:%02d  |  %s", hours, mins, weather);
        int w = tr.getWidth(text) + 12;
        int x = sw - w - 8, y = sh - 22;
        int bg = "SoftGlass".equals(PulseConfig.INSTANCE.getGuiStyle()) ? (PulseConfig.INSTANCE.lightTheme ? 0x6AF3F7FF : 0x5812192A) : (PulseConfig.INSTANCE.lightTheme ? 0xD0F0F4FA : 0xB8080D18);
        int fg = PulseConfig.INSTANCE.lightTheme ? 0xFF141824 : 0xFFE6EEFF;
        RenderUtil.fillRoundedRect(ctx, x, y, w, 15, 5, bg);
        RenderUtil.drawRoundedBorder(ctx, x, y, w, 15, 5, RenderUtil.withAlpha(theme.primary, 120));
        ctx.drawText(tr, text, x + 6, y + 4, fg, false);
    }

    private static void renderNotifications(DrawContext ctx, TextRenderer tr, Theme theme, int sw, int sh) {
        long now = System.currentTimeMillis();
        int y = sh - 46;
        for (int i = NotificationManager.TOASTS.size() - 1; i >= 0; i--) {
            NotificationManager.Toast t = NotificationManager.TOASTS.get(i);
            float age = (now - t.createdAt()) / 2400f;
            if (age >= 1f) continue;
            float fade = age > 0.78f ? (1f - age) / 0.22f : Math.min(1f, age * 8f);
            int alpha = (int) (fade * 225);
            String msg = t.title() + "  " + t.body();
            int w = tr.getWidth(msg) + 18;
            int x = sw - w - 8;
            int accent = t.enabled() ? theme.primary : 0xFFFF4D6D;
            RenderUtil.fillRoundedRect(ctx, x, y, w, 18, 5, RenderUtil.withAlpha(PulseConfig.INSTANCE.lightTheme ? 0xF0F4FA : 0x0A0E1A, alpha));
            RenderUtil.fillRoundedRect(ctx, x + 3, y + 4, 3, 10, 1, RenderUtil.withAlpha(accent, alpha));
            ctx.drawText(tr, t.title(), x + 10, y + 5, RenderUtil.withAlpha(PulseConfig.INSTANCE.lightTheme ? 0x111827 : 0xFFFFFF, alpha), false);
            ctx.drawText(tr, t.body(), x + 12 + tr.getWidth(t.title()), y + 5, RenderUtil.withAlpha(accent, alpha), false);
            y -= 22;
        }
    }


    private static void renderCornerMascot(DrawContext ctx, Theme theme, PulseConfig cfg, int sw, int sh) {
        int size = Math.max(44, Math.min(116, cfg.mascotSize));
        int pad = 10;
        String corner = cfg.getMascotCorner();
        int x = cfg.hudMascotX >= 0 ? cfg.hudMascotX : (corner.endsWith("Right") ? sw - size - pad : pad);
        int y = cfg.hudMascotY >= 0 ? cfg.hudMascotY : (corner.startsWith("Bottom") ? sh - size - pad - (cfg.environmentHud && corner.endsWith("Right") ? 20 : 0) : pad);
        if (cfg.mascotBob) {
            y += (int) Math.round(Math.sin(System.currentTimeMillis() / 550.0) * 2.5);
        }
        if (cfg.mascotFrame) {
            RenderUtil.fillRoundedRect(ctx, x - 3, y - 3, size + 6, size + 6, 11, 0x88080D18);
            RenderUtil.drawRoundedBorder(ctx, x - 3, y - 3, size + 6, size + 6, 11, RenderUtil.withAlpha(theme.primary, 185));
        }
        ctx.drawTexture(RenderPipelines.GUI_TEXTURED, MASCOT_TEX, x, y, 0.0f, 0.0f, size, size, size, size);
    }

}
