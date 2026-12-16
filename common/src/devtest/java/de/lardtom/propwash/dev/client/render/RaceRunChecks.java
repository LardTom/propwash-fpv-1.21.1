package de.lardtom.propwash.dev.client.render;

import com.mojang.blaze3d.platform.NativeImage;
import de.lardtom.propwash.bp.render.pass.LevelView;
import de.lardtom.propwash.build.DroneBuild;
import de.lardtom.propwash.build.DronePaint;
import de.lardtom.propwash.core.CoreComponents;
import de.lardtom.propwash.dev.SelfTest;
import de.lardtom.propwash.drone.DroneInteractions;
import de.lardtom.propwash.drone.DroneModule;
import de.lardtom.propwash.drone.DronePiloting;
import de.lardtom.propwash.drone.PilotMode;
import de.lardtom.propwash.drone.QuadcopterEntity;
import de.lardtom.propwash.drone.client.PilotSession;
import de.lardtom.propwash.input.StickPositions;
import de.lardtom.propwash.race.CourseData;
import de.lardtom.propwash.race.CourseRegistry;
import de.lardtom.propwash.race.EntryGhost;
import de.lardtom.propwash.race.GateEntity;
import de.lardtom.propwash.race.GateGeometry;
import de.lardtom.propwash.race.GateMount;
import de.lardtom.propwash.race.GateSize;
import de.lardtom.propwash.race.GhostLook;
import de.lardtom.propwash.race.GhostRecorder;
import de.lardtom.propwash.race.GhostTrack;
import de.lardtom.propwash.race.LapTracker;
import de.lardtom.propwash.race.RaceModule;
import de.lardtom.propwash.race.RacePayloads;
import de.lardtom.propwash.race.client.ClientCourses;
import de.lardtom.propwash.race.client.ClientRaceTracker;
import de.lardtom.propwash.race.client.GateRenderer;
import de.lardtom.propwash.race.client.RaceConfig;
import de.lardtom.propwash.race.client.RaceHud;
import de.lardtom.propwash.race.client.RaceLineRenderer;
import de.lardtom.propwash.race.client.RaceState;
import de.lardtom.propwash.race.client.ReplaySession;
import de.lardtom.propwash.race.client.ScoreAreaRenderer;
import de.lardtom.propwash.sim.StabMode;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

public final class RaceRunChecks {
    private static final int SETTLE = 20;
    private static final int GATES = 3;
    private static final double SIDE = 4.0;
    private static final double FIRST = 7.0;
    private static final double SPACING = 8.0;
    private static final double PARK = 3.0;
    private static final float YAW = -15.0F;
    private static final float PITCH = 10.0F;
    private static final long MS = 1_000_000L;
    private static final long LEAD = 1_000L * MS;
    private static final long LAP = 2_500L * MS;
    private static final double SPEED = 8.0;
    private static final float UPTILT = 30.0F;
    private static final double FRAME_SHARE = 0.005;
    private static final double HUD_SHARE = 0.03;
    private static final double VIEW_SHARE = 0.05;
    private static final double POSE_SLACK = 0.05;
    private static final float FOV_SLACK = 0.5F;
    private static final String FUTURE = "future";
    private static volatile int course = -1;
    private static final int[] GATE_IDS = {-1, -1, -1};
    private static volatile int drone = -1;
    private static volatile ItemStack heldBefore = ItemStack.EMPTY;
    private static final boolean[] CONFIG_BEFORE = new boolean[4];

    private RaceRunChecks() {
    }

    public static void register() {
        SelfTest.step("render: Rennen auf kleinem Kurs – Start und Gate-Durchflug, Lichtfarben, Rennlinie, Score-Bereich und Renn-HUD, Bildschirmfoto",
                900, RaceRunChecks::raceStep);
        SelfTest.step("render: Rennen Replay – Ghost-Drohne in der Verfolgeransicht, FPV-Kamera mit FOV, Bildschirmfoto", 600,
                RaceRunChecks::replayStep);
    }

