package de.lardtom.propwash.dev.client.render;

import com.mojang.blaze3d.platform.NativeImage;
import de.lardtom.propwash.dev.SelfTest;
import de.lardtom.propwash.race.CourseRegistry;
import de.lardtom.propwash.race.GateEntity;
import de.lardtom.propwash.race.GateMount;
import de.lardtom.propwash.race.GateSize;
import de.lardtom.propwash.race.RaceModule;
import de.lardtom.propwash.race.client.ClientCourses;
import de.lardtom.propwash.race.client.ClientLeaderboards;
import de.lardtom.propwash.race.client.CourseEditScreen;
import de.lardtom.propwash.race.client.CourseMenuScreen;
import de.lardtom.propwash.race.client.GateEditor;
import de.lardtom.propwash.race.client.LeaderboardScreen;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;

public final class RaceChecks {
    private static final int SETTLE = 30;
    private static final double MENU_SHARE = 0.25;
    private static final double HUD_SHARE = 0.05;
    private static final double GATE_DISTANCE = 3.0;
    private static int course = -1;
    private static int gateId = -1;
    private static ItemStack heldBefore = ItemStack.EMPTY;

    private RaceChecks() {
    }

    public static void register() {
        SelfTest.step("render: Rennen Kursmenü (CourseMenuScreen) mit Kurs vom Server, Bildschirmfoto", 600, ctx -> {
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
            if (!state.containsKey("plain")) {
                state.put("plain", photo(mc, "race-welt"));
                server.execute(() -> setup(server, state));
                return SelfTest.StepResult.pending();
            }
            Object problem = state.get("problem");
            if (problem instanceof String text) {
                return SelfTest.StepResult.fail(text);
            }
            if (course < 0 || ClientCourses.get(course) == null || !(mc.level.getEntity(gateId) instanceof GateEntity gate) || !gate.inCourse()) {
                return SelfTest.StepResult.pending();
            }
            return screen(ctx, mc, state, () -> new CourseMenuScreen(null, course), CourseMenuScreen.class, "race-kursmenue");
        });
        SelfTest.step("render: Rennen Kurs-Editor (CourseEditScreen), Bildschirmfoto", 300, ctx -> {
            Minecraft mc = Minecraft.getInstance();
            if (course < 0) {
                return SelfTest.StepResult.fail("kein Kurs aus dem vorigen Schritt");
            }
            pose(mc);
            return screen(ctx, mc, ctx.state(), () -> new CourseEditScreen(null, course), CourseEditScreen.class, "race-kurseditor");
        });
        SelfTest.step("render: Rennen Gate-Editor (GateEditor mit Leiste im HUD), Bildschirmfoto", 300, ctx -> {
            Minecraft mc = Minecraft.getInstance();
            Map<String, Object> state = ctx.state();
            if (mc.player == null || mc.level == null || !(mc.level.getEntity(gateId) instanceof GateEntity gate)) {
                return SelfTest.StepResult.fail("kein Gate aus dem ersten Schritt");
            }
            pose(mc, !state.containsKey("plain"));
            if (ctx.tick() == 1) {
                mc.setScreen(null);
                return SelfTest.StepResult.pending();
            }
            if (ctx.tick() < 10) {
                return SelfTest.StepResult.pending();
            }
            if (!state.containsKey("plain")) {
                state.put("plain", photo(mc, "race-gate-aus"));
                mc.options.hideGui = false;
                GateEditor.start(gate);
                return SelfTest.StepResult.pending();
            }
            int since = (int) state.computeIfAbsent("since", key -> ctx.tick());
            if (ctx.tick() - since < SETTLE) {
                return SelfTest.StepResult.pending();
            }
            if (!GateEditor.active()) {
                return SelfTest.StepResult.fail("Gate-Editor nach " + SETTLE + " Ticks nicht aktiv");
            }
            Photo on = photo(mc, "race-gate-editor");
            Photo off = (Photo) state.get("plain");
            int[] notice = GateEditor.startNoticeBox();
            GateEditor.stop();
            if (notice == null) {
                mc.options.hideGui = true;
                return SelfTest.StepResult.fail("Gate-Editor-Leiste mit Starthinweis nicht im HUD gezeichnet");
            }
            mc.options.hideGui = true;
            double share = on.changed(off);
            String report = String.format(Locale.ROOT, "%.1f %% der Pixel geändert, Fotos %s und %s", share * 100.0, off.file(), on.file());
            if (share < HUD_SHARE) {
                return SelfTest.StepResult.fail("Gate-Editor zeichnet nichts: " + report);
            }
            ctx.log(report);
            return SelfTest.StepResult.pass();
        });
        SelfTest.step("render: Rennen Bestenliste (LeaderboardScreen) mit Daten vom Server, Bildschirmfoto", 600, ctx -> {
            Minecraft mc = Minecraft.getInstance();
            MinecraftServer server = ctx.server();
            if (course < 0 || server == null) {
                return SelfTest.StepResult.fail("kein Kurs aus dem ersten Schritt");
            }
            pose(mc);
            SelfTest.StepResult result = screen(ctx, mc, ctx.state(), () -> new LeaderboardScreen(null, course), LeaderboardScreen.class,
                    "race-bestenliste");
            if (result.status() == SelfTest.Status.PASS && ClientLeaderboards.get(course) == null) {
                result = SelfTest.StepResult.fail("keine Bestenliste vom Server für Kurs " + course);
            }
            if (result.status() != SelfTest.Status.PENDING) {
                cleanup(mc, server);
            }
            return result;
        });
    }

