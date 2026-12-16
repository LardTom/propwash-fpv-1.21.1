package de.lardtom.propwash.interact.client;

import de.lardtom.propwash.build.DroneBuild;
import de.lardtom.propwash.core.CoreComponents;
import de.lardtom.propwash.dev.SelfTest.StepResult;
import de.lardtom.propwash.dev.SelfTest;
import de.lardtom.propwash.drone.DroneInteractions;
import de.lardtom.propwash.drone.DroneModule;
import de.lardtom.propwash.drone.DronePiloting;
import de.lardtom.propwash.drone.PilotMode;
import de.lardtom.propwash.drone.QuadcopterEntity;
import de.lardtom.propwash.drone.client.PilotSession;
import de.lardtom.propwash.input.StickPositions;
import de.lardtom.propwash.interact.DroneBreaks;
import de.lardtom.propwash.interact.InteractRules;
import de.lardtom.propwash.sim.DroneSim;
import de.lardtom.propwash.sim.SimSnapshot;
import de.lardtom.propwash.sim.StabMode;
import de.lardtom.propwash.sim.Telemetry;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import org.joml.Vector3d;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Locale;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicReference;

public final class InteractFlightSelfTests {
    private static final float FACING_YAW = -90.0F;
    private static final int ARENA_DX = 6;
    private static final int WALL_AHEAD = 5;
    private static final int WALL_HALF = 2;
    private static final int WALL_HEIGHT = 5;
    private static final double HOVER_HEIGHT = 2.5;
    private static final double HOLD_GAIN = 0.3;
    private static final double HOLD_DAMPING = 0.1;
    private static final double SPEED = 25.0;
    private static final List<BlockPos> BROKEN = new CopyOnWriteArrayList<>();
    private static final AtomicReference<@Nullable String> STARTED = new AtomicReference<>();
    private static volatile int droneId = -1;
    private static volatile int @Nullable [] arena;

    private InteractFlightSelfTests() {
    }

    public static void register() {
        DroneBreaks.BROKEN.register((drone, pilot, pos, state, impact) -> BROKEN.add(pos.immutable()));
        SelfTest.step("interaktion: 5-Zoll zerbricht im Flug eine Glasscheibe (Welt-Regel an), Client meldet, Server bricht", 900, ctx -> {
            MinecraftServer server = ctx.server();
            if (server == null) {
                return StepResult.fail("kein integrierter Server");
            }
            StepResult result = run(ctx, server);
            if (result.status() != SelfTest.Status.PENDING) {
                PilotSession.INSTANCE.setTestInput(null, false, null);
                server.execute(() -> cleanup(server));
            }
            return result;
        });
    }

    private static StepResult run(SelfTest.StepContext ctx, MinecraftServer server) {
        PilotSession session = PilotSession.INSTANCE;
        if (ctx.tick() == 0) {
            BROKEN.clear();
            STARTED.set(null);
            server.execute(() -> setup(server));
            return StepResult.pending();
        }
        String started = STARTED.get();
        if (started == null) {
            return StepResult.pending();
        }
        if (!started.equals("STARTED")) {
            return StepResult.fail("DronePiloting.tryStart: " + started);
        }
        QuadcopterEntity drone = session.drone();
        DroneSim sim = session.sim();
        int[] box = arena;
        if (!session.isActive() || drone == null || sim == null || box == null || drone.getId() != droneId) {
            return ctx.tick() < 200 ? StepResult.pending() : StepResult.fail("Sitzung startet nicht");
        }
        String phase = (String) ctx.state().getOrDefault("phase", "arm");
        int since = (int) ctx.state().getOrDefault("since", 0);
        Telemetry telemetry = sim.telemetry();
        switch (phase) {
            case "arm" -> {
                session.setTestInput(new StickPositions(0.0F, 0.0F, 0.0F, 0.0F), ctx.tick() - since >= 10, StabMode.ANGLE);
                if (!telemetry.armed) {
                    return ctx.tick() - since < 80 ? StepResult.pending() : StepResult.fail("nicht scharf, Sperren " + telemetry.armBlockers);
                }
                ctx.state().put("phase", "climb");
                ctx.state().put("since", ctx.tick());
            }
            case "climb" -> {
                session.setTestInput(new StickPositions(0.0F, 0.0F, 0.0F, (float) Math.min(1.0, telemetry.hoverThrottleStick + 0.15)), true,
                        StabMode.ANGLE);
                if (!telemetry.armed) {
                    return StepResult.fail("beim Steigen entschärft (" + telemetry.lastDisarmReason + ")");
                }
                if (drone.getY() - box[1] < HOVER_HEIGHT) {
                    return ctx.tick() - since < 300 ? StepResult.pending() : StepResult.fail("steigt nicht");
                }
                ctx.state().put("phase", "settle");
                ctx.state().put("since", ctx.tick());
            }
            case "settle" -> {
                hover(session, sim, drone, box);
                Vector3d velocity = new Vector3d();
                sim.getVelocity(velocity);
                boolean calm = Math.abs(drone.getY() - box[1] - HOVER_HEIGHT) < 0.4 && Math.abs(velocity.y) < 1.0
                        && Math.hypot(velocity.x, velocity.z) < 1.0;
                int calmTicks = calm ? (int) ctx.state().getOrDefault("calm", 0) + 1 : 0;
                ctx.state().put("calm", calmTicks);
                if (calmTicks < 10 || !ClientInteractRules.dronesBreakBlocks()) {
                    return ctx.tick() - since < 300 ? StepResult.pending() : StepResult.fail(String.format(Locale.ROOT,
                            "schwebt nicht ruhig oder Regel fehlt am Client: Höhe %.2f, Regel %s", drone.getY() - box[1], ClientInteractRules.dronesBreakBlocks()));
                }
                ctx.state().put("requests", PilotBreaks.INSTANCE.requests());
                push(sim, SPEED);
                ctx.state().put("phase", "fly");
                ctx.state().put("since", ctx.tick());
            }
            case "fly" -> {
                hover(session, sim, drone, box);
                if (BROKEN.isEmpty()) {
                    return ctx.tick() - since < 100 ? StepResult.pending() : StepResult.fail("keine Scheibe zerbrochen: Anfragen "
                            + ((int) ctx.state().get("requests")) + " → " + PilotBreaks.INSTANCE.requests() + ", Drohne bei x "
                            + String.format(Locale.ROOT, "%.1f", drone.getX() - box[0]));
                }
                if (PilotBreaks.INSTANCE.requests() <= (int) ctx.state().get("requests")) {
                    return StepResult.fail("Server hat gebrochen, ohne dass PilotBreaks angefragt hat");
                }
                BlockPos first = BROKEN.get(0);
                if (first.getX() != box[0] + WALL_AHEAD) {
                    return StepResult.fail("falscher Block zerbrochen: " + first);
                }
                ctx.log(BROKEN.size() + " Scheibe(n) zerbrochen, erste bei " + first.toShortString() + ", " + (PilotBreaks.INSTANCE.requests()
                        - (int) ctx.state().get("requests")) + " Anfrage(n) vom Client");
                return StepResult.pass();
            }
            default -> {
                return StepResult.fail("unbekannte Phase " + phase);
            }
        }
        return StepResult.pending();
    }

