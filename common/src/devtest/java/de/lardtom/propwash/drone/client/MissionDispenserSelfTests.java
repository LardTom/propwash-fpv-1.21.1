package de.lardtom.propwash.drone.client;

import de.lardtom.camdrones.integration.autonomy.WaypointTaskServer;
import de.lardtom.camdrones.integration.data.CamDroneData;
import de.lardtom.camdrones.integration.data.MissionData;
import de.lardtom.camdrones.integration.data.MissionStatus;
import de.lardtom.camdrones.logic.mission.Mission;
import de.lardtom.camdrones.logic.mission.Waypoint;
import de.lardtom.camdrones.net.CamNetwork;
import de.lardtom.camdrones.net.MissionCommand;
import de.lardtom.camdrones.planner.PlannerItems;
import de.lardtom.camdrones.planner.PlannerOwners;
import de.lardtom.propwash.api.PropwashApi;
import de.lardtom.propwash.api.part.AccessorySlot;
import de.lardtom.propwash.apiimpl.ExtensionTabs;
import de.lardtom.propwash.build.AccessoryType;
import de.lardtom.propwash.build.DroneBuild;
import de.lardtom.propwash.content.ContentTab;
import de.lardtom.propwash.dev.SelfTest;
import de.lardtom.propwash.dev.SelfTest.StepResult;
import de.lardtom.propwash.drone.DroneModule;
import de.lardtom.propwash.drone.DronePiloting;
import de.lardtom.propwash.drone.QuadcopterEntity;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

public final class MissionDispenserSelfTests {
    private static final ResourceLocation DISPENSER = ResourceLocation.fromNamespaceAndPath("mobdefense", "dispenser_mount");
    private static final int ARROWS = 16;
    private static final AtomicReference<String> SETUP = new AtomicReference<>();
    private static final AtomicReference<String> RESULT = new AtomicReference<>();
    private static volatile UUID serial;
    private static volatile int droneId = -1;

    private MissionDispenserSelfTests() {
    }

    public static void register() {
        SelfTest.step("planer: Flight Planner im Propwash-Tab, Rezept und Fortschritt geladen", 40, ctx -> {
            MinecraftServer server = ctx.server();
            if (server == null) {
                return StepResult.fail("kein integrierter Server");
            }
            if (ContentTab.contents().stream().noneMatch(PlannerItems::isPlanner)) {
                List<ItemStack> collected = PropwashApi.creativeTab().collect();
                return StepResult.fail("Flight Planner fehlt im Propwash-Tab (angemeldet " + PlannerItems.registered() + ", Planer-Stapel "
                        + PlannerItems.creativeStacks().size() + ", API-Einträge " + collected.size() + ", davon Planer "
                        + collected.stream().filter(PlannerItems::isPlanner).count() + ", eigener Tab camdrones "
                        + ExtensionTabs.INSTANCE.hasTab("camdrones") + ", Tab-Register " + BuiltInRegistries.CREATIVE_MODE_TAB.keySet() + ")");
            }
            ResourceLocation id = ResourceLocation.fromNamespaceAndPath("camdrones", "flight_planner");
            if (server.getRecipeManager().byKey(id).isEmpty()) {
                return StepResult.fail("Rezept " + id + " nicht geladen");
            }
            ResourceLocation advancement = ResourceLocation.fromNamespaceAndPath("camdrones", "recipes/tools/flight_planner");
            if (server.getAdvancements().get(advancement) == null) {
                return StepResult.fail("Fortschritt " + advancement + " nicht geladen");
            }
            ctx.log("im Propwash-Tab, Rezept " + id + ", Fortschritt " + advancement);
            return StepResult.pass();
        });
        SelfTest.step("planer: Mission ohne Pilot löst an Punkt 3 den Dispenser aus (wie Kamera-Selbsttest 705)", 20 * 120, ctx -> {
            MinecraftServer server = ctx.server();
            if (server == null) {
                return StepResult.fail("kein integrierter Server");
            }
            StepResult result = run(ctx, server);
            if (result.status() == SelfTest.Status.FAIL) {
                server.execute(() -> cleanup(server));
            }
            return result;
        });
    }