    private static SelfTest.StepResult raceStep(SelfTest.StepContext ctx) {
        Minecraft mc = Minecraft.getInstance();
        MinecraftServer server = ctx.server();
        Map<String, Object> state = ctx.state();
        if (server == null || mc.player == null || mc.level == null) {
            return SelfTest.StepResult.fail("keine Welt oder kein integrierter Server");
        }
        pose(mc);
        if (ctx.tick() < SETTLE) {
            return SelfTest.StepResult.pending();
        }
        if (!state.containsKey(FUTURE)) {
            state.put(FUTURE, ctx.onServer(RaceRunChecks::setup));
            return SelfTest.StepResult.pending();
        }
        CompletableFuture<?> future = (CompletableFuture<?>) state.get(FUTURE);
        if (future.isCompletedExceptionally()) {
            return endRace(mc, server, state, SelfTest.StepResult.fail("Aufbau auf dem Server: " + future.exceptionNow().getMessage()));
        }
        if (!future.isDone()) {
            return SelfTest.StepResult.pending();
        }
        CourseData data = ClientCourses.get(course);
        PilotSession session = PilotSession.INSTANCE;
        QuadcopterEntity piloted = session.isActive() ? session.drone() : null;
        boolean ready = data != null && data.gates().size() == GATES && gatesOnClient(mc) && piloted != null && piloted.getId() == drone
                && session.isLineOfSight();
        if (!state.containsKey("before")) {
            if (!ready) {
                return ctx.tick() > 500 ? endRace(mc, server, state, SelfTest.StepResult.fail("Kurs oder Sichtflug fehlt am Client: Kurs " + data + ", Sitzung "
                        + session.isActive() + ", Drohne " + piloted)) : SelfTest.StepResult.pending();
            }
            session.setTestInput(StickPositions.IDLE, false, StabMode.ANGLE);
            state.putIfAbsent("readyAt", ctx.tick());
            if (ctx.tick() - (int) state.get("readyAt") < SETTLE) {
                return SelfTest.StepResult.pending();
            }
            state.put("before", photo(mc, "race-start-vorher"));
            String problem = startRace(mc, data, piloted, state);
            if (problem != null) {
                return endRace(mc, server, state, SelfTest.StepResult.fail(problem));
            }
            state.put("raceAt", ctx.tick());
            state.put("lineFrames", RaceLineRenderer.framesDrawn());
            return SelfTest.StepResult.pending();
        }
        if (ctx.tick() - (int) state.get("raceAt") < SETTLE) {
            return SelfTest.StepResult.pending();
        }
        ClientRaceTracker tracker = ClientRaceTracker.INSTANCE;
        RaceState race = RaceState.INSTANCE;
        if (!race.racing() || race.nextGate() != 2 || tracker.nextGateIndex() != 2) {
            return endRace(mc, server, state, SelfTest.StepResult.fail("Rennen nicht mehr aktiv oder falsches nächstes Gate: Phase " + tracker.tracker().phase()
                    + ", nächstes " + race.nextGate()));
        }
        GateEntity next = gate(mc, 2);
        GateEntity passed = gate(mc, 1);
        int nextColor = lightColor(next);
        int passedColor = lightColor(passed);
        if (nextColor != GateRenderer.LIGHT_GREEN || passedColor != GateRenderer.LIGHT_WHITE) {
            return endRace(mc, server, state, SelfTest.StepResult.fail("Gate-Lichtfarben im Rennen falsch: nächstes " + Integer.toHexString(nextColor)
                    + ", passiert " + Integer.toHexString(passedColor)));
        }
        long lineFrames = RaceLineRenderer.framesDrawn() - (long) state.get("lineFrames");
        if (!RaceLineRenderer.active() || lineFrames <= 0L || RaceLineRenderer.lastSamples() <= 0) {
            return endRace(mc, server, state, SelfTest.StepResult.fail("Rennlinie nicht gezeichnet: aktiv " + RaceLineRenderer.active() + ", Bilder " + lineFrames
                    + ", Punkte " + RaceLineRenderer.lastSamples()));
        }
        List<ScoreAreaRenderer.Drawn> areas = ScoreAreaRenderer.lastDrawn();
        boolean opening = areas.stream().anyMatch(d -> d.entityId() == GATE_IDS[2] && d.kind() == ScoreAreaRenderer.Kind.OPENING
                && d.color() == GateRenderer.LIGHT_GREEN);
        boolean others = areas.stream().anyMatch(d -> d.entityId() == GATE_IDS[0] || d.entityId() == GATE_IDS[1]);
        if (!opening || others) {
            return endRace(mc, server, state, SelfTest.StepResult.fail("Score-Bereich nicht an Gate 3: " + areas));
        }
        Set<String> keys = RaceHud.recentMessages().stream().map(RaceRunChecks::key).collect(Collectors.toSet());
        if (!keys.contains("propwash.race.msg.start") || keys.stream().noneMatch(k -> k.startsWith("propwash.race.msg.gate"))) {
            return endRace(mc, server, state, SelfTest.StepResult.fail("Renn-HUD ohne Start- und Gate-Meldung: " + keys));
        }
        Photo on = photo(mc, "race-start-rennen");
        Photo off = (Photo) state.get("before");
        double share = on.changed(off);
        int scale = (int) Math.round(mc.getWindow().getGuiScale());
        int center = on.width() / 2;
        double hud = on.changed(off, center - 70 * scale, 4 * scale, center + 70 * scale, 44 * scale);
        String report = String.format(Locale.ROOT, "Bild %.1f %%, Meldungsfeld %.1f %% geändert, Rennlinie %d Bilder mit %d Punkten, Score-Bereiche %d, "
                + "Meldungen %s, Fotos %s und %s", share * 100.0, hud * 100.0, lineFrames, RaceLineRenderer.lastSamples(), areas.size(), keys, off.file(),
                on.file());
        if (share < FRAME_SHARE || hud < HUD_SHARE) {
            return endRace(mc, server, state, SelfTest.StepResult.fail("Rennen kaum sichtbar: " + report));
        }
        ctx.log(report);
        return endRace(mc, server, state, SelfTest.StepResult.pass());
    }

