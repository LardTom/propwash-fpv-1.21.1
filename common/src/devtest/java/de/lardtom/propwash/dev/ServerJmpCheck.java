package de.lardtom.propwash.dev;

import de.lardtom.justmoreparts.preset.JmpPresets;
import de.lardtom.propwash.Constants;
import de.lardtom.propwash.api.PropwashApi;
import de.lardtom.propwash.api.drone.AutonomyOptions;
import de.lardtom.propwash.api.drone.AutonomyResult;
import de.lardtom.propwash.api.drone.DroneView;
import de.lardtom.propwash.api.flight.AssistOutput;
import de.lardtom.propwash.api.flight.FlightAssist;
import de.lardtom.propwash.api.flight.FlightState;
import de.lardtom.propwash.build.DroneBuild;
import de.lardtom.propwash.content.BuildSlots;
import de.lardtom.propwash.content.DroneAssembly;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

final class ServerJmpCheck {
    static final int START_TICK = 90;
    static final int LIMIT_TICKS = 400;
    private static final double CLIMB = 2.5;
    private static final List<Flight> FLIGHTS = new ArrayList<>();
    private static @Nullable String result;

    private ServerJmpCheck() {
    }

    private static final class Flight {
        final String preset;
        final Entity drone;
        final ServerPlayer pilot;
        final double startY;
        double maxY;
        int doneAt = -1;

        Flight(String preset, Entity drone, ServerPlayer pilot) {
            this.preset = preset;
            this.drone = drone;
            this.pilot = pilot;
            this.startY = drone.getY();
            this.maxY = this.startY;
        }
    }

    static @Nullable String result() {
        return result;
    }

    static void tick(MinecraftServer server, int ticks, @Nullable BlockPos platform) {
        if (result != null || platform == null || ticks < START_TICK) {
            return;
        }
        try {
            if (ticks == START_TICK) {
                String failed = start(server, platform);
                if (failed != null) {
                    finish(failed);
                }
                return;
            }
            boolean all = true;
            for (Flight flight : FLIGHTS) {
                flight.maxY = Math.max(flight.maxY, flight.drone.getY());
                if (flight.doneAt < 0 && flight.maxY - flight.startY >= CLIMB) {
                    flight.doneAt = ticks - START_TICK;
                }
                all &= flight.doneAt >= 0;
            }
            if (all) {
                List<String> parts = new ArrayList<>();
                for (Flight flight : FLIGHTS) {
                    parts.add(String.format(Locale.ROOT, "%s %.2f m nach %d Ticks", flight.preset, flight.maxY - flight.startY, flight.doneAt));
                }
                Constants.LOG.info("[Server-Rauchtest] JMP: an der Werkbank gebaut und per Autonomie gestartet: {}", parts);
                finish("");
            } else if (ticks - START_TICK >= LIMIT_TICKS) {
                List<String> slow = new ArrayList<>();
                for (Flight flight : FLIGHTS) {
                    if (flight.doneAt < 0) {
                        slow.add(String.format(Locale.ROOT, "%s nur %.2f m", flight.preset, flight.maxY - flight.startY));
                    }
                }
                finish("JMP-Drohnen steigen nicht: " + slow);
            }
        } catch (RuntimeException e) {
            Constants.LOG.error("[Server-Rauchtest] JMP", e);
            finish(e.toString());
        }
    }

    private static void finish(String outcome) {
        for (Flight flight : FLIGHTS) {
            PropwashApi.drones().autonomy().stop(flight.drone);
            flight.drone.discard();
            TestPilots.leave(flight.pilot);
        }
        FLIGHTS.clear();
        result = outcome;
    }

    private static @Nullable String start(MinecraftServer server, BlockPos platform) {
        ServerLevel level = server.overworld();
        int index = 0;
        for (JmpPresets.Entry entry : JmpPresets.ALL) {
            SimpleContainer parts = new SimpleContainer(BuildSlots.COUNT);
            parts.setItem(BuildSlots.FRAME, part(entry.frame()));
            parts.setItem(BuildSlots.STACK, part(entry.stack()));
            for (int i = 0; i < DroneBuild.MOTOR_COUNT; i++) {
                parts.setItem(BuildSlots.MOTOR + i, part(entry.motor()));
                parts.setItem(BuildSlots.PROP + i, part(entry.prop()));
            }
            parts.setItem(BuildSlots.VIDEO, part(entry.video()));
            parts.setItem(BuildSlots.BATTERY, part(entry.battery()));
            ItemStack drone = DroneAssembly.assemble(parts);
            if (drone.isEmpty()) {
                return "Werkbank baut " + entry.path() + " nicht: " + DroneAssembly.check(parts);
            }
            BlockPos ground = platform.offset(index == 0 ? -2 : 2, -1, -2);
            Vec3 click = new Vec3(ground.getX() + 0.5, ground.getY() + 1.0, ground.getZ() + 0.5);
            ServerPlayer pilot = TestPilots.join(server, level, "PropwashJmp" + index, click.add(0.0, 0.0, 2.0));
            Set<UUID> before = new HashSet<>();
            for (DroneView view : PropwashApi.drones().dronesNear(level, click, 3.0, false)) {
                before.add(view.entity().getUUID());
            }
            pilot.setItemInHand(InteractionHand.MAIN_HAND, drone);
            drone.useOn(new UseOnContext(pilot, InteractionHand.MAIN_HAND, new BlockHitResult(click, Direction.UP, ground, false)));
            pilot.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            Entity placed = null;
            for (DroneView view : PropwashApi.drones().dronesNear(level, click, 3.0, false)) {
                if (!before.contains(view.entity().getUUID())) {
                    placed = view.entity();
                }
            }
            if (placed == null) {
                TestPilots.leave(pilot);
                return entry.path() + " nicht abgestellt";
            }
            FLIGHTS.add(new Flight(entry.path(), placed, pilot));
            double target = placed.getY() + 5.0;
            AutonomyResult started = PropwashApi.drones().autonomy().start(placed, pilot, new Hold(target),
                    AutonomyOptions.of(ResourceLocation.fromNamespaceAndPath("propwash_devtest", "jmp_" + index))
                            .maxDuration(Duration.ofSeconds(60)).takeoff(5.0));
            if (started != AutonomyResult.STARTED) {
                return entry.path() + ": Autonomie startet nicht: " + started;
            }
            index++;
        }
        return null;
    }

    private static ItemStack part(String path) {
        ResourceLocation id = path.contains(":") ? ResourceLocation.parse(path) : ResourceLocation.fromNamespaceAndPath("justmoreparts", path);
        ItemStack stack = PropwashApi.partItems().stack(id);
        if (stack.isEmpty()) {
            throw new IllegalStateException("kein Item für " + id);
        }
        return stack;
    }

    private record Hold(double targetY) implements FlightAssist {
        @Override
        public void update(FlightState state, AssistOutput output) {
            output.holdAltitude(this.targetY);
        }
    }
}
