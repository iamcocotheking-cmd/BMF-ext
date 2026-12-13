package com.flashbackanimator.ui;

import com.flashbackanimator.core.AnimationTrack;
import com.flashbackanimator.core.BodyPart;
import com.flashbackanimator.core.KeyRef;
import com.flashbackanimator.core.Keyframe;
import imgui.moulberry90.ImDrawList;
import imgui.moulberry90.ImGui;
import imgui.moulberry90.flag.ImGuiMouseButton;
import imgui.moulberry90.flag.ImGuiWindowFlags;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Per-part keyframe tracks over replay time. It drives Flashback's playhead and has no clock of its own. */
final class AnimationTimeline {
    private enum Drag { NONE, SCRUB, KEYS, BOX, SCROLL }

    private static final int[] MAJOR_STEPS = {1, 2, 5, 10, 20, 40, 100, 200, 400, 600, 1200, 2400, 6000, 12000, 24000};

    private final EditorSession session;
    private double viewStart = 0;
    private double visibleTicks = 200;
    private int rowScroll = 0;
    private Drag drag = Drag.NONE;
    private float dragStartX;
    private float dragStartY;
    private int moveOffset;
    private double scrollGrab;
    private boolean centreRequested = true;

    // Layout of the current frame, in screen pixels.
    private float left, top, width, height, labelWidth, rulerHeight, rowHeight, scrollHeight;

    AnimationTimeline(EditorSession session) {
        this.session = session;
    }

    void centreOnPlayhead() {
        centreRequested = true;
    }

    void render(float requestedHeight) {
        renderToolbar();
        float childHeight = Math.max(ImGui.getFontSize() * 7, requestedHeight - ImGui.getFrameHeight() - ImGui.getStyle().getItemSpacingY());
        if (ImGui.beginChild("##timeline", 0, childHeight, true, ImGuiWindowFlags.NoScrollbar | ImGuiWindowFlags.NoScrollWithMouse)) {
            renderCanvas();
        }
        ImGui.endChild();
    }

    private void renderToolbar() {
        if (ImGui.button(session.host.isPaused() ? "Play" : "Pause", ImGui.getFontSize() * 3.5f, 0)) {
            session.host.setPaused(!session.host.isPaused());
        }
        ImGui.sameLine();
        if (ImGui.button("<Key")) session.jumpToKeyframe(false);
        ImGui.sameLine();
        if (ImGui.button("Key>")) session.jumpToKeyframe(true);
        ImGui.sameLine();
        if (ImGui.button("Zoom -")) zoom(1.4, viewStart + visibleTicks / 2);
        ImGui.sameLine();
        if (ImGui.button("Zoom +")) zoom(1 / 1.4, viewStart + visibleTicks / 2);
        ImGui.sameLine();
        if (ImGui.button("Fit")) {
            viewStart = 0;
            visibleTicks = Math.max(20, session.host.totalTicks());
        }
        String time = timecode(session.editTick()) + "  tick " + session.editTick();
        AnimationEditorPanel.sameLineIfFits(ImGui.calcTextSize(time).x);
        ImGui.textDisabled(time);
    }

    static String timecode(int tick) {
        return String.format("%02d:%02d.%02d", tick / 1200, tick / 20 % 60, tick % 20);
    }

    private void zoom(double factor, double anchorTick) {
        double maximum = Math.max(40, session.host.totalTicks() * 1.1);
        double next = Math.max(10, Math.min(maximum, visibleTicks * factor));
        viewStart = anchorTick - (anchorTick - viewStart) * (next / visibleTicks);
        visibleTicks = next;
        clampView();
    }

    private void clampView() {
        double maxStart = Math.max(0, session.host.totalTicks() - visibleTicks * 0.9);
        viewStart = Math.max(0, Math.min(maxStart, viewStart));
    }

    private float tickX(double tick) {
        return (float) (left + labelWidth + (tick - viewStart) / visibleTicks * (width - labelWidth));
    }

    private int xTick(float x) {
        return (int) Math.round(viewStart + (x - left - labelWidth) / Math.max(1f, width - labelWidth) * visibleTicks);
    }