    private static @Nullable String startRace(Minecraft mc, CourseData data, QuadcopterEntity piloted, Map<String, Object> state) {
        RaceConfig config = RaceConfig.CONFIG.get();
        CONFIG_BEFORE[0] = config.reportResults;
        CONFIG_BEFORE[1] = config.raceLine;
        CONFIG_BEFORE[2] = config.scoreAreas;
        CONFIG_BEFORE[3] = config.showMessages;
        state.put("config", true);
        config.reportResults = false;
        config.raceLine = true;
        config.scoreAreas = true;
        config.showMessages = true;
        RaceHud.clear();
        List<GateGeometry> gates = ClientCourses.geometry(data);
        GateGeometry first = gates.get(0);
        GateGeometry second = gates.get(1);
        double x = first.centerX();
        double y = first.centerY();
        Vec3 before = new Vec3(x, y, first.centerZ() - 3.0);
        Vec3 park = new Vec3(piloted.getX(), piloted.getY() + piloted.getBbHeight() * 0.5, piloted.getZ());
        ClientRaceTracker tracker = ClientRaceTracker.INSTANCE;
        List<LapTracker.Event> events = new ArrayList<>();
        tracker.setEventListener(events::add);
        try {
            long now = tracker.now();
            if (tracker.tracker().phase() != LapTracker.Phase.IDLE) {
                tracker.tracker().abort(now, LapTracker.AbortReason.RESTART);
                tracker.tracker().drainEvents();
            }
            tracker.selectCourseAt(mc, before);
            if (tracker.courseId() != course) {
                return "Kurs nicht gewählt: " + tracker.courseId() + " statt " + course;
            }
            tracker.tracker().resetPosition();
            long t = now - 1_000L * MS;
            tracker.feed(t, before);
            tracker.feed(t + 200L * MS, new Vec3(x, y, first.centerZ() + 1.0));
            tracker.feed(t + 600L * MS, new Vec3(x, y, second.centerZ() - 1.0));
            tracker.feed(t + 750L * MS, new Vec3(x, y, second.centerZ() + 1.0));
            tracker.feed(t + 900L * MS, park);
        } finally {
            tracker.setEventListener(null);
        }
        long starts = events.stream().filter(e -> e.type() == LapTracker.EventType.START).count();
        long passes = events.stream().filter(e -> e.type() == LapTracker.EventType.GATE).count();
        if (starts != 1 || passes != 1 || !tracker.tracker().racing() || tracker.nextGateIndex() != 2) {
            return "Gate-Durchflug nicht erkannt: " + events.stream().map(e -> e.type().name()).toList() + ", Phase " + tracker.tracker().phase()
                    + ", nächstes Gate " + tracker.nextGateIndex();
        }
        return null;
    }

