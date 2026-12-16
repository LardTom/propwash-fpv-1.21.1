package de.lardtom.propwash.dev.client.camdrones;

import de.lardtom.camdrones.client.planner.CamSettingsTab;
import de.lardtom.camdrones.client.planner.MissionService;
import de.lardtom.camdrones.client.planner.MissionServiceScreen;
import de.lardtom.camdrones.client.planner.PlannerScreen;
import de.lardtom.camdrones.client.planner.WaypointPreview;
import de.lardtom.camdrones.crew.client.CrewScreen;
import de.lardtom.camdrones.integration.autonomy.WaypointTaskServer;
import de.lardtom.camdrones.integration.data.CamDroneData;
import de.lardtom.camdrones.integration.data.MissionData;
import de.lardtom.camdrones.logic.mission.Mission;
import de.lardtom.camdrones.logic.mission.Waypoint;
import de.lardtom.camdrones.part.CamPresets;
import de.lardtom.camdrones.planner.PlannerItems;
import de.lardtom.camdrones.planner.PlannerTablets;
import de.lardtom.camdrones.planner.ViewSettings;
import de.lardtom.camdrones.planner.model.EditorState;
import de.lardtom.camdrones.planner.model.EditorTexts;
import de.lardtom.camdrones.planner.model.TabletState;
import de.lardtom.camdrones.planner.model.WaypointField;
import de.lardtom.mobdefense.client.MobDefenseSettingsTab;
import de.lardtom.propwash.api.PropwashApi;
import de.lardtom.propwash.api.part.AccessorySlot;
import de.lardtom.propwash.apiimpl.BuildAccessImpl;
import de.lardtom.propwash.apiimpl.client.ServiceExtensions;
import de.lardtom.propwash.build.AccessoryType;
import de.lardtom.propwash.build.DroneBuild;
import de.lardtom.propwash.dev.SelfTest;
import de.lardtom.propwash.dev.SelfTest.StepResult;
import de.lardtom.propwash.drone.DroneModule;
import de.lardtom.propwash.drone.DronePiloting;
import de.lardtom.propwash.drone.QuadcopterEntity;
import de.lardtom.propwash.platform.Services;
import de.lardtom.propwash.ui.client.ConfiguratorScreen;
import de.lardtom.propwash.ui.client.config.ConfigTabs;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.lang.reflect.Method;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

public final class PlannerWindowSelfTests {
    private static final ResourceLocation DISPENSER = ResourceLocation.fromNamespaceAndPath("mobdefense", "dispenser_mount");
    private static final int ARROWS = 16;
    private static final int[][] CLICKS = {{1, 3}, {3, 2}, {3, -1}, {1, -3}};
    private static final int CLICK_TICKS = 30;
    private static final AtomicReference<String> SETUP = new AtomicReference<>();
    private static final AtomicReference<String> SERVER = new AtomicReference<>();
    private static volatile int droneId = -1;
    private static volatile BlockPos origin = BlockPos.ZERO;
    private static final int COMPARE_SCALE = 2;
    private static Integer savedScale;

    private PlannerWindowSelfTests() {
    }

    public static void register() {
        SelfTest.step("planer-fenster: Wegpunkte per Block-Klick, Editor mit Karte, Dispenser an Punkt 3, Senden und Start, Vorschau in der Welt",
                20 * 150, ctx -> guarded(ctx, PlannerWindowSelfTests::mission));
        SelfTest.step("planer-fenster: Wartung der Kino mit Mission und Crew, Service-Fenster (Kamera-Ansicht gesperrt), Crew-Fenster, Einstell-Tab Camera Drones",
                20 * 30, ctx -> guarded(ctx, PlannerWindowSelfTests::windows));
        SelfTest.step("planer-fenster: Einstell-Tab Dispenser-Kadenz (Mob Defense) mit zwei Reglern", 20 * 10, PlannerWindowSelfTests::cadenceTab);
    }

