package com.flashbackanimator.client;

import com.flashbackanimator.core.BodyPart;
import com.flashbackanimator.core.PartOverride;
import com.flashbackanimator.core.PoseResolver;
import com.flashbackanimator.ui.EditorSession;
import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.playback.ReplayServer;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Avatar;
import org.slf4j.Logger;

import java.util.Map;
import java.util.UUID;

/** Follows the replay lifecycle and produces each player's pose for the renderer. */
public final class PlayerAnimationController {
    private final EditorSession session;
    private final Logger logger;

    PlayerAnimationController(EditorSession session, Logger logger) {
        this.session = session;
        this.logger = logger;
    }

    void tick() {
        ReplayServer server = Flashback.getReplayServer();
        if (server == null) {
            close();
            return;
        }
        UUID replayId = server.getMetadata().replayIdentifier;
        if (session.data.project() == null || !session.data.project().replayId.equals(replayId)) {
            session.reset();
            session.data.open(replayId, server.getMetadata().name);
            logger.info("Opened animation project for replay {}: {}", replayId, session.data.status());
        }
        session.data.autosave(System.currentTimeMillis());
    }

    void close() {
        if (session.data.project() == null) return;
        session.reset();
        if (!session.data.close()) {
            logger.error("Animation changes were not saved: {}", session.data.status());
        }
    }

    public Map<BodyPart, PartOverride> poseFor(Avatar avatar) {
        // Only ever animate recorded actors inside a replay.
        if (!Flashback.isInReplay() || avatar == Minecraft.getInstance().player) return null;
        boolean exporting = Flashback.isExporting();
        // Unkeyed preview edits and scrub positions must never end up in an exported video.
        if (exporting) session.data.setPreview(null);
        Integer scrub = session.scrubTick();
        double tick = scrub != null && !exporting ? scrub : ReplayTimeSynchronizer.currentTick();
        return PoseResolver.resolve(session.data, avatar.getUUID(), tick);
    }
}