    private static StepResult run(SelfTest.StepContext ctx, MinecraftServer server) {
        if (ctx.tick() == 0) {
            SETUP.set(null);
            RESULT.set(null);
            server.execute(() -> setup(server));
            return StepResult.pending();
        }
        String setup = SETUP.get();
        if (setup == null) {
            return StepResult.pending();
        }
        if (!setup.equals("OK")) {
            return StepResult.fail(setup);
        }
        if (ctx.state().get("sent") == null) {
            if (!CamNetwork.sendToServer(new MissionCommand.Request(serial, MissionCommand.Command.START, 0))) {
                return ctx.tick() < 40 ? StepResult.pending() : StepResult.fail("MissionCommand lässt sich nicht senden");
            }
            ctx.state().put("sent", ctx.tick());
            return StepResult.pending();
        }
        List<String> seen = WaypointTaskServer.reports().stream().map(r -> (r.index() + 1) + ":" + r.task() + ":" + r.outcome()).toList();
        if (!seen.contains("3:accessory.1:DONE")) {
            return ctx.tick() < 20 * 110 ? StepResult.pending() : StepResult.fail("Berichte " + seen);
        }
        if (ctx.state().get("checked") == null) {
            ctx.state().put("checked", ctx.tick());
            server.execute(() -> check(server));
            return StepResult.pending();
        }
        String result = RESULT.get();
        if (result == null) {
            return StepResult.pending();
        }
        if (!result.startsWith("FAIL")) {
            server.execute(() -> cleanup(server));
        }
        return result.startsWith("FAIL") ? StepResult.fail(result) : passWith(ctx, "Berichte " + seen + ", " + result);
    }

    private static StepResult passWith(SelfTest.StepContext ctx, String message) {
        ctx.log(message);
        return StepResult.pass();
    }

    private static void setup(MinecraftServer server) {
        ServerPlayer player = server.getPlayerList().getPlayers().get(0);
        ServerLevel level = player.serverLevel();
        DronePiloting.pilotedBy(player.getUUID()).ifPresent(DronePiloting::release);
        AccessoryType dispenser = AccessoryType.byId(DISPENSER).orElse(null);
        if (dispenser == null) {
            SETUP.set("Dispenser-Halterung " + DISPENSER + " nicht angemeldet");
            return;
        }
        QuadcopterEntity drone = DroneModule.DRONE.get().create(level);
        if (drone == null) {
            SETUP.set("Drohne nicht erzeugt");
            return;
        }
        drone.moveTo(player.getX() + 6.0, player.getY(), player.getZ(), 0.0F, 0.0F);
        drone.setBuild(DroneBuild.FREESTYLE.withAccessory(dispenser));
        drone.setBatteryCharge(1.0F);
        if (!level.addFreshEntity(drone)) {
            SETUP.set("addFreshEntity fehlgeschlagen");
            return;
        }
        droneId = drone.getId();
        UUID id = UUID.randomUUID();
        PropwashApi.droneData().set(drone, CamDroneData.serial(), id);
        PlannerOwners.claim(drone, player.getUUID());
        serial = id;
        boolean loaded = PropwashApi.accessories().inventory(drone, AccessorySlot.FRONT).map(inventory -> {
            inventory.set(0, new ItemStack(Items.ARROW, ARROWS));
            return true;
        }).orElse(false);
        if (!loaded) {
            SETUP.set("Dispenser-Halterung ohne Fach");
            return;
        }
        List<Waypoint> waypoints = new ArrayList<>();
        for (double dz : new double[]{5.0, 11.0, 17.0, 23.0}) {
            waypoints.add(Waypoint.at(drone.getX(), drone.getY() + 6.0, drone.getZ() + dz));
        }
        waypoints.set(2, waypoints.get(2).withAccessory(Waypoint.Accessory.ACTION_1, false).withWait(2.0));
        PropwashApi.droneData().set(drone, CamDroneData.mission(), MissionData.of(Mission.of(waypoints).withEnd(Mission.End.HOVER).withBaseSpeed(4.0)));
        PropwashApi.droneData().set(drone, CamDroneData.missionState(), MissionStatus.IDLE);
        WaypointTaskServer.clearReports();
        SETUP.set("OK");
    }

    private static void check(MinecraftServer server) {
        ServerPlayer player = server.getPlayerList().getPlayers().get(0);
        Entity drone = player.serverLevel().getEntity(droneId);
        if (drone == null) {
            RESULT.set("FAIL Drohne verschwunden");
            return;
        }
        int flying = drone.level().getEntitiesOfClass(AbstractArrow.class, drone.getBoundingBox().inflate(48.0)).size();
        int left = PropwashApi.accessories().inventory(drone, AccessorySlot.FRONT).map(inventory -> inventory.get(0).getCount()).orElse(-1);
        if (flying < 1 && left >= ARROWS) {
            RESULT.set("FAIL kein Pfeil geflogen, " + left + " Pfeile im Fach");
            return;
        }
        RESULT.set(flying + " Pfeile in der Welt, " + left + " im Fach");
    }

    private static void cleanup(MinecraftServer server) {
        ServerPlayer player = server.getPlayerList().getPlayers().get(0);
        Entity drone = player.serverLevel().getEntity(droneId);
        if (drone != null) {
            drone.discard();
        }
    }
}
