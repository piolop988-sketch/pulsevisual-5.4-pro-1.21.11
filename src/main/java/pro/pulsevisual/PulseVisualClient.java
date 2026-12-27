package pro.pulsevisual;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;
import pro.pulsevisual.combat.CombatEffects;
import pro.pulsevisual.config.PulseConfig;
import pro.pulsevisual.gui.PulseClickGui;
import pro.pulsevisual.render.HudRenderer;
import pro.pulsevisual.render.WorldRenderer3D;

public class PulseVisualClient implements ClientModInitializer {
    public static final String MOD_ID = "pulsevisual";
    private static KeyBinding openGuiKey;
    private static KeyBinding zoomKey;
    private static Integer savedFov = null;

    @Override
    public void onInitializeClient() {
        PulseConfig.load();

        KeyBinding.Category category = KeyBinding.Category.create(Identifier.of(MOD_ID, "main"));
        openGuiKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.pulsevisual.open_gui",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_RIGHT_SHIFT,
                category
        ));
        zoomKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.pulsevisual.zoom",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_C,
                category
        ));

        // 2D HUD overlay
        HudElementRegistry.addLast(Identifier.of(MOD_ID, "hud"), HudRenderer::render);

        // Real 3D GPU geometry overlay (JumpCircles, Trails, SwordSlash, Trajectory, Custom Particles)
        WorldRenderEvents.AFTER_ENTITIES.register(WorldRenderer3D::render);

        AttackEntityCallback.EVENT.register((player, world, hand, entity, hitResult) -> {
            if (world.isClient()) {
                CombatEffects.onPlayerAttack(MinecraftClient.getInstance(), entity);
            }
            return ActionResult.PASS;
        });

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (openGuiKey.wasPressed()) {
                if (client.currentScreen == null) {
                    client.setScreen(new PulseClickGui());
                }
            }

            if (PulseConfig.INSTANCE.zoomEnabled && client.currentScreen == null && zoomKey.isPressed()) {
                if (savedFov == null) savedFov = client.options.getFov().getValue();
                client.options.getFov().setValue(30);
            } else if (savedFov != null) {
                client.options.getFov().setValue(savedFov);
                savedFov = null;
            }

            CombatEffects.onClientTick(client);
        });
    }
}
