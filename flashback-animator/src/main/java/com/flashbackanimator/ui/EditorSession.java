package com.flashbackanimator.ui;

import com.flashbackanimator.core.AnimationDataManager;
import com.flashbackanimator.core.AnimationTrack;
import com.flashbackanimator.core.BodyPart;
import com.flashbackanimator.core.Interpolation;
import com.flashbackanimator.core.KeyRef;
import com.flashbackanimator.core.Keyframe;
import com.flashbackanimator.core.PlayerAnimation;
import com.flashbackanimator.core.AnimationInterpolator;
import com.flashbackanimator.core.Transform;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

/** Editor state that survives closing the panel: selection, scrub position and the editing commands. */
public final class EditorSession {
    public final AnimationDataManager data;
    public final EditorHost host;

    private UUID selectedPlayer;
    private String selectedName = "";
    private BodyPart selectedPart = BodyPart.HEAD;
    public final Set<KeyRef> selection = new LinkedHashSet<>();
    private Integer scrubTick;
    public boolean autoKey = true;
    public Interpolation defaultInterpolation = Interpolation.SMOOTH;

    public EditorSession(AnimationDataManager data, EditorHost host) {
        this.data = data;
        this.host = host;
    }

    public UUID selectedPlayer() { return selectedPlayer; }
    public String selectedName() { return selectedName; }
    public BodyPart selectedPart() { return selectedPart; }
    public Integer scrubTick() { return scrubTick; }

    public void selectPlayer(UUID id, String name) {
        data.endChange();
        if (id == null || !id.equals(selectedPlayer)) {
            selection.clear();
            data.setPreview(null);
        }
        selectedPlayer = id;
        selectedName = name == null ? "" : name;
    }

    public void selectPart(BodyPart part) {
        if (part != selectedPart) {
            data.endChange();
            data.setPreview(null);
        }
        selectedPart = part;
    }

    public void reset() {
        selectPlayer(null, "");
        scrubTick = null;
    }

    /** The tick that edits apply to: the scrub position while dragging, otherwise the replay time. */
    public double previewTick() {
        return scrubTick != null ? scrubTick : host.currentTick();
    }

    public int editTick() {
        return (int) Math.max(0, Math.floor(previewTick()));
    }

    /** Previews a time while dragging. Backward seeks wait for release because Flashback has to rebuild the world. */
    public void scrub(int tick) {
        int clamped = Math.max(0, Math.min(host.totalTicks(), tick));
        scrubTick = clamped;
        host.setPaused(true);
        if (clamped > host.currentTick()) host.seek(clamped);
    }

    public void endScrub() {
        if (scrubTick != null) {
            host.seek(scrubTick);
            scrubTick = null;
        }
    }

    public void seek(int tick) {
        host.seek(Math.max(0, Math.min(host.totalTicks(), tick)));
    }

    /** Drops stale selection and preview. Call once per frame. */
    public void validate() {
        AnimationDataManager.Preview preview = data.preview();
        if (preview != null && preview.tick() != editTick()) data.setPreview(null);
        selection.removeIf(key -> keyframe(key) == null);
    }

    public PlayerAnimation animation() {
        return selectedPlayer == null ? null : data.animation(selectedPlayer);
    }

    public AnimationTrack track(BodyPart part) {
        PlayerAnimation animation = animation();
        return animation == null ? null : animation.existingTrack(part);
    }

    public Keyframe keyframe(KeyRef key) {
        AnimationTrack track = track(key.part());
        return track == null ? null : track.get(key.tick());
    }

    /** What the transform fields show for the selected part at the edit time. */
    public Transform shownTransform() {
        AnimationDataManager.Preview preview = data.preview();
        if (preview != null && preview.playerId().equals(selectedPlayer) && preview.part() == selectedPart) {
            return preview.value();
        }
        PlayerAnimation animation = animation();
        boolean hold = animation == null || animation.holdOutsideRange();
        Transform sampled = AnimationInterpolator.sample(track(selectedPart), editTick(), hold);
        return sampled == null ? Transform.IDENTITY : sampled;
    }

    /** Applies an edited value: stored in a keyframe with auto-key on, otherwise only previewed. */
    public void editTransform(Transform value) {
        if (selectedPlayer == null) return;
        if (!host.isPaused()) host.setPaused(true);
        if (autoKey) {
            data.setKeyframe(selectedPlayer, selectedName, selectedPart, editTick(), value, defaultInterpolation);
        } else {
            data.setPreview(new AnimationDataManager.Preview(selectedPlayer, selectedPart, editTick(), value));
        }
    }

    public void addKeyframe() {
        if (selectedPlayer == null) return;
        int tick = editTick();
        data.setKeyframe(selectedPlayer, selectedName, selectedPart, tick, shownTransform(), defaultInterpolation);
        selection.clear();
        selection.add(new KeyRef(selectedPart, tick));
    }

    /** The selection, or the selected part's keyframe at the playhead when nothing is selected. */
    private Set<KeyRef> targets() {
        if (!selection.isEmpty()) return new LinkedHashSet<>(selection);
        KeyRef here = new KeyRef(selectedPart, editTick());
        return keyframe(here) == null ? Set.of() : Set.of(here);
    }

    public void deleteSelected() {
        if (selectedPlayer == null) return;
        data.delete(selectedPlayer, targets());
        selection.clear();
    }

    public void copySelected() {
        if (selectedPlayer != null) data.copy(selectedPlayer, targets());
    }

    public void paste() {
        if (selectedPlayer == null || !data.hasClipboard()) return;
        replaceSelection(data.paste(selectedPlayer, selectedName, selectedPart, editTick()));
    }

    public void duplicateSelected() {
        if (selectedPlayer == null) return;
        replaceSelection(data.duplicate(selectedPlayer, targets(), editTick()));
    }

    public void moveSelected(int offset) {
        if (selectedPlayer == null || offset == 0) return;
        replaceSelection(data.move(selectedPlayer, selection, offset));
    }

    public void replaceSelection(Set<KeyRef> keys) {
        selection.clear();
        selection.addAll(keys);
    }

    /** Seeks to the neighbouring keyframe of any track of the selected player. */
    public void jumpToKeyframe(boolean forward) {
        PlayerAnimation animation = animation();
        if (animation == null) return;
        int now = editTick();
        int best = -1;
        for (AnimationTrack track : animation.tracks().values()) {
            Keyframe k = forward ? track.higher(now) : track.lower(now);
            if (k == null) continue;
            if (best < 0 || (forward ? k.tick() < best : k.tick() > best)) best = k.tick();
        }
        if (best >= 0) seek(best);
    }
}
