package com.flashbackanimator;

import com.flashbackanimator.core.*;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.Assert.*;

public class AnimationEngineTest {
    @Rule
    public TemporaryFolder folder = new TemporaryFolder();

    private final UUID replay = UUID.randomUUID();
    private final UUID alice = UUID.randomUUID();
    private final UUID bob = UUID.randomUUID();

    private static Transform rotX(float degrees) {
        return Transform.IDENTITY.with(3, degrees);
    }

    private AnimationDataManager manager() throws IOException {
        AnimationDataManager manager = new AnimationDataManager(new AnimationStorage(folder.newFolder().toPath()));
        manager.open(replay, "test");
        return manager;
    }

    private static AnimationTrack track(Interpolation interpolation, float from, float to) {
        AnimationTrack track = new AnimationTrack();
        track.put(new Keyframe(100, rotX(from), interpolation, true));
        track.put(new Keyframe(200, rotX(to), interpolation, true));
        return track;
    }

    private static float at(AnimationTrack track, double tick) {
        return AnimationInterpolator.sample(track, tick, true).get(3);
    }

    @Test
    public void easingCurves() {
        assertEquals(25, at(track(Interpolation.LINEAR, 0, 100), 125), 1e-4);
        assertEquals(15.625, at(track(Interpolation.SMOOTH, 0, 100), 125), 1e-4);
        assertEquals(6.25, at(track(Interpolation.EASE_IN, 0, 100), 125), 1e-4);
        assertEquals(43.75, at(track(Interpolation.EASE_OUT, 0, 100), 125), 1e-4);
        assertEquals(6.25, at(track(Interpolation.EASE_IN_OUT, 0, 100), 125), 1e-4);
        assertEquals(0, at(track(Interpolation.HOLD, 0, 100), 199.9), 1e-4);
        for (Interpolation i : Interpolation.values()) {
            assertEquals(i.name(), 0, at(track(i, 0, 100), 100), 1e-4);
            assertEquals(i.name(), 100, at(track(i, 0, 100), 200), 1e-4);
        }
    }

    @Test
    public void rotationTakesShortWayUnlessAskedNotTo() {
        AnimationTrack wrapped = track(Interpolation.LINEAR, 170, -170);
        assertEquals(180, at(wrapped, 150), 1e-4);

        AnimationTrack spin = new AnimationTrack();
        spin.put(new Keyframe(0, rotX(0), Interpolation.LINEAR, false));
        spin.put(new Keyframe(20, rotX(360), Interpolation.LINEAR, false));
        assertEquals(180, at(spin, 10), 1e-4);
    }

    @Test
    public void cubicPassesThroughKeysAndIsContinuous() {
        AnimationTrack track = new AnimationTrack();
        int[] ticks = {0, 10, 40, 50};
        float[] values = {0, 30, -20, 10};
        for (int i = 0; i < ticks.length; i++) {
            track.put(new Keyframe(ticks[i], rotX(values[i]), Interpolation.CUBIC, true));
        }
        for (int i = 0; i < ticks.length; i++) assertEquals(values[i], at(track, ticks[i]), 1e-3);
        for (int i = 1; i < ticks.length - 1; i++) {
            double before = (at(track, ticks[i]) - at(track, ticks[i] - 0.001)) / 0.001;
            double after = (at(track, ticks[i] + 0.001) - at(track, ticks[i])) / 0.001;
            assertEquals("velocity at key " + i, before, after, 0.05);
        }
    }

    @Test
    public void outsideRangeFollowsSetting() {
        AnimationTrack track = track(Interpolation.LINEAR, 10, 20);
        assertEquals(10, AnimationInterpolator.sample(track, 0, true).get(3), 1e-4);
        assertEquals(20, AnimationInterpolator.sample(track, 999, true).get(3), 1e-4);
        assertNull(AnimationInterpolator.sample(track, 99.9, false));
        assertNull(AnimationInterpolator.sample(track, 200.1, false));
        assertNotNull(AnimationInterpolator.sample(track, 200, false));
    }

    @Test
    public void unsafeValuesAreClamped() {
        Transform t = Transform.IDENTITY.with(6, 0).with(7, -5).with(8, Float.NaN).with(0, Float.POSITIVE_INFINITY);
        assertEquals(Transform.MIN_SCALE, t.get(6), 0);
        assertEquals(Transform.MIN_SCALE, t.get(7), 0);
        assertEquals(1, t.get(8), 0);
        assertEquals(0, t.get(0), 0);
    }

