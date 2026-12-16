package de.lardtom.propwash.dev;

public final class DevBootstrap {
    private DevBootstrap() {
    }

    public static void init() {
        NamespaceProbe.register();
        ServerSmoke.init();
        ServerCreateCheck.applyConfig();
    }
}
