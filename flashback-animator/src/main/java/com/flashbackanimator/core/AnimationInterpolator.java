package com.flashbackanimator.core;

/** Pure sampling of a track at a fractional replay tick. Stateless, so seeking and speed changes need no handling. */
public final class AnimationInterpolator {
    private AnimationInterpolator() {}

    /** @return the sampled transform, or null when the track has no effect at this time. */
    public static Transform sample(AnimationTrack track, double tick, boolean holdOutsideRange) {
        if (track == null || track.isEmpty()) return null;

        Keyframe first = track.first();
        Keyframe last = track.last();
        if (tick < first.tick()) return holdOutsideRange ? first.value() : null;
        if (tick >= last.tick()) {
            return holdOutsideRange || tick == last.tick() ? last.value() : null;
        }

        Keyframe a = track.floor(tick);
        Keyframe b = track.higher(a.tick());
        double u = (tick - a.tick()) / (b.tick() - a.tick());

        float[] out = new float[Transform.CHANNELS];
        if (a.interpolation() == Interpolation.CUBIC) {
            Keyframe before = track.lower(a.tick());
            Keyframe after = track.higher(b.tick());
            for (int c = 0; c < out.length; c++) {
                out[c] = (float) spline(before, a, b, after, c, u);
            }
        } else {
            double eased = a.interpolation().ease(u);
            for (int c = 0; c < out.length; c++) {
                double from = a.value().get(c);
                out[c] = (float) (from + delta(a, b, c) * eased);
            }
        }
        return Transform.of(out);
    }

    /** Change in one channel from a to b, taking the short way round for rotations if requested. */
    static double delta(Keyframe from, Keyframe to, int channel) {
        double d = to.value().get(channel) - from.value().get(channel);
        boolean rotation = channel >= Transform.ROTATION && channel < Transform.SCALE;
        if (rotation && from.shortestRotation()) {
            d = wrapDegrees(d);
        }
        return d;
    }

    public static double wrapDegrees(double degrees) {
        double d = degrees % 360.0;
        if (d >= 180.0) d -= 360.0;
        if (d < -180.0) d += 360.0;
        return d;
    }

    /** Cubic Hermite with Catmull-Rom tangents that respect uneven keyframe spacing. */
    private static double spline(Keyframe before, Keyframe a, Keyframe b, Keyframe after, int c, double u) {
        double p1 = a.value().get(c);
        double p2 = p1 + delta(a, b, c);
        double span = b.tick() - a.tick();

        double m1 = before == null
                ? p2 - p1
                : (p2 - (p1 - delta(before, a, c))) / (b.tick() - before.tick()) * span;
        double m2 = after == null
                ? p2 - p1
                : ((p2 + delta(b, after, c)) - p1) / (after.tick() - a.tick()) * span;

        double u2 = u * u;
        double u3 = u2 * u;
        return (2 * u3 - 3 * u2 + 1) * p1 + (u3 - 2 * u2 + u) * m1 + (-2 * u3 + 3 * u2) * p2 + (u3 - u2) * m2;
    }
}
