package de.lardtom.propwash.dev.client;

import de.lardtom.propwash.build.DroneBuild;
import de.lardtom.propwash.dev.SelfTest;
import de.lardtom.propwash.drone.QuadcopterEntity;
import de.lardtom.propwash.drone.client.PilotSelfTests;
import de.lardtom.propwash.server.ServerRules;
import de.lardtom.propwash.server.ViewAnchors;
import de.lardtom.propwash.server.WorldRules;
import de.lardtom.propwash.server.rules.WorldRuleSpecs;
import net.minecraft.client.Minecraft;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

public final class ChunkViewSelfTests {
    private static final int OUT_CHUNKS = 20;
    private static final int STEP_TICKS = 8;
    private static final int BACK_PAUSE_EVERY = 4;
    private static final int LOAD_TIMEOUT_TICKS = 300;
    private static final int HOLD_TICKS = 100;
    private static final double HEIGHT = 30.0;
    private static final AtomicReference<String> SERVER = new AtomicReference<>();

    private ChunkViewSelfTests() {
    }

    public static void register() {
        SelfTest.step("reichweite: Drohne weit weg – Chunks im Sichtradius um die Drohne am Client geladen, kein Blinken, Rückweg ohne Lücken", 3000,
                ChunkViewSelfTests::tick);
    }

    private static SelfTest.StepResult tick(SelfTest.StepContext ctx) {
        Minecraft minecraft = Minecraft.getInstance();
        MinecraftServer server = ctx.server();
        if (minecraft.player == null || minecraft.level == null || server == null) {
            return SelfTest.StepResult.fail("keine Welt");
        }
        Map<String, Object> state = ctx.state();
        String phase = (String) state.getOrDefault("phase", "start");
        int t = ctx.tick() - (int) state.getOrDefault("since", 0);
        @SuppressWarnings("unchecked")
        List<String> problems = (List<String>) state.computeIfAbsent("problems", key -> new ArrayList<String>());
        if (!phase.equals("start") && !phase.equals("bind")) {
            blinks(minecraft, state, problems);
        }
        switch (phase) {
            case "start" -> {
                PilotSelfTests.reset();
                SERVER.set(null);
                server.execute(() -> {
                    WorldRules.set(server, WorldRuleSpecs.DRONES_GENERATE_CHUNKS, 1);
                    PilotSelfTests.spawnAndBind(server, DroneBuild.RACER);
                    ServerPlayer player = server.getPlayerList().getPlayers().get(0);
                    SERVER.set(ServerRules.droneViewDistance(player) + ";" + player.getX() + ";" + player.getY() + ";" + player.getZ());
                });
                next(ctx, "bind");
            }
            case "bind" -> {
                String started = PilotSelfTests.started();
                String info = SERVER.get();
                if (started == null || info == null) {
                    return t < 100 ? SelfTest.StepResult.pending() : SelfTest.StepResult.fail("Drohne nicht gebunden");
                }
                if (!started.equals("STARTED")) {
                    return finish(server, SelfTest.StepResult.fail("DronePiloting.tryStart: " + started));
                }
                String[] parts = info.split(";");
                state.put("radius", Integer.parseInt(parts[0]) - 1);
                state.put("origin", new Vec3(Double.parseDouble(parts[1]), Double.parseDouble(parts[2]) + HEIGHT, Double.parseDouble(parts[3])));
                state.put("step", 0);
                ctx.log("Sichtweite der Drohne " + parts[0] + ", geprüfter Radius " + (Integer.parseInt(parts[0]) - 1));
                next(ctx, "out");
            }
            case "out" -> {
                if (t % STEP_TICKS != 0) {
                    return SelfTest.StepResult.pending();
                }
                int step = (int) state.get("step") + 1;
                state.put("step", step);
                place(server, state, step);
                if (step >= OUT_CHUNKS) {
                    next(ctx, "arrive");
                }
            }
            case "arrive" -> {
                List<Long> missing = missing(minecraft, state);
                if (!missing.isEmpty()) {
                    if (t < LOAD_TIMEOUT_TICKS) {
                        return SelfTest.StepResult.pending();
                    }
                    problems.add("am Ziel fehlen nach " + t + " Ticks " + missing.size() + " Chunks, etwa " + sample(missing));
                } else {
                    ctx.log("am Ziel " + OUT_CHUNKS + " Chunks weit alle Chunks im Radius nach " + t + " Ticks, verankert " + anchored(server));
                }
                next(ctx, "hold");
            }
            case "hold" -> {
                if (t < HOLD_TICKS) {
                    return SelfTest.StepResult.pending();
                }
                List<Long> missing = missing(minecraft, state);
                if (!missing.isEmpty()) {
                    problems.add("nach dem Halten fehlen " + missing.size() + " Chunks");
                }
                next(ctx, "back");
            }
            case "back" -> {
                if (t % STEP_TICKS != 0) {
                    return SelfTest.StepResult.pending();
                }
                int step = (int) state.get("step") - 1;
                state.put("step", step);
                place(server, state, step);
                if (step <= 0 || step % BACK_PAUSE_EVERY == 0) {
                    next(ctx, "pause");
                }
            }
            case "pause" -> {
                List<Long> missing = missing(minecraft, state);
                int step = (int) state.get("step");
                if (!missing.isEmpty()) {
                    if (t < LOAD_TIMEOUT_TICKS / 3) {
                        return SelfTest.StepResult.pending();
                    }
                    problems.add("Rückweg bei " + step + " Chunks: " + missing.size() + " Chunks fehlen, etwa " + sample(missing));
                }
                if (step <= 0) {
                    if (!problems.isEmpty()) {
                        return finish(server, SelfTest.StepResult.fail(String.join("; ", problems)));
                    }
                    ctx.log("Hin- und Rückweg über " + OUT_CHUNKS + " Chunks ohne fehlende oder blinkende Chunks, " + state.getOrDefault("checked", 0) + " Prüfungen");
                    return finish(server, SelfTest.StepResult.pass());
                }
                next(ctx, "back");
            }
            default -> {
            }
        }
        if (problems.size() > 8) {
            return finish(server, SelfTest.StepResult.fail(String.join("; ", problems)));
        }
        return SelfTest.StepResult.pending();
    }