    private List<BodyPart> rows() {
        List<BodyPart> rows = new ArrayList<>();
        for (BodyPart part : BodyPart.values()) {
            AnimationTrack track = session.track(part);
            // Overlay rows appear only once used, to keep the timeline uncluttered.
            if (!part.isOverlay() || part == session.selectedPart() || track != null && !track.isEmpty()) rows.add(part);
        }
        return rows;
    }

    private void renderCanvas() {
        float unit = ImGui.getFontSize();
        left = ImGui.getCursorScreenPosX();
        top = ImGui.getCursorScreenPosY();
        width = ImGui.getContentRegionAvailX();
        height = ImGui.getContentRegionAvailY();
        if (width < unit * 8 || height < unit * 3) return;
        labelWidth = unit * 6f;
        rulerHeight = unit * 1.4f;
        rowHeight = unit * 1.3f;
        scrollHeight = unit * 0.6f;

        List<BodyPart> rows = rows();
        int fittingRows = Math.max(1, (int) ((height - rulerHeight - scrollHeight) / rowHeight));
        rowScroll = Math.max(0, Math.min(rows.size() - fittingRows, rowScroll));

        if (centreRequested) {
            viewStart = session.editTick() - visibleTicks * 0.25;
            centreRequested = false;
            clampView();
        } else if (!session.host.isPaused() && drag == Drag.NONE) {
            double now = session.previewTick();
            if (now > viewStart + visibleTicks || now < viewStart) viewStart = Math.max(0, now - visibleTicks * 0.1);
        }

        // The invisible button owns the mouse so dragging in the timeline never moves the window.
        ImGui.invisibleButton("##canvas", width, height);
        boolean hovered = ImGui.isItemHovered();
        float mouseX = ImGui.getMousePosX();
        float mouseY = ImGui.getMousePosY();

        handleWheel(hovered, mouseX);
        // The wheel and a selection change can both alter the row range, so clamp again before using it.
        rows = rows();
        rowScroll = Math.max(0, Math.min(rows.size() - fittingRows, rowScroll));
        handleMouse(rows, fittingRows, ImGui.isItemActivated(), mouseX, mouseY);
        rows = rows();
        rowScroll = Math.max(0, Math.min(rows.size() - fittingRows, rowScroll));
        draw(rows, fittingRows, mouseX, mouseY);
    }

    private void handleWheel(boolean hovered, float mouseX) {
        if (!hovered) return;
        float wheel = ImGui.getIO().getMouseWheel();
        float sideways = ImGui.getIO().getMouseWheelH();
        if (sideways != 0 || wheel != 0 && ImGui.getIO().getKeyShift()) {
            viewStart -= (sideways != 0 ? sideways : wheel) * visibleTicks * 0.1;
            clampView();
        } else if (wheel != 0) {
            if (mouseX < left + labelWidth) rowScroll -= (int) Math.signum(wheel);
            else zoom(wheel > 0 ? 1 / 1.2 : 1.2, xTick(mouseX));
        }
    }

    private KeyRef keyAt(List<BodyPart> rows, int fittingRows, float x, float y) {
        BodyPart part = rowAt(rows, fittingRows, y);
        if (part == null || x < left + labelWidth) return null;
        AnimationTrack track = session.track(part);
        if (track == null) return null;
        KeyRef best = null;
        float bestDistance = ImGui.getFontSize() * 0.45f;
        for (Keyframe k : track.keyframes()) {
            float distance = Math.abs(tickX(k.tick()) - x);
            if (distance <= bestDistance) {
                bestDistance = distance;
                best = new KeyRef(part, k.tick());
            }
        }
        return best;
    }

    private BodyPart rowAt(List<BodyPart> rows, int fittingRows, float y) {
        float offset = y - top - rulerHeight;
        if (offset < 0) return null;
        int index = (int) (offset / rowHeight);
        if (index >= fittingRows || index + rowScroll >= rows.size()) return null;
        return rows.get(index + rowScroll);
    }