    @Test
    public void posesStayWithTheirPlayerAndTracksAreIndependent() throws IOException {
        AnimationDataManager m = manager();
        m.setKeyframe(alice, "Alice", BodyPart.HEAD, 0, rotX(10), Interpolation.LINEAR);
        m.setKeyframe(alice, "Alice", BodyPart.HEAD, 20, rotX(30), Interpolation.LINEAR);
        m.setKeyframe(alice, "Alice", BodyPart.RIGHT_ARM, 10, rotX(-90), Interpolation.LINEAR);

        var pose = PoseResolver.resolve(m, alice, 10);
        assertEquals(Set.of(BodyPart.HEAD, BodyPart.RIGHT_ARM), pose.keySet());
        assertEquals(20, pose.get(BodyPart.HEAD).transform().get(3), 1e-4);
        assertNull(PoseResolver.resolve(m, bob, 10));

        // Sampling depends only on the tick, so seek order and playback speed cannot change a pose.
        var later = PoseResolver.resolve(m, alice, 19);
        assertEquals(pose, PoseResolver.resolve(m, alice, 10));
        assertNotEquals(pose, later);

        m.setTrackEnabled(alice, "Alice", BodyPart.HEAD, false);
        assertEquals(Set.of(BodyPart.RIGHT_ARM), PoseResolver.resolve(m, alice, 10).keySet());
        m.setPlayerEnabled(alice, "Alice", false);
        assertNull(PoseResolver.resolve(m, alice, 10));
    }

    @Test
    public void unkeyedPreviewDoesNotStoreData() throws IOException {
        AnimationDataManager m = manager();
        m.setPreview(new AnimationDataManager.Preview(alice, BodyPart.HEAD, 5, rotX(45)));
        assertEquals(45, PoseResolver.resolve(m, alice, 5).get(BodyPart.HEAD).transform().get(3), 0);
        assertNull(PoseResolver.resolve(m, bob, 5));
        assertTrue(m.project().players.isEmpty());
    }

    @Test
    public void moveCopyPasteDuplicateDelete() throws IOException {
        AnimationDataManager m = manager();
        m.setKeyframe(alice, "Alice", BodyPart.LEFT_ARM, 10, rotX(1), Interpolation.LINEAR);
        m.setKeyframe(alice, "Alice", BodyPart.LEFT_ARM, 20, rotX(2), Interpolation.LINEAR);
        KeyRef a = new KeyRef(BodyPart.LEFT_ARM, 10);
        KeyRef b = new KeyRef(BodyPart.LEFT_ARM, 20);

        // Adjacent keys moved together must not overwrite each other.
        Set<KeyRef> moved = m.move(alice, List.of(a, b), 10);
        AnimationTrack arm = m.animation(alice).track(BodyPart.LEFT_ARM);
        assertEquals(2, arm.size());
        assertEquals(1, arm.get(20).value().get(3), 0);
        assertEquals(2, arm.get(30).value().get(3), 0);

        // Cannot be pushed before the start; spacing is kept.
        moved = m.move(alice, moved, -500);
        assertEquals(Set.of(new KeyRef(BodyPart.LEFT_ARM, 0), new KeyRef(BodyPart.LEFT_ARM, 10)), moved);

        m.duplicate(alice, moved, 100);
        assertEquals(4, m.animation(alice).track(BodyPart.LEFT_ARM).size());

        m.copy(alice, moved);
        m.paste(alice, "Alice", BodyPart.RIGHT_ARM, 50);
        assertNotNull(m.animation(alice).track(BodyPart.RIGHT_ARM).get(50));
        assertNotNull(m.animation(alice).track(BodyPart.RIGHT_ARM).get(60));

        m.delete(alice, moved);
        assertEquals(2, m.animation(alice).track(BodyPart.LEFT_ARM).size());
    }

    @Test
    public void undoRedoGroupsGestures() throws IOException {
        AnimationDataManager m = manager();
        m.beginChange();
        for (int i = 1; i <= 30; i++) {
            m.setKeyframe(alice, "Alice", BodyPart.HEAD, 0, rotX(i), Interpolation.LINEAR);
        }
        m.endChange();
        m.setKeyframe(alice, "Alice", BodyPart.HEAD, 5, rotX(99), Interpolation.LINEAR);

        m.undo();
        assertEquals(1, m.animation(alice).track(BodyPart.HEAD).size());
        m.undo();
        assertNull(m.animation(alice));
        assertFalse(m.canUndo());
        m.redo();
        m.redo();
        assertEquals(2, m.animation(alice).track(BodyPart.HEAD).size());
        assertEquals(30, m.animation(alice).track(BodyPart.HEAD).get(0).value().get(3), 0);
    }

