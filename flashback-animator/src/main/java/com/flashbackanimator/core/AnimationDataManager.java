package com.flashbackanimator.core;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Owns the open project: every edit, undo/redo, clipboard and autosave goes through here.
 * Not thread safe; call from the render thread only.
 */
public final class AnimationDataManager {
    private static final int HISTORY_LIMIT = 200;
    static final long AUTOSAVE_DELAY_MILLIS = 1500;

    /** An edit shown on the model but not stored in a keyframe (auto-key off). */
    public record Preview(UUID playerId, BodyPart part, int tick, Transform value) {}

    private record ClipboardEntry(BodyPart part, Keyframe keyframe) {}

    private final AnimationStorage storage;
    private AnimationProject project;
    private final Deque<Map<UUID, PlayerAnimation>> undo = new ArrayDeque<>();
    private final Deque<Map<UUID, PlayerAnimation>> redo = new ArrayDeque<>();
    private Map<UUID, PlayerAnimation> gestureStart;
    private final List<ClipboardEntry> clipboard = new ArrayList<>();
    private Preview preview;
    private boolean dirty;
    private long lastChangeMillis;
    private String status = "";
    private boolean readOnly;

    public AnimationDataManager(AnimationStorage storage) {
        this.storage = storage;
    }

    public AnimationStorage storage() { return storage; }
    public AnimationProject project() { return project; }
    public Preview preview() { return preview; }
    public void setPreview(Preview preview) { this.preview = preview; }
    public boolean isDirty() { return dirty; }
    public String status() { return status; }

    /** Switches to the project of a replay, saving the previous one first. */
    public void open(UUID replayId, String replayName) {
        if (project != null && project.replayId.equals(replayId)) return;
        close();
        AnimationStorage.LoadResult result = storage.load(replayId, replayName);
        project = result.project();
        readOnly = result.readOnly();
        status = result.message();
    }

    /** @return false when unsaved changes could not be written; {@link #status} says why. */
    public boolean close() {
        if (project == null) return true;
        endChange();
        boolean saved = save();
        project = null;
        undo.clear();
        redo.clear();
        preview = null;
        dirty = false;
        readOnly = false;
        return saved;
    }

    public boolean save() {
        if (project == null || !dirty) return true;
        if (readOnly) {
            status = "Not saved: this file was written by a newer version";
            return false;
        }
        try {
            project.modifiedMillis = System.currentTimeMillis();
            storage.save(project);
            dirty = false;
            status = "Saved";
            return true;
        } catch (IOException e) {
            status = "Save failed: " + e.getMessage();
            lastChangeMillis = System.currentTimeMillis();
            return false;
        }
    }

    /** Call regularly. Saves shortly after the last edit. */
    public void autosave(long nowMillis) {
        if (dirty && !readOnly && gestureStart == null && nowMillis - lastChangeMillis >= AUTOSAVE_DELAY_MILLIS) {
            save();
        }
    }

    public PlayerAnimation animation(UUID playerId) {
        return project == null ? null : project.players.get(playerId);
    }

    private PlayerAnimation createAnimation(UUID playerId, String name) {
        PlayerAnimation animation = project.players.computeIfAbsent(playerId, id -> new PlayerAnimation(name));
        if (name != null && !name.isEmpty()) animation.setName(name);
        return animation;
    }

    private Map<UUID, PlayerAnimation> snapshot() {
        Map<UUID, PlayerAnimation> copy = new LinkedHashMap<>();
        project.players.forEach((id, animation) -> copy.put(id, animation.copy()));
        return copy;
    }

    /** Starts an undo step. Several edits until {@link #endChange} (a drag, say) undo as one. */
    public void beginChange() {
        if (project != null && gestureStart == null) {
            gestureStart = snapshot();
        }
    }

    public void endChange() {
        if (project == null || gestureStart == null) return;
        Map<UUID, PlayerAnimation> before = gestureStart;
        gestureStart = null;
        project.players.values().removeIf(PlayerAnimation::isDefault);
        before.values().removeIf(PlayerAnimation::isDefault);
        if (before.equals(project.players)) return;
        undo.push(before);
        while (undo.size() > HISTORY_LIMIT) undo.removeLast();
        redo.clear();
        touch();
    }