    private void handleMouse(List<BodyPart> rows, int fittingRows, boolean pressed, float x, float y) {
        boolean ctrl = session.host.isCtrlDown();
        boolean shift = ImGui.getIO().getKeyShift();
        if (pressed && ImGui.isMouseDown(ImGuiMouseButton.Left)) {
            dragStartX = x;
            dragStartY = y;
            moveOffset = 0;
            if (y >= top + height - scrollHeight) {
                drag = Drag.SCROLL;
                scrollGrab = viewStart;
            } else if (x < left + labelWidth) {
                BodyPart part = rowAt(rows, fittingRows, y);
                if (part != null) session.selectPart(part);
            } else if (y < top + rulerHeight) {
                drag = Drag.SCRUB;
            } else {
                KeyRef key = keyAt(rows, fittingRows, x, y);
                if (key != null) {
                    session.selectPart(key.part());
                    if (ctrl) {
                        if (!session.selection.remove(key)) session.selection.add(key);
                    } else if (shift) {
                        session.selection.add(key);
                    } else if (!session.selection.contains(key)) {
                        session.selection.clear();
                        session.selection.add(key);
                    }
                    if (session.selection.contains(key)) drag = Drag.KEYS;
                } else {
                    BodyPart part = rowAt(rows, fittingRows, y);
                    if (part != null) session.selectPart(part);
                    if (!ctrl && !shift) session.selection.clear();
                    drag = Drag.BOX;
                }
            }
        }

        boolean down = ImGui.isMouseDown(ImGuiMouseButton.Left);
        switch (drag) {
            case SCRUB -> {
                if (down) session.scrub(xTick(x));
                else session.endScrub();
            }
            case KEYS -> {
                float dx = x - dragStartX;
                moveOffset = Math.abs(dx) < 4 ? 0 : (int) Math.round(dx / (width - labelWidth) * visibleTicks);
                int minTick = session.selection.stream().mapToInt(KeyRef::tick).min().orElse(0);
                moveOffset = Math.max(moveOffset, -minTick);
                if (!down) session.moveSelected(moveOffset);
            }
            case BOX -> {
                if (!down) selectBox(rows, fittingRows, x, y);
            }
            case SCROLL -> {
                if (down) {
                    double span = Math.max(session.host.totalTicks(), visibleTicks);
                    viewStart = scrollGrab + (x - dragStartX) / width * span;
                    clampView();
                }
            }
            case NONE -> {
            }
        }

        // Double-click on a key moves the replay there.
        if (ImGui.isItemHovered() && ImGui.isMouseDoubleClicked(ImGuiMouseButton.Left)) {
            KeyRef key = keyAt(rows, fittingRows, x, y);
            if (key != null) session.seek(key.tick());
        }
        if (!down) drag = Drag.NONE;
    }

    private void selectBox(List<BodyPart> rows, int fittingRows, float x, float y) {
        float minX = Math.min(x, dragStartX), maxX = Math.max(x, dragStartX);
        float minY = Math.min(y, dragStartY), maxY = Math.max(y, dragStartY);
        if (maxX - minX < 4 && maxY - minY < 4) return;
        Set<KeyRef> found = new LinkedHashSet<>();
        for (int i = rowScroll; i < Math.min(rows.size(), rowScroll + fittingRows); i++) {
            float centre = top + rulerHeight + (i - rowScroll + 0.5f) * rowHeight;
            AnimationTrack track = session.track(rows.get(i));
            if (track == null || centre < minY - rowHeight / 2 || centre > maxY + rowHeight / 2) continue;
            for (Keyframe k : track.keyframes()) {
                float keyX = tickX(k.tick());
                if (keyX >= minX && keyX <= maxX) found.add(new KeyRef(rows.get(i), k.tick()));
            }
        }
        session.selection.addAll(found);
    }

