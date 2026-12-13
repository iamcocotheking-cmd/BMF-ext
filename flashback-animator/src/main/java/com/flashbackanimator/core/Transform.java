package com.flashbackanimator.core;

import java.util.Arrays;

/**
 * Immutable offset applied to one model part.
 * Channels 0-2: position in model pixels (1/16 block), +Y is up.
 * Channels 3-5: rotation in degrees. Channels 6-8: scale multiplier.
 */
public final class Transform {
    public static final int CHANNELS = 9;
    public static final int POSITION = 0;
    public static final int ROTATION = 3;
    public static final int SCALE = 6;

    public static final float MAX_POSITION = 512f;
    public static final float MAX_ROTATION = 36000f;
    public static final float MIN_SCALE = 0.01f;
    public static final float MAX_SCALE = 10f;

    public static final Transform IDENTITY = new Transform(new float[]{0, 0, 0, 0, 0, 0, 1, 1, 1});

    private final float[] values;

    private Transform(float[] values) {
        this.values = values;
    }

    /** Builds a transform, replacing non-finite input with the identity value and clamping to safe limits. */
    public static Transform of(float[] input) {
        float[] copy = new float[CHANNELS];
        for (int i = 0; i < CHANNELS; i++) {
            copy[i] = sanitize(i, i < input.length ? input[i] : identityValue(i));
        }
        return new Transform(copy);
    }

    public static float identityValue(int channel) {
        return channel >= SCALE ? 1f : 0f;
    }

    public static float sanitize(int channel, float value) {
        if (!Float.isFinite(value)) return identityValue(channel);
        if (channel >= SCALE) return Math.max(MIN_SCALE, Math.min(MAX_SCALE, value));
        float limit = channel >= ROTATION ? MAX_ROTATION : MAX_POSITION;
        return Math.max(-limit, Math.min(limit, value));
    }

    public float get(int channel) {
        return values[channel];
    }

    public Transform with(int channel, float value) {
        float[] copy = values.clone();
        copy[channel] = sanitize(channel, value);
        return new Transform(copy);
    }

    public float[] toArray() {
        return values.clone();
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof Transform t && Arrays.equals(values, t.values);
    }

    @Override
    public int hashCode() {
        return Arrays.hashCode(values);
    }

    @Override
    public String toString() {
        return Arrays.toString(values);
    }
}