    private static StepResult cadenceTab(SelfTest.StepContext ctx) {
        Minecraft minecraft = Minecraft.getInstance();
        if (ctx.tick() == 0) {
            ConfigTabs.open(null, MobDefenseSettingsTab.ID);
            return StepResult.pending();
        }
        if (!(minecraft.screen instanceof ConfiguratorScreen)) {
            return ctx.tick() < 60 ? StepResult.pending() : StepResult.fail("Konfigurator nicht offen: " + minecraft.screen);
        }
        if (ctx.tick() < 30) {
            return StepResult.pending();
        }
        MobDefenseSettingsTab tab = MobDefenseSettingsTab.active();
        if (tab == null || tab.delaySlider() == null || tab.intervalSlider() == null) {
            minecraft.setScreen(null);
            return StepResult.fail("Einstell-Tab Dispenser-Kadenz nicht aufgebaut");
        }
        Screenshot.grab(Services.PLATFORM.getGameDir().toFile(), "mobdefense-settings.png", minecraft.getMainRenderTarget(), message -> {
        });
        ctx.log("Kadenz-Tab offen: Verzögerung " + tab.setting().delayTicks() + " Ticks, Abstand " + tab.setting().intervalTicks() + " Ticks");
        minecraft.setScreen(null);
        return StepResult.pass();
    }

    private interface Body {
        StepResult run(SelfTest.StepContext ctx, MinecraftServer server, Minecraft minecraft) throws ReflectiveOperationException;
    }

    private static StepResult guarded(SelfTest.StepContext ctx, Body body) {
        MinecraftServer server = ctx.server();
        Minecraft minecraft = Minecraft.getInstance();
        if (server == null || minecraft.player == null || minecraft.gameMode == null) {
            return StepResult.fail("kein integrierter Server oder Spieler");
        }
        StepResult result;
        try {
            result = body.run(ctx, server, minecraft);
        } catch (ReflectiveOperationException | RuntimeException e) {
            result = StepResult.fail(e.toString());
        }
        if (result.status() != SelfTest.Status.PENDING) {
            minecraft.setScreen(null);
            restoreScale(minecraft);
            server.execute(() -> cleanup(server));
        }
        return result;
    }

