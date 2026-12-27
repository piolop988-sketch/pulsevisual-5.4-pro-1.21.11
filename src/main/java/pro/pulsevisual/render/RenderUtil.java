package pro.pulsevisual.render;

import net.minecraft.client.gui.DrawContext;

import java.awt.Color;

public final class RenderUtil {
    private static final int[] GARLAND_COLORS = {0xFFFF4D6D, 0xFFFFD166, 0xFF7AD7FF, 0xFF3EF5A2};

    private RenderUtil() {}

    public static int withAlpha(int argb, int alpha) {
        alpha = Math.max(0, Math.min(255, alpha));
        return (alpha << 24) | (argb & 0x00FFFFFF);
    }

    public static int lerpColor(int c1, int c2, float t) {
        t = Math.max(0f, Math.min(1f, t));
        int a1 = (c1 >> 24) & 0xFF, r1 = (c1 >> 16) & 0xFF, g1 = (c1 >> 8) & 0xFF, b1 = c1 & 0xFF;
        int a2 = (c2 >> 24) & 0xFF, r2 = (c2 >> 16) & 0xFF, g2 = (c2 >> 8) & 0xFF, b2 = c2 & 0xFF;
        return ((int) (a1 + (a2 - a1) * t) << 24)
                | ((int) (r1 + (r2 - r1) * t) << 16)
                | ((int) (g1 + (g2 - g1) * t) << 8)
                | (int) (b1 + (b2 - b1) * t);
    }

    public static int rainbow(long offsetMs, boolean winterPalette) {
        if (winterPalette) {
            float t = (float) ((Math.sin((System.currentTimeMillis() + offsetMs) / 650.0) * 0.5) + 0.5);
            return lerpColor(0xFF7AD7FF, 0xFFFFD166, t);
        }
        float hue = ((System.currentTimeMillis() + offsetMs) % 4000L) / 4000.0f;
        return 0xFF000000 | (Color.HSBtoRGB(hue, 0.72f, 1.0f) & 0x00FFFFFF);
    }

    public static float lerp(float current, float target, float speed) {
        return current + (target - current) * Math.max(0f, Math.min(1f, speed));
    }

    public static void fillRoundedRect(DrawContext ctx, int x, int y, int width, int height, int radius, int color) {
        if (width <= 0 || height <= 0) return;
        radius = Math.min(radius, Math.min(width, height) / 2);
        if (radius <= 0) { ctx.fill(x, y, x + width, y + height, color); return; }
        ctx.fill(x, y + radius, x + width, y + height - radius, color);
        for (int i = 0; i < radius; i++) {
            double dy = radius - i - 0.5;
            int dx = (int) Math.floor(radius - Math.sqrt(Math.max(0, radius * radius - dy * dy)));
            ctx.fill(x + dx, y + i, x + width - dx, y + i + 1, color);
            ctx.fill(x + dx, y + height - i - 1, x + width - dx, y + height - i, color);
        }
    }

    public static void fillRoundedGradientH(DrawContext ctx, int x, int y, int width, int height, int radius, int leftColor, int rightColor) {
        if (width <= 0 || height <= 0) return;
        int steps = Math.min(width, 28);
        float stepW = (float) width / steps;
        for (int i = 0; i < steps; i++) {
            int sx = x + Math.round(i * stepW);
            int ex = (i == steps - 1) ? x + width : x + Math.round((i + 1) * stepW);
            float t = steps == 1 ? 0f : (float) i / (steps - 1);
            int col = lerpColor(leftColor, rightColor, t);
            int inset = 0;
            if (radius > 0) {
                if (sx < x + radius) {
                    double dx = (x + radius) - (sx + 0.5);
                    inset = (int) Math.ceil(radius - Math.sqrt(Math.max(0, radius * radius - dx * dx)));
                } else if (ex > x + width - radius) {
                    double dx = (ex - 0.5) - (x + width - radius);
                    inset = (int) Math.ceil(radius - Math.sqrt(Math.max(0, radius * radius - dx * dx)));
                }
            }
            ctx.fill(sx, y + inset, ex, y + height - inset, col);
        }
    }

    public static void drawRoundedBorder(DrawContext ctx, int x, int y, int width, int height, int radius, int borderColor) {
        if (width <= 2 || height <= 2) return;
        ctx.fill(x + radius, y, x + width - radius, y + 1, borderColor);
        ctx.fill(x + radius, y + height - 1, x + width - radius, y + height, borderColor);
        ctx.fill(x, y + radius, x + 1, y + height - radius, borderColor);
        ctx.fill(x + width - 1, y + radius, x + width, y + height - radius, borderColor);
        for (int i = 0; i < radius; i++) {
            double dy = radius - i - 0.5;
            int dx = (int) Math.floor(radius - Math.sqrt(Math.max(0, radius * radius - dy * dy)));
            ctx.fill(x + dx, y + i, x + dx + 1, y + i + 1, borderColor);
            ctx.fill(x + width - dx - 1, y + i, x + width - dx, y + i + 1, borderColor);
            ctx.fill(x + dx, y + height - i - 1, x + dx + 1, y + height - i, borderColor);
            ctx.fill(x + width - dx - 1, y + height - i - 1, x + width - dx, y + height - i, borderColor);
        }
    }

