package com.flashbackanimator.ui;

import com.flashbackanimator.core.AnimationProject;
import com.flashbackanimator.core.AnimationTrack;
import com.flashbackanimator.core.BlendMode;
import com.flashbackanimator.core.BodyPart;
import com.flashbackanimator.core.Interpolation;
import com.flashbackanimator.core.KeyRef;
import com.flashbackanimator.core.Keyframe;
import com.flashbackanimator.core.PlayerAnimation;
import imgui.moulberry90.ImGui;
import imgui.moulberry90.flag.ImGuiCond;
import imgui.moulberry90.flag.ImGuiFocusedFlags;
import imgui.moulberry90.flag.ImGuiKey;
import imgui.moulberry90.flag.ImGuiTableFlags;
import imgui.moulberry90.flag.ImGuiWindowFlags;
import imgui.moulberry90.type.ImBoolean;
import imgui.moulberry90.type.ImString;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * The animator window. It is an ordinary ImGui window inside Flashback's dockspace, so it can be moved,
 * resized or docked next to the existing panels.
 */
public final class AnimationEditorPanel {
    public static final String WINDOW_ID = "Player Animator###FlashbackAnimator";

    private final EditorSession session;
    private final TransformEditor transformEditor;
    private final AnimationTimeline timeline;
    private final ImBoolean open = new ImBoolean(false);
    private final ImString clipName = new ImString(96);
    private boolean focused;
    private String message = "";

    public AnimationEditorPanel(EditorSession session) {
        this.session = session;
        this.transformEditor = new TransformEditor(session);
        this.timeline = new AnimationTimeline(session);
    }

    public boolean isOpen() { return open.get(); }

    /** True while the panel has keyboard focus; Flashback's timeline shortcuts are suppressed then. */
    public boolean hasKeyboardFocus() { return open.get() && focused; }

    public void setOpen(boolean value) {
        if (value && !open.get()) timeline.centreOnPlayhead();
        open.set(value);
        if (!value) closeGestures();
    }

    public void toggle() {
        setOpen(!open.get());
    }

    private void closeGestures() {
        focused = false;
        session.endScrub();
        session.data.endChange();
        session.data.setPreview(null);
        session.data.save();
    }

    /**
     * @param x      preferred first-use rectangle: normally inside the game view, so that Flashback's
     *               timeline and menus stay uncovered. Later positions are remembered by ImGui.
     */
    public void render(float x, float y, float width, float height) {
        if (!open.get()) {
            focused = false;
            return;
        }
        float unit = ImGui.getFontSize();
        ImGui.setNextWindowPos(x, y, ImGuiCond.FirstUseEver);
        ImGui.setNextWindowSize(width, height, ImGuiCond.FirstUseEver);
        ImGui.setNextWindowSizeConstraints(unit * 18, unit * 14, Float.MAX_VALUE, Float.MAX_VALUE);

        Theme.push();
        if (ImGui.begin(WINDOW_ID, open, ImGuiWindowFlags.NoCollapse)) {
            focused = ImGui.isWindowFocused(ImGuiFocusedFlags.RootAndChildWindows);
            if (session.data.project() == null) {
                ImGui.textDisabled("Waiting for a replay...");
            } else {
                session.validate();
                renderContents();
                if (focused) handleShortcuts();
            }
        } else {
            focused = false;
        }
        ImGui.end();
        Theme.pop();

        if (!open.get()) closeGestures();
    }

    private void handleShortcuts() {
        if (ImGui.getIO().getWantTextInput()) return;
        boolean ctrl = session.host.isCtrlDown();
        // WASD are deliberately unused: Flashback hands those keys to camera movement.
        if (ctrl && ImGui.isKeyPressed(ImGuiKey.Z, false)) {
            if (ImGui.getIO().getKeyShift()) session.data.redo();
            else session.data.undo();
        } else if (ctrl && ImGui.isKeyPressed(ImGuiKey.Y, false)) {
            session.data.redo();
        } else if (ctrl && ImGui.isKeyPressed(ImGuiKey.C, false)) {
            session.copySelected();
        } else if (ctrl && ImGui.isKeyPressed(ImGuiKey.V, false)) {
            session.paste();
        } else if (ctrl && ImGui.isKeyPressed(ImGuiKey.B, false)) {
            session.duplicateSelected();
        } else if (ImGui.isKeyPressed(ImGuiKey.K, false)) {
            session.addKeyframe();
        } else if (ImGui.isKeyPressed(ImGuiKey.Delete, false) || ImGui.isKeyPressed(ImGuiKey.Backspace, false)) {
            session.deleteSelected();
        } else if (ImGui.isKeyPressed(ImGuiKey.LeftArrow, true)) {
            session.seek(session.editTick() - (ctrl ? 5 : 1));
        } else if (ImGui.isKeyPressed(ImGuiKey.RightArrow, true)) {
            session.seek(session.editTick() + (ctrl ? 5 : 1));
        }
    }