    private static StepResult mission(SelfTest.StepContext ctx, MinecraftServer server, Minecraft minecraft) throws ReflectiveOperationException {
        if (ctx.tick() == 0) {
            SETUP.set(null);
            SERVER.set(null);
            server.execute(() -> setupMission(server));
            return StepResult.pending();
        }
        String setup = SETUP.get();
        if (setup == null) {
            return StepResult.pending();
        }
        if (!setup.equals("OK")) {
            return StepResult.fail(setup);
        }
        String phase = (String) ctx.state().getOrDefault("phase", "click");
        int since = (int) ctx.state().getOrDefault("since", 0);
        int t = ctx.tick() - since;
        switch (phase) {
            case "click" -> {
                if (!PlannerItems.isPlanner(minecraft.player.getMainHandItem())) {
                    return t < 100 ? StepResult.pending() : StepResult.fail("Tablet nicht in der Hand");
                }
                int index = t / CLICK_TICKS;
                if (t % CLICK_TICKS == 5 && index < CLICKS.length) {
                    BlockPos pos = origin.offset(CLICKS[index][0], 0, CLICKS[index][1]);
                    Vec3 top = Vec3.atCenterOf(pos).add(0.0, 0.5, 0.0);
                    minecraft.gameMode.useItemOn(minecraft.player, InteractionHand.MAIN_HAND, new BlockHitResult(top, Direction.UP, pos, false));
                }
                if (index >= CLICKS.length) {
                    next(ctx, "placed");
                }
            }
            case "placed" -> {
                Mission mission = PlannerTablets.read(minecraft.player.getMainHandItem()).activeMission();
                if (mission.size() < CLICKS.length) {
                    return t < 200 ? StepResult.pending() : StepResult.fail(mission.size() + " von " + CLICKS.length + " Wegpunkten im Tablet");
                }
                ctx.log(mission.size() + " Wegpunkte per Block-Klick im Tablet");
                compareScale(minecraft);
                minecraft.gameMode.useItem(minecraft.player, InteractionHand.MAIN_HAND);
                next(ctx, "open");
            }
            case "open" -> {
                if (!(minecraft.screen instanceof PlannerScreen screen)) {
                    return t < 100 ? StepResult.pending() : StepResult.fail("Editor nicht offen: " + minecraft.screen);
                }
                if (t < 40) {
                    return StepResult.pending();
                }
                if (!screen.state().mapExpanded()) {
                    Method toggle = PlannerScreen.class.getDeclaredMethod("toggleMap");
                    toggle.setAccessible(true);
                    toggle.invoke(screen);
                    if (!screen.state().mapExpanded()) {
                        return StepResult.fail("Karte im Editor lässt sich nicht einblenden");
                    }
                    ctx.state().put("since", ctx.tick());
                    return StepResult.pending();
                }
                if (t < 60) {
                    return StepResult.pending();
                }
                Screenshot.grab(Services.PLATFORM.getGameDir().toFile(), "camdrones-planner.png", minecraft.getMainRenderTarget(), message -> {
                });
                EditorState state = screen.state();
                if (state.mission().size() != CLICKS.length) {
                    return StepResult.fail("Editor zeigt " + state.mission().size() + " Wegpunkte");
                }
                state.select(EditorState.Selection.waypoint(2));
                Waypoint before = state.mission().waypoints().get(2);
                if (call(screen, "stepDetail", WaypointField.ACTION.ordinal(), 1) || call(screen, "stepDetail", WaypointField.LIGHT.ordinal(), 1)) {
                    return StepResult.fail("Foto/Video oder Licht lässt sich am Wegpunkt einstellen");
                }
                if (!state.mission().waypoints().get(2).equals(before)) {
                    return StepResult.fail("Wegpunkt 3 durch gesperrte Zeile verändert");
                }
                if (!call(screen, "stepDetail", WaypointField.ACCESSORY.ordinal(), 1)) {
                    return StepResult.fail("Zubehör an Wegpunkt 3 lässt sich nicht einstellen");
                }
                Waypoint.Accessory accessory = state.mission().waypoints().get(2).accessory();
                if (accessory != Waypoint.Accessory.ACTION_1) {
                    return StepResult.fail("Zubehör an Wegpunkt 3: " + accessory);
                }
                footer(screen, EditorTexts.Footer.SAVE);
                footer(screen, EditorTexts.Footer.SEND);
                next(ctx, "sent");
            }
            case "sent" -> {
                if (t == 1) {
                    SERVER.set(null);
                    server.execute(() -> SERVER.set(storedMission(server)));
                }
                String stored = SERVER.get();
                if (stored == null || stored.startsWith("WAIT")) {
                    if (stored != null && t % 10 == 0) {
                        SERVER.set(null);
                        server.execute(() -> SERVER.set(storedMission(server)));
                    }
                    return t < 200 ? StepResult.pending() : StepResult.fail("Mission nicht an der Drohne: " + stored);
                }
                if (!stored.equals("OK")) {
                    return StepResult.fail(stored);
                }
                if (!(minecraft.screen instanceof PlannerScreen screen)) {
                    return StepResult.fail("Editor nach dem Senden zu: " + minecraft.screen);
                }
                Screenshot.grab(Services.PLATFORM.getGameDir().toFile(), "camdrones-planner-sent.png", minecraft.getMainRenderTarget(), message -> {
                });
                footer(screen, EditorTexts.Footer.START);
                ctx.log("Mission per Editor gesendet (Dispenser an Punkt 3) und gestartet");
                minecraft.setScreen(null);
                restoreScale(minecraft);
                server.execute(() -> {
                    ServerPlayer player = player(server);
                    player.teleportTo(player.serverLevel(), origin.getX() - 9.5, origin.getY() + 1.0, origin.getZ() + 0.5, -90.0F, -30.0F);
                });
                next(ctx, "preview");
            }
            case "preview" -> {
                if (t < 30) {
                    return StepResult.pending();
                }
                int drawn = WaypointPreview.lastDrawn();
                if (drawn < CLICKS.length) {
                    return StepResult.fail("Vorschau zeichnet " + drawn + " Marker");
                }
                Screenshot.grab(Services.PLATFORM.getGameDir().toFile(), "camdrones-preview.png", minecraft.getMainRenderTarget(), message -> {
                });
                ctx.log("Vorschau in der Welt: " + drawn + " Marker, " + WaypointPreview.shapes().size() + " Formen");
                next(ctx, "fly");
            }
            case "fly" -> {
                List<String> seen = WaypointTaskServer.reports().stream().map(r -> (r.index() + 1) + ":" + r.task() + ":" + r.outcome()).toList();
                if (!seen.contains("3:accessory.1:DONE")) {
                    return t < 20 * 110 ? StepResult.pending() : StepResult.fail("Berichte " + seen);
                }
                if (ctx.state().putIfAbsent("asked", t) == null) {
                    SERVER.set(null);
                    server.execute(() -> SERVER.set(arrows(server)));
                    return StepResult.pending();
                }
                String result = SERVER.get();
                if (result == null) {
                    return StepResult.pending();
                }
                if (result.startsWith("FAIL")) {
                    return StepResult.fail(result);
                }
                ctx.log("Berichte " + seen + ", " + result);
                return StepResult.pass();
            }
            default -> {
                return StepResult.fail("unbekannte Phase " + phase);
            }
        }
        return StepResult.pending();
    }

