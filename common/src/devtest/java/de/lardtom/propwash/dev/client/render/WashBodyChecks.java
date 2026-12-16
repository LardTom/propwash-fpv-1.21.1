package de.lardtom.propwash.dev.client.render;

import com.mojang.blaze3d.platform.NativeImage;
import de.lardtom.propwash.build.DroneBuild;
import de.lardtom.propwash.content.ContentIds;
import de.lardtom.propwash.core.CoreComponents;
import de.lardtom.propwash.dev.SelfTest;
import de.lardtom.propwash.drone.DroneInteractions;
import de.lardtom.propwash.drone.DroneModule;
import de.lardtom.propwash.drone.DronePiloting;
import de.lardtom.propwash.drone.PilotMode;
import de.lardtom.propwash.drone.QuadcopterEntity;
import de.lardtom.propwash.drone.client.PilotBodyPose;
import de.lardtom.propwash.drone.client.PilotSession;
import de.lardtom.propwash.drone.client.RemoteHoldPose;
import de.lardtom.propwash.drone.client.dust.DustConfig;
import de.lardtom.propwash.drone.client.dust.DustEffects;
import de.lardtom.propwash.drone.client.dust.WashParticle;
import de.lardtom.propwash.drone.client.render.DroneRenderConfig;
import de.lardtom.propwash.drone.client.render.DroneRenderConfigTab;
import de.lardtom.propwash.drone.client.render.FpvPropPass;
import de.lardtom.propwash.drone.dust.DustModel;
import de.lardtom.propwash.input.client.InputSelfTests;
import de.lardtom.propwash.ui.client.ConfiguratorScreen;
import de.lardtom.propwash.video.client.VideoState;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

public final class WashBodyChecks {
    private static final int SETTLE = 20;
    private static final int CHANGED = 40;
    private static final int MIN_FRAMES = 10;
    private static final double HOVER_HEIGHT = 0.4;
    private static final float MOTOR = 0.45F;
    private static final int AHEAD = 3;
    private static final String DRONE = "drone";
    private static final String BLOCKS = "blocks";
    private static final String GROUND = "ground";
    private static final String BASE = "base";
    private static final String MARK = "mark";
    private static final String RESTORE = "restore";

    private record Restore(boolean enabled, float intensity, ParticleStatus particles) {
    }

    private WashBodyChecks() {
    }

    public static void register() {
        SelfTest.step("render: Staub und Prop-Wash unter einer schwebenden Drohne (DustEffects, WashParticle), Partikel zählen, Bildschirmfoto",
                600, WashBodyChecks::dustStep);
        SelfTest.step("render: Spieler hält die Funke in der dritten Person (RemoteHoldPose über HumanoidModel und ItemInHandLayer), Bildschirmfoto",
                300, WashBodyChecks::remoteStep);
        SelfTest.step("render: Tab Darstellung im K-Menü (DroneRenderConfigTab) mit Staub-Einstellung, Bildschirmfoto", 120, WashBodyChecks::tabStep);
        SelfTest.step("render: Props der eigenen Drohne im FPV-Bild (FpvPropPass), Bildschirmfoto mit und ohne Props", 900, WashBodyChecks::fpvPropsStep);
    }

