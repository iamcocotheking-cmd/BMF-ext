package com.flashbackanimator.ui;

import java.util.List;
import java.util.UUID;

/** Everything the editor needs from the game. Keeping it small lets the UI run and be tested without Minecraft. */
public interface EditorHost {
    record PlayerEntry(UUID id, String name, boolean loaded) {}

    /** Players currently present in the replay. */
    List<PlayerEntry> loadedPlayers();

    /** The player being spectated or looked at, or null. */
    UUID focusedPlayer();

    /** Replay time as shown by Flashback, including a playhead drag in its own timeline. */
    double currentTick();

    int totalTicks();

    boolean isPaused();

    void setPaused(boolean paused);

    /** Asks Flashback to jump to a tick. */
    void seek(int tick);

    boolean isCtrlDown();
}
