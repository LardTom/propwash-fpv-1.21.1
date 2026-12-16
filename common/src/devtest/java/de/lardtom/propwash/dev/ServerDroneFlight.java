package de.lardtom.propwash.dev;

import com.mojang.authlib.GameProfile;
import de.lardtom.propwash.Constants;
import de.lardtom.propwash.api.PropwashApi;
import de.lardtom.propwash.api.drone.AutonomyOptions;
import de.lardtom.propwash.api.drone.AutonomyResult;
import de.lardtom.propwash.api.flight.AssistOutput;
import de.lardtom.propwash.api.flight.FlightAssist;
import de.lardtom.propwash.api.flight.FlightState;
import de.lardtom.propwash.build.DroneBuild;
import de.lardtom.propwash.build.PartWear;
import de.lardtom.propwash.drone.DroneModule;
import de.lardtom.propwash.drone.QuadcopterEntity;
import de.lardtom.propwash.rescue.AddonAutonomy;
import de.lardtom.propwash.sim.DroneSim;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import de.lardtom.propwash.mixin.dev.PlayerListAccessor;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import org.jspecify.annotations.Nullable;

import java.time.Duration;
import java.util.Locale;
import java.util.UUID;

final class ServerDroneFlight {
    static final int LIMIT_TICKS = 600;
    private static final int SETTLE_TICKS = 40;
    private static final double TAKEOFF_METRES = 5.0;
    private static final double REQUIRED_CLIMB = 2.5;
    private static @Nullable QuadcopterEntity drone;
    private static double startY;
    private static double maxY;
    private static @Nullable String result;
    private static @Nullable ServerPlayer pilot;
    private static @Nullable BlockPos platform;

    private ServerDroneFlight() {
    }

    static @Nullable String start(MinecraftServer server) {
        try {
            return begin(server);
        } catch (RuntimeException e) {
            Constants.LOG.error("[Server-Rauchtest] Flug", e);
            return e.toString();
        }
    }

    private static @Nullable String begin(MinecraftServer server) {
        ServerLevel level = server.overworld();
        BlockPos spawn = level.getSharedSpawnPos();
        ChunkPos chunk = new ChunkPos(spawn);
        level.setChunkForced(chunk.x, chunk.z, true);
        BlockPos surface = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, spawn);
        BlockPos ground = surface.above(20);
        platform = ground;
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                level.setBlockAndUpdate(ground.offset(dx, -1, dz), Blocks.STONE.defaultBlockState());
            }
        }
        QuadcopterEntity quad = DroneModule.DRONE.get().create(level);
        if (quad == null) {
            return "Drohne nicht erzeugt";
        }
        quad.setBuild(DroneBuild.RACER);
        quad.setBatteryCharge(1.0F);
        quad.moveTo(ground.getX() + 0.5, ground.getY() + 0.05, ground.getZ() + 0.5, 0.0F, 0.0F);
        if (!level.addFreshEntity(quad)) {
            return "Drohne nicht in die Welt gesetzt";
        }
        drone = quad;
        return null;
    }

    private static @Nullable String launch(QuadcopterEntity quad) {
        MinecraftServer server = quad.getServer();
        quad.setWear(PartWear.PRISTINE);
        ServerPlayer owner = testPilot(server, (ServerLevel) quad.level(), quad);
        startY = quad.getY();
        maxY = startY;
        AutonomyResult started = PropwashApi.drones().autonomy().start(quad, owner, new Climb(startY + TAKEOFF_METRES),
                AutonomyOptions.of(ResourceLocation.fromNamespaceAndPath("propwash_devtest", "smoke_flight")).maxDuration(Duration.ofSeconds(30))
                        .takeoff(TAKEOFF_METRES));
        if (started != AutonomyResult.STARTED) {
            return "Autonomie startet nicht: " + started;
        }
        return null;
    }

    static void tick(int ticks) {
        QuadcopterEntity quad = drone;
        if (quad == null || result != null) {
            return;
        }
        if (quad.isRemoved()) {
            result = "Drohne entfernt nach " + ticks + " Ticks";
            return;
        }
        if (ticks < SETTLE_TICKS) {
            return;
        }
        if (ticks == SETTLE_TICKS) {
            String failed = launch(quad);
            if (failed != null) {
                result = failed;
            }
            return;
        }
        maxY = Math.max(maxY, quad.getY());
        double climb = maxY - startY;
        if (ticks % 40 == 0) {
            DroneSim sim = AddonAutonomy.sim(quad);
            Constants.LOG.info("[Server-Rauchtest] Flug nach {} Ticks: {}, Höhe +{} m{}", ticks,
                    AddonAutonomy.phase(quad).orElse("-"), String.format(Locale.ROOT, "%.2f", quad.getY() - startY),
                    sim == null ? "" : String.format(Locale.ROOT, ", Gas %.2f, Schub/Gewicht %.2f, Prop-Strikes %d", sim.telemetry().throttleOut,
                            sim.telemetry().thrustToWeight, sim.telemetry().propStrikeCount));
        }
        if (climb >= REQUIRED_CLIMB || ticks >= LIMIT_TICKS) {
            result = climb >= REQUIRED_CLIMB ? "" : String.format(Locale.ROOT, "Drohne stieg nur %.2f m in %d Ticks", climb, ticks);
            Constants.LOG.info("[Server-Rauchtest] Flug: Racer per Autonomie {} m gestiegen nach {} Ticks, Akku {}",
                    String.format(Locale.ROOT, "%.2f", climb), ticks, String.format(Locale.ROOT, "%.3f", quad.batteryCharge()));
            PropwashApi.drones().autonomy().stop(quad);
            quad.discard();
            ServerPlayer player = pilot;
            if (player != null) {
                TestPilots.leave(player);
            }
        }
    }

    static @Nullable ServerPlayer pilot() {
        return pilot;
    }

    static @Nullable BlockPos platform() {
        return platform;
    }

    static @Nullable String result() {
        return result;
    }

    private static ServerPlayer testPilot(MinecraftServer server, ServerLevel level, QuadcopterEntity quad) {
        ServerPlayer player = TestPilots.join(server, level, "PropwashSmoke", quad.position().add(2.0, 0.0, 0.0));
        pilot = player;
        return player;
    }

    private record Climb(double targetY) implements FlightAssist {
        @Override
        public void update(FlightState state, AssistOutput output) {
            output.holdAltitude(this.targetY);
        }
    }
}