    private static SelfTest.StepResult endRace(Minecraft mc, MinecraftServer server, Map<String, Object> state, SelfTest.StepResult result) {
        ClientRaceTracker tracker = ClientRaceTracker.INSTANCE;
        tracker.tracker().abort(tracker.now(), LapTracker.AbortReason.RESTART);
        tracker.tracker().resetPosition();
        tracker.tracker().drainEvents();
        PilotSession.INSTANCE.clearTestInput();
        if (state.containsKey("config")) {
            RaceConfig config = RaceConfig.CONFIG.get();
            config.reportResults = CONFIG_BEFORE[0];
            config.raceLine = CONFIG_BEFORE[1];
            config.scoreAreas = CONFIG_BEFORE[2];
            config.showMessages = CONFIG_BEFORE[3];
        }
        int id = drone;
        ItemStack held = heldBefore;
        server.execute(() -> {
            ServerPlayer player = server.getPlayerList().getPlayers().get(0);
            if (player.serverLevel().getEntity(id) instanceof QuadcopterEntity quad) {
                DronePiloting.release(quad);
                quad.discard();
            }
            player.setItemInHand(InteractionHand.MAIN_HAND, held);
        });
        drone = -1;
        if (result.status() != SelfTest.Status.PASS) {
            removeCourse(mc, server);
        }
        return result;
    }