    public static void drawGlassCard(DrawContext ctx, int x, int y, int width, int height, int radius, int bgColor, int borderColor, int glowColor) {
        fillRoundedRect(ctx, x - 3, y - 2, width + 6, height + 6, radius + 3, withAlpha(glowColor, 20));
        fillRoundedRect(ctx, x - 1, y, width + 2, height + 2, radius + 1, withAlpha(0xFF000000, 76));
        fillRoundedRect(ctx, x, y, width, height, radius, bgColor);
        ctx.fill(x + radius, y + 1, x + width - radius, y + 2, 0x3AFFFFFF);
        drawRoundedBorder(ctx, x, y, width, height, radius, borderColor);
    }

    public static void drawGarland(DrawContext ctx, int x, int y, int width, int spacing) {
        if (width < 20) return;
        double time = System.currentTimeMillis() / 420.0;
        ctx.fill(x + 6, y, x + width - 6, y + 1, 0x55FFFFFF);
        int idx = 0;
        for (int bx = x + 10; bx < x + width - 10; bx += spacing) {
            int baseColor = GARLAND_COLORS[idx % GARLAND_COLORS.length];
            float pulse = (float) (0.55 + 0.45 * Math.sin(time + idx * 1.15));
            int sag = (idx % 2 == 0) ? 1 : 2;
            fillRoundedRect(ctx, bx - 2, y + sag - 1, 6, 6, 3, withAlpha(baseColor, (int) (75 * pulse)));
            ctx.fill(bx, y + sag, bx + 2, y + sag + 3, withAlpha(baseColor, (int) (205 + 50 * pulse)));
            ctx.fill(bx, y + sag, bx + 1, y + sag + 1, 0xFFFFFFFF);
            idx++;
        }
    }

    public static void drawSoftGlassCard(DrawContext ctx, int x, int y, int width, int height, int radius, boolean light, int accent) {
        // Multi-layer diffused soft drop shadow
        fillRoundedRect(ctx, x - 5, y - 3, width + 10, height + 10, radius + 5, withAlpha(0x000000, 18));
        fillRoundedRect(ctx, x - 3, y - 2, width + 6, height + 6, radius + 3, withAlpha(0x000000, 26));
        fillRoundedRect(ctx, x - 1, y, width + 2, height + 2, radius + 1, withAlpha(0x000000, 32));

        // Airy frosted milky glass body
        int body = light ? 0x62F3F7FF : 0x5212192A;
        fillRoundedRect(ctx, x, y, width, height, radius, body);

        // Subtle inner sheen gradient at the top of the glass
        fillRoundedGradientH(ctx, x + 2, y + 1, width - 4, Math.min(26, height / 3), Math.max(2, radius - 2),
                withAlpha(0xFFFFFF, light ? 72 : 34), withAlpha(accent, light ? 36 : 22));

        // Soft 1px specular top highlight + translucent frosted border
        ctx.fill(x + radius, y + 1, x + width - radius, y + 2, withAlpha(0xFFFFFF, light ? 135 : 88));
        drawRoundedBorder(ctx, x, y, width, height, radius, withAlpha(0xFFFFFF, light ? 115 : 58));
    }


    public static void fillShimmerRoundedGradientH(DrawContext ctx, int x, int y, int width, int height, int radius,
                                                   int c1, int c2, float phase, int alpha) {
        if (width <= 0 || height <= 0 || alpha <= 0) return;
        int steps = Math.min(width, 18);
        float stepW = (float) width / steps;
        int r2 = radius * radius;
        for (int i = 0; i < steps; i++) {
            int sx = x + Math.round(i * stepW);
            int ex = (i == steps - 1) ? x + width : x + Math.round((i + 1) * stepW);
            float pos = (steps == 1) ? 0f : (float) i / (steps - 1);
            float wave = 0.5f + 0.5f * (float) Math.sin((pos * 5.0265f) - phase);
            int base = lerpColor(c1, c2, wave);
            float crest = Math.max(0f, (float) Math.sin((pos * 3.7699f) - phase * 1.25f));
            int col = withAlpha(lerpColor(base, 0xFFFFFFFF, crest * 0.28f), alpha);
            int inset = 0;
            if (radius > 0) {
                if (sx < x + radius) {
                    double dx = (x + radius) - (sx + 0.5);
                    inset = (int) Math.ceil(radius - Math.sqrt(Math.max(0, r2 - dx * dx)));
                } else if (ex > x + width - radius) {
                    double dx = (ex - 0.5) - (x + width - radius);
                    inset = (int) Math.ceil(radius - Math.sqrt(Math.max(0, r2 - dx * dx)));
                }
            }
            ctx.fill(sx, y + inset, ex, y + height - inset, col);
        }
    }

}
