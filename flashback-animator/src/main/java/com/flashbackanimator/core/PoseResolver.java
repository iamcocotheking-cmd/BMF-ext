package com.flashbackanimator.core;

import java.util.EnumMap;
import java.util.Map;
import java.util.UUID;

/** Turns project data plus any unkeyed preview edit into the pose of one player at one time. */
public final class PoseResolver {
    private PoseResolver() {}

    /** @return null when the player should render exactly as recorded. */
    public static Map<BodyPart, PartOverride> resolve(AnimationDataManager data, UUID playerId, double tick) {
        AnimationProject project = data.project();
        if (project == null) return null;

        PlayerAnimation animation = project.players.get(playerId);
        if (animation != null && !animation.enabled()) return null;

        EnumMap<BodyPart, PartOverride> pose = new EnumMap<>(BodyPart.class);
        if (animation != null) {
            animation.tracks().forEach((part, track) -> {
                if (!track.enabled()) return;
                Transform value = AnimationInterpolator.sample(track, tick, animation.holdOutsideRange());
                if (value != null) pose.put(part, new PartOverride(value, track.blendMode()));
            });
        }

        AnimationDataManager.Preview preview = data.preview();
        if (preview != null && preview.playerId().equals(playerId)) {
            AnimationTrack track = animation == null ? null : animation.existingTrack(preview.part());
            BlendMode mode = track == null ? BlendMode.ADD : track.blendMode();
            pose.put(preview.part(), new PartOverride(preview.value(), mode));
        }

        return pose.isEmpty() ? null : pose;
    }
}
