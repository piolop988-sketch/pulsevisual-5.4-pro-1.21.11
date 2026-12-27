package pro.pulsevisual.gui;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import pro.pulsevisual.config.Lang;
import pro.pulsevisual.config.PulseConfig;
import pro.pulsevisual.config.Theme;
import pro.pulsevisual.render.RenderUtil;
import pro.pulsevisual.util.PulseSounds;

/**
 * Interactive drag-and-drop HUD Editor for PulseVisual 5.3 Pro.
 * Click a widget once to pick it up, move mouse to place it, click again to lock & save.
 */
public class HudEditorScreen extends Screen {
    private static final String[] NAMES = {"Watermark", "TargetHUD", "ArmorHUD", "Keystrokes", "CornerMascot"};
    private final Screen parent;
    private int dragging = -1;
    private int dragOffX = 0, dragOffY = 0;

    public HudEditorScreen(Screen parent) {
        super(Text.literal("PulseVisual HUD Editor"));
        this.parent = parent;
    }

    private int[] getBox(int id) {
        PulseConfig cfg = PulseConfig.INSTANCE;
        int sw = this.width, sh = this.height;
        return switch (id) {
            case 0 -> new int[]{cfg.hudWatermarkX >= 0 ? cfg.hudWatermarkX : 10, cfg.hudWatermarkY >= 0 ? cfg.hudWatermarkY : 10, 140, 22};
            case 1 -> new int[]{cfg.hudTargetX >= 0 ? cfg.hudTargetX : sw / 2 + 28, cfg.hudTargetY >= 0 ? cfg.hudTargetY : sh / 2 + 12, 156, 46};
            case 2 -> new int[]{cfg.hudArmorX >= 0 ? cfg.hudArmorX : sw / 2 + 102, cfg.hudArmorY >= 0 ? cfg.hudArmorY : sh - 30, 96, 26};
            case 3 -> new int[]{cfg.hudKeystrokesX >= 0 ? cfg.hudKeystrokesX : 10, cfg.hudKeystrokesY >= 0 ? cfg.hudKeystrokesY : sh - 86, 66, 78};
            default -> {
                int sz = Math.max(44, Math.min(116, cfg.mascotSize));
                yield new int[]{cfg.hudMascotX >= 0 ? cfg.hudMascotX : sw - sz - 10, cfg.hudMascotY >= 0 ? cfg.hudMascotY : sh - sz - 10, sz, sz};
            }
        };
    }

