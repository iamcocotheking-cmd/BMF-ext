package com.flashbackanimator.client;

import com.flashbackanimator.core.AnimationDataManager;
import com.flashbackanimator.core.AnimationStorage;
import com.flashbackanimator.ui.AnimationEditorPanel;
import com.flashbackanimator.ui.EditorSession;
import com.mojang.blaze3d.platform.InputConstants;
import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.editor.ui.ReplayUI;
import imgui.moulberry90.ImGui;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class FlashbackAnimatorClient implements ClientModInitializer {
    public static final String MOD_ID = "flashback_animator";
    private static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    private static EditorSession session;
    private static AnimationEditorPanel panel;
    private static PlayerAnimationController controller;
    private static KeyMapping toggleKey;

    @Override
    public void onInitializeClient() {
        AnimationStorage storage = new AnimationStorage(FabricLoader.getInstance().getConfigDir().resolve(MOD_ID));
        session = new EditorSession(new AnimationDataManager(storage), new FlashbackEditorHost());
        panel = new AnimationEditorPanel(session);
        controller = new PlayerAnimationController(session, LOGGER);

        KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(MOD_ID, "keybind"));
        toggleKey = KeyBindingHelper.registerKeyBinding(new KeyMapping("flashback_animator.keybind.toggle",
                InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_F8, category));

        ClientTickEvents.END_CLIENT_TICK.register(minecraft -> {
            controller.tick();
            while (toggleKey.consumeClick()) {
                if (Flashback.isInReplay()) panel.toggle();
            }
        });
        ClientLifecycleEvents.CLIENT_STOPPING.register(minecraft -> controller.close());
    }

    public static PlayerAnimationController controller() { return controller; }
    public static AnimationEditorPanel panel() { return panel; }

    /** Called inside Flashback's ImGui frame, after its own windows. */
    public static void renderEditor() {
        if (panel == null) return;
        // Flashback sends keys either to the game or to ImGui, so this cannot double-toggle with consumeClick.
        InputConstants.Key bound = KeyBindingHelper.getBoundKeyOf(toggleKey);
        int imguiKey = bound.getType() == InputConstants.Type.KEYSYM ? ImGuiKeys.fromGlfw(bound.getValue()) : -1;
        if (imguiKey >= 0 && !ImGui.getIO().getWantTextInput() && ImGui.isKeyPressed(imguiKey, false)) {
            panel.toggle();
        }

        // First use: the right part of the game view, which leaves Flashback's timeline and menus clear.
        boolean viewports = ReplayUI.getIO().hasConfigFlags(imgui.moulberry90.flag.ImGuiConfigFlags.ViewportsEnable);
        float originX = viewports ? ImGui.getMainViewport().getPosX() : 0;
        float originY = viewports ? ImGui.getMainViewport().getPosY() : 0;
        float width = Math.min(ReplayUI.frameWidth, Math.max(ReplayUI.frameWidth * 0.42f, ImGui.getFontSize() * 22f));
        panel.render(originX + ReplayUI.frameX + ReplayUI.frameWidth - width, originY + ReplayUI.frameY,
                width, ReplayUI.frameHeight);
    }

    /** From Flashback's right-click entity popup. */
    public static void animate(Entity entity) {
        if (session == null || !(entity instanceof Player player)) return;
        session.selectPlayer(player.getUUID(), player.getGameProfile().name());
        panel.setOpen(true);
    }
}