    @Test
    public void saveAndReloadKeepsEverything() throws IOException {
        Path root = folder.newFolder().toPath();
        AnimationDataManager m = new AnimationDataManager(new AnimationStorage(root));
        m.open(replay, "My Replay");
        Transform full = Transform.of(new float[]{1, 2, 3, 40, 50, 60, 1.5f, 2, 0.5f});
        m.setKeyframe(alice, "Alice", BodyPart.JACKET, 123, full, Interpolation.CUBIC);
        m.setShortestRotation(alice, List.of(new KeyRef(BodyPart.JACKET, 123)), false);
        m.setBlendMode(alice, "Alice", BodyPart.JACKET, BlendMode.REPLACE);
        m.setHoldOutsideRange(alice, "Alice", false);
        PlayerAnimation expected = m.animation(alice).copy();
        assertTrue(m.close());

        AnimationDataManager reloaded = new AnimationDataManager(new AnimationStorage(root));
        reloaded.open(replay, "My Replay");
        assertEquals(expected, reloaded.animation(alice));
        assertNull(reloaded.animation(bob));
    }

    @Test
    public void autosaveWaitsForIdle() throws IOException {
        AnimationStorage storage = new AnimationStorage(folder.newFolder().toPath());
        AnimationDataManager m = new AnimationDataManager(storage);
        m.open(replay, "test");
        m.setKeyframe(alice, "Alice", BodyPart.HEAD, 0, rotX(1), Interpolation.LINEAR);
        m.autosave(System.currentTimeMillis());
        assertFalse(Files.exists(storage.projectPath(replay)));
        m.autosave(System.currentTimeMillis() + 5000);
        assertTrue(Files.exists(storage.projectPath(replay)));
        assertFalse(m.isDirty());
    }

    @Test
    public void damagedFileIsKeptAndBackupRecovered() throws IOException {
        AnimationStorage storage = new AnimationStorage(folder.newFolder().toPath());
        AnimationDataManager m = new AnimationDataManager(storage);
        m.open(replay, "test");
        m.setKeyframe(alice, "Alice", BodyPart.HEAD, 0, rotX(1), Interpolation.LINEAR);
        m.save();
        m.setKeyframe(alice, "Alice", BodyPart.HEAD, 10, rotX(2), Interpolation.LINEAR);
        m.close();
        Files.writeString(storage.projectPath(replay), "{ truncated");

        AnimationStorage.LoadResult result = storage.load(replay, "test");
        assertEquals("Recovered from backup", result.message());
        assertEquals(1, result.project().players.get(alice).track(BodyPart.HEAD).size());
        try (var files = Files.list(storage.projectPath(replay).getParent())) {
            assertTrue(files.anyMatch(p -> p.getFileName().toString().contains(".damaged-")));
        }
    }

    @Test
    public void newerFormatIsNeverOverwritten() throws IOException {
        AnimationStorage storage = new AnimationStorage(folder.newFolder().toPath());
        AnimationDataManager m = new AnimationDataManager(storage);
        m.open(replay, "test");
        m.setKeyframe(alice, "Alice", BodyPart.HEAD, 0, rotX(1), Interpolation.LINEAR);
        m.close();
        Path path = storage.projectPath(replay);
        String newer = Files.readString(path).replace("\"version\": 1", "\"version\": 2");
        Files.writeString(path, newer);

        m.open(replay, "test");
        m.setKeyframe(alice, "Alice", BodyPart.HEAD, 5, rotX(3), Interpolation.LINEAR);
        assertFalse(m.close());
        assertEquals(newer, Files.readString(path));
    }

    @Test
    public void libraryExportImportShiftsToPlayhead() throws IOException {
        AnimationDataManager m = manager();
        m.setKeyframe(alice, "Alice", BodyPart.HEAD, 100, rotX(1), Interpolation.LINEAR);
        m.setKeyframe(alice, "Alice", BodyPart.BODY, 130, rotX(2), Interpolation.LINEAR);
        Path file = m.storage().exportAnimation("../we ird:name", m.animation(alice));
        assertEquals(m.storage().libraryDirectory(), file.getParent());

        m.importAnimation(bob, "Bob", m.storage().importAnimation(file), 500);
        assertNotNull(m.animation(bob).track(BodyPart.HEAD).get(500));
        assertNotNull(m.animation(bob).track(BodyPart.BODY).get(530));
        assertEquals("Bob", m.animation(bob).name());
        assertNotNull(m.animation(alice).track(BodyPart.HEAD).get(100));
    }
}