    private static SelfTest.StepResult replayStep(SelfTest.StepContext ctx) {
        Minecraft mc = Minecraft.getInstance();
        MinecraftServer server = ctx.server();
        Map<String, Object> state = ctx.state();
        ReplaySession session = ReplaySession.INSTANCE;
        CourseData data = course < 0 ? null : ClientCourses.get(course);
        if (server == null || mc.player == null || data == null) {
            return SelfTest.StepResult.fail("kein Kurs aus dem vorigen Schritt");
        }
        String stage = (String) state.getOrDefault("stage", "wait");
        switch (stage) {
            case "wait" -> {
                pose(mc);
                if (PilotSession.INSTANCE.isActive() || ctx.tick() < SETTLE) {
                    return ctx.tick() > 300 ? endReplay(mc, server, SelfTest.StepResult.fail("Sichtflug endet nicht")) : SelfTest.StepResult.pending();
                }
                GhostTrack track = ghost(data);
                if (track == null) {
                    return endReplay(mc, server, SelfTest.StepResult.fail("Ghost-Aufzeichnung leer"));
                }
                String frame = DroneBuild.RACER.frame().key();
                long millis = System.currentTimeMillis();
                UUID pilot = mc.player.getUUID();
                EntryGhost entry = new EntryGhost(new EntryGhost.Info(pilot, "Selbsttest", frame, LAP, millis, 0, data.layoutHash(), UPTILT, "",
                        EntryGhost.Source.PILOT), new byte[0]);
                RacePayloads.BoardRow row = new RacePayloads.BoardRow("Selbsttest", frame, LAP, millis, true, 1, 1, 0, List.of(), pilot, "", true, null);
                mc.options.hideGui = false;
                session.start(mc, course, row, entry, track);
                session.setPlaying(false);
                session.seek(track.beginNanos() + (track.durationNanos() - track.beginNanos()) / 2);
                if (!session.active() || !mc.options.hideGui || session.view() != ReplaySession.View.FPV) {
                    return endReplay(mc, server, SelfTest.StepResult.fail("Replay startet nicht in FPV mit verborgenem HUD"));
                }
                state.put("stage", "fpv");
                state.put("at", ctx.tick());
                return SelfTest.StepResult.pending();
            }
            case "fpv" -> {
                if (ctx.tick() - (int) state.get("at") < 10) {
                    return SelfTest.StepResult.pending();
                }
                String pose = checkCamera(mc, session);
                if (pose != null) {
                    return endReplay(mc, server, SelfTest.StepResult.fail("FPV-Kamera: " + pose));
                }
                float wanted = session.fov(-1.0F);
                float used = LevelView.fov();
                if (wanted <= 0.0F || Math.abs(used - wanted) > FOV_SLACK) {
                    return endReplay(mc, server, SelfTest.StepResult.fail(String.format(Locale.ROOT, "FOV im Replay %.2f statt %.2f", used, wanted)));
                }
                state.put("fpvPhoto", photo(mc, "race-replay-fpv"));
                state.put("fov", used);
                state.put("drawn", replayDrawn());
                session.setView(ReplaySession.View.CHASE);
                state.put("stage", "chase");
                state.put("at", ctx.tick());
                return SelfTest.StepResult.pending();
            }
            default -> {
                if (ctx.tick() - (int) state.get("at") < 10) {
                    return SelfTest.StepResult.pending();
                }
                String pose = checkCamera(mc, session);
                if (pose != null) {
                    return endReplay(mc, server, SelfTest.StepResult.fail("Verfolger-Kamera: " + pose));
                }
                int drawn = replayDrawn() - (int) state.get("drawn");
                if (drawn <= 0) {
                    return endReplay(mc, server, SelfTest.StepResult.fail("Ghost-Drohne im Replay nicht gezeichnet (" + drawn + ")"));
                }
                Photo chase = photo(mc, "race-replay-chase");
                Photo fpv = (Photo) state.get("fpvPhoto");
                double share = chase.changed(fpv);
                int w = chase.width();
                int h = chase.height();
                double middle = chase.changed(fpv, w * 2 / 5, h * 2 / 5, w * 3 / 5, h * 3 / 5);
                String report = String.format(Locale.ROOT, "Ghost %d-mal gezeichnet, FOV %.1f°, Ansichten %.1f %% verschieden, Bildmitte %.1f %%, Fotos %s und %s",
                        drawn, (float) state.get("fov"), share * 100.0, middle * 100.0, fpv.file(), chase.file());
                if (share < VIEW_SHARE) {
                    return endReplay(mc, server, SelfTest.StepResult.fail("Verfolgeransicht gleicht der FPV-Ansicht: " + report));
                }
                session.stop();
                if (session.active() || mc.options.hideGui) {
                    return endReplay(mc, server, SelfTest.StepResult.fail("Replay-Ende stellt das HUD nicht wieder her"));
                }
                ctx.log(report);
                return endReplay(mc, server, SelfTest.StepResult.pass());
            }
        }
    }

    private static SelfTest.StepResult endReplay(Minecraft mc, MinecraftServer server, SelfTest.StepResult result) {
        ReplaySession.INSTANCE.stop();
        mc.options.hideGui = false;
        removeCourse(mc, server);
        return result;
    }

    private static @Nullable GhostTrack ghost(CourseData data) {
        List<GateGeometry> gates = ClientCourses.geometry(data);
        GateGeometry first = gates.get(0);
        double x = first.centerX();
        double y = first.centerY() - 0.1;
        double z0 = first.centerZ();
        Quaternionf heading = new Quaternionf().rotateY((float) Math.PI).rotateX((float) Math.toRadians(-UPTILT));
        GhostRecorder recorder = new GhostRecorder();
        long end = LEAD + LAP;
        for (long t = 0L; t <= end; t += GhostRecorder.RAW_SPACING_NANOS) {
            if (t == LEAD) {
                recorder.onLapStart(course, t);
            }
            double seconds = (t - LEAD) / 1.0E9;
            recorder.sample(t, x, y + 0.4 * Math.sin(seconds * 2.0), z0 + seconds * SPEED, heading);
        }
        GhostTrack track = recorder.onLapComplete(LAP, end, DroneBuild.RACER.frame().key(), data.layoutHash());
        return track == null ? null : track.withLook(GhostLook.of(DroneBuild.RACER, DronePaint.DEFAULT));
    }

