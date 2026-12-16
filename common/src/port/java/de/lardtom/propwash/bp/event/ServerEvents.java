package de.lardtom.propwash.bp.event;

import net.minecraft.server.MinecraftServer;

public final class ServerEvents {
    public static final BackportEvent<MinecraftServer> STARTED = new BackportEvent<>();
    public static final BackportEvent<MinecraftServer> TICK_END = new BackportEvent<>();

    private ServerEvents() {
    }
}
