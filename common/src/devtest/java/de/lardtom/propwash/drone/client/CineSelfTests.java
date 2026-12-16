package de.lardtom.propwash.drone.client;

import de.lardtom.camdrones.integration.CamControl;
import de.lardtom.camdrones.integration.NavAssist;
import de.lardtom.camdrones.integration.NavStatus;
import de.lardtom.camdrones.logic.nav.NavLogic;
import de.lardtom.camdrones.logic.nav.NavOutput;
import de.lardtom.camdrones.part.CamPresets;
import de.lardtom.propwash.accessory.client.AddonFlightClient;
import de.lardtom.propwash.api.flight.FlightAssist;
import de.lardtom.propwash.apiimpl.BuildAccessImpl;
import de.lardtom.propwash.dev.SelfTest;
import de.lardtom.propwash.dev.SelfTest.StepResult;
import de.lardtom.propwash.drone.QuadcopterEntity;
import de.lardtom.propwash.input.DeviceProfile;
import de.lardtom.propwash.input.InputConfig;
import de.lardtom.propwash.input.SwitchAssignment;
import de.lardtom.propwash.input.client.InputSelfTests;
import de.lardtom.propwash.input.client.SimulatedGlfw;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Locale;
import java.util.Optional;

public final class CineSelfTests {
    private static final String RADIO_GUID = "0300000009120000544f000000020000";
    private static final int THROTTLE_AXIS = 2;
    private static final int NORMAL_BUTTON = 10;
    private static final int CINE_BUTTON = 11;
    private static final int SPORT_BUTTON = 12;
    private static final double STOPPED_SPEED = 0.25;
    private static final double HOLD_LIMIT = 1.0;
    private static final int HOLD_TICKS = 100;
    private static final int TRACK_TICKS = 10;
    private static final int COMPASS_ATTEMPTS = 4;
    private static SimulatedGlfw.@Nullable Pad radio;

    private CineSelfTests() {
    }

    public static void register() {
        SelfTest.step("kino: Kino fliegt N, C und S über Funken-Schalter und hält die Position", 20 * 240, ctx -> {
            MinecraftServer server = ctx.server();
            if (server == null) {
                return StepResult.fail("kein integrierter Server");
            }
            StepResult result = run(ctx, server);
            if (result.status() == SelfTest.Status.FAIL) {
                finish(server);
            }
            return result;
        });
    }