    private void setPos(int id, int x, int y, int w, int h) {
        PulseConfig cfg = PulseConfig.INSTANCE;
        int cx = Math.max(2, Math.min(this.width - w - 2, x));
        int cy = Math.max(2, Math.min(this.height - h - 2, y));
        // Gentle magnetic snap to center axis
        if (Math.abs((cx + w / 2) - this.width / 2) < 8) cx = this.width / 2 - w / 2;
        if (Math.abs((cy + h / 2) - this.height / 2) < 8) cy = this.height / 2 - h / 2;
        switch (id) {
            case 0 -> { cfg.hudWatermarkX = cx; cfg.hudWatermarkY = cy; }
            case 1 -> { cfg.hudTargetX = cx; cfg.hudTargetY = cy; }
            case 2 -> { cfg.hudArmorX = cx; cfg.hudArmorY = cy; }
            case 3 -> { cfg.hudKeystrokesX = cx; cfg.hudKeystrokesY = cy; }
            default -> { cfg.hudMascotX = cx; cfg.hudMascotY = cy; }
        }
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        double mx = click.x(), my = click.y();
        int btn = click.button();

        // Top toolbar buttons
        int tbW = 240, tbX = (this.width - tbW) / 2, tbY = 12;
        if (btn == 0 && mx >= tbX + 8 && mx <= tbX + 114 && my >= tbY + 26 && my <= tbY + 46) {
            PulseConfig.INSTANCE.resetHudPositions();
            PulseSounds.playUi(PulseSounds.DISABLE, 0.55f);
            dragging = -1;
            return true;
        }
        if (btn == 0 && mx >= tbX + 124 && mx <= tbX + tbW - 8 && my >= tbY + 26 && my <= tbY + 46) {
            PulseConfig.save();
            PulseSounds.playUi(PulseSounds.CONFIG_SAVE, 0.55f);
            MinecraftClient.getInstance().setScreen(parent);
            return true;
        }

        // Release active dragged widget
        if (dragging != -1) {
            PulseConfig.save();
            PulseSounds.playUi(PulseSounds.ENABLE, 0.45f);
            dragging = -1;
            return true;
        }

        // Pick up widget under cursor
        if (btn == 0) {
            for (int i = NAMES.length - 1; i >= 0; i--) {
                int[] b = getBox(i);
                if (mx >= b[0] && mx <= b[0] + b[2] && my >= b[1] && my <= b[1] + b[3]) {
                    dragging = i;
                    dragOffX = (int) mx - b[0];
                    dragOffY = (int) my - b[1];
                    PulseSounds.playUi(PulseSounds.SWITCH_RIGHT, 0.45f);
                    return true;
                }
            }
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        PulseConfig cfg = PulseConfig.INSTANCE;
        Theme theme = cfg.getTheme();

        // Subtle translucent backdrop + center snap crosshairs
        ctx.fill(0, 0, this.width, this.height, 0x44050914);
        ctx.fill(this.width / 2, 0, this.width / 2 + 1, this.height, 0x26FFFFFF);
        ctx.fill(0, this.height / 2, this.width, this.height / 2 + 1, 0x26FFFFFF);

        // Update dragged widget live
        if (dragging != -1) {
            int[] cur = getBox(dragging);
            setPos(dragging, mouseX - dragOffX, mouseY - dragOffY, cur[2], cur[3]);
        }

        // Draw editable widget boxes
        for (int i = 0; i < NAMES.length; i++) {
            int[] b = getBox(i);
            boolean hov = mouseX >= b[0] && mouseX <= b[0] + b[2] && mouseY >= b[1] && mouseY <= b[1] + b[3];
            boolean active = (dragging == i);
            int bg = active ? RenderUtil.withAlpha(theme.primary, 105) : (hov ? RenderUtil.withAlpha(theme.secondary, 68) : 0x5510182B);
            int brd = active ? 0xFFFFFFFF : (hov ? theme.secondary : RenderUtil.withAlpha(theme.primary, 185));
            RenderUtil.fillRoundedRect(ctx, b[0], b[1], b[2], b[3], 7, bg);
            RenderUtil.drawRoundedBorder(ctx, b[0], b[1], b[2], b[3], 7, brd);
            String label = active ? (NAMES[i] + " *") : NAMES[i];
            int tw = this.textRenderer.getWidth(label);
            ctx.drawText(this.textRenderer, label, b[0] + (b[2] - tw) / 2, b[1] + (b[3] - 8) / 2, 0xFFFFFFFF, true);
        }

        // Floating top toolbar
        int tbW = 240, tbX = (this.width - tbW) / 2, tbY = 12;
        RenderUtil.drawSoftGlassCard(ctx, tbX, tbY, tbW, 54, 11, cfg.lightTheme, theme.primary);
        String title = Lang.tr("HUD Editor") + "  (клик — взять / закрепить)";
        ctx.drawText(this.textRenderer, title, tbX + (tbW - this.textRenderer.getWidth(title)) / 2, tbY + 9, 0xFFFFFFFF, false);

        boolean hRst = mouseX >= tbX + 8 && mouseX <= tbX + 114 && mouseY >= tbY + 26 && mouseY <= tbY + 46;
        RenderUtil.fillRoundedRect(ctx, tbX + 8, tbY + 26, 106, 20, 6, hRst ? 0x88FF4D6D : 0x33FFFFFF);
        String rst = Lang.tr("Reset Pos");
        ctx.drawText(this.textRenderer, rst, tbX + 8 + (106 - this.textRenderer.getWidth(rst)) / 2, tbY + 32, 0xFFFFFFFF, false);

        boolean hDone = mouseX >= tbX + 124 && mouseX <= tbX + tbW - 8 && mouseY >= tbY + 26 && mouseY <= tbY + 46;
        RenderUtil.fillRoundedGradientH(ctx, tbX + 124, tbY + 26, 108, 20, 6,
                RenderUtil.withAlpha(theme.primary, hDone ? 225 : 170),
                RenderUtil.withAlpha(theme.secondary, hDone ? 225 : 170));
        String done = cfg.russianUi ? "Готово" : "Done";
        ctx.drawText(this.textRenderer, done, tbX + 124 + (108 - this.textRenderer.getWidth(done)) / 2, tbY + 32, 0xFFFFFFFF, false);

        super.render(ctx, mouseX, mouseY, delta);
    }

    @Override
    public void close() {
        PulseConfig.save();
        MinecraftClient.getInstance().setScreen(parent);
    }
}
