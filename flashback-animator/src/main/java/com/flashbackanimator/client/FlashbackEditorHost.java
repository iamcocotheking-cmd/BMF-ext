package com.flashbackanimator.client;

import com.flashbackanimator.ui.EditorHost;
import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.editor.ui.ReplayUI;
import com.moulberry.flashback.playback.ReplayServer;

import java.util.List;
import java.util.UUID;

/** Connects the editor to the running Flashback replay. */
final class FlashbackEditorHost implements EditorHost {
    @Override
    public List<PlayerEntry> loadedPlayers() {
        return ReplayPlayerSelector.loadedPlayers();
    }

    @Override
    public UUID focusedPlayer() {
        return ReplayPlayerSelector.focusedPlayer();
    }

    @Override
    public double currentTick() {
        return ReplayTimeSynchronizer.currentTick();
    }

    @Override
    public int totalTicks() {
        ReplayServer server = Flashback.getReplayServer();
        return server == null ? 0 : server.getTotalReplayTicks();
    }

    @Override
    public boolean isPaused() {
        ReplayServer server = Flashback.getReplayServer();
        return server == null || server.replayPaused;
    }

    @Override
    public void setPaused(boolean paused) {
        ReplayServer server = Flashback.getReplayServer();
        if (server != null) server.replayPaused = paused;
    }

    @Override
    public void seek(int tick) {
        ReplayServer server = Flashback.getReplayServer();
        if (server != null) server.goToReplayTick(tick);
    }

    @Override
    public boolean isCtrlDown() {
        return ReplayUI.isCtrlOrCmdDown();
    }
}