    private static StepResult run(SelfTest.StepContext ctx, MinecraftServer server) {
        if (ctx.tick() == 0) {
            PilotSelfTests.reset();
            radio = InputSelfTests.plugRadio();
            server.execute(() -> PilotSelfTests.spawnAndBind(server, BuildAccessImpl.requireBuild(CamPresets.CINE.build())));
            return StepResult.pending();
        }
        if ("respawn".equals(ctx.state().get("phase"))) {
            if (ctx.tick() < (int) ctx.state().get("since") + 10) {
                return StepResult.pending();
            }
            PilotSelfTests.reset();
            server.execute(() -> PilotSelfTests.spawnAndBind(server, BuildAccessImpl.requireBuild(CamPresets.CINE.build())));
            ctx.state().put("phase", "arm");
            ctx.state().put("since", ctx.tick());
            ctx.state().put("sessionFrom", ctx.tick());
            return StepResult.pending();
        }
        String started = PilotSelfTests.started();
        if (started == null) {
            return StepResult.pending();
        }
        if (!started.equals("STARTED")) {
            return StepResult.fail("DronePiloting.tryStart: " + started);
        }
        SimulatedGlfw.Pad tx = radio;
        QuadcopterEntity drone = PilotSession.INSTANCE.drone();
        if (tx == null || !PilotSession.INSTANCE.isActive() || drone == null || drone.getId() != PilotSelfTests.droneId()) {
            return ctx.tick() < (int) ctx.state().getOrDefault("sessionFrom", 0) + 200 ? StepResult.pending()
                    : StepResult.fail("Sitzung mit der Kino startet nicht");
        }
        Object phase = ctx.state().getOrDefault("phase", "bind");
        switch ((String) phase) {
            case "bind" -> {
                InputConfig config = InputConfig.get();
                DeviceProfile profile = config.profile(RADIO_GUID);
                if (profile == null) {
                    return StepResult.pending();
                }
                profile.setAddonBinding(CamControl.MODE_NORMAL.id(), SwitchAssignment.button(NORMAL_BUTTON, false));
                profile.setAddonBinding(CamControl.MODE_CINE.id(), SwitchAssignment.button(CINE_BUTTON, false));
                profile.setAddonBinding(CamControl.MODE_SPORT.id(), SwitchAssignment.button(SPORT_BUTTON, false));
                InputConfig.commit(config);
                tx.buttons[NORMAL_BUTTON] = 1;
                ctx.state().put("phase", "arm");
                ctx.state().put("since", ctx.tick());
            }
            case "arm" -> {
                if (ctx.tick() < (int) ctx.state().get("since") + 10) {
                    return StepResult.pending();
                }
                tx.axes[InputSelfTests.armAxis()] = 1.0F;
                if (PilotSession.INSTANCE.armed()) {
                    ctx.state().put("phase", "gps");
                    ctx.state().put("since", ctx.tick());
                } else if (ctx.tick() > (int) ctx.state().get("since") + 300) {
                    return StepResult.fail("Kino lässt sich nicht scharf schalten");
                }
            }
            case "gps" -> {
                int waited = ctx.tick() - (int) ctx.state().get("since");
                if (waited >= 20 && nav().map(status -> status.warns(NavOutput.Warning.COMPASS)).orElse(false)) {
                    int attempt = (int) ctx.state().getOrDefault("compassAttempt", 0);
                    if (attempt >= COMPASS_ATTEMPTS) {
                        return StepResult.fail("Kompass bleibt nach " + attempt + " Neustarts gestört: " + describe());
                    }
                    ctx.log("Kompass laut Propwash in diesem Flug gestört (Zufall, wie main), Flug neu starten (" + (attempt + 1) + ")");
                    tx.axes[InputSelfTests.armAxis()] = -1.0F;
                    tx.axes[THROTTLE_AXIS] = -1.0F;
                    server.execute(() -> PilotSelfTests.release(server));
                    ctx.state().put("compassAttempt", attempt + 1);
                    ctx.state().put("phase", "respawn");
                    ctx.state().put("since", ctx.tick());
                    return StepResult.pending();
                }
                if (waited < 10 || nav().map(NavStatus::atti).orElse(true)) {
                    return waited < 600 ? StepResult.pending() : StepResult.fail("kein GPS-Fix nach 30 s: " + describe());
                }
                ctx.log("GPS-Fix nach " + waited + " Ticks: " + describe());
                tx.axes[THROTTLE_AXIS] = 0.8F;
                ctx.state().put("phase", "climb");
                ctx.state().put("since", ctx.tick());
                ctx.state().put("startY", drone.getY());
            }
            case "climb" -> {
                if (drone.getY() - (double) ctx.state().get("startY") < 3.0) {
                    return ctx.tick() < (int) ctx.state().get("since") + 200 ? StepResult.pending() : StepResult.fail("Kino steigt nicht: " + describe());
                }
                tx.axes[THROTTLE_AXIS] = 0.0F;
                ctx.state().put("phase", "settle");
                ctx.state().put("since", ctx.tick());
            }
            case "settle" -> {
                track(ctx, drone.position());
                double speed = speed(ctx, true);
                double vertical = speed(ctx, false);
                boolean still = Double.isFinite(speed) && speed < STOPPED_SPEED && vertical < STOPPED_SPEED;
                int calm = still ? (int) ctx.state().getOrDefault("calm", 0) + 1 : 0;
                ctx.state().put("calm", calm);
                if (calm < 10) {
                    return ctx.tick() < (int) ctx.state().get("since") + 300 ? StepResult.pending()
                            : StepResult.fail(String.format(Locale.ROOT, "kommt in N nicht zur Ruhe: %.2f m/s waagrecht, %.2f m/s senkrecht, %s", speed, vertical, describe()));
                }
                ctx.log(String.format(Locale.ROOT, "N: steht nach %d Ticks (%.2f m/s)", ctx.tick() - (int) ctx.state().get("since"), speed));
                ctx.state().put("start", drone.position());
                ctx.state().put("deviation", 0.0);
                ctx.state().put("phase", "hold");
                ctx.state().put("since", ctx.tick());
            }
            case "hold" -> {
                double deviation = Math.max((double) ctx.state().get("deviation"), drone.position().distanceTo((Vec3) ctx.state().get("start")));
                ctx.state().put("deviation", deviation);
                if (deviation > HOLD_LIMIT) {
                    return StepResult.fail(String.format(Locale.ROOT, "hält in N nicht: weicht %.2f m ab (Grenze %.1f m), %s", deviation, HOLD_LIMIT, describe()));
                }
                if (ctx.tick() < (int) ctx.state().get("since") + HOLD_TICKS) {
                    return StepResult.pending();
                }
                NavLogic.StickMode mode = stickMode().orElse(null);
                if (mode != NavLogic.StickMode.NORMAL) {
                    return StepResult.fail("N nicht aktiv: " + mode);
                }
                ctx.log(String.format(Locale.ROOT, "N: hält 5 s auf %.2f m genau", deviation));
                tx.buttons[NORMAL_BUTTON] = 0;
                tx.buttons[CINE_BUTTON] = 1;
                ctx.state().put("phase", "cine");
                ctx.state().put("since", ctx.tick());
            }
            case "cine" -> {
                if (stickMode().orElse(null) != NavLogic.StickMode.CINE) {
                    return ctx.tick() < (int) ctx.state().get("since") + 60 ? StepResult.pending() : StepResult.fail("C nicht aktiv: " + stickMode());
                }
                tx.buttons[CINE_BUTTON] = 0;
                tx.buttons[SPORT_BUTTON] = 1;
                ctx.state().put("phase", "sport");
                ctx.state().put("since", ctx.tick());
            }
            case "sport" -> {
                if (stickMode().orElse(null) != NavLogic.StickMode.SPORT) {
                    return ctx.tick() < (int) ctx.state().get("since") + 60 ? StepResult.pending() : StepResult.fail("S nicht aktiv: " + stickMode());
                }
                tx.buttons[SPORT_BUTTON] = 0;
                finish(server);
                ctx.log("C und S über die Funke aktiv, Kino freigegeben");
                return StepResult.pass();
            }
            default -> {
                return StepResult.fail("unbekannte Phase " + phase);
            }
        }
        return StepResult.pending();
    }