    private void renderContents() {
        renderHeader();
        if (session.selectedPlayer() == null) {
            ImGui.textDisabled("Choose a player above to start animating.");
            return;
        }

        float unit = ImGui.getFontSize();
        float availableWidth = ImGui.getContentRegionAvailX();
        float availableHeight = ImGui.getContentRegionAvailY();

        if (availableWidth >= unit * 42 && availableHeight >= unit * 26) {
            // Wide layout: hierarchy, transform and keyframe columns above the timeline.
            float topHeight = Math.min(unit * 21, availableHeight - unit * 12);
            if (ImGui.beginTable("##columns", 3, ImGuiTableFlags.SizingStretchProp)) {
                ImGui.tableSetupColumn("parts", 0, 0.8f);
                ImGui.tableSetupColumn("transform", 0, 1.2f);
                ImGui.tableSetupColumn("keyframe", 0, 1.2f);
                ImGui.tableNextColumn();
                section("##parts", topHeight, this::renderHierarchy);
                ImGui.tableNextColumn();
                section("##transform", topHeight, transformEditor::render);
                ImGui.tableNextColumn();
                section("##keyframe", topHeight, () -> {
                    renderKeyframeProperties();
                    ImGui.separator();
                    renderSettings();
                });
                ImGui.endTable();
            }
            timeline.render(ImGui.getContentRegionAvailY());
        } else {
            // Narrow layout (docked at a side): one scrolling column.
            if (ImGui.beginChild("##scroll", 0, 0, false)) {
                section("##parts", unit * 10, this::renderHierarchy);
                timeline.render(unit * 15);
                section("##transform", unit * 19, transformEditor::render);
                section("##keyframe", unit * 12, this::renderKeyframeProperties);
                section("##settings", unit * 18, this::renderSettings);
            }
            ImGui.endChild();
        }
    }

    private static void section(String id, float height, Runnable contents) {
        if (ImGui.beginChild(id, 0, height, true)) contents.run();
        ImGui.endChild();
    }

    /** Loaded players plus animated players that are currently absent from the replay. */
    private List<EditorHost.PlayerEntry> players() {
        List<EditorHost.PlayerEntry> list = new ArrayList<>(session.host.loadedPlayers());
        AnimationProject project = session.data.project();
        project.players.forEach((id, animation) -> {
            if (list.stream().noneMatch(p -> p.id().equals(id))) {
                list.add(new EditorHost.PlayerEntry(id, animation.name(), false));
            }
        });
        return list;
    }

    private static String label(String name, UUID id) {
        return name == null || name.isEmpty() ? id.toString().substring(0, 8) : name;
    }

