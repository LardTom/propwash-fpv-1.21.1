package de.lardtom.propwash.bp.client;

import de.lardtom.propwash.bp.event.BackportEvent;
import net.minecraft.client.Minecraft;

public final class ClientEvents {
    public static final BackportEvent<Minecraft> TICK_END = new BackportEvent<>();

    private ClientEvents() {
    }
}
