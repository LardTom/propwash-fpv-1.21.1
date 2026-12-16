package de.lardtom.propwash.drone.client;

import de.lardtom.camdrones.client.gimbal.GimbalClient;
import de.lardtom.camdrones.client.gimbal.model.PilotView;
import de.lardtom.camdrones.crew.CrewData;
import de.lardtom.camdrones.crew.GimbalData;
import de.lardtom.camdrones.integration.CamControl;
import de.lardtom.camdrones.integration.data.CamDroneData;
import de.lardtom.camdrones.integration.data.MissionData;
import de.lardtom.camdrones.integration.data.MissionStatus;
import de.lardtom.camdrones.logic.mission.Mission;
import de.lardtom.camdrones.logic.mission.Waypoint;
import de.lardtom.camdrones.net.CamNetwork;
import de.lardtom.camdrones.net.MissionCommand;
import de.lardtom.camdrones.part.CamPresets;
import de.lardtom.camdrones.planner.PlannerOwners;
import de.lardtom.propwash.accessory.client.AddonCamera;
import de.lardtom.propwash.api.PropwashApi;
import de.lardtom.propwash.api.client.PropwashClientApi;
import de.lardtom.propwash.api.client.camera.GimbalProvider;
import de.lardtom.propwash.apiimpl.BuildAccessImpl;
import de.lardtom.propwash.dev.SelfTest;
import de.lardtom.propwash.dev.SelfTest.StepResult;
import de.lardtom.propwash.content.ContentIds;
import de.lardtom.propwash.core.CoreComponents;
import de.lardtom.propwash.drone.DroneInteractions;
import de.lardtom.propwash.drone.DroneModule;
import de.lardtom.propwash.drone.DronePiloting;
import de.lardtom.propwash.drone.PilotMode;
import de.lardtom.propwash.drone.QuadcopterEntity;
import de.lardtom.propwash.input.DeviceProfile;
import de.lardtom.propwash.input.InputConfig;
import de.lardtom.propwash.input.SwitchAssignment;
import de.lardtom.propwash.input.client.InputSelfTests;
import de.lardtom.propwash.input.client.SimulatedGlfw;
import de.lardtom.propwash.platform.Services;
import de.lardtom.propwash.rescue.client.AutonomyLabels;
import de.lardtom.propwash.video.client.SpectateSession;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

public final class GimbalCameraSelfTests {
    private static final double TILT = -45.0;
    private static final int PILLAR = 3;
    private static final String RADIO_GUID = "0300000009120000544f000000020000";
    private static final int VIEW_BUTTON = 13;
    private static volatile SimulatedGlfw.Pad radio;
    private static final AtomicReference<String> STARTED = new AtomicReference<>();
    private static volatile int droneId = -1;
    private static volatile BlockPos pillar;
    private static volatile UUID serial;

    private GimbalCameraSelfTests() {
    }

    public static void registerSpectator() {
        SelfTest.step("gimbal: Zuschauer-Bild – Kino fliegt Mission ohne Pilot, Live-Bild über OperatorView mit Gimbal, Bildschirmfoto", 20 * 70, ctx -> {
            MinecraftServer server = ctx.server();
            if (server == null) {
                return StepResult.fail("kein integrierter Server");
            }
            StepResult result = spectate(ctx, server);
            if (result.status() != SelfTest.Status.PENDING) {
                server.execute(() -> release(server));
            }
            return result;
        });
    }

    public static void register() {
        SelfTest.step("gimbal: Kino im FPV, Kamera-Gimbal über AddonCamera, Neigung -45° wirkt aufs Bild, Bildschirmfotos", 20 * 40, ctx -> {
            MinecraftServer server = ctx.server();
            if (server == null) {
                return StepResult.fail("kein integrierter Server");
            }
            StepResult result = run(ctx, server);
            if (result.status() != SelfTest.Status.PENDING) {
                radio = null;
                InputSelfTests.unplugRadio();
                server.execute(() -> release(server));
            }
            return result;
        });
    }

    private static String spectateProblem(Minecraft minecraft, Entity drone) {
        SpectateSession session = SpectateSession.INSTANCE;
        de.lardtom.propwash.video.net.ChannelListS2C.Entry entry = session.entry(drone.getUUID());
        net.minecraft.network.chat.Component blocker = session.blocker(minecraft, entry);
        return "Pilot aktiv " + de.lardtom.propwash.drone.client.PilotSession.INSTANCE.isActive() + ", ohne Pilot " + AutonomyLabels.active(drone)
                + ", Kanal-Eintrag " + (entry != null) + " (" + session.channels().size() + " Kanäle, erlaubt " + session.allowed() + "), Brille "
                + SpectateSession.goggles(minecraft) + ", Hinderung " + (blocker == null ? "keine" : blocker.getString()) + ", Fenster "
                + (minecraft.screen == null ? "keins" : minecraft.screen.getClass().getSimpleName());
    }