    private static @Nullable String checkCamera(Minecraft mc, ReplaySession session) {
        Vector3d expected = new Vector3d();
        Quaternionf rotation = new Quaternionf();
        if (!session.cameraPose(expected, rotation)) {
            return "keine Pose";
        }
        Vec3 actual = mc.gameRenderer.getMainCamera().getPosition();
        double distance = actual.distanceTo(new Vec3(expected.x, expected.y, expected.z));
        if (distance > POSE_SLACK) {
            return String.format(Locale.ROOT, "Kamera %.2f Blöcke neben der Replay-Pose (%s statt %.2f/%.2f/%.2f)", distance, actual, expected.x, expected.y,
                    expected.z);
        }
        return null;
    }

    private static void setup(MinecraftServer server) {
        ServerPlayer player = server.getPlayerList().getPlayers().get(0);
        ServerLevel level = player.serverLevel();
        CourseRegistry registry = CourseRegistry.get();
        if (registry == null) {
            throw new IllegalStateException("keine Kurs-Verwaltung auf dem Server");
        }
        DronePiloting.pilotedBy(player.getUUID()).ifPresent(DronePiloting::release);
        int id = registry.createCourse(CourseRegistry.dimensionOf(level), player);
        double x = Math.floor(player.getX()) + 0.5 + SIDE;
        double y = player.getY();
        double z0 = Math.floor(player.getZ()) + 0.5 + FIRST;
        for (int i = 0; i < GATES; i++) {
            GateEntity gate = RaceModule.GATE.get().create(level);
            if (gate == null) {
                throw new IllegalStateException("kein Gate erzeugt");
            }
            gate.setSize(GateSize.MEDIUM);
            gate.setMount(GateMount.STANDING, false);
            gate.setCourse(GateEntity.NO_COURSE, GateEntity.NO_INDEX);
            gate.moveTo(x, y, z0 + i * SPACING, 0.0F, 0.0F);
            if (!level.addFreshEntity(gate)) {
                throw new IllegalStateException("Gate " + i + " nicht in die Welt gesetzt");
            }
            int index = registry.appendGate(id, gate);
            if (index != i) {
                throw new IllegalStateException("Gate " + i + " im Kurs an Stelle " + index);
            }
            GATE_IDS[i] = gate.getId();
        }
        QuadcopterEntity quad = DroneModule.DRONE.get().create(level);
        if (quad == null) {
            throw new IllegalStateException("Drohne nicht erzeugt");
        }
        quad.moveTo(x, y, z0 + SPACING + PARK, 0.0F, 0.0F);
        quad.setBuild(DroneBuild.RACER);
        quad.setBatteryCharge(1.0F);
        if (!level.addFreshEntity(quad)) {
            throw new IllegalStateException("Drohne nicht in die Welt gesetzt");
        }
        heldBefore = player.getMainHandItem().copy();
        ItemStack remote = new ItemStack(DroneModule.REMOTE.get());
        remote.set(CoreComponents.BOUND_DRONE.get(), DroneInteractions.binding(quad));
        player.setItemInHand(InteractionHand.MAIN_HAND, remote);
        DronePiloting.StartResult result = DronePiloting.tryStart(player, quad, PilotMode.LINE_OF_SIGHT);
        if (result != DronePiloting.StartResult.STARTED) {
            throw new IllegalStateException("DronePiloting.tryStart: " + result);
        }
        drone = quad.getId();
        course = id;
    }