    private void renderHeader() {
        float unit = ImGui.getFontSize();
        UUID selected = session.selectedPlayer();
        List<EditorHost.PlayerEntry> players = players();
        EditorHost.PlayerEntry current = players.stream().filter(p -> p.id().equals(selected)).findFirst().orElse(null);
        boolean loaded = current != null && current.loaded();

        String shown = selected == null ? "Select player" : label(session.selectedName(), selected);
        if (selected != null && !loaded) shown += " (not loaded)";
        ImGui.setNextItemWidth(unit * 12);
        if (ImGui.beginCombo("##player", shown)) {
            for (EditorHost.PlayerEntry player : players) {
                ImGui.pushID(player.id().toString());
                // The UUID suffix tells apart players or NPCs that share a name.
                String text = label(player.name(), player.id()) + "  " + player.id().toString().substring(0, 4)
                        + (player.loaded() ? "" : "  (not loaded)")
                        + (session.data.animation(player.id()) != null ? "  *" : "");
                if (ImGui.selectable(text, player.id().equals(selected))) session.selectPlayer(player.id(), player.name());
                ImGui.popID();
            }
            if (players.isEmpty()) ImGui.textDisabled("No players loaded");
            ImGui.endCombo();
        }
        sameLineIfFits(unit * 6);
        UUID focusedPlayer = session.host.focusedPlayer();
        ImGui.beginDisabled(focusedPlayer == null);
        if (ImGui.button("Pick viewed")) {
            players.stream().filter(p -> p.id().equals(focusedPlayer)).findFirst()
                    .ifPresent(p -> session.selectPlayer(p.id(), p.name()));
        }
        ImGui.endDisabled();

        sameLineIfFits(unit * 3);
        ImGui.beginDisabled(!session.data.canUndo());
        if (ImGui.button("Undo")) session.data.undo();
        ImGui.endDisabled();
        sameLineIfFits(unit * 3);
        ImGui.beginDisabled(!session.data.canRedo());
        if (ImGui.button("Redo")) session.data.redo();
        ImGui.endDisabled();

        sameLineIfFits(unit * 6);
        if (ImGui.checkbox("Auto-key", session.autoKey)) {
            session.autoKey = !session.autoKey;
            session.data.setPreview(null);
        }
        String status = session.data.isDirty() ? "Unsaved" : session.data.status();
        sameLineIfFits(ImGui.calcTextSize(status).x);
        ImGui.textDisabled(status);
    }

    /** Keeps the next widget on this line only if it will not be cut off, so narrow docks wrap. */
    static void sameLineIfFits(float width) {
        ImGui.sameLine();
        if (ImGui.getContentRegionAvailX() < width) ImGui.newLine();
    }

    private void renderHierarchy() {
        ImGui.textDisabled("Body parts");
        for (BodyPart part : new BodyPart[]{BodyPart.HEAD, BodyPart.BODY, BodyPart.LEFT_ARM,
                BodyPart.RIGHT_ARM, BodyPart.LEFT_LEG, BodyPart.RIGHT_LEG}) {
            renderPartRow(part);
            for (BodyPart child : BodyPart.values()) {
                if (child.parent() == part) renderPartRow(child);
            }
        }
    }

    private void renderPartRow(BodyPart part) {
        ImGui.pushID(part.id());
        AnimationTrack track = session.track(part);
        boolean enabled = track == null || track.enabled();
        if (ImGui.checkbox("##enabled", enabled)) {
            session.data.setTrackEnabled(session.selectedPlayer(), session.selectedName(), part, !enabled);
        }
        ImGui.sameLine();
        String count = track == null || track.isEmpty() ? "" : "  (" + track.size() + ")";
        if (ImGui.selectable((part.isOverlay() ? "    " : "") + part.label() + count, part == session.selectedPart())) {
            session.selectPart(part);
        }
        ImGui.popID();
    }

    private void renderKeyframeProperties() {
        ImGui.textDisabled("Keyframe");
        if (ImGui.button("Add (K)")) session.addKeyframe();
        ImGui.sameLine();
        if (ImGui.button("Delete")) session.deleteSelected();
        ImGui.sameLine();
        if (ImGui.button("Duplicate")) session.duplicateSelected();
        ImGui.setItemTooltip("Copies the selection to the playhead (Ctrl+B)");
        if (ImGui.button("Copy")) session.copySelected();
        ImGui.sameLine();
        ImGui.beginDisabled(!session.data.hasClipboard());
        if (ImGui.button("Paste")) session.paste();
        ImGui.endDisabled();

        List<KeyRef> keys = new ArrayList<>(session.selection);
        if (keys.isEmpty()) {
            KeyRef here = new KeyRef(session.selectedPart(), session.editTick());
            if (session.keyframe(here) != null) keys.add(here);
        }
        // The buttons above (or Undo) may have just removed or moved a selected keyframe.
        keys.removeIf(k -> session.keyframe(k) == null);
        if (keys.isEmpty()) {
            ImGui.textDisabled("No keyframe selected");
            return;
        }

        Keyframe first = session.keyframe(keys.get(0));
        if (keys.size() == 1) {
            ImGui.textUnformatted(keys.get(0).part().label() + " at tick " + first.tick()
                    + " (" + AnimationTimeline.timecode(first.tick()) + ")");
        } else {
            ImGui.textUnformatted(keys.size() + " keyframes selected");
        }
        if (ImGui.button("-1 tick")) move(keys, -1);
        ImGui.sameLine();
        if (ImGui.button("+1 tick")) move(keys, 1);
        ImGui.sameLine();
        if (ImGui.button("Go to")) session.seek(first.tick());

        ImGui.setNextItemWidth(ImGui.getFontSize() * 9);
        if (ImGui.beginCombo("Easing", first.interpolation().label())) {
            for (Interpolation value : Interpolation.values()) {
                if (ImGui.selectable(value.label(), value == first.interpolation())) {
                    session.data.setInterpolation(session.selectedPlayer(), keys, value);
                }
            }
            ImGui.endCombo();
        }
        if (ImGui.checkbox("Shortest rotation", first.shortestRotation())) {
            session.data.setShortestRotation(session.selectedPlayer(), keys, !first.shortestRotation());
        }
        ImGui.setItemTooltip("Off keeps full turns, e.g. 0 to 360 spins once");
    }

