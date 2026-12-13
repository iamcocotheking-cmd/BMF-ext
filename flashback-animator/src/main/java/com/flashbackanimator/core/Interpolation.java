package com.flashbackanimator.core;

/** How a keyframe blends towards the next one. */
public enum Interpolation {
    LINEAR("linear", "Linear"),
    SMOOTH("smooth", "Smooth"),
    EASE_IN("ease_in", "Ease In"),
    EASE_OUT("ease_out", "Ease Out"),
    EASE_IN_OUT("ease_in_out", "Ease In-Out"),
    CUBIC("cubic", "Cubic (spline)"),
    HOLD("hold", "Hold");

    private final String id;
    private final String label;

    Interpolation(String id, String label) {
        this.id = id;
        this.label = label;
    }

    public String id() { return id; }
    public String label() { return label; }

    public static Interpolation byId(String id) {
        for (Interpolation value : values()) {
            if (value.id.equals(id)) return value;
        }
        return LINEAR;
    }

    /** Easing curve for u in [0,1]. CUBIC is handled as a spline by the interpolator. */
    public double ease(double u) {
        return switch (this) {
            case LINEAR, CUBIC -> u;
            case SMOOTH -> u * u * (3 - 2 * u);
            case EASE_IN -> u * u;
            case EASE_OUT -> 1 - (1 - u) * (1 - u);
            case EASE_IN_OUT -> u < 0.5 ? 4 * u * u * u : 1 - Math.pow(-2 * u + 2, 3) / 2;
            case HOLD -> 0;
        };
    }
}