    private static StepResult spectate(SelfTest.StepContext ctx, MinecraftServer server) {
        Minecraft minecraft = Minecraft.getInstance();
        if (ctx.tick() == 0) {
            STARTED.set(null);
            server.execute(() -> mission(server));
            return StepResult.pending();
        }
        String setup = STARTED.get();
        if (setup == null) {
            return StepResult.pending();
        }
        if (!setup.equals("OK")) {
            return StepResult.fail(setup);
        }
        Entity drone = minecraft.level == null ? null : minecraft.level.getEntity(droneId);
        if (drone == null) {
            return ctx.tick() < 100 ? StepResult.pending() : StepResult.fail("Kino am Client nicht da");
        }
        String phase = (String) ctx.state().getOrDefault("phase", "start");
        int t = ctx.tick() - (int) ctx.state().getOrDefault("since", 0);
        switch (phase) {
            case "start" -> {
                if (!CamNetwork.sendToServer(new MissionCommand.Request(serial, MissionCommand.Command.START, 0))) {
                    return ctx.tick() < 60 ? StepResult.pending() : StepResult.fail("MissionCommand lässt sich nicht senden");
                }
                next(ctx, "flying");
            }
            case "flying" -> {
                if (!AutonomyLabels.active(drone)) {
                    return t < 20 * 40 ? StepResult.pending() : StepResult.fail("Kino fliegt die Mission nicht ohne Pilot");
                }
                if (!PropwashClientApi.spectate(drone)) {
                    return t < 20 * 45 ? StepResult.pending() : StepResult.fail("Live-Bild lässt sich nicht öffnen (OperatorView.spectate): " + spectateProblem(minecraft, drone));
                }
                next(ctx, "watching");
            }
            case "watching" -> {
                SpectateSession session = SpectateSession.INSTANCE;
                if (!session.active() || !drone.getUUID().equals(session.target())) {
                    return t < 200 ? StepResult.pending() : StepResult.fail("Zuschauer-Sitzung startet nicht: aktiv " + session.active());
                }
                if (!ctx.state().containsKey("frames")) {
                    ctx.state().put("frames", AddonCamera.appliedFrames());
                    ctx.state().put("watched", t);
                    return StepResult.pending();
                }
                if (t < (int) ctx.state().get("watched") + 60) {
                    return StepResult.pending();
                }
                int frames = AddonCamera.appliedFrames() - (int) ctx.state().get("frames");
                if (frames <= 0) {
                    return StepResult.fail("Zuschauer-Bild ohne Gimbal");
                }
                if (GimbalClient.provider().image(drone, true) != PilotView.Image.GIMBAL) {
                    return StepResult.fail("Zuschauer sieht nicht das Gimbal-Bild");
                }
                Screenshot.grab(Services.PLATFORM.getGameDir().toFile(), "camdrones-zuschauer.png", minecraft.getMainRenderTarget(), message -> {
                });
                session.stop(minecraft, true);
                ctx.log("Live-Bild der Kino im Missionsflug: " + frames + " Bilder über das Gimbal");
                return StepResult.pass();
            }
            default -> {
                return StepResult.fail("unbekannte Phase " + phase);
            }
        }
        return StepResult.pending();
    }

    private static void next(SelfTest.StepContext ctx, String phase) {
        ctx.state().put("phase", phase);
        ctx.state().put("since", ctx.tick());
    }