    private static SelfTest.StepResult finish(MinecraftServer server, SelfTest.StepResult result) {
        server.execute(() -> PilotSelfTests.release(server));
        return result;
    }

    private static void next(SelfTest.StepContext ctx, String phase) {
        ctx.state().put("phase", phase);
        ctx.state().put("since", ctx.tick() + 1);
    }

    private static void place(MinecraftServer server, Map<String, Object> state, int step) {
        Vec3 target = ((Vec3) state.get("origin")).add(step * 16.0, 0.0, 0.0);
        state.put("target", new ChunkPos((int) Math.floor(target.x) >> 4, (int) Math.floor(target.z) >> 4));
        server.execute(() -> {
            Entity entity = server.getPlayerList().getPlayers().get(0).serverLevel().getEntity(PilotSelfTests.droneId());
            if (entity instanceof QuadcopterEntity drone) {
                drone.resetTo(target, new Quaternionf());
            }
        });
    }

    private static boolean anchored(MinecraftServer server) {
        return server.submit(() -> ViewAnchors.isAnchored(server.getPlayerList().getPlayers().get(0))).join();
    }

    private static List<Long> missing(Minecraft minecraft, Map<String, Object> state) {
        ChunkPos center = (ChunkPos) state.get("target");
        int radius = (int) state.get("radius");
        List<Long> missing = new ArrayList<>();
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                if (dx * dx + dz * dz <= radius * radius && !minecraft.level.getChunkSource().hasChunk(center.x + dx, center.z + dz)) {
                    missing.add(ChunkPos.asLong(center.x + dx, center.z + dz));
                }
            }
        }
        state.put("checked", (int) state.getOrDefault("checked", 0) + 1);
        return missing;
    }

    @SuppressWarnings("unchecked")
    private static void blinks(Minecraft minecraft, Map<String, Object> state, List<String> problems) {
        ChunkPos center = (ChunkPos) state.get("target");
        if (center == null) {
            return;
        }
        int radius = (int) state.get("radius");
        Set<Long> seen = (Set<Long>) state.computeIfAbsent("seen", key -> new HashSet<Long>());
        seen.removeIf(key -> {
            ChunkPos pos = new ChunkPos(key);
            int dx = pos.x - center.x;
            int dz = pos.z - center.z;
            return dx * dx + dz * dz > radius * radius;
        });
        int blinked = (int) state.getOrDefault("blinked", 0);
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                if (dx * dx + dz * dz > radius * radius) {
                    continue;
                }
                long key = ChunkPos.asLong(center.x + dx, center.z + dz);
                boolean loaded = minecraft.level.getChunkSource().hasChunk(center.x + dx, center.z + dz);
                if (loaded) {
                    seen.add(key);
                } else if (seen.remove(key)) {
                    blinked++;
                    if (blinked <= 3) {
                        problems.add("Chunk " + new ChunkPos(key) + " im Radius wieder entladen");
                    }
                }
            }
        }
        state.put("blinked", blinked);
    }

    private static String sample(List<Long> missing) {
        List<String> out = new ArrayList<>();
        for (int i = 0; i < Math.min(4, missing.size()); i++) {
            out.add(new ChunkPos(missing.get(i)).toString());
        }
        return String.join(" ", out);
    }
}