    private static void hover(PilotSession session, DroneSim sim, QuadcopterEntity drone, int[] box) {
        Vector3d velocity = new Vector3d();
        sim.getVelocity(velocity);
        double error = HOVER_HEIGHT - (drone.getY() - box[1]);
        double throttle = sim.telemetry().hoverThrottleStick + HOLD_GAIN * error - HOLD_DAMPING * velocity.y;
        session.setTestInput(new StickPositions(0.0F, 0.0F, 0.0F, (float) Math.max(0.0, Math.min(1.0, throttle))), true, StabMode.ANGLE);
    }

    private static void push(DroneSim sim, double vx) {
        SimSnapshot snapshot = new SimSnapshot();
        sim.copyStateTo(snapshot);
        snapshot.vx = vx;
        snapshot.vy = 0.0;
        snapshot.vz = 0.0;
        snapshot.sleeping = false;
        sim.copyStateFrom(snapshot);
    }

    private static void setup(MinecraftServer server) {
        ServerPlayer player = server.getPlayerList().getPlayers().get(0);
        ServerLevel level = player.serverLevel();
        player.setGameMode(GameType.CREATIVE);
        InteractRules.breakRule().set(server.getGameRules(), true, server);
        DronePiloting.pilotedBy(player.getUUID()).ifPresent(DronePiloting::release);
        int x = player.getBlockX() + ARENA_DX;
        int z = player.getBlockZ();
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
        int[] box = {x, y, z};
        arena = box;
        clear(level, box);
        BlockState pane = Blocks.GLASS_PANE.defaultBlockState().setValue(CrossCollisionBlock.NORTH, true).setValue(CrossCollisionBlock.SOUTH, true);
        for (int dz = -WALL_HALF; dz <= WALL_HALF; dz++) {
            for (int dy = 0; dy < WALL_HEIGHT; dy++) {
                level.setBlock(new BlockPos(x + WALL_AHEAD, y + dy, z + dz), pane, 3);
            }
        }
        QuadcopterEntity drone = DroneModule.DRONE.get().create(level);
        if (drone == null) {
            STARTED.set("Drohne nicht erzeugt");
            return;
        }
        drone.moveTo(x + 0.5, y, z + 0.5, FACING_YAW, 0.0F);
        drone.setBuild(DroneBuild.FREESTYLE);
        drone.setBatteryCharge(1.0F);
        if (!level.addFreshEntity(drone)) {
            STARTED.set("addFreshEntity fehlgeschlagen");
            return;
        }
        droneId = drone.getId();
        ItemStack remote = new ItemStack(DroneModule.REMOTE.get());
        remote.set(CoreComponents.BOUND_DRONE.get(), DroneInteractions.binding(drone));
        player.setItemInHand(InteractionHand.MAIN_HAND, remote);
        STARTED.set(DronePiloting.tryStart(player, drone, PilotMode.LINE_OF_SIGHT).name());
    }

    private static void clear(ServerLevel level, int[] box) {
        for (int dx = -2; dx <= WALL_AHEAD + 12; dx++) {
            for (int dz = -WALL_HALF - 1; dz <= WALL_HALF + 1; dz++) {
                for (int dy = 0; dy < WALL_HEIGHT + 2; dy++) {
                    level.setBlock(new BlockPos(box[0] + dx, box[1] + dy, box[2] + dz), Blocks.AIR.defaultBlockState(), 3);
                }
            }
        }
    }

    private static void cleanup(MinecraftServer server) {
        ServerPlayer player = server.getPlayerList().getPlayers().get(0);
        InteractRules.breakRule().set(server.getGameRules(), false, server);
        Entity entity = player.serverLevel().getEntity(droneId);
        if (entity instanceof QuadcopterEntity drone) {
            DronePiloting.release(drone);
            drone.discard();
        }
        int[] box = arena;
        if (box != null) {
            clear(player.serverLevel(), box);
        }
    }
}
