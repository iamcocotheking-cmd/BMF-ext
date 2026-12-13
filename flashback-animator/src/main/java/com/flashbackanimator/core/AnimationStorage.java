package com.flashbackanimator.core;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;

/** Versioned JSON files kept apart from Flashback's own data. See docs/FORMAT.md. */
public final class AnimationStorage {
    public static final int FORMAT_VERSION = 1;
    private static final String PROJECT_FORMAT = "flashback-animator/project";
    private static final String CLIP_FORMAT = "flashback-animator/animation";
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public record LoadResult(AnimationProject project, boolean readOnly, String message) {}

    private final Path root;

    public AnimationStorage(Path root) {
        this.root = root;
    }

    public Path projectPath(UUID replayId) {
        return root.resolve("projects").resolve(replayId + ".json");
    }

    public Path libraryDirectory() {
        return root.resolve("library");
    }

    public LoadResult load(UUID replayId, String replayName) {
        Path path = projectPath(replayId);
        Path backup = path.resolveSibling(path.getFileName() + ".bak");
        String problem = "";
        for (Path candidate : new Path[]{path, backup}) {
            if (!Files.exists(candidate)) continue;
            try {
                JsonObject json = read(candidate);
                if (!PROJECT_FORMAT.equals(json.get("format").getAsString())) {
                    throw new IOException("not an animation project");
                }
                AnimationProject project = readProject(json, replayId, replayName);
                if (json.get("version").getAsInt() > FORMAT_VERSION) {
                    return new LoadResult(project, true, "Made by a newer version: opened read-only");
                }
                return new LoadResult(project, false, candidate.equals(backup) ? "Recovered from backup" : "Loaded");
            } catch (IOException | RuntimeException e) {
                // Keep the damaged file for the user instead of overwriting it on the next save.
                Path aside = candidate.resolveSibling(candidate.getFileName() + ".damaged-" + System.currentTimeMillis());
                try {
                    Files.move(candidate, aside);
                    problem = "Damaged file kept as " + aside.getFileName();
                } catch (IOException moveFailed) {
                    return new LoadResult(new AnimationProject(replayId, replayName), true,
                            "Unreadable project file: saving is disabled");
                }
            }
        }
        return new LoadResult(new AnimationProject(replayId, replayName), false, problem);
    }

    public void save(AnimationProject project) throws IOException {
        JsonObject json = header(PROJECT_FORMAT);
        JsonObject replay = new JsonObject();
        replay.addProperty("id", project.replayId.toString());
        replay.addProperty("name", project.replayName);
        json.add("replay", replay);
        json.addProperty("createdMillis", project.createdMillis);
        json.addProperty("modifiedMillis", project.modifiedMillis);
        JsonArray players = new JsonArray();
        project.players.forEach((id, animation) -> {
            JsonObject player = writeAnimation(animation);
            player.addProperty("uuid", id.toString());
            players.add(player);
        });
        json.add("players", players);
        write(projectPath(project.replayId), json, true);
    }

    /** Saves one player's animation for reuse. @return the file written */
    public Path exportAnimation(String clipName, PlayerAnimation animation) throws IOException {
        JsonObject json = header(CLIP_FORMAT);
        json.add("animation", writeAnimation(animation));
        Path path = libraryDirectory().resolve(safeFileName(clipName) + ".json");
        write(path, json, true);
        return path;
    }

    public PlayerAnimation importAnimation(Path path) throws IOException {
        try {
            JsonObject json = read(path);
            if (!CLIP_FORMAT.equals(json.get("format").getAsString())) throw new IOException("not an animation file");
            if (json.get("version").getAsInt() > FORMAT_VERSION) throw new IOException("made by a newer version");
            return readAnimation(json.getAsJsonObject("animation"));
        } catch (RuntimeException e) {
            throw new IOException("damaged animation file", e);
        }
    }

    public List<Path> listLibrary() {
        if (!Files.isDirectory(libraryDirectory())) return List.of();
        try (Stream<Path> files = Files.list(libraryDirectory())) {
            return files.filter(p -> p.getFileName().toString().endsWith(".json")).sorted().toList();
        } catch (IOException e) {
            return List.of();
        }
    }

    public static String safeFileName(String name) {
        String cleaned = name == null ? "" : name.replaceAll("[^\\p{L}\\p{N} ._-]", "_").strip();
        while (cleaned.startsWith(".")) cleaned = cleaned.substring(1);
        if (cleaned.length() > 80) cleaned = cleaned.substring(0, 80);
        return cleaned.isEmpty() ? "animation" : cleaned;
    }

    private static JsonObject header(String format) {
        JsonObject json = new JsonObject();
        json.addProperty("format", format);
        json.addProperty("version", FORMAT_VERSION);
        return json;
    }

