package com.flashbackanimator.ui;

import imgui.moulberry90.ImGui;
import imgui.moulberry90.flag.ImGuiCol;
import imgui.moulberry90.flag.ImGuiStyleVar;

/** Neutral dark style, pushed only around the animator window so Flashback's look is untouched. */
final class Theme {
    private Theme() {}

    // Colours are ImGui ABGR.
    static final int TEXT = 0xFFE4E4E4;
    static final int TEXT_DIM = 0xFF8C8C8C;
    static final int WINDOW = 0xFF141414;
    static final int PANEL = 0xFF1B1B1B;
    static final int ROW_ALT = 0xFF1F1F1F;
    static final int ROW_SELECTED = 0xFF343434;
    static final int CONTROL = 0xFF282828;
    static final int CONTROL_HOVER = 0xFF363636;
    static final int CONTROL_ACTIVE = 0xFF444444;
    static final int BORDER = 0xFF333333;
    static final int GRID = 0xFF2A2A2A;
    static final int ACCENT = 0xFFE0A15C;
    static final int KEY = 0xFFB4B4B4;
    static final int AXIS_X = 0xFF6C6CD8;
    static final int AXIS_Y = 0xFF72B872;
    static final int AXIS_Z = 0xFFD8956C;

    private static final int[][] COLOURS = {
            {ImGuiCol.Text, TEXT}, {ImGuiCol.TextDisabled, TEXT_DIM},
            {ImGuiCol.WindowBg, WINDOW}, {ImGuiCol.ChildBg, PANEL}, {ImGuiCol.PopupBg, PANEL},
            {ImGuiCol.Border, BORDER},
            {ImGuiCol.FrameBg, CONTROL}, {ImGuiCol.FrameBgHovered, CONTROL_HOVER}, {ImGuiCol.FrameBgActive, CONTROL_ACTIVE},
            {ImGuiCol.TitleBg, WINDOW}, {ImGuiCol.TitleBgActive, PANEL},
            {ImGuiCol.Button, CONTROL}, {ImGuiCol.ButtonHovered, CONTROL_HOVER}, {ImGuiCol.ButtonActive, CONTROL_ACTIVE},
            {ImGuiCol.Header, ROW_SELECTED}, {ImGuiCol.HeaderHovered, CONTROL_HOVER}, {ImGuiCol.HeaderActive, CONTROL_ACTIVE},
            {ImGuiCol.CheckMark, ACCENT}, {ImGuiCol.Separator, BORDER}, {ImGuiCol.TableBorderLight, BORDER},
    };

    static void push() {
        for (int[] colour : COLOURS) ImGui.pushStyleColor(colour[0], colour[1]);
        float unit = ImGui.getFontSize();
        ImGui.pushStyleVar(ImGuiStyleVar.FrameRounding, unit * 0.18f);
        ImGui.pushStyleVar(ImGuiStyleVar.ChildRounding, unit * 0.18f);
        ImGui.pushStyleVar(ImGuiStyleVar.ChildBorderSize, 1f);
        ImGui.pushStyleVar(ImGuiStyleVar.ItemSpacing, unit * 0.35f, unit * 0.25f);
        ImGui.pushStyleVar(ImGuiStyleVar.FramePadding, unit * 0.35f, unit * 0.15f);
    }

    static void pop() {
        ImGui.popStyleVar(5);
        ImGui.popStyleColor(COLOURS.length);
    }
}