    private static SelfTest.StepResult dustStep(SelfTest.StepContext ctx) {
        Minecraft mc = Minecraft.getInstance();
        MinecraftServer server = ctx.server();
        Map<String, Object> state = ctx.state();
        if (server == null || mc.player == null || mc.level == null) {
            return SelfTest.StepResult.fail("keine Welt oder kein integrierter Server");
        }
        look(mc, 30.0F);
        if (ctx.tick() == 0) {
            mc.options.hideGui = true;
            DustConfig config = DustConfig.get();
            state.put(RESTORE, new Restore(config.enabled, config.intensity, mc.options.particles().get()));
            config.enabled = true;
            config.intensity = DustModel.MAX_INTENSITY;
            mc.options.particles().set(ParticleStatus.ALL);
            Map<BlockPos, BlockState> saved = new LinkedHashMap<>();
            state.put(BLOCKS, saved);
            server.execute(() -> spawnHover(server, state, saved));
            return SelfTest.StepResult.pending();
        }
        Object id = state.get(DRONE);
        if (id instanceof String problem) {
            return finishDust(mc, server, state, SelfTest.StepResult.fail(problem));
        }
        if (!(id instanceof Integer entityId) || !(mc.level.getEntity(entityId) instanceof QuadcopterEntity drone)) {
            return ctx.tick() > 200 ? finishDust(mc, server, state, SelfTest.StepResult.fail("Drohne kam nicht beim Client an")) : SelfTest.StepResult.pending();
        }
        if (!state.containsKey(BASE)) {
            drone.setArmed(false);
            drone.setMotorOutputs(0.0F, 0.0F, 0.0F, 0.0F);
            if (!state.containsKey(MARK)) {
                state.put(MARK, ctx.tick());
            }
            if (ctx.tick() < (int) state.get(MARK) + SETTLE) {
                return SelfTest.StepResult.pending();
            }
            if (DustEffects.live() > 0) {
                return finishDust(mc, server, state, SelfTest.StepResult.fail("Staub ohne laufende Motoren: " + DustEffects.live()));
            }
            state.put(BASE, photo(mc, "staub-aus"));
            state.put("spawned", DustEffects.spawnedTotal());
            state.put(MARK, ctx.tick());
            return SelfTest.StepResult.pending();
        }
        drone.setArmed(true);
        drone.setMotorOutputs(MOTOR, MOTOR, MOTOR, MOTOR);
        if (DustEffects.live() > DustModel.Detail.ALL.cap) {
            return finishDust(mc, server, state, SelfTest.StepResult.fail("mehr Staubpartikel als erlaubt: " + DustEffects.live()));
        }
        long spawned = DustEffects.spawnedTotal() - (long) state.get("spawned");
        int dust = DustEffects.liveOf(WashParticle.Style.DUST);
        if (ctx.tick() < (int) state.get(MARK) + 40 || dust < 10) {
            if (ctx.tick() > (int) state.get(MARK) + 300) {
                return finishDust(mc, server, state, SelfTest.StepResult.fail("kein Staub beim Schweben: " + spawned + " erzeugt, " + dust + " aktiv, "
                        + DustEffects.lastWash(drone) + ", Boden " + DustEffects.lastGround(drone) + ", Motor " + drone.motorOutput(0)));
            }
            return SelfTest.StepResult.pending();
        }
        if (DustEffects.untextured() > 0) {
            return finishDust(mc, server, state, SelfTest.StepResult.fail("Staubpartikel ohne Textur: " + DustEffects.untextured()));
        }
        Photo on = photo(mc, "staub-an");
        Photo off = (Photo) state.get(BASE);
        double changed = on.changedShare(off, 0.3, 0.3, 0.7, 0.65);
        String report = String.format(Locale.ROOT, "%d Partikel erzeugt, %d Staub aktiv, %d im Partikel-Motor, %s, Boden %s, Bildmitte %.1f %% anders, Fotos %s und %s",
                spawned, dust, DustEffects.live(), DustEffects.lastWash(drone), DustEffects.lastGround(drone), changed * 100.0, off.file, on.file);
        if (changed < 0.004) {
            return finishDust(mc, server, state, SelfTest.StepResult.fail("Staub im Bild nicht zu sehen: " + report));
        }
        ctx.log(report);
        return finishDust(mc, server, state, SelfTest.StepResult.pass());
    }

