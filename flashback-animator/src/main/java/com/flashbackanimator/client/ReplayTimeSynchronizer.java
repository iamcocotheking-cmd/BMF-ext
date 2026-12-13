package com.flashbackanimator.client;

import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.editor.ui.ReplayUI;
import com.moulberry.flashback.editor.ui.windows.TimelineWindow;
import com.moulberry.flashback.exporting.ExportJob;
import com.moulberry.flashback.playback.ReplayServer;

/** Reads Flashback's replay clock. The addon never advances time itself. */
public final class ReplayTimeSynchronizer {
    private ReplayTimeSynchronizer() {}

    public static double currentTick() {
        ExportJob export = Flashback.EXPORT_JOB;
        if (export != null && export.isRunning()) {
            // The export job counts from the start of the exported range.
            return export.getSettings().startTick() + export.getCurrentTickDouble();
        }
        ReplayServer server = Flashback.getReplayServer();
        if (server == null) return 0;
        if (!server.replayPaused) return server.getPartialReplayTick();
        // While paused the timeline cursor also follows a drag of Flashback's own playhead.
        return ReplayUI.isActive() ? TimelineWindow.getCursorTick() : server.getReplayTick();
    }
}