    private static void removeCourse(Minecraft mc, MinecraftServer server) {
        int id = course;
        int[] gates = GATE_IDS.clone();
        server.execute(() -> {
            CourseRegistry registry = CourseRegistry.get();
            if (registry != null && id >= 0) {
                registry.deleteCourse(id);
            }
            for (ServerLevel level : server.getAllLevels()) {
                for (int gate : gates) {
                    Entity entity = level.getEntity(gate);
                    if (entity != null) {
                        entity.discard();
                    }
                }
            }
        });
        course = -1;
        Arrays.fill(GATE_IDS, -1);
    }

    private static boolean gatesOnClient(Minecraft mc) {
        for (int i = 0; i < GATES; i++) {
            if (gate(mc, i) == null) {
                return false;
            }
        }
        return true;
    }

    private static @Nullable GateEntity gate(Minecraft mc, int index) {
        return mc.level != null && mc.level.getEntity(GATE_IDS[index]) instanceof GateEntity gate && gate.inCourse() ? gate : null;
    }

    private static int lightColor(@Nullable GateEntity gate) {
        if (gate == null) {
            return 0;
        }
        try {
            Method method = GateRenderer.class.getDeclaredMethod("lightColor", GateEntity.class, float.class);
            method.setAccessible(true);
            return (int) method.invoke(null, gate, 0.0F);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("GateRenderer.lightColor nicht erreichbar", e);
        }
    }

    private static int replayDrawn() {
        try {
            Method method = Class.forName("de.lardtom.propwash.race.client.GhostRenderer").getDeclaredMethod("replayDrawn");
            method.setAccessible(true);
            return (int) method.invoke(null);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("GhostRenderer.replayDrawn nicht erreichbar", e);
        }
    }

    private static String key(Component text) {
        return text.getContents() instanceof TranslatableContents contents ? contents.getKey() : text.getString();
    }

    private static void pose(Minecraft mc) {
        LocalPlayer player = mc.player;
        if (player == null) {
            return;
        }
        mc.options.hideGui = false;
        mc.options.setCameraType(CameraType.FIRST_PERSON);
        player.setYRot(YAW);
        player.yRotO = YAW;
        player.setXRot(PITCH);
        player.xRotO = PITCH;
    }

    private static Photo photo(Minecraft mc, String name) {
        Path out = mc.gameDirectory.toPath().resolve("screenshots/s2-" + name + ".png");
        try (NativeImage image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            Files.createDirectories(out.getParent());
            image.writeToFile(out);
            int width = image.getWidth();
            int height = image.getHeight();
            int[] rgb = new int[width * height];
            for (int y = 0; y < height; y++) {
                for (int x = 0; x < width; x++) {
                    int abgr = image.getPixelRGBA(x, y);
                    rgb[y * width + x] = (abgr & 0xFF) << 16 | (abgr >> 8 & 0xFF) << 8 | (abgr >> 16 & 0xFF);
                }
            }
            return new Photo(width, height, rgb, out);
        } catch (IOException e) {
            throw new IllegalStateException("Bildschirmfoto " + out + " nicht geschrieben", e);
        }
    }

    private record Photo(int width, int height, int[] rgb, Path file) {
        double changed(Photo other) {
            return this.changed(other, 0, 0, this.width, this.height);
        }

        double changed(Photo other, int x0, int y0, int x1, int y1) {
            if (other == null || other.width != this.width || other.height != this.height) {
                return 1.0;
            }
            int left = Math.max(0, x0);
            int top = Math.max(0, y0);
            int right = Math.min(this.width, x1);
            int bottom = Math.min(this.height, y1);
            int changed = 0;
            int total = 0;
            for (int y = top; y < bottom; y++) {
                for (int x = left; x < right; x++) {
                    int a = this.rgb[y * this.width + x];
                    int b = other.rgb[y * this.width + x];
                    int diff = Math.abs((a >> 16 & 0xFF) - (b >> 16 & 0xFF)) + Math.abs((a >> 8 & 0xFF) - (b >> 8 & 0xFF)) + Math.abs((a & 0xFF) - (b & 0xFF));
                    total++;
                    if (diff > 40) {
                        changed++;
                    }
                }
            }
            return total == 0 ? 0.0 : changed / (double) total;
        }
    }
}