    private static JsonObject read(Path path) throws IOException {
        return JsonParser.parseString(Files.readString(path, StandardCharsets.UTF_8)).getAsJsonObject();
    }

    /** Writes to a temporary file first so a crash cannot leave a half-written project. */
    private static void write(Path path, JsonObject json, boolean backup) throws IOException {
        Files.createDirectories(path.getParent());
        Path temp = path.resolveSibling(path.getFileName() + ".tmp");
        Files.writeString(temp, GSON.toJson(json), StandardCharsets.UTF_8);
        if (backup && Files.exists(path)) {
            Files.copy(path, path.resolveSibling(path.getFileName() + ".bak"), StandardCopyOption.REPLACE_EXISTING);
        }
        try {
            Files.move(temp, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private static AnimationProject readProject(JsonObject json, UUID replayId, String replayName) {
        AnimationProject project = new AnimationProject(replayId, replayName);
        project.createdMillis = json.get("createdMillis").getAsLong();
        project.modifiedMillis = json.get("modifiedMillis").getAsLong();
        for (JsonElement element : json.getAsJsonArray("players")) {
            JsonObject player = element.getAsJsonObject();
            project.players.put(UUID.fromString(player.get("uuid").getAsString()), readAnimation(player));
        }
        return project;
    }

    private static JsonObject writeAnimation(PlayerAnimation animation) {
        JsonObject json = new JsonObject();
        json.addProperty("name", animation.name());
        json.addProperty("enabled", animation.enabled());
        json.addProperty("holdOutsideRange", animation.holdOutsideRange());
        JsonObject tracks = new JsonObject();
        for (Map.Entry<BodyPart, AnimationTrack> entry : animation.tracks().entrySet()) {
            AnimationTrack track = entry.getValue();
            if (track.isDefault()) continue;
            JsonObject trackJson = new JsonObject();
            trackJson.addProperty("enabled", track.enabled());
            trackJson.addProperty("blend", track.blendMode().id());
            JsonArray keyframes = new JsonArray();
            for (Keyframe k : track.keyframes()) {
                JsonObject key = new JsonObject();
                key.addProperty("tick", k.tick());
                key.add("position", triple(k.value(), Transform.POSITION));
                key.add("rotation", triple(k.value(), Transform.ROTATION));
                key.add("scale", triple(k.value(), Transform.SCALE));
                key.addProperty("interpolation", k.interpolation().id());
                key.addProperty("shortestRotation", k.shortestRotation());
                keyframes.add(key);
            }
            trackJson.add("keyframes", keyframes);
            tracks.add(entry.getKey().id(), trackJson);
        }
        json.add("tracks", tracks);
        return json;
    }

    private static PlayerAnimation readAnimation(JsonObject json) {
        PlayerAnimation animation = new PlayerAnimation(json.get("name").getAsString());
        animation.setEnabled(json.get("enabled").getAsBoolean());
        animation.setHoldOutsideRange(json.get("holdOutsideRange").getAsBoolean());
        for (Map.Entry<String, JsonElement> entry : json.getAsJsonObject("tracks").entrySet()) {
            BodyPart part = BodyPart.byId(entry.getKey());
            if (part == null) continue;
            JsonObject trackJson = entry.getValue().getAsJsonObject();
            AnimationTrack track = animation.track(part);
            track.setEnabled(trackJson.get("enabled").getAsBoolean());
            track.setBlendMode(BlendMode.byId(trackJson.get("blend").getAsString()));
            for (JsonElement element : trackJson.getAsJsonArray("keyframes")) {
                JsonObject key = element.getAsJsonObject();
                float[] values = new float[Transform.CHANNELS];
                readTriple(key.getAsJsonArray("position"), values, Transform.POSITION);
                readTriple(key.getAsJsonArray("rotation"), values, Transform.ROTATION);
                readTriple(key.getAsJsonArray("scale"), values, Transform.SCALE);
                track.put(new Keyframe(key.get("tick").getAsInt(), Transform.of(values),
                        Interpolation.byId(key.get("interpolation").getAsString()),
                        key.get("shortestRotation").getAsBoolean()));
            }
        }
        return animation;
    }

    private static JsonArray triple(Transform value, int offset) {
        JsonArray array = new JsonArray();
        for (int i = 0; i < 3; i++) array.add(value.get(offset + i));
        return array;
    }

    private static void readTriple(JsonArray array, float[] out, int offset) {
        List<Float> list = new ArrayList<>();
        array.forEach(e -> list.add(e.getAsFloat()));
        for (int i = 0; i < 3; i++) out[offset + i] = list.get(i);
    }
}
