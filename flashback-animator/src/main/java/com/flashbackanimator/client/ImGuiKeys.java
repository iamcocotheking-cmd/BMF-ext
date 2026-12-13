package com.flashbackanimator.client;

import imgui.moulberry90.flag.ImGuiKey;
import org.lwjgl.glfw.GLFW;

/** Translates the configured Minecraft key for use while Flashback routes input to ImGui. */
final class ImGuiKeys {
    private ImGuiKeys() {}

    static int fromGlfw(int key) {
        if (key >= GLFW.GLFW_KEY_A && key <= GLFW.GLFW_KEY_Z) return ImGuiKey.A + (key - GLFW.GLFW_KEY_A);
        if (key >= GLFW.GLFW_KEY_0 && key <= GLFW.GLFW_KEY_9) return ImGuiKey._0 + (key - GLFW.GLFW_KEY_0);
        if (key >= GLFW.GLFW_KEY_F1 && key <= GLFW.GLFW_KEY_F12) return ImGuiKey.F1 + (key - GLFW.GLFW_KEY_F1);
        return -1;
    }
}
