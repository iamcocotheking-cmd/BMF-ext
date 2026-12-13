package com.flashbackanimator.core;

import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

/** All animation belonging to one replay player. */
public final class PlayerAnimation {
    private String name;
    private boolean enabled = true;
    private boolean holdOutsideRange = true;
    private final EnumMap<BodyPart, AnimationTrack> tracks = new EnumMap<>(BodyPart.class);

    public PlayerAnimation(String name) {
        this.name = name == null ? "" : name;
    }

    public String name() { return name; }
    public void setName(String name) { this.name = name == null ? "" : name; }
    public boolean enabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }

    /** When true the first and last pose persist before and after the keyframed range. */
    public boolean holdOutsideRange() { return holdOutsideRange; }
    public void setHoldOutsideRange(boolean hold) { this.holdOutsideRange = hold; }

    public AnimationTrack track(BodyPart part) {
        return tracks.computeIfAbsent(part, p -> new AnimationTrack());
    }

    public AnimationTrack existingTrack(BodyPart part) {
        return tracks.get(part);
    }

    public Map<BodyPart, AnimationTrack> tracks() { return tracks; }

    public boolean hasKeyframes() {
        return tracks.values().stream().anyMatch(t -> !t.isEmpty());
    }

    public boolean isDefault() {
        return enabled && holdOutsideRange && tracks.values().stream().allMatch(AnimationTrack::isDefault);
    }

    public PlayerAnimation copy() {
        PlayerAnimation copy = new PlayerAnimation(name);
        copy.enabled = enabled;
        copy.holdOutsideRange = holdOutsideRange;
        tracks.forEach((part, track) -> copy.tracks.put(part, track.copy()));
        return copy;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof PlayerAnimation p && enabled == p.enabled && holdOutsideRange == p.holdOutsideRange
                && name.equals(p.name) && tracks.equals(p.tracks);
    }

    @Override
    public int hashCode() {
        return Objects.hash(name, tracks);
    }
}
