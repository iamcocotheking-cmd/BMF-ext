package com.flashbackanimator.client;

import com.flashbackanimator.ui.EditorHost.PlayerEntry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.Entity;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/** Finds the recorded players. The local player in a replay is the viewer's camera, not a recorded actor. */
public final class ReplayPlayerSelector {
    private ReplayPlayerSelector() {}

    public static List<PlayerEntry> loadedPlayers() {
        Minecraft minecraft = Minecraft.getInstance();
        List<PlayerEntry> players = new ArrayList<>();
        if (minecraft.level == null) return players;
        for (AbstractClientPlayer player : minecraft.level.players()) {
            if (player == minecraft.player) continue;
            players.add(new PlayerEntry(player.getUUID(), player.getGameProfile().name(), true));
        }
        players.sort(Comparator.comparing(PlayerEntry::name, String.CASE_INSENSITIVE_ORDER));
        return players;
    }

    /** The player currently being spectated, or null. */
    public static UUID focusedPlayer() {
        Minecraft minecraft = Minecraft.getInstance();
        Entity camera = minecraft.getCameraEntity();
        return camera instanceof AbstractClientPlayer && camera != minecraft.player ? camera.getUUID() : null;
    }
}