    private void move(List<KeyRef> keys, int offset) {
        session.replaceSelection(session.data.move(session.selectedPlayer(), keys, offset));
    }

    private void renderSettings() {
        UUID player = session.selectedPlayer();
        String name = session.selectedName();
        PlayerAnimation animation = session.animation();
        AnimationTrack track = session.track(session.selectedPart());

        ImGui.textDisabled("Animation settings");
        boolean enabled = animation == null || animation.enabled();
        if (ImGui.checkbox("Apply to this player", enabled)) session.data.setPlayerEnabled(player, name, !enabled);
        boolean hold = animation == null || animation.holdOutsideRange();
        if (ImGui.checkbox("Hold pose outside keys", hold)) session.data.setHoldOutsideRange(player, name, !hold);

        BlendMode mode = track == null ? BlendMode.ADD : track.blendMode();
        ImGui.textDisabled(session.selectedPart().label() + " blending");
        ImGui.setNextItemWidth(-1);
        if (ImGui.beginCombo("##blend", mode.label())) {
            for (BlendMode value : BlendMode.values()) {
                if (ImGui.selectable(value.label(), value == mode)) {
                    session.data.setBlendMode(player, name, session.selectedPart(), value);
                }
            }
            ImGui.endCombo();
        }

        ImGui.textDisabled("Easing for new keys");
        ImGui.setNextItemWidth(-1);
        if (ImGui.beginCombo("##defaultEasing", session.defaultInterpolation.label())) {
            for (Interpolation value : Interpolation.values()) {
                if (ImGui.selectable(value.label(), value == session.defaultInterpolation)) {
                    session.defaultInterpolation = value;
                }
            }
            ImGui.endCombo();
        }

        if (ImGui.button("Clear part")) session.data.clearTrack(player, session.selectedPart());
        ImGui.sameLine();
        if (ImGui.button("Clear player")) session.data.clearPlayer(player);
        ImGui.sameLine();
        if (ImGui.button("Save now")) session.data.save();

        renderLibrary(player, name);
    }

    private void renderLibrary(UUID player, String name) {
        ImGui.separator();
        ImGui.textDisabled("Animation library");
        ImGui.setNextItemWidth(ImGui.getFontSize() * 9);
        ImGui.inputText("##clipName", clipName);
        ImGui.sameLine();
        PlayerAnimation animation = session.animation();
        ImGui.beginDisabled(animation == null || !animation.hasKeyframes());
        if (ImGui.button("Export")) {
            try {
                String requested = clipName.get().isBlank() ? label(name, player) : clipName.get();
                message = "Exported " + session.data.storage().exportAnimation(requested, animation).getFileName();
            } catch (IOException e) {
                message = "Export failed: " + e.getMessage();
            }
        }
        ImGui.endDisabled();

        if (ImGui.beginCombo("##library", "Import at playhead...")) {
            for (Path file : session.data.storage().listLibrary()) {
                if (ImGui.selectable(file.getFileName().toString())) {
                    try {
                        session.data.importAnimation(player, name, session.data.storage().importAnimation(file), session.editTick());
                        session.selection.clear();
                        message = "Imported (Undo restores the old animation)";
                    } catch (IOException e) {
                        message = "Import failed: " + e.getMessage();
                    }
                }
            }
            ImGui.endCombo();
        }
        if (!message.isEmpty()) ImGui.textWrapped(message);
    }
}
