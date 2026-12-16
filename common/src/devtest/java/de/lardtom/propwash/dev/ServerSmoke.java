package de.lardtom.propwash.dev;

import de.lardtom.propwash.Constants;
import de.lardtom.propwash.bp.event.ServerEvents;
import de.lardtom.propwash.network.ProtocolVersionPayload;
import de.lardtom.propwash.platform.Services;
import net.minecraft.server.MinecraftServer;
import org.jspecify.annotations.Nullable;

public final class ServerSmoke {
    public static final String PROPERTY = "propwash.serversmoke";
    public static final int RUN_TICKS = 100;
    private static final long WATCHDOG_MILLIS = 5L * 60L * 1000L;
    private static final boolean ENABLED = Boolean.getBoolean(PROPERTY);
    private static int ticksSinceStart = -1;
    private static @Nullable String failure;
    private static volatile boolean finished;

    private ServerSmoke() {
    }

    public static boolean enabled() {
        return ENABLED;
    }

    public static void init() {
        if (!ENABLED) {
            return;
        }
        Constants.LOG.info("[Server-Rauchtest] aktiv ({})", Services.PLATFORM.getPlatformName());
        ServerEvents.STARTED.register(ServerSmoke::onStarted);
        ServerEvents.TICK_END.register(ServerSmoke::onTickEnd);
        Thread watchdog = new Thread(() -> {
            try {
                Thread.sleep(WATCHDOG_MILLIS);
            } catch (InterruptedException e) {
                return;
            }
            if (!finished) {
                Constants.LOG.error("PROPWASH SERVER SMOKE FAIL Watchdog: Server hängt");
                SelfTest.writeResult("FAIL Watchdog: Server hängt (Ticks " + ticksSinceStart + ")");
                Runtime.getRuntime().halt(3);
            }
        }, "Propwash-ServerSmoke-Watchdog");
        watchdog.setDaemon(true);
        watchdog.start();
    }

    private static void onStarted(MinecraftServer server) {
        ticksSinceStart = 0;
        if (!server.isDedicatedServer()) {
            fail("kein dedizierter Server");
            return;
        }
        if (!Services.PLATFORM.isModLoaded(Constants.MOD_ID)) {
            fail("Mod " + Constants.MOD_ID + " nicht geladen");
            return;
        }
        String core = CoreFlightCheck.run();
        if (core != null) {
            fail("Flugmodell: " + core);
            return;
        }
        Constants.LOG.info("[Server-Rauchtest] Flugmodell: {}", CoreFlightCheck.summary());
        String namespaces = NamespaceProbe.check();
        if (namespaces != null) {
            fail("Namensraum-Probe: " + namespaces);
            return;
        }
        Constants.LOG.info("[Server-Rauchtest] Namensraum-Probe: {}", NamespaceProbe.summary());
        String commands = ServerCommandCheck.check(server);
        if (commands != null) {
            fail("Befehle: " + commands);
            return;
        }
        Constants.LOG.info("[Server-Rauchtest] Befehle: {}", ServerCommandCheck.summary());
        String bridge = ServerCreateCheck.check(server);
        if (bridge != null) {
            fail("Create-Bridge: " + bridge);
            return;
        }
        String flight = ServerDroneFlight.start(server);
        if (flight != null) {
            fail("Flug: " + flight);
            return;
        }
        Constants.LOG.info("[Server-Rauchtest] gestartet, {} {}, Netzprotokoll {}, läuft {} Ticks", Constants.MOD_NAME,
                Services.PLATFORM.getModVersion(), ProtocolVersionPayload.localProtocol(), RUN_TICKS);
    }

    private static void onTickEnd(MinecraftServer server) {
        if (ticksSinceStart < 0 || finished) {
            return;
        }
        ticksSinceStart++;
        ServerDroneFlight.tick(ticksSinceStart);
        ServerDispenserCheck.tick(ticksSinceStart, ServerDroneFlight.pilot(), ServerDroneFlight.platform());
        boolean flat = server.getWorldData().isFlatWorld();
        if (flat) {
            ServerBandoCheck.tick(server, ticksSinceStart);
        } else {
            ServerBandoWorldCheck.tick(server, ticksSinceStart);
        }
        String bandos = flat ? ServerBandoCheck.result() : ServerBandoWorldCheck.result();
        ServerJmpCheck.tick(server, ticksSinceStart, ServerDroneFlight.platform());
        ServerCreateCheck.tick(server, ticksSinceStart, ServerDroneFlight.platform());
        String belt = ServerCreateCheck.result();
        if (belt != null && !belt.isEmpty()) {
            fail("Create-Bridge: " + belt);
        }
        String jmp = ServerJmpCheck.result();
        if (jmp != null && !jmp.isEmpty()) {
            fail("JMP: " + jmp);
        }
        if (bandos != null && !bandos.isEmpty()) {
            fail("Bandos: " + bandos);
        }
        if (ticksSinceStart > ServerBandoCheck.RUN_TICK && bandos == null) {
            fail("Bandos: kein Ergebnis");
        }
        String dispenser = ServerDispenserCheck.result();
        if (dispenser != null && !dispenser.isEmpty()) {
            fail("Dispenser: " + dispenser);
        }
        if (ticksSinceStart > ServerDispenserCheck.CHECK_TICK && dispenser == null) {
            fail("Dispenser: kein Ergebnis");
        }
        String flight = ServerDroneFlight.result();
        if (flight != null && !flight.isEmpty()) {
            fail("Flug: " + flight);
        }
        if (ticksSinceStart >= ServerDroneFlight.LIMIT_TICKS && flight == null) {
            fail("Flug: kein Ergebnis nach " + ticksSinceStart + " Ticks");
        }
        if ((ticksSinceStart < RUN_TICKS || flight == null || jmp == null || belt == null) && failure == null) {
            return;
        }
        finished = true;
        String result = failure == null ? "PASS dedizierter Server, " + ticksSinceStart + " Ticks" : "FAIL " + failure;
        if (failure == null) {
            Constants.LOG.info("PROPWASH SERVER SMOKE {} ({})", result, Services.PLATFORM.getPlatformName());
        } else {
            Constants.LOG.error("PROPWASH SERVER SMOKE {} ({})", result, Services.PLATFORM.getPlatformName());
        }
        SelfTest.writeResult(result);
        server.halt(false);
    }

    private static void fail(String message) {
        if (failure == null) {
            failure = message;
        }
        Constants.LOG.error("[Server-Rauchtest] {}", message);
    }
}