    public boolean inChange() { return gestureStart != null; }

    private void touch() {
        dirty = true;
        lastChangeMillis = System.currentTimeMillis();
    }

    private void edit(Runnable action) {
        if (project == null) return;
        boolean nested = gestureStart != null;
        beginChange();
        action.run();
        if (nested) touch();
        else endChange();
    }

    public boolean canUndo() { return !undo.isEmpty(); }
    public boolean canRedo() { return !redo.isEmpty(); }

    public void undo() { step(undo, redo); }
    public void redo() { step(redo, undo); }

    private void step(Deque<Map<UUID, PlayerAnimation>> from, Deque<Map<UUID, PlayerAnimation>> to) {
        endChange();
        if (project == null || from.isEmpty()) return;
        to.push(snapshot());
        project.players.clear();
        from.pop().forEach((id, animation) -> project.players.put(id, animation.copy()));
        preview = null;
        touch();
    }

    // ---- edits ----

    /** Creates or overwrites the keyframe at a tick, keeping the existing interpolation. */
    public void setKeyframe(UUID player, String name, BodyPart part, int tick, Transform value, Interpolation defaultInterpolation) {
        edit(() -> {
            AnimationTrack track = createAnimation(player, name).track(part);
            Keyframe old = track.get(Math.max(0, tick));
            track.put(old != null ? old.withValue(value) : new Keyframe(tick, value, defaultInterpolation, true));
        });
        if (preview != null && preview.playerId().equals(player) && preview.part() == part) preview = null;
    }

    public void delete(UUID player, Collection<KeyRef> keys) {
        edit(() -> {
            PlayerAnimation animation = animation(player);
            if (animation == null) return;
            for (KeyRef key : keys) {
                AnimationTrack track = animation.existingTrack(key.part());
                if (track != null) track.remove(key.tick());
            }
        });
    }

    /**
     * Shifts keyframes together. The shift is limited so none goes below tick 0, and a moved keyframe
     * replaces an unmoved one it lands on.
     *
     * @return the new references of the moved keyframes
     */
    public Set<KeyRef> move(UUID player, Collection<KeyRef> keys, int offset) {
        Set<KeyRef> result = new LinkedHashSet<>();
        edit(() -> {
            PlayerAnimation animation = animation(player);
            if (animation == null) return;
            List<ClipboardEntry> moving = collect(animation, keys);
            if (moving.isEmpty()) return;
            int minTick = moving.stream().mapToInt(e -> e.keyframe().tick()).min().getAsInt();
            int shift = Math.max(offset, -minTick);
            moving.forEach(e -> animation.track(e.part()).remove(e.keyframe().tick()));
            for (ClipboardEntry e : moving) {
                Keyframe moved = e.keyframe().at(e.keyframe().tick() + shift);
                animation.track(e.part()).put(moved);
                result.add(new KeyRef(e.part(), moved.tick()));
            }
        });
        return result;
    }

    /** Copies keyframes so that the earliest of them lands on {@code atTick}. */
    public Set<KeyRef> duplicate(UUID player, Collection<KeyRef> keys, int atTick) {
        PlayerAnimation animation = animation(player);
        if (animation == null) return Set.of();
        return insert(player, animation.name(), collect(animation, keys), atTick, null);
    }

    public void copy(UUID player, Collection<KeyRef> keys) {
        PlayerAnimation animation = animation(player);
        if (animation == null) return;
        List<ClipboardEntry> entries = collect(animation, keys);
        if (entries.isEmpty()) return;
        clipboard.clear();
        clipboard.addAll(entries);
    }

    public boolean hasClipboard() { return !clipboard.isEmpty(); }

