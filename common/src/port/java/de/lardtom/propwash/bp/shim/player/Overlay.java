package de.lardtom.propwash.bp.shim.player;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

public final class Overlay {
    private Overlay() {
    }

    public static void show(Player player, Component text) {
        player.displayClientMessage(text, true);
    }
}
