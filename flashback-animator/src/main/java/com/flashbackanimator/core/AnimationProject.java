package com.flashbackanimator.core;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Animation data for one replay. */
public final class AnimationProject {
    public final UUID replayId;
    public String replayName;
    public long createdMillis;
    public long modifiedMillis;
    /** Keyed by the player's UUID, which is stable across seeks and sessions. */
    public final Map<UUID, PlayerAnimation> players = new LinkedHashMap<>();

    public AnimationProject(UUID replayId, String replayName) {
        this.replayId = replayId;
        this.replayName = replayName == null ? "" : replayName;
        this.createdMillis = System.currentTimeMillis();
        this.modifiedMillis = this.createdMillis;
    }
}