    private static void mission(MinecraftServer server) {
        ServerPlayer player = server.getPlayerList().getPlayers().get(0);
        ServerLevel level = player.serverLevel();
        DronePiloting.pilotedBy(player.getUUID()).ifPresent(DronePiloting::release);
        player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(BuiltInRegistries.ITEM.get(ContentIds.GOGGLES_DIGITAL)));
        QuadcopterEntity drone = DroneModule.DRONE.get().create(level);
        if (drone == null) {
            STARTED.set("Kino nicht erzeugt");
            return;
        }
        drone.moveTo(player.getX() + 5.0, player.getY(), player.getZ(), 0.0F, 0.0F);
        drone.setBuild(BuildAccessImpl.requireBuild(CamPresets.CINE.build()));
        drone.setBatteryCharge(1.0F);
        if (!level.addFreshEntity(drone)) {
            STARTED.set("addFreshEntity fehlgeschlagen");
            return;
        }
        droneId = drone.getId();
        UUID id = UUID.randomUUID();
        PropwashApi.droneData().set(drone, CamDroneData.serial(), id);
        PlannerOwners.claim(drone, player.getUUID());
        serial = id;
        List<Waypoint> waypoints = new ArrayList<>();
        for (double dz : new double[]{6.0, 14.0, 22.0, 30.0}) {
            waypoints.add(Waypoint.at(drone.getX(), drone.getY() + 8.0, drone.getZ() + dz));
        }
        PropwashApi.droneData().set(drone, CamDroneData.mission(), MissionData.of(Mission.of(waypoints).withEnd(Mission.End.HOVER).withBaseSpeed(3.0)));
        PropwashApi.droneData().set(drone, CamDroneData.missionState(), MissionStatus.IDLE);
        GimbalData data = CrewData.get(drone);
        CrewData.set(drone, data.withSetting(data.setting().withTilt(-30.0)));
        STARTED.set("OK");
    }

    private static StepResult run(SelfTest.StepContext ctx, MinecraftServer server) {
        if (ctx.tick() == 0) {
            STARTED.set(null);
            radio = InputSelfTests.plugRadio();
            server.execute(() -> start(server));
            return StepResult.pending();
        }
        String started = STARTED.get();
        if (started == null) {
            return StepResult.pending();
        }
        if (!started.equals("STARTED")) {
            return StepResult.fail("DronePiloting.tryStart: " + started);
        }
        QuadcopterEntity drone = PilotSession.INSTANCE.drone();
        if (!PilotSession.INSTANCE.isActive() || !PilotSession.INSTANCE.isFpv() || drone == null || drone.getId() != droneId) {
            return ctx.tick() < 200 ? StepResult.pending() : StepResult.fail("FPV-Sitzung mit der Kino startet nicht: aktiv " + PilotSession.INSTANCE.isActive()
                    + ", FPV " + PilotSession.INSTANCE.isFpv() + ", Drohne " + drone);
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (ctx.state().putIfAbsent("since", ctx.tick()) == null) {
            return StepResult.pending();
        }
        String phase = (String) ctx.state().getOrDefault("phase", "bind");
        int t = ctx.tick() - (int) ctx.state().getOrDefault("since", 0);
        SimulatedGlfw.Pad tx = radio;
        switch (phase) {
            case "bind" -> {
                DeviceProfile profile = InputConfig.get().profile(RADIO_GUID);
                if (tx == null || profile == null) {
                    return t < 100 ? StepResult.pending() : StepResult.fail("simulierte Funke ohne Profil");
                }
                if (!ctx.state().containsKey("bound")) {
                    InputConfig config = InputConfig.get();
                    config.profile(RADIO_GUID).setAddonBinding(CamControl.PILOT_VIEW.id(), SwitchAssignment.button(VIEW_BUTTON, false));
                    InputConfig.commit(config);
                    ctx.state().put("bound", t);
                    return StepResult.pending();
                }
                int bound = (int) ctx.state().get("bound");
                tx.buttons[VIEW_BUTTON] = t >= bound + 10 && t < bound + 20 ? (byte) 1 : (byte) 0;
                if (GimbalClient.provider().image(drone, false) == PilotView.Image.GIMBAL) {
                    tx.buttons[VIEW_BUTTON] = 0;
                    ctx.state().put("phase", "level");
                    ctx.state().put("since", ctx.tick());
                    return StepResult.pending();
                }
                return t < 200 ? StepResult.pending() : StepResult.fail("Taste Kamera-Bild schaltet nicht aufs Gimbal");
            }
            case "level" -> {
                GimbalProvider provider = AddonCamera.provider(drone);
                if (provider != GimbalClient.provider()) {
                    return t < 100 ? StepResult.pending() : StepResult.fail("Kamera-Gimbal nicht bei AddonCamera: " + provider);
                }
                if (t == 20) {
                    ctx.state().put("frames", AddonCamera.appliedFrames());
                }
                if (t < 60) {
                    return StepResult.pending();
                }
                int frames = AddonCamera.appliedFrames() - (int) ctx.state().get("frames");
                if (frames <= 0) {
                    return StepResult.fail("FPV-Bild ohne Gimbal (AddonCamera.apply nie)");
                }
                Screenshot.grab(Services.PLATFORM.getGameDir().toFile(), "camdrones-gimbal-level.png", minecraft.getMainRenderTarget(), message -> {
                });
                ctx.state().put("level", GimbalClient.tilt(drone));
                ctx.log(frames + " FPV-Bilder mit Gimbal, Neigung " + format(GimbalClient.tilt(drone)));
                int id = drone.getId();
                server.execute(() -> {
                    Entity entity = server.overworld().getEntity(id);
                    if (entity != null) {
                        GimbalData data = CrewData.get(entity);
                        CrewData.set(entity, data.withSetting(data.setting().withTilt(TILT)));
                    }
                });
                ctx.state().put("phase", "tilt");
                ctx.state().put("since", ctx.tick());
            }
            case "tilt" -> {
                if (!ctx.state().containsKey("taken")) {
                    if (!(Math.abs(CrewData.get(drone).setting().tilt() - TILT) < 0.5)) {
                        return t < 100 ? StepResult.pending() : StepResult.fail("Gimbal-Daten erreichen den Client nicht");
                    }
                    GimbalClient.control().release();
                    ctx.state().put("taken", t);
                    return StepResult.pending();
                }
                double tilt = GimbalClient.tilt(drone);
                if (!(Math.abs(tilt - TILT) < 2.0)) {
                    return t < 200 ? StepResult.pending() : StepResult.fail("Neigung bleibt bei " + format(tilt) + " statt " + format(TILT));
                }
                if (t < 40) {
                    return StepResult.pending();
                }
                Screenshot.grab(Services.PLATFORM.getGameDir().toFile(), "camdrones-gimbal-tilt.png", minecraft.getMainRenderTarget(), message -> {
                });
                ctx.log("Neigung " + format((double) ctx.state().get("level")) + " → " + format(tilt) + ", Gimbal-Bild fotografiert");
                return StepResult.pass();
            }
            default -> {
                return StepResult.fail("unbekannte Phase " + phase);
            }
        }
        return StepResult.pending();
    }

    private static void start(MinecraftServer server) {
        ServerPlayer player = server.getPlayerList().getPlayers().get(0);
        ServerLevel level = player.serverLevel();
        player.setGameMode(GameType.CREATIVE);
        DronePiloting.pilotedBy(player.getUUID()).ifPresent(DronePiloting::release);
        player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(BuiltInRegistries.ITEM.get(ContentIds.GOGGLES_DIGITAL)));
        BlockPos ground = BlockPos.containing(player.getX() + 8.0, player.getY() - 0.5, player.getZ());
        for (int i = 1; i <= PILLAR; i++) {
            level.setBlockAndUpdate(ground.above(i), Blocks.STONE.defaultBlockState());
        }
        pillar = ground;
        QuadcopterEntity drone = DroneModule.DRONE.get().create(level);
        if (drone == null) {
            STARTED.set("Kino nicht erzeugt");
            return;
        }
        drone.moveTo(ground.getX() + 0.5, ground.getY() + PILLAR + 1.0, ground.getZ() + 0.5, 90.0F, 0.0F);
        drone.setBuild(BuildAccessImpl.requireBuild(CamPresets.CINE.build()));
        drone.setBatteryCharge(1.0F);
        if (!level.addFreshEntity(drone)) {
            STARTED.set("addFreshEntity fehlgeschlagen");
            return;
        }
        droneId = drone.getId();
        ItemStack remote = new ItemStack(DroneModule.REMOTE.get());
        remote.set(CoreComponents.BOUND_DRONE.get(), DroneInteractions.binding(drone));
        player.setItemInHand(InteractionHand.MAIN_HAND, remote);
        STARTED.set(DronePiloting.tryStart(player, drone, PilotMode.FPV).name());
    }

    private static void release(MinecraftServer server) {
        ServerPlayer player = server.getPlayerList().getPlayers().get(0);
        DronePiloting.pilotedBy(player.getUUID()).ifPresent(DronePiloting::release);
        Entity drone = player.serverLevel().getEntity(droneId);
        if (drone != null) {
            drone.discard();
        }
        player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        if (pillar != null) {
            for (int i = 1; i <= PILLAR; i++) {
                player.serverLevel().setBlockAndUpdate(pillar.above(i), Blocks.AIR.defaultBlockState());
            }
        }
    }

    private static String format(double degrees) {
        return String.format(Locale.ROOT, "%.1f°", degrees);
    }
}
