package de.lardtom.propwash.dev.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.platform.Window;
import de.lardtom.propwash.bp.content.ComboGoggles;
import de.lardtom.propwash.bp.content.flash.FlashSticks;
import de.lardtom.propwash.build.BatteryType;
import de.lardtom.propwash.build.DroneBuild;
import de.lardtom.propwash.content.Batteries;
import de.lardtom.propwash.content.BatteryChargerBlockEntity;
import de.lardtom.propwash.content.ContentBlocks;
import de.lardtom.propwash.content.ContentIds;
import de.lardtom.propwash.content.DroneAssembly;
import de.lardtom.propwash.content.DroneWorkbenchMenu;
import de.lardtom.propwash.content.client.DroneWorkbenchScreen;
import de.lardtom.propwash.core.CoreComponents;
import de.lardtom.propwash.core.FlightTune;
import de.lardtom.propwash.dev.FlashStickCheck;
import de.lardtom.propwash.dev.SelfTest;
import de.lardtom.propwash.drone.DroneInteractions;
import de.lardtom.propwash.drone.DroneModule;
import de.lardtom.propwash.drone.DronePiloting;
import de.lardtom.propwash.drone.PilotMode;
import de.lardtom.propwash.drone.QuadcopterEntity;
import de.lardtom.propwash.drone.TuneMapping;
import de.lardtom.propwash.drone.client.PilotSession;
import de.lardtom.propwash.race.GateEntity;
import de.lardtom.propwash.race.GateMount;
import de.lardtom.propwash.race.GateSize;
import de.lardtom.propwash.race.RaceModule;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.Button;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.features.TreeFeatures;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Stream;

/**
 * Bilder für das GitHub-README des Backports (tools/github/AUFNAHMEN.md). Läuft nur auf Anfrage mit -PpropwashListing=true
 * und -PpropwashSelftestOnly=listing; ohne die Eigenschaft wird nichts angemeldet. Fotos landen unter screenshots/listing/
 * im Run-Ordner, die Einzelbilder für das GIF unter screenshots/listing/gif/.
 */
public final class ListingShots {
    public static final String PROPERTY = "propwash.selftest.listing";
    private static final String LINE = "de.lardtom.propwash.dev.loader.CreateDroneLineCheck";
    private static final String SCENE = "de.lardtom.propwash.dev.loader.CreateItemScene";
    private static final String STICK_CLIENT = "de.lardtom.propwash.neoforge.bp.content.FlashStickClient";
    private static final int WIDTH = 1920;
    private static final int HEIGHT = 1080;
    private static final int GUI_SCALE = 3;
    private static final int GIF_WIDTH = 960;
    private static final int GIF_HEIGHT = 540;
    private static final float SLOW_RATE = 5.0F;
    private static final int TAIL = 40;
    private static final int MAX_FRAMES = 1600;
    private static final int SETTLE = 24;
    private static final int PRESS_Z = 1;
    private static final int MIXER_Z = -2;
    private static int[] savedWindow;

    private ListingShots() {
    }

    public static void register() {
        if (!Boolean.getBoolean(PROPERTY)) {
            return;
        }
        SelfTest.step("listing: Fenster 1920x1080, GUI-Skala 3", 80, ListingShots::resize);
        SelfTest.step("listing: Create-Fabrik – GIF vom Band, Totale, Ladeturm, Kombibrille", 9000, ListingShots::factory);
        SelfTest.step("listing: Drohne im Abendlicht", 600, ListingShots::sunset);
        SelfTest.step("listing: FPV durch Gates mit OSD", 600, ListingShots::gates);
        SelfTest.step("listing: Werkbank mit Flash-Stick", 600, ListingShots::bench);
        SelfTest.step("listing: Fenster zurück", 5, ListingShots::restore);
    }

    // --- Fenster ---

    private static SelfTest.StepResult resize(SelfTest.StepContext ctx) {
        Minecraft mc = Minecraft.getInstance();
        Window window = mc.getWindow();
        if (ctx.tick() == 0) {
            float density = Math.max(1.0F, (float) window.getWidth() / Math.max(1, window.getScreenWidth()));
            savedWindow = new int[]{window.getScreenWidth(), window.getScreenHeight(), mc.options.guiScale().get()};
            window.setWindowed(Math.round(WIDTH / density), Math.round(HEIGHT / density));
            return SelfTest.StepResult.pending();
        }
        boolean sized = window.getWidth() >= WIDTH && window.getHeight() >= HEIGHT;
        if (!sized && ctx.tick() < 60) {
            return SelfTest.StepResult.pending();
        }
        mc.options.guiScale().set(GUI_SCALE);
        mc.resizeDisplay();
        ctx.log("Fenster " + window.getWidth() + "x" + window.getHeight() + ", GUI " + window.getGuiScaledWidth() + "x" + window.getGuiScaledHeight());
        return SelfTest.StepResult.check(sized, "Fenster nur " + window.getWidth() + "x" + window.getHeight());
    }