    /**
     * Pastes at a tick. A clipboard taken from a single track goes into {@code targetPart};
     * one spanning several tracks keeps its original parts.
     */
    public Set<KeyRef> paste(UUID player, String name, BodyPart targetPart, int atTick) {
        boolean singleTrack = clipboard.stream().map(ClipboardEntry::part).distinct().count() == 1;
        return insert(player, name, List.copyOf(clipboard), atTick, singleTrack ? targetPart : null);
    }

    private Set<KeyRef> insert(UUID player, String name, List<ClipboardEntry> entries, int atTick, BodyPart targetPart) {
        Set<KeyRef> result = new LinkedHashSet<>();
        if (entries.isEmpty()) return result;
        int origin = entries.stream().mapToInt(e -> e.keyframe().tick()).min().getAsInt();
        edit(() -> {
            PlayerAnimation animation = createAnimation(player, name);
            for (ClipboardEntry e : entries) {
                BodyPart part = targetPart != null ? targetPart : e.part();
                Keyframe placed = e.keyframe().at(Math.max(0, atTick) + e.keyframe().tick() - origin);
                animation.track(part).put(placed);
                result.add(new KeyRef(part, placed.tick()));
            }
        });
        return result;
    }

    private static List<ClipboardEntry> collect(PlayerAnimation animation, Collection<KeyRef> keys) {
        List<ClipboardEntry> out = new ArrayList<>();
        for (KeyRef key : keys) {
            AnimationTrack track = animation.existingTrack(key.part());
            Keyframe keyframe = track == null ? null : track.get(key.tick());
            if (keyframe != null) out.add(new ClipboardEntry(key.part(), keyframe));
        }
        return out;
    }

    public void setInterpolation(UUID player, Collection<KeyRef> keys, Interpolation interpolation) {
        modify(player, keys, k -> k.withInterpolation(interpolation));
    }

    public void setShortestRotation(UUID player, Collection<KeyRef> keys, boolean shortest) {
        modify(player, keys, k -> k.withShortestRotation(shortest));
    }

    private void modify(UUID player, Collection<KeyRef> keys, java.util.function.UnaryOperator<Keyframe> change) {
        edit(() -> {
            PlayerAnimation animation = animation(player);
            if (animation == null) return;
            for (ClipboardEntry e : collect(animation, keys)) {
                animation.track(e.part()).put(change.apply(e.keyframe()));
            }
        });
    }

    public void setTrackEnabled(UUID player, String name, BodyPart part, boolean enabled) {
        edit(() -> createAnimation(player, name).track(part).setEnabled(enabled));
    }

    public void setBlendMode(UUID player, String name, BodyPart part, BlendMode mode) {
        edit(() -> createAnimation(player, name).track(part).setBlendMode(mode));
    }

    public void setPlayerEnabled(UUID player, String name, boolean enabled) {
        edit(() -> createAnimation(player, name).setEnabled(enabled));
    }

    public void setHoldOutsideRange(UUID player, String name, boolean hold) {
        edit(() -> createAnimation(player, name).setHoldOutsideRange(hold));
    }

    public void clearTrack(UUID player, BodyPart part) {
        edit(() -> {
            PlayerAnimation animation = animation(player);
            if (animation != null && animation.existingTrack(part) != null) animation.existingTrack(part).clear();
        });
    }

    public void clearPlayer(UUID player) {
        edit(() -> project.players.remove(player));
    }

    /** Applies a saved animation to a player, shifted so that its first keyframe sits at {@code atTick}. */
    public void importAnimation(UUID player, String name, PlayerAnimation source, int atTick) {
        int origin = source.tracks().values().stream().filter(t -> !t.isEmpty())
                .mapToInt(t -> t.first().tick()).min().orElse(0);
        edit(() -> {
            PlayerAnimation target = new PlayerAnimation(name);
            target.setHoldOutsideRange(source.holdOutsideRange());
            source.tracks().forEach((part, track) -> {
                AnimationTrack copy = target.track(part);
                copy.setEnabled(track.enabled());
                copy.setBlendMode(track.blendMode());
                for (Keyframe k : track.keyframes()) copy.put(k.at(k.tick() - origin + Math.max(0, atTick)));
            });
            project.players.put(player, target);
        });
    }
}
