package com.flashbackanimator.core;

import java.util.Collection;
import java.util.Collections;
import java.util.Map;
import java.util.TreeMap;

/** Keyframes of one body part, at most one per tick. */
public final class AnimationTrack {
    private final TreeMap<Integer, Keyframe> keyframes = new TreeMap<>();
    private boolean enabled = true;
    private BlendMode blendMode = BlendMode.ADD;

    public boolean enabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public BlendMode blendMode() { return blendMode; }
    public void setBlendMode(BlendMode blendMode) { this.blendMode = blendMode; }

    public boolean isEmpty() { return keyframes.isEmpty(); }
    public int size() { return keyframes.size(); }
    public Keyframe get(int tick) { return keyframes.get(tick); }
    public void put(Keyframe keyframe) { keyframes.put(keyframe.tick(), keyframe); }
    public Keyframe remove(int tick) { return keyframes.remove(tick); }
    public void clear() { keyframes.clear(); }

    public Collection<Keyframe> keyframes() {
        return Collections.unmodifiableCollection(keyframes.values());
    }

    public Keyframe floor(double tick) {
        return value(keyframes.floorEntry((int) Math.floor(tick)));
    }

    public Keyframe higher(int tick) {
        return value(keyframes.higherEntry(tick));
    }

    public Keyframe lower(int tick) {
        return value(keyframes.lowerEntry(tick));
    }

    public Keyframe first() {
        return value(keyframes.firstEntry());
    }

    public Keyframe last() {
        return value(keyframes.lastEntry());
    }

    private static Keyframe value(Map.Entry<Integer, Keyframe> entry) {
        return entry == null ? null : entry.getValue();
    }

    public AnimationTrack copy() {
        AnimationTrack copy = new AnimationTrack();
        copy.keyframes.putAll(keyframes);
        copy.enabled = enabled;
        copy.blendMode = blendMode;
        return copy;
    }

    /** True when there is nothing worth saving. */
    public boolean isDefault() {
        return keyframes.isEmpty() && enabled && blendMode == BlendMode.ADD;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof AnimationTrack t && enabled == t.enabled && blendMode == t.blendMode && keyframes.equals(t.keyframes);
    }

    @Override
    public int hashCode() {
        return keyframes.hashCode();
    }
}