    private static void finish(MinecraftServer server) {
        SimulatedGlfw.Pad tx = radio;
        if (tx != null) {
            tx.axes[InputSelfTests.armAxis()] = -1.0F;
            tx.axes[THROTTLE_AXIS] = -1.0F;
        }
        server.execute(() -> PilotSelfTests.release(server));
        InputSelfTests.unplugRadio();
        radio = null;
    }

    @SuppressWarnings("unchecked")
    private static void track(SelfTest.StepContext ctx, Vec3 position) {
        Deque<Vec3> track = (Deque<Vec3>) ctx.state().computeIfAbsent("track", key -> new ArrayDeque<Vec3>());
        track.addLast(position);
        while (track.size() > TRACK_TICKS + 1) {
            track.removeFirst();
        }
    }

    @SuppressWarnings("unchecked")
    private static double speed(SelfTest.StepContext ctx, boolean horizontal) {
        Deque<Vec3> track = (Deque<Vec3>) ctx.state().get("track");
        if (track == null || track.size() <= TRACK_TICKS) {
            return Double.NaN;
        }
        Vec3 now = track.peekLast();
        Vec3 then = track.peekFirst();
        double distance = horizontal ? Math.hypot(now.x - then.x, now.z - then.z) : Math.abs(now.y - then.y);
        return distance * 20.0 / TRACK_TICKS;
    }

    private static Optional<NavStatus> nav() {
        FlightAssist assist = AddonFlightClient.INSTANCE.assist();
        return assist instanceof NavAssist nav ? nav.status() : Optional.empty();
    }

    private static Optional<NavLogic.StickMode> stickMode() {
        return nav().map(NavStatus::stickMode);
    }

    private static String describe() {
        return nav().map(s -> s.label() + ", " + s.function() + (s.atti() ? ", ATTI" : "") + ", Warnungen " + s.warnings())
                .orElse("kein Status der Flughilfe");
    }
}