    private static StepResult windows(SelfTest.StepContext ctx, MinecraftServer server, Minecraft minecraft) {
        if (ctx.tick() == 0) {
            SETUP.set(null);
            server.execute(() -> setupCine(server));
            return StepResult.pending();
        }
        String setup = SETUP.get();
        if (setup == null) {
            return StepResult.pending();
        }
        if (!setup.equals("OK")) {
            return StepResult.fail(setup);
        }
        String phase = (String) ctx.state().getOrDefault("phase", "service");
        int t = ctx.tick() - (int) ctx.state().getOrDefault("since", 0);
        switch (phase) {
            case "service" -> {
                Entity drone = minecraft.level == null ? null : minecraft.level.getEntity(droneId);
                if (drone == null) {
                    return t < 100 ? StepResult.pending() : StepResult.fail("Kino am Client nicht da");
                }
                if (!(minecraft.screen instanceof MissionServiceScreen screen)) {
                    List<String> header = ServiceExtensions.visible(drone).stream().map(e -> e.id().toString()).toList();
                    if (!header.contains(MissionService.ID.toString()) || header.stream().noneMatch(id -> id.startsWith("camdrones:crew"))) {
                        return StepResult.fail("Wartung der Kino ohne Mission- oder Crew-Knopf: " + header);
                    }
                    ctx.state().put("header", header);
                    minecraft.setScreen(new MissionServiceScreen(drone, null));
                    return StepResult.pending();
                }
                if (t < 30) {
                    return StepResult.pending();
                }
                Optional<?> view = ViewSettings.read(drone);
                screen.stepView(1);
                if (!view.equals(ViewSettings.read(drone))) {
                    return StepResult.fail("Kamera-Ansicht lässt sich umstellen");
                }
                ctx.state().put("view", view);
                Screenshot.grab(Services.PLATFORM.getGameDir().toFile(), "camdrones-service.png", minecraft.getMainRenderTarget(), message -> {
                });
                minecraft.setScreen(new CrewScreen(drone, null));
                next(ctx, "crew");
            }
            case "crew" -> {
                if (!(minecraft.screen instanceof CrewScreen)) {
                    return StepResult.fail("Crew-Fenster nicht offen: " + minecraft.screen);
                }
                if (t < 30) {
                    return StepResult.pending();
                }
                Screenshot.grab(Services.PLATFORM.getGameDir().toFile(), "camdrones-crew.png", minecraft.getMainRenderTarget(), message -> {
                });
                minecraft.setScreen(null);
                ConfigTabs.open(null, CamSettingsTab.ID);
                next(ctx, "settings");
            }
            case "settings" -> {
                if (!(minecraft.screen instanceof ConfiguratorScreen)) {
                    return t < 60 ? StepResult.pending() : StepResult.fail("Konfigurator nicht offen: " + minecraft.screen);
                }
                if (t < 30) {
                    return StepResult.pending();
                }
                CamSettingsTab tab = CamSettingsTab.active();
                if (tab == null || tab.volumeSlider() == null || tab.servoSlider() == null || tab.previewButton() == null) {
                    return StepResult.fail("Einstell-Tab Camera Drones nicht aufgebaut");
                }
                Screenshot.grab(Services.PLATFORM.getGameDir().toFile(), "camdrones-settings.png", minecraft.getMainRenderTarget(), message -> {
                });
                ctx.log("Wartung zeigt " + ctx.state().get("header") + "; Service-, Crew-Fenster und Einstell-Tab offen, Kamera-Ansicht bleibt "
                        + ctx.state().get("view"));
                return StepResult.pass();
            }
            default -> {
                return StepResult.fail("unbekannte Phase " + phase);
            }
        }
        return StepResult.pending();
    }

