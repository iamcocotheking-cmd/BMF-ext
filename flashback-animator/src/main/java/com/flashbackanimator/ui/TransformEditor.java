package com.flashbackanimator.ui;

import com.flashbackanimator.core.BodyPart;
import com.flashbackanimator.core.Transform;
import imgui.moulberry90.ImGui;
import imgui.moulberry90.flag.ImGuiCol;

/** Position, rotation and scale fields for the selected part. */
final class TransformEditor {
    private static final String[] GROUPS = {"Position", "Rotation", "Scale"};
    private static final String[] AXES = {"X", "Y", "Z"};
    private static final int[] AXIS_COLOURS = {Theme.AXIS_X, Theme.AXIS_Y, Theme.AXIS_Z};
    private static final float[] STEPS = {0.5f, 5f, 0.05f};
    private static final float[] DRAG_SPEEDS = {0.1f, 0.5f, 0.005f};
    private static final String[] FORMATS = {"%.2f px", "%.1f deg", "%.3f x"};

    private final EditorSession session;
    private final float[] field = new float[1];
    private boolean linkScale;

    TransformEditor(EditorSession session) {
        this.session = session;
    }

    void render() {
        BodyPart part = session.selectedPart();
        ImGui.textUnformatted(part.label());
        ImGui.sameLine();
        ImGui.textDisabled(part.isOverlay() ? "relative to " + part.parent().label() : "transform");

        boolean unkeyed = session.data.preview() != null;
        if (unkeyed) {
            ImGui.sameLine();
            ImGui.textDisabled("(unkeyed)");
        }

        for (int group = 0; group < 3; group++) {
            ImGui.pushID(group);
            ImGui.textDisabled(GROUPS[group]);
            ImGui.sameLine();
            if (ImGui.smallButton("Reset")) {
                Transform value = session.shownTransform();
                for (int axis = 0; axis < 3; axis++) {
                    value = value.with(group * 3 + axis, Transform.identityValue(group * 3 + axis));
                }
                session.editTransform(value);
            }
            if (group == 2) {
                ImGui.sameLine();
                if (ImGui.checkbox("Uniform", linkScale)) linkScale = !linkScale;
            }
            for (int axis = 0; axis < 3; axis++) {
                renderChannel(group, axis);
            }
            ImGui.popID();
        }
        ImGui.textDisabled("Double-click to type. Shift = fine steps.");
    }

    private void renderChannel(int group, int axis) {
        int channel = group * 3 + axis;
        ImGui.pushID(axis);

        ImGui.pushStyleColor(ImGuiCol.Text, AXIS_COLOURS[axis]);
        ImGui.textUnformatted(AXES[axis]);
        ImGui.popStyleColor();
        ImGui.sameLine();

        float button = ImGui.getFrameHeight();
        float step = STEPS[group] * (ImGui.getIO().getKeyShift() ? 0.1f : 1f);
        if (ImGui.button("-", button, button)) apply(channel, session.shownTransform().get(channel) - step);
        ImGui.sameLine();

        field[0] = session.shownTransform().get(channel);
        ImGui.setNextItemWidth(Math.max(button * 3, ImGui.getContentRegionAvailX() - button - ImGui.getStyle().getItemSpacingX()));
        boolean changed = ImGui.dragFloat("##value", field, DRAG_SPEEDS[group], 0f, 0f, FORMATS[group]);
        // One drag or typing session is one undo step.
        if (ImGui.isItemActivated()) session.data.beginChange();
        if (changed) apply(channel, field[0]);
        if (ImGui.isItemDeactivated()) session.data.endChange();

        ImGui.sameLine();
        if (ImGui.button("+", button, button)) apply(channel, session.shownTransform().get(channel) + step);
        ImGui.popID();
    }

    private void apply(int channel, float value) {
        Transform current = session.shownTransform();
        Transform next = current.with(channel, value);
        if (linkScale && channel >= Transform.SCALE) {
            for (int c = Transform.SCALE; c < Transform.CHANNELS; c++) next = next.with(c, value);
        }
        if (!next.equals(current)) session.editTransform(next);
    }
}
