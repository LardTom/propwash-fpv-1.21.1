package de.lardtom.propwash.zone.client;

import de.lardtom.propwash.zone.ZoneRelease;

public final class ClientZones {
    public static final ClientZones INSTANCE = new ClientZones();

    private ClientZones() {
    }

    public ZoneRelease release() {
        return ZoneRelease.DEFAULT;
    }

    public int version() {
        return 0;
    }
}