    private static void compareScale(Minecraft minecraft) {
        if (savedScale == null) {
            savedScale = minecraft.options.guiScale().get();
            minecraft.options.guiScale().set(COMPARE_SCALE);
            minecraft.resizeDisplay();
        }
    }

    private static void restoreScale(Minecraft minecraft) {
        if (savedScale != null) {
            minecraft.options.guiScale().set(savedScale);
            minecraft.resizeDisplay();
            savedScale = null;
        }
    }

    private static void next(SelfTest.StepContext ctx, String phase) {
        ctx.state().put("phase", phase);
        ctx.state().put("since", ctx.tick());
    }

    private static boolean call(PlannerScreen screen, String name, int row, int direction) throws ReflectiveOperationException {
        Method method = PlannerScreen.class.getDeclaredMethod(name, int.class, int.class, boolean.class, boolean.class);
        method.setAccessible(true);
        return (boolean) method.invoke(screen, row, direction, false, false);
    }

    private static void footer(PlannerScreen screen, EditorTexts.Footer which) throws ReflectiveOperationException {
        Method method = PlannerScreen.class.getDeclaredMethod("footer", EditorTexts.Footer.class);
        method.setAccessible(true);
        method.invoke(screen, which);
    }

    private static ServerPlayer player(MinecraftServer server) {
        return server.getPlayerList().getPlayers().get(0);
    }

    private static void setupMission(MinecraftServer server) {
        ServerPlayer player = player(server);
        ServerLevel level = player.serverLevel();
        DronePiloting.pilotedBy(player.getUUID()).ifPresent(DronePiloting::release);
        AccessoryType dispenser = AccessoryType.byId(DISPENSER).orElse(null);
        Optional<net.minecraft.world.item.Item> planner = PlannerItems.flightPlanner();
        if (dispenser == null || planner.isEmpty()) {
            SETUP.set("Dispenser " + (dispenser != null) + ", Flugplaner " + planner.isPresent());
            return;
        }
        int x = (int) Math.floor(player.getX()) + 40;
        int z = (int) Math.floor(player.getZ());
        int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
        origin = new BlockPos(x, top - 1, z);
        player.teleportTo(level, x + 0.5, top, z + 0.5, -90.0F, 50.0F);
        QuadcopterEntity drone = DroneModule.DRONE.get().create(level);
        if (drone == null) {
            SETUP.set("Drohne nicht erzeugt");
            return;
        }
        drone.moveTo(x - 1.5, top, z + 0.5, 0.0F, 0.0F);
        drone.setBuild(DroneBuild.FREESTYLE.withAccessory(dispenser));
        drone.setBatteryCharge(1.0F);
        if (!level.addFreshEntity(drone)) {
            SETUP.set("addFreshEntity fehlgeschlagen");
            return;
        }
        droneId = drone.getId();
        boolean loaded = PropwashApi.accessories().inventory(drone, AccessorySlot.FRONT).map(inventory -> {
            inventory.set(0, new ItemStack(Items.ARROW, ARROWS));
            return true;
        }).orElse(false);
        if (!loaded) {
            SETUP.set("Dispenser-Halterung ohne Fach");
            return;
        }
        ItemStack tablet = new ItemStack(planner.get());
        PlannerTablets.write(tablet, TabletState.EMPTY);
        if (!PlannerTablets.pairDrone(player, tablet, drone) || PlannerTablets.link(tablet).isEmpty()) {
            SETUP.set("Tablet nicht mit der Drohne verknüpft");
            return;
        }
        player.setItemInHand(InteractionHand.MAIN_HAND, tablet);
        WaypointTaskServer.clearReports();
        SETUP.set("OK");
    }