    private static void spawnHover(MinecraftServer server, Map<String, Object> state, Map<BlockPos, BlockState> saved) {
        ServerPlayer player = server.getPlayerList().getPlayers().get(0);
        ServerLevel level = player.serverLevel();
        int x = player.getBlockX();
        int z = player.getBlockZ() + AHEAD;
        int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
        BlockPos center = new BlockPos(x, top - 1, z);
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                BlockPos pos = center.offset(dx, 0, dz);
                saved.putIfAbsent(pos, level.getBlockState(pos));
                level.setBlockAndUpdate(pos, Blocks.SAND.defaultBlockState());
            }
        }
        QuadcopterEntity drone = DroneModule.DRONE.get().create(level);
        if (drone == null) {
            state.put(DRONE, "Drohne nicht erzeugt");
            return;
        }
        drone.moveTo(x + 0.5, top + HOVER_HEIGHT, z + 0.5, 0.0F, 0.0F);
        drone.setBuild(DroneBuild.RACER);
        drone.setNoGravity(true);
        if (!level.addFreshEntity(drone)) {
            state.put(DRONE, "addFreshEntity fehlgeschlagen");
            return;
        }
        state.put(GROUND, center);
        state.put(DRONE, drone.getId());
    }

    private static SelfTest.StepResult finishDust(Minecraft mc, MinecraftServer server, Map<String, Object> state, SelfTest.StepResult result) {
        mc.options.hideGui = false;
        if (state.get(RESTORE) instanceof Restore restore) {
            DustConfig config = DustConfig.get();
            config.enabled = restore.enabled();
            config.intensity = restore.intensity();
            mc.options.particles().set(restore.particles());
        }
        Object id = state.get(DRONE);
        @SuppressWarnings("unchecked")
        Map<BlockPos, BlockState> saved = (Map<BlockPos, BlockState>) state.get(BLOCKS);
        server.execute(() -> {
            ServerLevel level = server.getPlayerList().getPlayers().get(0).serverLevel();
            if (id instanceof Integer entityId && level.getEntity(entityId) instanceof QuadcopterEntity drone) {
                drone.discard();
            }
            if (saved != null) {
                saved.forEach(level::setBlockAndUpdate);
            }
        });
        return result;
    }

    private static SelfTest.StepResult remoteStep(SelfTest.StepContext ctx) {
        Minecraft mc = Minecraft.getInstance();
        MinecraftServer server = ctx.server();
        Map<String, Object> state = ctx.state();
        if (server == null || mc.player == null || mc.level == null) {
            return SelfTest.StepResult.fail("keine Welt oder kein integrierter Server");
        }
        look(mc, 10.0F);
        mc.player.yBodyRot = 0.0F;
        mc.player.yBodyRotO = 0.0F;
        mc.player.yHeadRot = 0.0F;
        mc.player.yHeadRotO = 0.0F;
        if (ctx.tick() == 0) {
            mc.options.hideGui = true;
            mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
            server.execute(() -> server.getPlayerList().getPlayers().get(0).setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY));
            return SelfTest.StepResult.pending();
        }
        if (ctx.tick() < SETTLE) {
            return SelfTest.StepResult.pending();
        }
        if (!state.containsKey(BASE)) {
            state.put(BASE, photo(mc, "funke-dritte-aus"));
            server.execute(() -> server.getPlayerList().getPlayers().get(0).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(DroneModule.REMOTE.get())));
            return SelfTest.StepResult.pending();
        }
        if (!ContentIds.isRemote(mc.player.getMainHandItem())) {
            return ctx.tick() < 200 ? SelfTest.StepResult.pending() : finishRemote(mc, server, SelfTest.StepResult.fail("Funke kommt nicht in die Hand"));
        }
        if (!state.containsKey("held")) {
            state.put("held", ctx.tick());
            state.put("frames", RemoteHoldPose.frames());
            return SelfTest.StepResult.pending();
        }
        if (ctx.tick() < (int) state.get("held") + SETTLE) {
            return SelfTest.StepResult.pending();
        }
        int frames = RemoteHoldPose.frames() - (int) state.get("frames");
        Photo on = photo(mc, "funke-dritte-an");
        Photo off = (Photo) state.get(BASE);
        double changed = on.changedShare(off, 0.3, 0.3, 0.7, 0.8);
        String report = String.format(Locale.ROOT, "Hand %s, %d Bilder mit Funke vor der Brust, %.1f %% der Bildmitte verändert, Fotos %s und %s",
                RemoteHoldPose.holdingArm(mc.player), frames, changed * 100.0, off.file, on.file);
        if (RemoteHoldPose.holdingArm(mc.player) == null || frames < MIN_FRAMES || changed < 0.01) {
            return finishRemote(mc, server, SelfTest.StepResult.fail("Funke in der dritten Person nicht gehalten: " + report));
        }
        ctx.log(report);
        return finishRemote(mc, server, SelfTest.StepResult.pass());
    }

    private static SelfTest.StepResult finishRemote(Minecraft mc, MinecraftServer server, SelfTest.StepResult result) {
        mc.options.hideGui = false;
        mc.options.setCameraType(CameraType.FIRST_PERSON);
        server.execute(() -> server.getPlayerList().getPlayers().get(0).setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY));
        return result;
    }

    private static SelfTest.StepResult tabStep(SelfTest.StepContext ctx) {
        Minecraft mc = Minecraft.getInstance();
        if (ctx.tick() == 0) {
            mc.options.hideGui = false;
            ConfiguratorScreen.open(null, "drone_render");
            return SelfTest.StepResult.pending();
        }
        if (ctx.tick() < SETTLE) {
            return SelfTest.StepResult.pending();
        }
        if (!(mc.screen instanceof ConfiguratorScreen screen)) {
            return SelfTest.StepResult.fail("K-Menü nicht offen: " + mc.screen);
        }
        if (!(screen.activeTab() instanceof DroneRenderConfigTab tab)) {
            mc.setScreen(null);
            return SelfTest.StepResult.fail("Tab Darstellung nicht aktiv: " + screen.activeTab());
        }
        int frames = screen.extractedFrames("drone_render");
        mc.getToasts().clear();
        if (frames < 5 && ctx.tick() < 100 || ctx.tick() < SETTLE + 5) {
            return SelfTest.StepResult.pending();
        }
        Photo photo = photo(mc, "tab-darstellung");
        String errors = String.valueOf(screen.tabErrors());
        DustConfig before = DustConfig.get().copy();
        float changed = before.intensity >= 0.8F ? 0.2F : 0.9F;
        String problem = null;
        try {
            tab.dustDraft().intensity = changed;
            if (DustConfig.get().intensity != before.intensity) {
                problem = "Tab verändert die Staub-Einstellung vor dem Speichern";
            } else {
                tab.save();
                if (DustConfig.get().intensity != changed) {
                    problem = "Speichern übernimmt die Staub-Stärke nicht: " + DustConfig.get().intensity;
                }
            }
        } finally {
            DustConfig.CONFIG.set(before);
        }
        mc.setScreen(null);
        String report = String.format(Locale.ROOT, "%d Bilder gezeichnet, Fehler %s, Streuung %.1f, Foto %s", frames, errors, photo.spread(), photo.file);
        if (problem != null) {
            return SelfTest.StepResult.fail(problem + ": " + report);
        }
        if (frames < 5 || !screen.tabErrors().isEmpty() || photo.spread() < 8.0) {
            return SelfTest.StepResult.fail("Tab Darstellung zeichnet nicht: " + report);
        }
        ctx.log(report);
        return SelfTest.StepResult.pass();
    }

    private static SelfTest.StepResult fpvPropsStep(SelfTest.StepContext ctx) {
        Minecraft mc = Minecraft.getInstance();
        MinecraftServer server = ctx.server();
        Map<String, Object> state = ctx.state();
        if (server == null || mc.player == null || mc.level == null) {
            return SelfTest.StepResult.fail("keine Welt oder kein integrierter Server");
        }
        if (ctx.tick() == 0) {
            mc.options.hideGui = true;
            look(mc, 10.0F);
            state.put(RESTORE, DroneRenderConfig.get().fpvProps);
            DroneRenderConfig.get().fpvProps = true;
            InputSelfTests.plugRadio();
            server.execute(() -> startFpv(server, state));
            return SelfTest.StepResult.pending();
        }
        Object id = state.get(DRONE);
        if (id instanceof String problem) {
            return finishFpv(mc, server, state, SelfTest.StepResult.fail(problem));
        }
        if (!(id instanceof Integer entityId)) {
            return SelfTest.StepResult.pending();
        }
        PilotSession session = PilotSession.INSTANCE;
        QuadcopterEntity drone = session.drone();
        boolean ready = session.isActive() && session.isFpv() && drone != null && drone.getId() == entityId && mc.getCameraEntity() == drone
                && VideoState.INSTANCE.status() == VideoState.LinkStatus.CONNECTED;
        if (!ready) {
            return ctx.tick() > 300 ? finishFpv(mc, server, state, SelfTest.StepResult.fail("FPV startet nicht: aktiv " + session.isActive()
                    + ", FPV " + session.isFpv() + ", Kamera " + mc.getCameraEntity() + ", Video " + VideoState.INSTANCE.status())) : SelfTest.StepResult.pending();
        }
        drone.setArmed(true);
        if (!state.containsKey(MARK)) {
            state.put(MARK, ctx.tick());
            return SelfTest.StepResult.pending();
        }
        int mark = (int) state.get(MARK);
        if (!state.containsKey(BASE)) {
            if (ctx.tick() < mark + SETTLE) {
                return SelfTest.StepResult.pending();
            }
            state.put("passes", FpvPropPass.passes());
            state.put("deferred", FpvPropPass.deferred());
            state.put("posed", PilotBodyPose.posedFrames());
            state.put(BASE, Boolean.TRUE);
            state.put(MARK, ctx.tick());
            return SelfTest.StepResult.pending();
        }
        if (!state.containsKey("on")) {
            if (ctx.tick() < mark + SETTLE) {
                return SelfTest.StepResult.pending();
            }
            state.put("on", photo(mc, "fpv-props-an"));
            state.put("passesOn", FpvPropPass.passes() - (int) state.get("passes"));
            state.put("deferredOn", FpvPropPass.deferred() - (int) state.get("deferred"));
            FpvPropPass.forceWorld(true);
            state.put(MARK, ctx.tick());
            return SelfTest.StepResult.pending();
        }
        if (!state.containsKey("world")) {
            if (ctx.tick() < mark + SETTLE) {
                return SelfTest.StepResult.pending();
            }
            state.put("world", photo(mc, "fpv-props-welt"));
            FpvPropPass.forceWorld(false);
            DroneRenderConfig.get().fpvProps = false;
            state.put(MARK, ctx.tick());
            return SelfTest.StepResult.pending();
        }
        if (ctx.tick() < mark + SETTLE) {
            return SelfTest.StepResult.pending();
        }
        Photo off = photo(mc, "fpv-props-aus");
        Photo on = (Photo) state.get("on");
        Photo world = (Photo) state.get("world");
        int passes = (int) state.get("passesOn");
        int deferred = (int) state.get("deferredOn");
        double changed = on.changedShare(off, 0.0, 0.0, 1.0, 1.0);
        double fromWorld = on.changedShare(world, 0.0, 0.0, 1.0, 1.0);
        long posed = PilotBodyPose.posedFrames() - (long) state.get("posed");
        String report = String.format(Locale.ROOT, "eigener Durchgang %d Bilder (%d zurückgestellt, aus: %s), Bild mit Props %.1f %% anders als ohne, "
                        + "%.1f %% anders als mit Props im Welt-Durchgang, Pilotenkörper %d Bilder in FPV-Haltung, Fotos %s, %s und %s",
                passes, deferred, FpvPropPass.disabled(), changed * 100.0, fromWorld * 100.0, posed, on.file, world.file, off.file);
        if (passes < MIN_FRAMES || FpvPropPass.disabled()) {
            return finishFpv(mc, server, state, SelfTest.StepResult.fail("FPV-Props nicht im eigenen Durchgang: " + report));
        }
        if (changed < 0.005) {
            return finishFpv(mc, server, state, SelfTest.StepResult.fail("Props im FPV-Bild nicht zu sehen: " + report));
        }
        if (posed < MIN_FRAMES) {
            return finishFpv(mc, server, state, SelfTest.StepResult.fail("Pilotenkörper nicht in FPV-Haltung gezeichnet: " + report));
        }
        ctx.log(report);
        return finishFpv(mc, server, state, SelfTest.StepResult.pass());
    }

    private static void startFpv(MinecraftServer server, Map<String, Object> state) {
        ServerPlayer player = server.getPlayerList().getPlayers().get(0);
        ServerLevel level = player.serverLevel();
        player.setGameMode(GameType.CREATIVE);
        DronePiloting.pilotedBy(player.getUUID()).ifPresent(DronePiloting::release);
        player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(BuiltInRegistries.ITEM.get(ContentIds.GOGGLES_ANALOG)));
        int x = player.getBlockX();
        int z = player.getBlockZ() + 6;
        int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
        QuadcopterEntity drone = DroneModule.DRONE.get().create(level);
        if (drone == null) {
            state.put(DRONE, "Drohne nicht erzeugt");
            return;
        }
        drone.moveTo(x + 0.5, top + 0.05, z + 0.5, 180.0F, 0.0F);
        drone.setBuild(DroneBuild.RACER);
        drone.setBatteryCharge(1.0F);
        if (!level.addFreshEntity(drone)) {
            state.put(DRONE, "addFreshEntity fehlgeschlagen");
            return;
        }
        ItemStack remote = new ItemStack(DroneModule.REMOTE.get());
        remote.set(CoreComponents.BOUND_DRONE.get(), DroneInteractions.binding(drone));
        player.setItemInHand(InteractionHand.MAIN_HAND, remote);
        DronePiloting.StartResult result = DronePiloting.tryStart(player, drone, PilotMode.FPV);
        state.put(DRONE, result == DronePiloting.StartResult.STARTED ? (Object) drone.getId() : "DronePiloting.tryStart: " + result);
    }

    private static SelfTest.StepResult finishFpv(Minecraft mc, MinecraftServer server, Map<String, Object> state, SelfTest.StepResult result) {
        mc.options.hideGui = false;
        FpvPropPass.forceWorld(false);
        if (state.get(RESTORE) instanceof Boolean props) {
            DroneRenderConfig.get().fpvProps = props;
        }
        InputSelfTests.unplugRadio();
        Object id = state.get(DRONE);
        server.execute(() -> {
            ServerPlayer player = server.getPlayerList().getPlayers().get(0);
            ServerLevel level = player.serverLevel();
            if (id instanceof Integer entityId && level.getEntity(entityId) instanceof QuadcopterEntity drone) {
                DronePiloting.release(drone);
                drone.discard();
            }
            player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        });
        return result;
    }

    private static void look(Minecraft mc, float pitch) {
        mc.player.setYRot(0.0F);
        mc.player.yRotO = 0.0F;
        mc.player.setXRot(pitch);
        mc.player.xRotO = pitch;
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
        static int distance(int a, int b) {
            return Math.abs((a >> 16 & 0xFF) - (b >> 16 & 0xFF)) + Math.abs((a >> 8 & 0xFF) - (b >> 8 & 0xFF)) + Math.abs((a & 0xFF) - (b & 0xFF));
        }

        double changedShare(Photo before, double x0, double y0, double x1, double y1) {
            if (before.rgb.length != this.rgb.length) {
                return 1.0;
            }
            int changed = 0;
            int total = 0;
            for (int y = (int) (this.height * y0); y < (int) (this.height * y1); y++) {
                for (int x = (int) (this.width * x0); x < (int) (this.width * x1); x++) {
                    total++;
                    if (distance(this.rgb[y * this.width + x], before.rgb[y * this.width + x]) > CHANGED) {
                        changed++;
                    }
                }
            }
            return total == 0 ? 0.0 : changed / (double) total;
        }

        double spread() {
            double sum = 0.0;
            double squares = 0.0;
            for (int value : this.rgb) {
                double luma = 0.299 * (value >> 16 & 0xFF) + 0.587 * (value >> 8 & 0xFF) + 0.114 * (value & 0xFF);
                sum += luma;
                squares += luma * luma;
            }
            double mean = sum / this.rgb.length;
            return Math.sqrt(Math.max(0.0, squares / this.rgb.length - mean * mean));
        }
    }
}
