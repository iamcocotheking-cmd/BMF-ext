package com.flashbackanimator.core;

import java.util.Objects;

/**
 * @param tick             absolute replay tick
 * @param shortestRotation rotate the short way round to the next keyframe; false keeps full turns
 */
public record Keyframe(int tick, Transform value, Interpolation interpolation, boolean shortestRotation) {
    public Keyframe {
        tick = Math.max(0, tick);
        Objects.requireNonNull(value);
        Objects.requireNonNull(interpolation);
    }

    public Keyframe at(int newTick) {
        return new Keyframe(newTick, value, interpolation, shortestRotation);
    }

    public Keyframe withValue(Transform newValue) {
        return new Keyframe(tick, newValue, interpolation, shortestRotation);
    }

    public Keyframe withInterpolation(Interpolation newInterpolation) {
        return new Keyframe(tick, value, newInterpolation, shortestRotation);
    }

    public Keyframe withShortestRotation(boolean shortest) {
        return new Keyframe(tick, value, interpolation, shortest);
    }
}