    private static SelfTest.StepResult restore(SelfTest.StepContext ctx) {
        Minecraft mc = Minecraft.getInstance();
        mc.options.hideGui = false;
        MinecraftServer server = ctx.server();
        if (server != null) {
            server.execute(() -> {
                server.tickRateManager().setTickRate(20.0F);
                server.tickRateManager().setFrozen(false);
            });
        }
        if (savedWindow != null) {
            mc.options.guiScale().set(savedWindow[2]);
            mc.getWindow().setWindowed(savedWindow[0], savedWindow[1]);
            mc.resizeDisplay();
            savedWindow = null;
        }
        return SelfTest.StepResult.pass();
    }

    // --- 1, 2, 3, 5: Create-Fabrik ---

    @SuppressWarnings("unchecked")
    private static SelfTest.StepResult factory(SelfTest.StepContext ctx) {
        Minecraft mc = Minecraft.getInstance();
        MinecraftServer server = ctx.server();
        if (mc.player == null || mc.level == null || server == null) {
            return SelfTest.StepResult.fail("keine Welt oder kein integrierter Server");
        }
        if (!ComboGoggles.createLoaded()) {
            ctx.log("ohne Create: keine Fabrik");
            return SelfTest.StepResult.pass();
        }
        Map<String, Object> state = ctx.state();
        mc.getToasts().clear();
        if (!state.containsKey("base")) {
            call(LINE, "reset");
            BlockPos base = mc.player.blockPosition().offset(6, 0, -22);
            state.put("base", base);
            state.put("phase", "build");
            state.put("server", new AtomicReference<String>());
            state.put("length", new AtomicReference<Integer>());
            state.put("stop", new AtomicReference<>(Boolean.FALSE));
            state.put("last", new java.util.concurrent.atomic.AtomicInteger(-1));
            state.put("frames", 0);
            state.put("log", new ArrayList<String>());
            clear(gifDir(mc));
            server.execute(() -> {
                server.overworld().setDayTime(5000L);
                ServerPlayer player = server.getPlayerList().getPlayers().get(0);
                player.setGameMode(GameType.CREATIVE);
                player.getAbilities().flying = true;
                player.onUpdateAbilities();
            });
            return SelfTest.StepResult.pending();
        }
        BlockPos base = (BlockPos) state.get("base");
        AtomicReference<String> outcome = (AtomicReference<String>) state.get("server");
        AtomicReference<Integer> length = (AtomicReference<Integer>) state.get("length");
        AtomicReference<Boolean> stop = (AtomicReference<Boolean>) state.get("stop");
        java.util.concurrent.atomic.AtomicInteger last = (java.util.concurrent.atomic.AtomicInteger) state.get("last");
        String phase = (String) state.get("phase");
        if (outcome.get() != null && !outcome.get().isEmpty()) {
            return endFactory(mc, server, state, SelfTest.StepResult.fail("Drohnen-Linie: " + outcome.get()));
        }
        if (!phase.equals("goggles")) {
            mc.options.hideGui = true;
        }
        mc.options.fov().set(phase.equals("warm") || phase.equals("capture") || phase.equals("build") ? 55 : 70);
        mc.options.setCameraType(CameraType.FIRST_PERSON);
        switch (phase) {
            case "build" -> {
                if (length.get() == null) {
                    server.execute(() -> {
                        if (length.get() != null || server.getTickCount() == last.get()) {
                            return;
                        }
                        last.set(server.getTickCount());
                        String out = (String) call(LINE, "tick", server, base, false);
                        if (out != null) {
                            outcome.set(out);
                            return;
                        }
                        try {
                            length.set(decorate(server.overworld(), base));
                        } catch (RuntimeException e) {
                            outcome.set("Dekoration: " + e.getMessage());
                        }
                    });
                    return SelfTest.StepResult.pending();
                }
                state.put("camX", CAM_MIN + 0.8);
                Vec3[] cam = gifCamera(base, CAM_MIN + 0.8);
                aim(mc, server, cam[0], cam[1]);
                server.execute(() -> server.tickRateManager().setTickRate(SLOW_RATE));
                state.put("phase", "warm");
                state.put("at", ctx.tick());
                return SelfTest.StepResult.pending();
            }
            case "warm" -> {
                Vec3[] cam = gifCamera(base, (double) state.get("camX"));
                place(mc, cam[0], cam[1]);
                tickLine(server, base, outcome, stop, last);
                if (ctx.tick() - (int) state.get("at") < 4) {
                    return SelfTest.StepResult.pending();
                }
                state.put("phase", "capture");
                return SelfTest.StepResult.pending();
            }
            case "capture" -> {
                int frames = (int) state.get("frames");
                frame(mc, frames);
                List<String> log = (List<String>) state.get("log");
                String stage = (String) call(LINE, "stage");
                int at = (int) call(LINE, "workpieceAt");
                double item = itemX(mc, base, length.get(), at);
                double camX = (double) state.get("camX");
                // zwei feste Einstellungen (Teile-Einsetzer, dann Zubehör, Flash und Lack), dazwischen ein kurzer Schwenk:
                // ein durchgehender Schwenk macht das GIF doppelt so groß
                double wanted = item > 6.6 ? length.get() - 3.4 : CAM_MIN + 0.8;
                camX += (wanted - camX) * 0.25;
                state.put("camX", camX);
                Vec3[] cam = gifCamera(base, camX);
                place(mc, cam[0], cam[1]);
                log.add(String.format(Locale.ROOT, "%04d %s %d %.2f %.2f", frames, stage, at, item, camX));
                state.put("frames", frames + 1);
                if (!stop.get()) {
                    ItemStack seen = (ItemStack) call(LINE, "seen");
                    if (seen != null && DroneAssembly.isDrone(seen) && at >= length.get() - 2 && !stage.equals("Drohne")) {
                        stop.set(Boolean.TRUE);
                        state.put("stopped", frames);
                    }
                    tickLine(server, base, outcome, stop, last);
                }
                boolean tailDone = state.get("stopped") instanceof Integer stopped && frames - stopped >= TAIL;
                if (tailDone || frames >= MAX_FRAMES) {
                    writeLog(mc, log);
                    ctx.log("GIF: " + (frames + 1) + " Einzelbilder, Linie angehalten bei Bild " + state.get("stopped") + ", Band " + length.get()
                            + " lang; Ablauf in screenshots/listing/gif/stufen.txt");
                    server.execute(() -> {
                        server.tickRateManager().setTickRate(20.0F);
                        server.tickRateManager().setFrozen(true);
                    });
                    state.put("phase", "stills");
                    state.put("shot", 0);
                    state.put("at", ctx.tick());
                }
                return SelfTest.StepResult.pending();
            }
            case "stills" -> {
                int shot = (int) state.get("shot");
                List<Vec3[]> cams = stillCameras(base, length.get());
                List<String> names = List.of("create-overview", "create-charging");
                Vec3[] cam = cams.get(shot);
                place(mc, cam[0], cam[1]);
                if (ctx.tick() - (int) state.get("at") < SETTLE) {
                    return SelfTest.StepResult.pending();
                }
                ctx.log("Foto " + photo(mc, names.get(shot)));
                if (shot + 1 < cams.size()) {
                    state.put("shot", shot + 1);
                    state.put("at", ctx.tick() + 1);
                    return SelfTest.StepResult.pending();
                }
                state.put("phase", "goggles");
                state.put("at", ctx.tick() + 1);
                server.execute(() -> {
                    ServerPlayer player = server.getPlayerList().getPlayers().get(0);
                    player.setItemSlot(EquipmentSlot.HEAD, ComboGoggles.withLens(new ItemStack(BuiltInRegistries.ITEM.get(ContentIds.GOGGLES_ANALOG))));
                    player.getInventory().selected = 0;
                    player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("create", "wrench"))));
                });
                return SelfTest.StepResult.pending();
            }
            case "goggles" -> {
                mc.options.hideGui = false;
                Vec3 press = Vec3.atCenterOf(base.offset(-3, 2, PRESS_Z));
                Vec3 eye = press.add(2.3, 0.4, 2.3);
                place(mc, eye, press);
                if (ctx.tick() - (int) state.get("at") < 50) {
                    return SelfTest.StepResult.pending();
                }
                ctx.log("Foto " + photo(mc, "create-combo-goggles") + ", Ziel " + mc.hitResult);
                server.execute(() -> {
                    ServerPlayer player = server.getPlayerList().getPlayers().get(0);
                    player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
                    player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                });
                return endFactory(mc, server, state, SelfTest.StepResult.pass());
            }
            default -> {
                return endFactory(mc, server, state, SelfTest.StepResult.fail("unbekannte Phase " + phase));
            }
        }
    }

    private static void tickLine(MinecraftServer server, BlockPos base, AtomicReference<String> outcome, AtomicReference<Boolean> stop,
                                 java.util.concurrent.atomic.AtomicInteger last) {
        server.execute(() -> {
            if (outcome.get() != null || stop.get() || server.getTickCount() == last.get()) {
                return;
            }
            last.set(server.getTickCount());
            String out = (String) call(LINE, "tick", server, base, false);
            if (out != null) {
                outcome.set(out);
            }
        });
    }

    private static SelfTest.StepResult endFactory(Minecraft mc, MinecraftServer server, Map<String, Object> state, SelfTest.StepResult result) {
        mc.options.hideGui = true;
        server.execute(() -> {
            server.tickRateManager().setTickRate(20.0F);
            server.tickRateManager().setFrozen(false);
        });
        return result;
    }

    private static final double CAM_MIN = 2.6;

    /** Kamera für das GIF: seitlich vor dem Band, etwa 30° von oben, fährt mit dem Werkstück mit (x = Bandposition). */
    private static Vec3[] gifCamera(BlockPos base, double x) {
        Vec3 o = Vec3.atLowerCornerOf(base);
        return new Vec3[]{o.add(x + 0.8, 2.9, 3.5), o.add(x - 0.1, 0.8, 0.4)};
    }

    /** x des Werkstücks auf dem Band (Create: TransportedItemStack.beltPosition am Client), -1 ohne Werkstück. */
    private static double itemX(Minecraft mc, BlockPos base, int length, int segment) {
        if (mc.level == null) {
            return -1.0;
        }
        try {
            Object be = mc.level.getBlockEntity(base);
            if (be == null) {
                return -1.0;
            }
            Object controller = be.getClass().getMethod("getControllerBE").invoke(be);
            if (controller == null) {
                return -1.0;
            }
            Object inventory = controller.getClass().getMethod("getInventory").invoke(controller);
            List<?> items = (List<?>) inventory.getClass().getMethod("getTransportedItems").invoke(inventory);
            double best = -1.0;
            for (Object item : items) {
                best = Math.max(best, item.getClass().getField("beltPosition").getFloat(item));
            }
            if (best < 0.0) {
                return -1.0;
            }
            return segment < 0 || Math.abs(best - segment) <= Math.abs(length - best - segment) ? best : length - best;
        } catch (ReflectiveOperationException | RuntimeException e) {
            return -1.0;
        }
    }

    /** Setzt die Kamera am Client direkt (ohne Server-Teleport), damit die Fahrt pro Tick genau ein Schritt ist. */
    private static void place(Minecraft mc, Vec3 eye, Vec3 target) {
        if (mc.player == null) {
            return;
        }
        double y = eye.y - mc.player.getEyeHeight();
        mc.player.setPos(eye.x, y, eye.z);
        mc.player.xo = eye.x;
        mc.player.yo = y;
        mc.player.zo = eye.z;
        mc.player.xOld = eye.x;
        mc.player.yOld = y;
        mc.player.zOld = eye.z;
        mc.player.setDeltaMovement(Vec3.ZERO);
        hold(mc, eye, target);
    }

    private static List<Vec3[]> stillCameras(BlockPos base, int length) {
        Vec3 o = Vec3.atLowerCornerOf(base);
        Vec3 overview = o.add(length / 2.0 - 2.5, 0.5, -0.5);
        Vec3 tower = o.add(1.5, 3.0, 0.5);
        return List.of(new Vec3[]{o.add(length / 2.0 + 0.5, 6.4, 8.2), overview}, new Vec3[]{tower.add(2.9, 1.1, 4.1), tower});
    }

    /** Baut um die Linie herum: Boden, Endblock (Create-Gehäuse statt Stein), Ladeturm über dem Akku-Einsetzer, Presse und Mischer über Becken. */
    private static int decorate(ServerLevel level, BlockPos base) {
        int length = 0;
        for (int i = 4; i < 40; i++) {
            if (level.getBlockState(at(base, i, 0, 0)).is(Blocks.STONE)) {
                length = i;
                break;
            }
        }
        if (length == 0) {
            throw new IllegalStateException("kein Endblock der Linie gefunden");
        }
        for (int x = -5; x <= length + 2; x++) {
            for (int z = -3; z <= 6; z++) {
                level.setBlockAndUpdate(at(base, x, -1, z), Blocks.POLISHED_ANDESITE.defaultBlockState());
            }
        }
        place(level, at(base, length, 0, 0), "create:andesite_casing");
        // Ladeturm: Trichter oben, Ladegerät, Trichter unten, darunter der Akku-Einsetzer (Einsetzer 1 bei x=1, y=2)
        place(level, at(base, 1, 3, 0), "minecraft:hopper", "facing", "down");
        place(level, at(base, 1, 4, 0), "propwash:battery_charger", "facing", "south");
        place(level, at(base, 1, 5, 0), "minecraft:hopper", "facing", "down");
        if (level.getBlockEntity(at(base, 1, 4, 0)) instanceof BatteryChargerBlockEntity charger) {
            charger.setItem(0, Batteries.stackOf(BatteryType.B6S_1300, 0.35F));
            charger.setItem(1, Batteries.stackOf(BatteryType.B6S_1300, 0.6F));
        }
        if (level.getBlockEntity(at(base, 1, 5, 0)) instanceof net.minecraft.world.level.block.entity.HopperBlockEntity hopper) {
            hopper.setItem(0, Batteries.stackOf(BatteryType.B6S_1300, 0.1F).copyWithCount(1));
        }
        // hinter der Linie: Presse über Becken (Props) und Mischer über Becken (LiPo-Zellen), je mit kreativem Motor
        place(level, at(base, -3, 0, PRESS_Z), "create:basin");
        place(level, at(base, -3, 2, PRESS_Z), "create:mechanical_press", "facing", "north");
        place(level, at(base, -3, 2, PRESS_Z + 1), "create:creative_motor", "facing", "north");
        place(level, at(base, -3, 0, MIXER_Z), "create:basin");
        place(level, at(base, -3, 2, MIXER_Z), "create:mechanical_mixer");
        place(level, at(base, -3, 3, MIXER_Z), "create:creative_motor", "facing", "down");
        basin(level, at(base, -3, 0, PRESS_Z), List.of(new ItemStack(Items.DRIED_KELP, 12), new ItemStack(Items.GOLD_NUGGET, 2)));
        basin(level, at(base, -3, 0, MIXER_Z), List.of(new ItemStack(Items.DRIED_KELP, 4), new ItemStack(Items.REDSTONE, 4),
                new ItemStack(Items.LAPIS_LAZULI, 2), copperNugget().copyWithCount(2)));
        return length;
    }

    private static ItemStack copperNugget() {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath("create", "copper_nugget");
        return BuiltInRegistries.ITEM.containsKey(id) ? new ItemStack(BuiltInRegistries.ITEM.get(id)) : ItemStack.EMPTY;
    }

    private static void basin(ServerLevel level, BlockPos pos, List<ItemStack> items) {
        for (ItemStack stack : items) {
            if (!stack.isEmpty()) {
                call(SCENE, "insert", level, pos, stack.copy());
            }
        }
    }

    // --- 8: Drohne im Abendlicht ---

    @SuppressWarnings("unchecked")
    private static SelfTest.StepResult sunset(SelfTest.StepContext ctx) {
        Minecraft mc = Minecraft.getInstance();
        MinecraftServer server = ctx.server();
        if (mc.player == null || server == null) {
            return SelfTest.StepResult.fail("keine Welt");
        }
        Map<String, Object> state = ctx.state();
        mc.options.hideGui = true;
        mc.options.setCameraType(CameraType.FIRST_PERSON);
        mc.getToasts().clear();
        if (ctx.tick() == 0) {
            AtomicReference<Vec3> drone = new AtomicReference<>();
            state.put("drone", drone);
            state.put("id", new AtomicReference<Integer>());
            server.execute(() -> {
                ServerLevel level = server.overworld();
                server.tickRateManager().setFrozen(false);
                BlockPos s = scene(level);
                trees(level, s);
                level.setDayTime(12450L);
                Vec3 at = Vec3.atBottomCenterOf(s).add(0.0, 6.0, 0.0);
                drone.set(at);
                ServerPlayer player = server.getPlayerList().getPlayers().get(0);
                player.getAbilities().flying = true;
                player.onUpdateAbilities();
                Vec3 eye = sunsetEye(at);
                look(player, eye, at);
            });
            return SelfTest.StepResult.pending();
        }
        AtomicReference<Vec3> drone = (AtomicReference<Vec3>) state.get("drone");
        AtomicReference<Integer> id = (AtomicReference<Integer>) state.get("id");
        if (drone.get() == null) {
            return SelfTest.StepResult.pending();
        }
        Vec3 at = drone.get();
        Vec3 eye = sunsetEye(at);
        mc.options.fov().set(45);
        hold(mc, eye, at);
        if (ctx.tick() == 60) {
            server.execute(() -> {
                ServerLevel level = server.overworld();
                QuadcopterEntity quad = DroneModule.DRONE.get().create(level);
                if (quad == null) {
                    return;
                }
                quad.moveTo(at.x, at.y, at.z, 90.0F, 0.0F);
                quad.setBuild(DroneBuild.FREESTYLE);
                quad.setBatteryCharge(1.0F);
                quad.setAttitude(attitude(70.0F, -16.0F, 12.0F));
                quad.setArmed(true);
                quad.setNoGravity(true);
                level.addFreshEntity(quad);
                id.set(quad.getId());
            });
        }
        if (ctx.tick() == 66) {
            server.execute(() -> server.tickRateManager().setFrozen(true));
        }
        if (ctx.tick() < 66 + SETTLE * 2) {
            return SelfTest.StepResult.pending();
        }
        ctx.log("Foto " + photo(mc, "fly-1211-sunset") + ", Drohne " + id.get());
        mc.options.fov().set(70);
        server.execute(() -> {
            server.tickRateManager().setFrozen(false);
            if (id.get() != null && server.overworld().getEntity(id.get()) instanceof QuadcopterEntity quad) {
                quad.discard();
            }
        });
        return SelfTest.StepResult.check(id.get() != null, "Drohne nicht erzeugt");
    }

    private static Vec3 sunsetEye(Vec3 drone) {
        return drone.add(1.05, -0.28, 0.55);
    }

    // --- 7: FPV durch Gates ---

    @SuppressWarnings("unchecked")
    private static SelfTest.StepResult gates(SelfTest.StepContext ctx) {
        Minecraft mc = Minecraft.getInstance();
        MinecraftServer server = ctx.server();
        if (mc.player == null || server == null) {
            return SelfTest.StepResult.fail("keine Welt");
        }
        Map<String, Object> state = ctx.state();
        mc.getToasts().clear();
        if (ctx.tick() == 0) {
            mc.options.hideGui = true;
            AtomicReference<Object> result = new AtomicReference<>();
            state.put("result", result);
            server.execute(() -> {
                ServerLevel level = server.overworld();
                server.tickRateManager().setFrozen(false);
                level.setDayTime(7500L);
                BlockPos s = scene(level).offset(0, 0, -26);
                trees(level, scene(level));
                int[][] course = {{7, 0}, {17, -3}, {28, 1}, {40, -2}};
                for (int i = 0; i < course.length; i++) {
                    GateEntity gate = RaceModule.GATE.get().create(level);
                    if (gate == null) {
                        result.set("kein Gate erzeugt");
                        return;
                    }
                    gate.setSize(GateSize.MEDIUM);
                    gate.setMount(GateMount.STANDING, false);
                    gate.setCourse(GateEntity.NO_COURSE, GateEntity.NO_INDEX);
                    int x = s.getX() + course[i][0];
                    int z = s.getZ() + course[i][1];
                    gate.moveTo(x + 0.5, ground(level, x, z), z + 0.5, -90.0F, 0.0F);
                    level.addFreshEntity(gate);
                }
                ServerPlayer player = server.getPlayerList().getPlayers().get(0);
                player.getAbilities().flying = false;
                player.onUpdateAbilities();
                player.teleportTo(level, s.getX() - 3.5, ground(level, s.getX() - 3, s.getZ() + 2), s.getZ() + 2.5, -90.0F, 0.0F);
                result.set(s);
            });
            return SelfTest.StepResult.pending();
        }
        AtomicReference<Object> result = (AtomicReference<Object>) state.get("result");
        Object got = result.get();
        if (got instanceof String problem) {
            return finishFpv(server, state, SelfTest.StepResult.fail(problem));
        }
        if (!(got instanceof BlockPos s)) {
            return SelfTest.StepResult.pending();
        }
        if (ctx.tick() == 40) {
            server.execute(() -> {
                ServerPlayer player = server.getPlayerList().getPlayers().get(0);
                ServerLevel level = player.serverLevel();
                player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(BuiltInRegistries.ITEM.get(ContentIds.GOGGLES_DIGITAL)));
                QuadcopterEntity drone = DroneModule.DRONE.get().create(level);
                if (drone == null) {
                    result.set("Drohne nicht erzeugt");
                    return;
                }
                double y = ground(level, s.getX(), s.getZ()) + 1.9;
                drone.moveTo(s.getX() + 0.5, y, s.getZ() + 0.5, -90.0F, 0.0F);
                drone.setBuild(DroneBuild.FREESTYLE);
                drone.setTune(FlightTune.EMPTY.with(TuneMapping.CAMERA_UPTILT, 18.0F));
                drone.setBatteryCharge(1.0F);
                drone.setAttitude(GATE_ATTITUDE);
                drone.setNoGravity(true);
                if (!level.addFreshEntity(drone)) {
                    result.set("addFreshEntity fehlgeschlagen");
                    return;
                }
                ItemStack remote = new ItemStack(DroneModule.REMOTE.get());
                remote.set(CoreComponents.BOUND_DRONE.get(), DroneInteractions.binding(drone));
                player.setItemInHand(InteractionHand.MAIN_HAND, remote);
                DronePiloting.StartResult started = DronePiloting.tryStart(player, drone, PilotMode.FPV);
                state.put("drone", drone.getId());
                if (started != DronePiloting.StartResult.STARTED) {
                    result.set("DronePiloting.tryStart: " + started);
                }
            });
            return SelfTest.StepResult.pending();
        }
        if (ctx.tick() < 40) {
            return SelfTest.StepResult.pending();
        }
        PilotSession session = PilotSession.INSTANCE;
        if (!session.isActive() || !session.isFpv()) {
            return ctx.tick() > 400 ? finishFpv(server, state, SelfTest.StepResult.fail("FPV startet nicht")) : SelfTest.StepResult.pending();
        }
        mc.options.hideGui = false;
        Integer ready = (Integer) state.computeIfAbsent("ready", k -> ctx.tick());
        if (ctx.tick() == ready + 6) {
            server.execute(() -> server.tickRateManager().setFrozen(true));
        }
        if (ctx.tick() < ready + 6 + SETTLE * 2) {
            return SelfTest.StepResult.pending();
        }
        ctx.log("Foto " + photo(mc, "fly-1211-gates"));
        return finishFpv(server, state, SelfTest.StepResult.pass());
    }

    /** Freestyle-Drohne waagerecht, Kamera mit 18° Neigung (Tune), damit die Gates mittig im Bild stehen. */
    private static final Quaternionf GATE_ATTITUDE = attitude(-90.0F, 0.0F, 0.0F);

    private static SelfTest.StepResult finishFpv(MinecraftServer server, Map<String, Object> state, SelfTest.StepResult result) {
        Object id = state.get("drone");
        server.execute(() -> {
            server.tickRateManager().setFrozen(false);
            ServerPlayer player = server.getPlayerList().getPlayers().get(0);
            if (id instanceof Integer entityId && player.serverLevel().getEntity(entityId) instanceof QuadcopterEntity drone) {
                DronePiloting.release(drone);
                drone.discard();
            }
            player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        });
        return result;
    }

    // --- 4: Werkbank mit Flash-Stick ---

    @SuppressWarnings("unchecked")
    private static SelfTest.StepResult bench(SelfTest.StepContext ctx) {
        Minecraft mc = Minecraft.getInstance();
        MinecraftServer server = ctx.server();
        if (mc.player == null || server == null) {
            return SelfTest.StepResult.fail("keine Welt");
        }
        if (!ComboGoggles.createLoaded()) {
            ctx.log("ohne Create: kein Flash-Stick");
            return SelfTest.StepResult.pass();
        }
        Map<String, Object> state = ctx.state();
        mc.options.hideGui = false;
        mc.getToasts().clear();
        if (ctx.tick() == 0) {
            server.execute(() -> {
                ServerPlayer player = server.getPlayerList().getPlayers().get(0);
                player.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(BuiltInRegistries.ITEM.get(FlashSticks.ID)));
                player.serverLevel().setDayTime(6000L);
            });
            return SelfTest.StepResult.pending();
        }
        if (ctx.tick() == 20) {
            BlockPos pos = mc.player.blockPosition().offset(0, 0, 2);
            state.put("bench", pos);
            server.execute(() -> {
                ServerPlayer player = server.getPlayerList().getPlayers().get(0);
                ServerLevel level = player.serverLevel();
                level.setBlockAndUpdate(pos, ContentBlocks.DRONE_WORKBENCH.block().get().defaultBlockState());
                player.openMenu(level.getBlockState(pos).getMenuProvider(level, pos));
                if (player.containerMenu instanceof DroneWorkbenchMenu menu) {
                    menu.getSlot(DroneWorkbenchMenu.SALVAGE_SLOT).set(FlashStickCheck.tunedWhoop());
                    menu.broadcastChanges();
                }
            });
            return SelfTest.StepResult.pending();
        }
        if (ctx.tick() < 20) {
            return SelfTest.StepResult.pending();
        }
        if (!(mc.screen instanceof DroneWorkbenchScreen screen) || screen.getMenu().resultPreview().isEmpty()) {
            return ctx.tick() < 300 ? SelfTest.StepResult.pending() : SelfTest.StepResult.fail("Werkbank öffnet nicht mit Drohne");
        }
        List<Button> buttons = (List<Button>) call(STICK_CLIENT, "buttons");
        if (!state.containsKey("pressed")) {
            if (buttons.size() != 3 || !buttons.get(0).active) {
                return ctx.tick() < 300 ? SelfTest.StepResult.pending() : SelfTest.StepResult.fail("Werkbank-Knöpfe fehlen: " + buttons.size());
            }
            buttons.get(0).onPress();
            state.put("pressed", ctx.tick());
            return SelfTest.StepResult.pending();
        }
        if (ctx.tick() - (int) state.get("pressed") < 30) {
            return SelfTest.StepResult.pending();
        }
        ctx.log("Foto " + photo(mc, "create-flash-stick") + ", Knöpfe " + buttons.stream().map(b -> b.getMessage().getString() + (b.active ? "" : " (aus)")).toList());
        mc.player.closeContainer();
        BlockPos pos = (BlockPos) state.get("bench");
        server.execute(() -> {
            ServerPlayer player = server.getPlayerList().getPlayers().get(0);
            player.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
            player.serverLevel().setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
        });
        return SelfTest.StepResult.pass();
    }

    // --- Szene draußen ---

    private static BlockPos scene(ServerLevel level) {
        BlockPos spawn = level.getSharedSpawnPos();
        int x = spawn.getX();
        int z = spawn.getZ() + 80;
        return new BlockPos(x, ground(level, x, z), z);
    }

    private static int ground(ServerLevel level, int x, int z) {
        return level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
    }

    private static final List<ResourceKey<ConfiguredFeature<?, ?>>> TREES = List.of(TreeFeatures.FANCY_OAK, TreeFeatures.OAK, TreeFeatures.BIRCH,
            TreeFeatures.FANCY_OAK, TreeFeatures.OAK);
    private static boolean planted;

    private static void trees(ServerLevel level, BlockPos s) {
        if (planted) {
            return;
        }
        planted = true;
        RandomSource random = RandomSource.create(7L);
        var registry = level.registryAccess().registryOrThrow(Registries.CONFIGURED_FEATURE);
        for (int i = 0; i < 150; i++) {
            double angle = random.nextDouble() * Math.PI * 2.0;
            double radius = 12.0 + random.nextDouble() * 80.0;
            int dx = (int) Math.round(Math.cos(angle) * radius);
            int dz = (int) Math.round(Math.sin(angle) * radius) - 13;
            boolean course = dz > -34 && dz < -18 && dx > -8 && dx < 60;
            boolean sunsetView = Math.abs(dz) < 6 && dx > -26 && dx < 6;
            if (course || sunsetView) {
                continue;
            }
            int x = s.getX() + dx;
            int z = s.getZ() + dz;
            BlockPos pos = new BlockPos(x, ground(level, x, z), z);
            ResourceKey<ConfiguredFeature<?, ?>> key = TREES.get(random.nextInt(TREES.size()));
            registry.getHolder(key).ifPresent(tree -> tree.value().place(level, level.getChunkSource().getGenerator(), random, pos));
        }
    }

    // --- Kamera und Fotos ---

    /** Drohnen-Lage aus Gierwinkel (Minecraft-Grad), Nick (negativ = Nase runter) und Roll, wie QuadcopterItem beim Absetzen. */
    private static Quaternionf attitude(float yaw, float pitch, float roll) {
        return new Quaternionf().rotationY((float) (Math.PI - Math.toRadians(yaw))).rotateX((float) Math.toRadians(pitch))
                .rotateZ((float) Math.toRadians(roll));
    }

    private static float[] angles(Vec3 eye, Vec3 target) {
        Vec3 d = target.subtract(eye);
        float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
        float pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)));
        return new float[]{yaw, pitch};
    }

    private static void look(ServerPlayer player, Vec3 eye, Vec3 target) {
        float[] a = angles(eye, target);
        player.teleportTo(player.serverLevel(), eye.x, eye.y - player.getEyeHeight(), eye.z, a[0], a[1]);
    }

    private static void aim(Minecraft mc, MinecraftServer server, Vec3 eye, Vec3 target) {
        server.execute(() -> {
            ServerPlayer player = server.getPlayerList().getPlayers().get(0);
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
            look(player, eye, target);
        });
        hold(mc, eye, target);
    }

    private static void hold(Minecraft mc, Vec3 eye, Vec3 target) {
        float[] a = angles(eye, target);
        if (mc.player != null) {
            mc.player.setYRot(a[0]);
            mc.player.yRotO = a[0];
            mc.player.setYHeadRot(a[0]);
            mc.player.setXRot(a[1]);
            mc.player.xRotO = a[1];
        }
    }

    private static BlockPos at(BlockPos base, int x, int y, int z) {
        return base.offset(x, y, z);
    }

    private static void place(ServerLevel level, BlockPos pos, String id, String... properties) {
        ResourceLocation key = ResourceLocation.parse(id);
        if (!BuiltInRegistries.BLOCK.containsKey(key)) {
            throw new IllegalStateException("Block fehlt: " + id);
        }
        Block block = BuiltInRegistries.BLOCK.get(key);
        BlockState state = block.defaultBlockState();
        for (int i = 0; i + 1 < properties.length; i += 2) {
            Property<?> property = block.getStateDefinition().getProperty(properties[i]);
            if (property == null) {
                throw new IllegalStateException(id + " ohne Eigenschaft " + properties[i]);
            }
            state = with(state, property, properties[i + 1]);
        }
        level.setBlockAndUpdate(pos, state);
    }

    private static <T extends Comparable<T>> BlockState with(BlockState state, Property<T> property, String value) {
        return property.getValue(value).map(v -> state.setValue(property, v)).orElseThrow(() -> new IllegalStateException(property.getName() + "=" + value));
    }

    private static Path gifDir(Minecraft mc) {
        return mc.gameDirectory.toPath().resolve("screenshots/listing/gif");
    }

    private static void clear(Path dir) {
        try {
            Files.createDirectories(dir);
            try (Stream<Path> files = Files.list(dir)) {
                for (Path file : files.toList()) {
                    Files.deleteIfExists(file);
                }
            }
        } catch (IOException e) {
            throw new IllegalStateException("GIF-Ordner " + dir + " nicht geleert", e);
        }
    }

    private static void frame(Minecraft mc, int index) {
        Path out = gifDir(mc).resolve(String.format(Locale.ROOT, "f%04d.png", index));
        try (NativeImage image = Screenshot.takeScreenshot(mc.getMainRenderTarget());
             NativeImage small = new NativeImage(GIF_WIDTH, GIF_HEIGHT, false)) {
            image.resizeSubRectTo(0, 0, image.getWidth(), image.getHeight(), small);
            small.writeToFile(out);
        } catch (IOException e) {
            throw new IllegalStateException("Einzelbild " + out + " nicht geschrieben", e);
        }
    }

    private static void writeLog(Minecraft mc, List<String> log) {
        try {
            Files.write(gifDir(mc).resolve("stufen.txt"), log);
        } catch (IOException e) {
            throw new IllegalStateException("stufen.txt nicht geschrieben", e);
        }
    }

    private static String photo(Minecraft mc, String name) {
        Path out = mc.gameDirectory.toPath().resolve("screenshots/listing/" + name + ".png");
        try (NativeImage image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            Files.createDirectories(out.getParent());
            image.writeToFile(out);
            return out.getFileName() + " " + image.getWidth() + "x" + image.getHeight();
        } catch (IOException e) {
            throw new IllegalStateException("Bildschirmfoto " + out + " nicht geschrieben", e);
        }
    }

    private static Object call(String owner, String name, Object... args) {
        try {
            for (Method method : Class.forName(owner).getMethods()) {
                if (method.getName().equals(name) && method.getParameterCount() == args.length) {
                    return method.invoke(null, args);
                }
            }
            throw new IllegalStateException(owner + "." + name + " fehlt");
        } catch (InvocationTargetException e) {
            throw new IllegalStateException(name + ": " + e.getCause(), e.getCause());
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(name + ": " + e, e);
        }
    }
}