    private static void setupCine(MinecraftServer server) {
        ServerPlayer player = player(server);
        ServerLevel level = player.serverLevel();
        DronePiloting.pilotedBy(player.getUUID()).ifPresent(DronePiloting::release);
        QuadcopterEntity drone = DroneModule.DRONE.get().create(level);
        if (drone == null) {
            SETUP.set("Kino nicht erzeugt");
            return;
        }
        drone.moveTo(player.getX() + 3.0, player.getY(), player.getZ(), 0.0F, 0.0F);
        drone.setBuild(BuildAccessImpl.requireBuild(CamPresets.CINE.build()));
        drone.setBatteryCharge(1.0F);
        if (!level.addFreshEntity(drone)) {
            SETUP.set("addFreshEntity fehlgeschlagen");
            return;
        }
        droneId = drone.getId();
        ItemStack tablet = new ItemStack(PlannerItems.flightPlanner().orElseThrow());
        PlannerTablets.pairDrone(player, tablet, drone);
        SETUP.set("OK");
    }

    private static String storedMission(MinecraftServer server) {
        Entity drone = player(server).serverLevel().getEntity(droneId);
        if (drone == null) {
            return "FAIL Drohne verschwunden";
        }
        MissionData data = PropwashApi.droneData().get(drone, CamDroneData.mission());
        Optional<Mission> mission = data == null ? Optional.empty() : data.mission();
        if (mission.isEmpty() || mission.get().size() < CLICKS.length) {
            return "WAIT " + mission.map(Mission::size).orElse(0) + " Wegpunkte an der Drohne";
        }
        Waypoint.Accessory accessory = mission.get().waypoints().get(2).accessory();
        return accessory == Waypoint.Accessory.ACTION_1 ? "OK" : "FAIL Zubehör an Punkt 3 an der Drohne: " + accessory;
    }

    private static String arrows(MinecraftServer server) {
        Entity drone = player(server).serverLevel().getEntity(droneId);
        if (drone == null) {
            return "FAIL Drohne verschwunden";
        }
        int flying = drone.level().getEntitiesOfClass(AbstractArrow.class, drone.getBoundingBox().inflate(48.0)).size();
        int left = PropwashApi.accessories().inventory(drone, AccessorySlot.FRONT).map(inventory -> inventory.get(0).getCount()).orElse(-1);
        if (flying < 1 && left >= ARROWS) {
            return "FAIL kein Pfeil geflogen, " + left + " Pfeile im Fach";
        }
        return flying + " Pfeile in der Welt, " + left + " im Fach";
    }

    private static void cleanup(MinecraftServer server) {
        ServerPlayer player = player(server);
        Entity drone = player.serverLevel().getEntity(droneId);
        if (drone != null) {
            drone.discard();
        }
        if (PlannerItems.isPlanner(player.getMainHandItem())) {
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        }
        player.serverLevel().getEntitiesOfClass(AbstractArrow.class, player.getBoundingBox().inflate(96.0)).forEach(Entity::discard);
    }
}