    private static SelfTest.StepResult screen(SelfTest.StepContext ctx, Minecraft mc, Map<String, Object> state, Supplier<Screen> factory,
                                              Class<? extends Screen> type, String name) {
        if (!state.containsKey("opened")) {
            if (!state.containsKey("before")) {
                mc.setScreen(null);
                state.put("before", null);
                state.put("beforeAt", ctx.tick());
                return SelfTest.StepResult.pending();
            }
            if (ctx.tick() - (int) state.get("beforeAt") < 5) {
                return SelfTest.StepResult.pending();
            }
            state.put("before", photo(mc, name + "-aus"));
            mc.setScreen(factory.get());
            state.put("opened", ctx.tick());
            return SelfTest.StepResult.pending();
        }
        if (ctx.tick() - (int) state.get("opened") < SETTLE) {
            return SelfTest.StepResult.pending();
        }
        if (!type.isInstance(mc.screen)) {
            return SelfTest.StepResult.fail("offen ist " + (mc.screen == null ? "kein Fenster" : mc.screen.getClass().getName()) + " statt "
                    + type.getSimpleName());
        }
        Photo on = photo(mc, name);
        Photo off = (Photo) state.get("before");
        mc.setScreen(null);
        double share = on.changed(off);
        String report = String.format(Locale.ROOT, "%s: %.1f %% der Pixel geändert, Fotos %s und %s", type.getSimpleName(), share * 100.0, off.file(),
                on.file());
        if (share < MENU_SHARE) {
            return SelfTest.StepResult.fail("Fenster zeichnet zu wenig: " + report);
        }
        ctx.log(report);
        return SelfTest.StepResult.pass();
    }

    private static void setup(MinecraftServer server, Map<String, Object> state) {
        ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
        ServerLevel level = player.serverLevel();
        CourseRegistry registry = CourseRegistry.get();
        if (registry == null) {
            state.put("problem", "keine Kurs-Verwaltung auf dem Server");
            return;
        }
        int id = registry.createCourse(CourseRegistry.dimensionOf(level), player);
        GateEntity gate = RaceModule.GATE.get().create(level);
        if (gate == null) {
            state.put("problem", "kein Gate erzeugt");
            return;
        }
        gate.setSize(GateSize.MEDIUM);
        gate.setMount(GateMount.STANDING, false);
        gate.setCourse(GateEntity.NO_COURSE, GateEntity.NO_INDEX);
        gate.moveTo(player.getX(), player.getY(), player.getZ() + GATE_DISTANCE, 0.0F, 0.0F);
        level.addFreshEntity(gate);
        if (registry.appendGate(id, gate) != 0) {
            state.put("problem", "Gate nicht als Start im Kurs");
            return;
        }
        heldBefore = player.getMainHandItem().copy();
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(RaceModule.COURSE_TOOL.get()));
        gateId = gate.getId();
        course = id;
    }

    private static void cleanup(Minecraft mc, MinecraftServer server) {
        mc.setScreen(null);
        mc.options.hideGui = false;
        int id = course;
        int gate = gateId;
        ItemStack held = heldBefore;
        server.execute(() -> {
            CourseRegistry registry = CourseRegistry.get();
            if (registry != null) {
                registry.deleteCourse(id);
            }
            for (ServerLevel level : server.getAllLevels()) {
                Entity entity = level.getEntity(gate);
                if (entity != null) {
                    entity.discard();
                }
            }
            ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
            player.setItemInHand(InteractionHand.MAIN_HAND, held);
        });
        course = -1;
        gateId = -1;
    }

    private static void pose(Minecraft mc) {
        pose(mc, true);
    }

    private static void pose(Minecraft mc, boolean hideGui) {
        LocalPlayer player = mc.player;
        if (player == null) {
            return;
        }
        mc.options.hideGui = hideGui;
        mc.options.setCameraType(CameraType.FIRST_PERSON);
        player.setYRot(0.0F);
        player.yRotO = 0.0F;
        player.setXRot(20.0F);
        player.xRotO = 20.0F;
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
            if (other == null || other.width != this.width || other.height != this.height) {
                return 1.0;
            }
            int changed = 0;
            for (int i = 0; i < this.rgb.length; i++) {
                int a = this.rgb[i];
                int b = other.rgb[i];
                int diff = Math.abs((a >> 16 & 0xFF) - (b >> 16 & 0xFF)) + Math.abs((a >> 8 & 0xFF) - (b >> 8 & 0xFF)) + Math.abs((a & 0xFF) - (b & 0xFF));
                if (diff > 40) {
                    changed++;
                }
            }
            return changed / (double) this.rgb.length;
        }
    }
}