    private void draw(List<BodyPart> rows, int fittingRows, float mouseX, float mouseY) {
        ImDrawList list = ImGui.getWindowDrawList();
        float unit = ImGui.getFontSize();
        float trackLeft = left + labelWidth;
        float right = left + width;
        float tracksBottom = top + height - scrollHeight;

        list.addRectFilled(left, top, right, top + rulerHeight, Theme.CONTROL);

        int visibleRows = Math.min(fittingRows, rows.size() - rowScroll);
        for (int i = 0; i < visibleRows; i++) {
            BodyPart part = rows.get(i + rowScroll);
            float rowTop = top + rulerHeight + i * rowHeight;
            int background = part == session.selectedPart() ? Theme.ROW_SELECTED : i % 2 == 0 ? Theme.PANEL : Theme.ROW_ALT;
            list.addRectFilled(left, rowTop, right, rowTop + rowHeight, background);
            AnimationTrack track = session.track(part);
            boolean muted = track != null && !track.enabled();
            list.addText(left + unit * (part.isOverlay() ? 0.9f : 0.3f), rowTop + (rowHeight - unit) / 2,
                    muted ? Theme.TEXT_DIM : Theme.TEXT, part.label());
        }

        list.pushClipRect(trackLeft, top, right, tracksBottom, true);
        int step = majorStep(unit * 5.5f);
        for (long tick = (long) Math.floor(viewStart / step) * step; tick <= viewStart + visibleTicks; tick += step) {
            if (tick < 0) continue;
            float x = tickX(tick);
            list.addLine(x, top + rulerHeight, x, tracksBottom, Theme.GRID);
            list.addLine(x, top + rulerHeight * 0.5f, x, top + rulerHeight, Theme.BORDER);
            list.addText(x + 3, top + 1, Theme.TEXT_DIM, timecode((int) tick));
        }
        float endX = tickX(session.host.totalTicks());
        if (endX < right) list.addRectFilled(Math.max(trackLeft, endX), top, right, tracksBottom, 0x60000000);

        float size = unit * 0.32f;
        for (int i = 0; i < visibleRows; i++) {
            BodyPart part = rows.get(i + rowScroll);
            AnimationTrack track = session.track(part);
            if (track == null) continue;
            float y = top + rulerHeight + (i + 0.5f) * rowHeight;
            for (Keyframe k : track.keyframes()) {
                boolean selected = session.selection.contains(new KeyRef(part, k.tick()));
                float x = tickX(k.tick() + (selected && drag == Drag.KEYS ? moveOffset : 0));
                if (x < trackLeft - size || x > right + size) continue;
                int colour = selected ? Theme.ACCENT : track.enabled() ? Theme.KEY : Theme.TEXT_DIM;
                list.addQuadFilled(x, y - size, x + size, y, x, y + size, x - size, y, colour);
            }
        }

        float playhead = tickX(session.previewTick());
        list.addLine(playhead, top, playhead, tracksBottom, Theme.ACCENT, 1.5f);
        list.addTriangleFilled(playhead - size, top, playhead + size, top, playhead, top + size * 1.6f, Theme.ACCENT);

        if (drag == Drag.BOX) {
            list.addRectFilled(dragStartX, dragStartY, mouseX, mouseY, 0x30FFFFFF);
            list.addRect(dragStartX, dragStartY, mouseX, mouseY, 0x90FFFFFF);
        }
        list.popClipRect();

        list.addLine(trackLeft, top, trackLeft, tracksBottom, Theme.BORDER);
        double span = Math.max(session.host.totalTicks(), visibleTicks);
        float thumbLeft = left + (float) (viewStart / span * width);
        float thumbRight = left + (float) (Math.min(span, viewStart + visibleTicks) / span * width);
        list.addRectFilled(left, tracksBottom, right, top + height, Theme.WINDOW);
        list.addRectFilled(thumbLeft, tracksBottom + 1, Math.max(thumbLeft + unit, thumbRight), top + height - 1,
                Theme.CONTROL_ACTIVE, scrollHeight / 2);
    }

    private int majorStep(float minimumPixels) {
        double ticksPerPixel = visibleTicks / Math.max(1f, width - labelWidth);
        for (int step : MAJOR_STEPS) {
            if (step / ticksPerPixel >= minimumPixels) return step;
        }
        return MAJOR_STEPS[MAJOR_STEPS.length - 1];
    }
}
