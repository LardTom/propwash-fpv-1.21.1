package de.lardtom.propwash.dev.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.NativeImage;
import de.lardtom.propwash.Constants;
import de.lardtom.propwash.bp.preview.PreviewShaders;
import de.lardtom.propwash.build.DroneBuild;
import de.lardtom.propwash.dev.SelfTest;
import de.lardtom.propwash.dev.SelfTest.StepResult;
import de.lardtom.propwash.drone.DroneModule;
import de.lardtom.propwash.drone.QuadcopterEntity;
import de.lardtom.propwash.platform.Services;
import de.lardtom.propwash.preview.PreviewBuild;
import de.lardtom.propwash.preview.PreviewFont;
import de.lardtom.propwash.preview.PreviewStamp;
import de.lardtom.propwash.preview.client.PreviewMark;
import de.lardtom.propwash.registry.client.ClientRegistrar;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.locale.Language;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;

public final class PreviewSelfTests {
    public static final String EXPECTED_PROPERTY = "propwash.selftest.preview";
    public static final String SHOTS_PROPERTY = "propwash.selftest.shots";
    public static final String PACK = "propwash-selftest-preview";
    private static final String PACK_ID = "file/" + PACK;
    private static final String FLAG_FILE = "/META-INF/propwash-build.properties";
    private static final List<String> BLANK_FONTS = List.of("textures/font/ascii.png", "textures/font/accented.png",
            "textures/font/nonlatin_european.png");
    private static final String FONT_PROBE = "Propwash Preview";
    private static final String PASSES = "passes";
    private static final String DRAWN = "drawn";
    private static final String READY = "ready";
    private static final String CHANGED = "changed";
    private static final String PIXELS = "pixels";
    private static final String WINDOW = "window";
    private static final String SHOT = "shot";
    private static final String CAPTURE = "capture";
    private static final String RELOAD = "reload";
    private static final int LIMIT_TICKS = 200;
    private static final int INK_MIN = 170;
    private static final int SHADOW_MAX = 90;
    private static final String TITLE_PREFIX = "Propwash Preview ";
    private static final String DISCARD_MARK = "abs(color.a - 180.0 / 255.0) < 0.003";
    private static final String GUI_FRAGMENT = """
            #version 150

            in vec4 vertexColor;

            uniform vec4 ColorModulator;

            out vec4 fragColor;

            void main() {
                vec4 color = vertexColor;
                if (color.a == 0.0) {
                    discard;
                }
                if (abs(color.a - 180.0 / 255.0) < 0.003 && (all(greaterThan(color.rgb, vec3(0.99))) || all(lessThan(color.rgb, vec3(0.01))))) {
                    discard;
                }
                fragColor = color * ColorModulator;
            }
            """;
    private static final List<String> GUI_SHADERS = List.of("shaders/core/rendertype_gui.fsh", "shaders/core/position_color.fsh");
    private static final String BLIT_SHADER = "shaders/core/blit_screen.fsh";
    private static final String BLIT_MAGENTA = "fragColor = vec4(1.0, 0.0, 1.0, 1.0);";
    private static final String BLIT_FRAGMENT = """
            #version 150

            uniform sampler2D DiffuseSampler;

            in vec2 texCoord;

            out vec4 fragColor;

            void main() {
                fragColor = vec4(1.0, 0.0, 1.0, 1.0);
            }
            """;
    private static final String OWN_JSON = """
            {
                "vertex": "%s",
                "fragment": "%s",
                "samplers": [],
                "uniforms": []
            }
            """;
    private static final String OWN_VERTEX = """
            #version 150

            in vec3 Position;

            void main() {
                gl_Position = vec4(2.0, 2.0, 2.0, 1.0);
            }
            """;
    private static final String OWN_FRAGMENT = """
            #version 150

            out vec4 fragColor;

            void main() {
                discard;
            }
            """;
    private static final int PROBE_LEFT = 8;
    private static final int PROBE_TOP = 24;
    private static final int PROBE_SIZE = 24;
    private static final int PROBE_INSET = 6;
    private static final int PROBE_BACK_ARGB = 0xFF808080;
    private static final int PROBE_DISCARDED_MIN = 100;
    private static final int PROBE_DISCARDED_MAX = 150;
    private static final int NO_PROBE = -1;
    private static @Nullable String probeKey;
    private static int normalFontWidth;
    private static volatile boolean probe;
    private static int droneId = -1;
    private static final List<BlockPos> PLACED = new ArrayList<>();

    private PreviewSelfTests() {
    }

    public static void register() {
        ClientRegistrar.hudLayer(Constants.id("selftest_preview_probe"), (graphics, deltaTracker) -> {
            if (probe) {
                graphics.fill(PROBE_LEFT, PROBE_TOP, PROBE_LEFT + PROBE_SIZE, PROBE_TOP + PROBE_SIZE, PROBE_BACK_ARGB);
                graphics.fill(PROBE_LEFT + PROBE_INSET, PROBE_TOP + PROBE_INSET, PROBE_LEFT + PROBE_SIZE - PROBE_INSET,
                        PROBE_TOP + PROBE_SIZE - PROBE_INSET, PreviewStamp.TEXT_ARGB);
            }
        });
        SelfTest.step("preview: Build-Schalter, erzeugte Konstante und Kennzeichen im Jar stimmen überein", 5, PreviewSelfTests::switchStep);
        SelfTest.step("preview: Fenstertitel nennt den Vorschau-Build", 5, PreviewSelfTests::titleStep);
        SelfTest.step("preview: Testdrohne vor dem Spieler", 100, PreviewSelfTests::droneStep);
        SelfTest.step("preview: Wasserzeichen im Spiel über dem HUD, im Bild und im Fenster", LIMIT_TICKS, ctx -> sceneStep(ctx, Scene.HUD));
        SelfTest.step("preview: Wasserzeichen im Spiel bei ausgeblendetem HUD (F1)", LIMIT_TICKS, ctx -> sceneStep(ctx, Scene.HIDDEN_HUD));
        SelfTest.step("preview: Wasserzeichen im Pausenmenü", LIMIT_TICKS, ctx -> sceneStep(ctx, Scene.MENU));
        SelfTest.step("preview: Wasserzeichen im F2-Bildschirmfoto", LIMIT_TICKS, PreviewSelfTests::f2Step);
        SelfTest.step("preview: Ressourcenpaket leert alle Propwash-Texte und die Standardschrift, ersetzt GUI- und Blit-Shader", 1200,
                PreviewSelfTests::packOnStep);
        SelfTest.step("preview: Wasserzeichen bleibt mit diesem Ressourcenpaket unverändert, im Bild und im Fenster", LIMIT_TICKS,
                ctx -> sceneStep(ctx, Scene.PACK));
        SelfTest.step("preview: Ressourcenpaket wieder entfernt", 1200, PreviewSelfTests::packOffStep);
        SelfTest.step("preview: Wasserzeichen im Titelbildschirm über der Copyright-Zeile", 400, ctx -> sceneStep(ctx, Scene.TITLE));
        SelfTest.step("preview: Testdrohne und Blöcke entfernt", 40, PreviewSelfTests::cleanupStep);
    }

    private static boolean expected() {
        return Boolean.parseBoolean(System.getProperty(EXPECTED_PROPERTY, "false"));
    }

    private static boolean shots() {
        return Boolean.getBoolean(SHOTS_PROPERTY);
    }

    private static StepResult switchStep(SelfTest.StepContext ctx) {
        boolean expected = expected();
        boolean actual = PreviewBuild.enabled();
        if (actual != expected) {
            return StepResult.fail("Build-Schalter propwash_preview=" + expected + ", im Code steht " + actual);
        }
        String flag = jarFlag();
        if (flag == null || !flag.equals(Boolean.toString(actual))) {
            return StepResult.fail("Kennzeichen " + FLAG_FILE + " sagt preview=" + flag + ", der Code " + actual);
        }
        String text = PreviewMark.text();
        String version = Services.PLATFORM.getModVersion();
        if (!text.equals("Propwash Preview " + version + " · not final")) {
            return StepResult.fail("Wasserzeichen „" + text + "“ nennt nicht die Version " + version);
        }
        ctx.log(actual ? "Vorschau-Build: „" + text + "“, Kennzeichen preview=" + flag : "Release-Build: kein Wasserzeichen, Kennzeichen preview=" + flag);
        return StepResult.pass();
    }

    private static @Nullable String jarFlag() {
        try (InputStream in = PreviewSelfTests.class.getResourceAsStream(FLAG_FILE)) {
            if (in == null) {
                return null;
            }
            Properties properties = new Properties();
            properties.load(new InputStreamReader(in, StandardCharsets.UTF_8));
            return properties.getProperty("preview", "").trim();
        } catch (IOException e) {
            return "unlesbar: " + e;
        }
    }

    private static StepResult titleStep(SelfTest.StepContext ctx) {
        Minecraft mc = Minecraft.getInstance();
        String before = PreviewWindow.lastTitle();
        int count = PreviewWindow.titles();
        mc.updateTitle();
        String updated = PreviewWindow.lastTitle();
        if (PreviewWindow.titles() == count) {
            return StepResult.fail("Window#setTitle nicht aufgerufen (Test-Mixin nicht aktiv?)");
        }
        String problem = before == null ? null : titleProblem(before);
        if (problem == null) {
            problem = titleProblem(updated);
        }
        if (problem != null) {
            return StepResult.fail(problem);
        }
        ctx.log((PreviewBuild.enabled() ? "Fenstertitel „" : "Release-Build: Fenstertitel „") + updated + "“, vorher „" + before + "“");
        return StepResult.pass();
    }

    private static @Nullable String titleProblem(@Nullable String title) {
        if (!PreviewBuild.enabled()) {
            return title != null && !title.contains(TITLE_PREFIX.trim()) ? null : "Release-Build mit Fenstertitel „" + title + "“";
        }
        String expected = TITLE_PREFIX + Services.PLATFORM.getModVersion();
        return expected.equals(title) ? null : "Fenstertitel „" + title + "“ statt „" + expected + "“";
    }

    private static StepResult droneStep(SelfTest.StepContext ctx) {
        Map<String, Object> state = ctx.state();
        if (!state.containsKey(READY)) {
            state.put(READY, ctx.onServer(PreviewSelfTests::placeDrone));
            return StepResult.pending();
        }
        CompletableFuture<?> placed = (CompletableFuture<?>) state.get(READY);
        if (!placed.isDone()) {
            return StepResult.pending();
        }
        if (placed.isCompletedExceptionally() || droneId < 0) {
            return StepResult.fail("Testdrohne nicht gesetzt: " + (placed.isCompletedExceptionally() ? placed.exceptionNow() : "keine Id"));
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.level.getEntity(droneId) == null) {
            return StepResult.pending();
        }
        mc.player.setXRot(38.0F);
        mc.player.xRotO = 38.0F;
        ctx.log("Testdrohne " + droneId + " vor dem Spieler" + (PLACED.isEmpty() ? "" : ", dazu " + PLACED.size() + " Create-Blöcke"));
        return StepResult.pass();
    }

    private static void placeDrone(MinecraftServer server) {
        ServerPlayer player = server.getPlayerList().getPlayers().get(0);
        ServerLevel level = player.serverLevel();
        QuadcopterEntity drone = DroneModule.DRONE.get().create(level);
        if (drone == null) {
            return;
        }
        Vec3 look = Vec3.directionFromRotation(0.0F, player.getYRot()).scale(1.8);
        Vec3 side = Vec3.directionFromRotation(0.0F, player.getYRot() + 90.0F).scale(1.6);
        drone.moveTo(player.getX() + look.x, player.getY() + 0.2, player.getZ() + look.z, player.getYRot() + 180.0F, 0.0F);
        drone.setBuild(DroneBuild.RACER);
        drone.setBatteryCharge(1.0F);
        if (!level.addFreshEntity(drone)) {
            return;
        }
        droneId = drone.getId();
        PLACED.clear();
        Optional<Block> casing = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.fromNamespaceAndPath("create", "andesite_casing"));
        Optional<Block> cog = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.fromNamespaceAndPath("create", "large_cogwheel"));
        if (casing.isPresent()) {
            BlockPos base = BlockPos.containing(player.getX() + look.x * 1.6 - side.x, player.getY(), player.getZ() + look.z * 1.6 - side.z);
            level.setBlockAndUpdate(base, casing.get().defaultBlockState());
            PLACED.add(base);
            if (cog.isPresent()) {
                level.setBlockAndUpdate(base.above(), cog.get().defaultBlockState());
                PLACED.add(base.above());
            }
        }
    }

    private static StepResult cleanupStep(SelfTest.StepContext ctx) {
        Map<String, Object> state = ctx.state();
        if (!state.containsKey(READY)) {
            state.put(READY, ctx.onServer(server -> {
                ServerLevel level = server.getPlayerList().getPlayers().get(0).serverLevel();
                Entity drone = level.getEntity(droneId);
                if (drone != null) {
                    drone.discard();
                }
                for (BlockPos pos : PLACED) {
                    level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
                }
            }));
            return StepResult.pending();
        }
        CompletableFuture<?> done = (CompletableFuture<?>) state.get(READY);
        if (!done.isDone()) {
            return StepResult.pending();
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            mc.player.setXRot(0.0F);
        }
        droneId = -1;
        PLACED.clear();
        return StepResult.check(!done.isCompletedExceptionally(), "Aufräumen fehlgeschlagen");
    }

    private static StepResult sceneStep(SelfTest.StepContext ctx, Scene scene) {
        Minecraft mc = Minecraft.getInstance();
        Map<String, Object> state = ctx.state();
        if (!state.containsKey(READY)) {
            StepResult prepared = prepare(mc, scene, state);
            if (prepared.status() != SelfTest.Status.PASS) {
                return ctx.tick() > LIMIT_TICKS - 20 ? fail(mc, scene, state, "Szene " + scene.label + " nicht erreicht: " + mc.screen) : prepared;
            }
            state.put(READY, ctx.tick());
            state.put(PASSES, PreviewMark.passes());
            state.put(DRAWN, scene.count());
            return StepResult.pending();
        }
        if (!scene.holds(mc)) {
            return fail(mc, scene, state, "Szene " + scene.label + " verlassen: " + mc.screen);
        }
        if (ctx.tick() - (int) state.get(READY) < scene.settleTicks) {
            return StepResult.pending();
        }
        long passes = PreviewMark.passes() - (long) state.get(PASSES);
        long drawn = scene.count() - (long) state.get(DRAWN);
        if (!PreviewBuild.enabled()) {
            if (PreviewMark.passes() != 0L || PreviewMark.drawn() != 0L || PreviewShaders.compiles() != 0L) {
                return fail(mc, scene, state, "Release-Build ruft das Wasserzeichen auf (" + PreviewMark.passes() + " Aufrufe, " + PreviewMark.drawn()
                        + " gezeichnet, eigener Shader " + PreviewShaders.compiles() + "-mal übersetzt)");
            }
            if (scene == Scene.TITLE) {
                String title = titleProblem(PreviewWindow.lastTitle());
                if (title != null) {
                    return fail(mc, scene, state, title);
                }
            }
            if (scene == Scene.PACK) {
                if (!state.containsKey(WINDOW)) {
                    state.put(WINDOW, PreviewWindow.requestFrame());
                    return StepResult.pending();
                }
                CompletableFuture<?> frame = (CompletableFuture<?>) state.get(WINDOW);
                if (!frame.isDone()) {
                    return StepResult.pending();
                }
                PreviewWindow.Frame window = (PreviewWindow.Frame) frame.join();
                int center = window.get(window.width() / 2, window.height() / 2);
                if (center == 0xFF00FF) {
                    return fail(mc, scene, state, "Blit-Shader des Pakets färbt das Fenster magenta");
                }
                ctx.log(scene.label + ": Blit-Shader des Pakets bleibt ungenutzt, Bildmitte im Fenster " + String.format("%06X", center));
            }
            ctx.log(scene.label + ": Release-Build ohne Wasserzeichen-Aufruf, eigener Shader nie übersetzt");
            return finish(mc, scene, state);
        }
        if (passes <= 0L) {
            return fail(mc, scene, state, "GameRenderer#render ohne Aufruf des Wasserzeichens (Mixin nicht aktiv?)");
        }
        if (drawn <= 0L) {
            return fail(mc, scene, state, scene.label + ": Wasserzeichen in " + passes + " Bildern nicht gezeichnet");
        }
        if (!state.containsKey(PIXELS)) {
            PixelCheck check;
            try (NativeImage image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
                check = compare(new ImagePixels(image), lift(mc), scene == Scene.PACK);
            }
            state.put(PIXELS, check);
            state.put(WINDOW, PreviewWindow.requestFrame());
            return StepResult.pending();
        }
        PixelCheck check = (PixelCheck) state.get(PIXELS);
        if (!check.matches()) {
            return fail(mc, scene, state, scene.label + ": Wasserzeichen im Bild weicht vom Text „" + PreviewMark.text() + "“ ab: " + check);
        }
        if (scene == Scene.PACK && !check.probeDiscarded()) {
            return fail(mc, scene, state, scene.label + ": GUI-Shader des Ressourcenpakets wirkt nicht, die Probe-Fläche in den Farben des "
                    + "Wasserzeichens ist noch zu sehen: " + check);
        }
        @SuppressWarnings("unchecked")
        CompletableFuture<PreviewWindow.Frame> windowFrame = (CompletableFuture<PreviewWindow.Frame>) state.get(WINDOW);
        if (!windowFrame.isDone()) {
            return StepResult.pending();
        }
        if (windowFrame.isCompletedExceptionally()) {
            return fail(mc, scene, state, "Fensterbild nicht gelesen: " + windowFrame.exceptionNow());
        }
        PreviewWindow.Frame frame = windowFrame.join();
        PixelCheck window = compare(new FramePixels(frame), lift(mc), false);
        int center = frame.get(frame.width() / 2, frame.height() / 2);
        if (!window.matches() || center == 0xFF00FF) {
            return fail(mc, scene, state, scene.label + ": Wasserzeichen im Fenster (nach dem Blit) weicht ab: " + window + ", Bildmitte "
                    + String.format("%06X", center));
        }
        if (scene == Scene.TITLE) {
            String title = titleProblem(PreviewWindow.lastTitle());
            if (title != null) {
                return fail(mc, scene, state, scene.label + ": " + title);
            }
        }
        if (shots() && scene.shot != null) {
            StepResult shot = shot(ctx, mc, scene, state);
            if (shot != null) {
                return shot;
            }
        }
        ctx.log(scene.label + ": Wasserzeichen in " + drawn + " von " + passes + " Bildern, „" + PreviewMark.text() + "“; Bild " + check
                + "; Fenster " + window + ", Bildmitte " + String.format("%06X", center) + "; eigener Shader " + PreviewShaders.compiles() + "-mal übersetzt");
        return finish(mc, scene, state);
    }

    private static @Nullable StepResult shot(SelfTest.StepContext ctx, Minecraft mc, Scene scene, Map<String, Object> state) {
        if (!state.containsKey(SHOT)) {
            CompletableFuture<String> saved = new CompletableFuture<>();
            Screenshot.grab(Services.PLATFORM.getGameDir().toFile(), scene.shot + ".png", mc.getMainRenderTarget(),
                    message -> saved.complete(message.getString()));
            state.put(SHOT, saved);
            if (scene == Scene.TITLE) {
                state.put(CAPTURE, PreviewWindow.captureWindow(Services.PLATFORM.getGameDir().resolve("screenshots").resolve(scene.shot + "_window.png")));
            }
            return StepResult.pending();
        }
        CompletableFuture<?> saved = (CompletableFuture<?>) state.get(SHOT);
        CompletableFuture<?> capture = (CompletableFuture<?>) state.getOrDefault(CAPTURE, CompletableFuture.completedFuture("ohne Fenster"));
        if (!saved.isDone() || !capture.isDone()) {
            return StepResult.pending();
        }
        ctx.log("Bildschirmfoto " + scene.shot + ": " + saved.join() + "; Fenster: " + capture.join());
        return null;
    }

    private static int lift(Minecraft mc) {
        int guiScale = Math.max(1, (int) Math.round(mc.getWindow().getGuiScale()));
        return mc.screen instanceof TitleScreen ? PreviewMark.TITLE_COPYRIGHT_LINE * guiScale : 0;
    }

    private static StepResult f2Step(SelfTest.StepContext ctx) {
        Minecraft mc = Minecraft.getInstance();
        Map<String, Object> state = ctx.state();
        String name = shots() ? "preview_f2.png" : "propwash-preview-f2-probe.png";
        Path file = Services.PLATFORM.getGameDir().resolve("screenshots").resolve(name);
        if (!state.containsKey(SHOT)) {
            if (mc.screen != null) {
                mc.setScreen(null);
                return StepResult.pending();
            }
            if (!state.containsKey(READY)) {
                state.put(READY, ctx.tick());
                return StepResult.pending();
            }
            if (ctx.tick() - (int) state.get(READY) < 10) {
                return StepResult.pending();
            }
            try {
                Files.deleteIfExists(file);
            } catch (IOException e) {
                return StepResult.fail("altes Foto nicht gelöscht: " + e);
            }
            CompletableFuture<String> saved = new CompletableFuture<>();
            Screenshot.grab(Services.PLATFORM.getGameDir().toFile(), name, mc.getMainRenderTarget(), message -> saved.complete(message.getString()));
            state.put(SHOT, saved);
            return StepResult.pending();
        }
        CompletableFuture<?> saved = (CompletableFuture<?>) state.get(SHOT);
        if (!saved.isDone()) {
            return StepResult.pending();
        }
        if (!Files.isRegularFile(file)) {
            return StepResult.fail("F2-Foto " + file + " fehlt: " + saved.join());
        }
        PixelCheck check;
        try (InputStream in = Files.newInputStream(file); NativeImage image = NativeImage.read(in)) {
            check = compare(new ImagePixels(image), 0, false);
        } catch (IOException e) {
            return StepResult.fail("F2-Foto unlesbar: " + e);
        }
        try {
            if (!shots()) {
                Files.deleteIfExists(file);
            }
        } catch (IOException e) {
            return StepResult.fail("F2-Foto nicht gelöscht: " + e);
        }
        if (!PreviewBuild.enabled()) {
            return StepResult.check(check.inkOk() < check.ink() / 2, "Release-Build mit Wasserzeichen im F2-Foto: " + check);
        }
        if (!check.matches()) {
            return StepResult.fail("Wasserzeichen im F2-Foto weicht ab: " + check);
        }
        ctx.log("F2-Foto " + name + ": " + check);
        return StepResult.pass();
    }

    private static PixelCheck compare(Pixels image, int lift, boolean withProbe) {
        PreviewFont.Raster raster = PreviewFont.raster(PreviewMark.text());
        PreviewStamp.Placement at = PreviewStamp.place(raster, image.width(), image.height(), lift);
        int guiScale = Math.max(1, (int) Math.round(Minecraft.getInstance().getWindow().getGuiScale()));
        int probeX = (PROBE_LEFT + PROBE_SIZE / 2) * guiScale;
        int probeY = (PROBE_TOP + PROBE_SIZE / 2) * guiScale;
        int probeRgb = !withProbe ? NO_PROBE : probeX < image.width() && probeY < image.height() ? image.rgb(probeX, probeY) : 0;
        int ink = 0;
        int inkOk = 0;
        int shadow = 0;
        int shadowOk = 0;
        int scale = at.scale();
        for (int y = 0; y <= raster.height(); y++) {
            for (int x = 0; x <= raster.width(); x++) {
                boolean text = raster.ink(x, y);
                boolean shade = !text && raster.ink(x - 1, y - 1);
                if (!text && !shade) {
                    continue;
                }
                int px = at.left() + x * scale + scale / 2;
                int py = at.top() + y * scale + scale / 2;
                if (text) {
                    ink++;
                } else {
                    shadow++;
                }
                if (px < 0 || py < 0 || px >= image.width() || py >= image.height()) {
                    continue;
                }
                int rgb = image.rgb(px, py);
                int r = rgb >> 16 & 0xFF;
                int g = rgb >> 8 & 0xFF;
                int b = rgb & 0xFF;
                if (text && Math.min(r, Math.min(g, b)) >= INK_MIN) {
                    inkOk++;
                } else if (!text && Math.max(r, Math.max(g, b)) <= SHADOW_MAX) {
                    shadowOk++;
                }
            }
        }
        return new PixelCheck(ink, inkOk, shadow, shadowOk, image.width(), image.height(), at, probeRgb);
    }

    private static StepResult prepare(Minecraft mc, Scene scene, Map<String, Object> state) {
        Screen screen = mc.screen;
        switch (scene) {
            case HUD, HIDDEN_HUD, PACK -> {
                if (screen != null) {
                    mc.setScreen(null);
                    return StepResult.pending();
                }
                probe = scene == Scene.PACK;
                boolean wantHidden = scene == Scene.HIDDEN_HUD;
                if (mc.options.hideGui != wantHidden) {
                    mc.options.hideGui = wantHidden;
                    state.put(CHANGED, Boolean.TRUE);
                }
            }
            case MENU -> {
                if (!(screen instanceof PauseScreen)) {
                    mc.setScreen(new PauseScreen(true));
                    return StepResult.pending();
                }
            }
            case TITLE -> {
                if (!(screen instanceof TitleScreen)) {
                    mc.setScreen(new TitleScreen());
                    return StepResult.pending();
                }
            }
        }
        if (mc.getOverlay() != null) {
            return StepResult.pending();
        }
        return StepResult.pass();
    }

    private static StepResult finish(Minecraft mc, Scene scene, Map<String, Object> state) {
        restore(mc, scene, state);
        return StepResult.pass();
    }

    private static StepResult fail(Minecraft mc, Scene scene, Map<String, Object> state, String reason) {
        restore(mc, scene, state);
        return StepResult.fail(reason);
    }

    private static void restore(Minecraft mc, Scene scene, Map<String, Object> state) {
        probe = false;
        if (state.remove(CHANGED) != null) {
            mc.options.hideGui = !mc.options.hideGui;
        }
        if (scene == Scene.MENU && mc.screen instanceof PauseScreen || scene == Scene.TITLE && mc.screen instanceof TitleScreen) {
            mc.setScreen(null);
        }
    }

    private static Path packDir(Minecraft mc) {
        return mc.getResourcePackDirectory().resolve(PACK);
    }

    private static void write(Path file, String text) throws IOException {
        Files.createDirectories(file.getParent());
        Files.writeString(file, text, StandardCharsets.UTF_8);
    }

    private static void writePack(Minecraft mc) throws IOException {
        Path root = packDir(mc);
        deleteTree(root);
        Files.createDirectories(root);
        int format = SharedConstants.getCurrentVersion().getPackVersion(PackType.CLIENT_RESOURCES);
        write(root.resolve("pack.mcmeta"), "{\"pack\": {\"pack_format\": " + format + ", \"description\": \"Propwash Selbsttest: Texte und Schrift "
                + "leer, GUI-Shader ohne Wasserzeichen-Farben, Blit magenta\"}}\n");
        for (String gui : GUI_SHADERS) {
            write(root.resolve("assets/minecraft").resolve(gui), GUI_FRAGMENT);
        }
        write(root.resolve("assets/minecraft").resolve(BLIT_SHADER), BLIT_FRAGMENT);
        for (String own : List.of(PreviewShaders.MARK)) {
            for (String namespace : List.of("minecraft", "propwash")) {
                Path dir = root.resolve("assets").resolve(namespace).resolve("shaders/core");
                write(dir.resolve(own + ".json"), OWN_JSON.formatted(own, own));
                write(dir.resolve(own + ".vsh"), OWN_VERTEX);
                write(dir.resolve(own + ".fsh"), OWN_FRAGMENT);
            }
        }
        Map<ResourceLocation, Resource> languages = mc.getResourceManager().listResources("lang",
                id -> id.getNamespace().equals("propwash") && id.getPath().endsWith(".json"));
        if (languages.isEmpty()) {
            throw new IOException("keine Propwash-Sprachdateien gefunden");
        }
        for (Map.Entry<ResourceLocation, Resource> language : languages.entrySet()) {
            JsonObject original;
            try (InputStream in = language.getValue().open()) {
                original = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            }
            JsonObject blank = new JsonObject();
            for (String key : original.keySet()) {
                blank.addProperty(key, "");
                if (probeKey == null) {
                    probeKey = key;
                }
            }
            write(root.resolve("assets/propwash").resolve(language.getKey().getPath()), blank.toString());
        }
        for (String font : BLANK_FONTS) {
            Resource resource = mc.getResourceManager().getResource(ResourceLocation.withDefaultNamespace(font))
                    .orElseThrow(() -> new IOException(font + " fehlt"));
            int width;
            int height;
            try (InputStream in = resource.open(); NativeImage image = NativeImage.read(in)) {
                width = image.getWidth();
                height = image.getHeight();
            }
            Path file = root.resolve("assets/minecraft").resolve(font);
            Files.createDirectories(file.getParent());
            try (NativeImage empty = new NativeImage(width, height, true)) {
                empty.writeToFile(file);
            }
        }
    }

    private static void deleteTree(Path root) throws IOException {
        if (!Files.exists(root)) {
            return;
        }
        try (Stream<Path> files = Files.walk(root)) {
            for (Path path : files.sorted(Comparator.reverseOrder()).toList()) {
                Files.delete(path);
            }
        }
    }

    private static StepResult packOnStep(SelfTest.StepContext ctx) {
        Minecraft mc = Minecraft.getInstance();
        Map<String, Object> state = ctx.state();
        if (!state.containsKey(RELOAD)) {
            if (mc.getOverlay() != null) {
                return StepResult.pending();
            }
            normalFontWidth = mc.font.width(FONT_PROBE);
            try {
                writePack(mc);
            } catch (IOException | RuntimeException e) {
                return StepResult.fail("Ressourcenpaket nicht geschrieben: " + e);
            }
            PackRepository packs = mc.getResourcePackRepository();
            packs.reload();
            if (!packs.addPack(PACK_ID)) {
                return StepResult.fail("Ressourcenpaket " + PACK_ID + " nicht auswählbar: " + packs.getAvailableIds());
            }
            state.put(RELOAD, mc.reloadResourcePacks());
            return StepResult.pending();
        }
        StepResult reloaded = waitForReload(mc, state);
        if (reloaded.status() != SelfTest.Status.PASS) {
            return reloaded;
        }
        String translated = probeKey == null ? null : Language.getInstance().getOrDefault(probeKey);
        int blankWidth = mc.font.width(FONT_PROBE);
        List<String> problems = new ArrayList<>();
        if (!mc.getResourcePackRepository().getSelectedIds().contains(PACK_ID)) {
            problems.add("Paket nicht aktiv");
        }
        if (translated == null || !translated.isEmpty()) {
            problems.add("Propwash-Text " + probeKey + " nicht überschrieben: „" + translated + "“");
        }
        if (blankWidth * 3 > normalFontWidth) {
            problems.add("Standardschrift nicht geleert: „" + FONT_PROBE + "“ " + blankWidth + " statt " + normalFontWidth + " breit");
        }
        for (String gui : GUI_SHADERS) {
            addProblem(problems, packShader(mc, ResourceLocation.withDefaultNamespace(gui), DISCARD_MARK));
        }
        addProblem(problems, packShader(mc, ResourceLocation.withDefaultNamespace(BLIT_SHADER), BLIT_MAGENTA));
        for (String own : List.of(PreviewShaders.MARK)) {
            addProblem(problems, packShader(mc, ResourceLocation.withDefaultNamespace("shaders/core/" + own + ".fsh"), "discard;"));
            addProblem(problems, packShader(mc, ResourceLocation.fromNamespaceAndPath("propwash", "shaders/core/" + own + ".vsh"),
                    "gl_Position = vec4(2.0"));
        }
        if (!problems.isEmpty()) {
            return StepResult.fail(String.join("; ", problems));
        }
        ctx.log("Ressourcenpaket aktiv: alle Propwash-Texte leer (" + probeKey + " = „“), Standardschrift leer („" + FONT_PROBE + "“ " + blankWidth
                + " statt " + normalFontWidth + " Bildpunkte breit), " + String.join(" und ", GUI_SHADERS)
                + " verwerfen Weiß und Schwarz mit Alpha 180/255, " + BLIT_SHADER + " malt alles magenta, Shader "
                + PreviewShaders.MARK + " im Paket (minecraft und propwash) verwirft alles");
        return StepResult.pass();
    }

    private static void addProblem(List<String> problems, @Nullable String problem) {
        if (problem != null) {
            problems.add(problem);
        }
    }

    private static @Nullable String packShader(Minecraft mc, ResourceLocation id, String marker) {
        Resource resource = mc.getResourceManager().getResource(id).orElse(null);
        if (resource == null) {
            return id + " fehlt";
        }
        if (!resource.sourcePackId().equals(PACK_ID)) {
            return id + " stammt aus " + resource.sourcePackId() + " statt aus " + PACK_ID;
        }
        try (InputStream in = resource.open()) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).contains(marker) ? null : id + " ist nicht der Shader des Pakets";
        } catch (IOException e) {
            return id + " unlesbar: " + e;
        }
    }

    private static StepResult packOffStep(SelfTest.StepContext ctx) {
        Minecraft mc = Minecraft.getInstance();
        Map<String, Object> state = ctx.state();
        if (!state.containsKey(RELOAD)) {
            if (mc.getOverlay() != null) {
                return StepResult.pending();
            }
            mc.getResourcePackRepository().removePack(PACK_ID);
            state.put(RELOAD, mc.reloadResourcePacks());
            return StepResult.pending();
        }
        StepResult reloaded = waitForReload(mc, state);
        if (reloaded.status() != SelfTest.Status.PASS) {
            return reloaded;
        }
        try {
            deleteTree(packDir(mc));
        } catch (IOException e) {
            return StepResult.fail("Ressourcenpaket nicht gelöscht: " + e);
        }
        mc.getResourcePackRepository().reload();
        String translated = probeKey == null ? "" : Language.getInstance().getOrDefault(probeKey);
        int width = mc.font.width(FONT_PROBE);
        if (mc.getResourcePackRepository().getSelectedIds().contains(PACK_ID) || translated.isEmpty() || width != normalFontWidth) {
            return StepResult.fail("Ressourcenpaket wirkt noch: " + probeKey + " = „" + translated + "“, „" + FONT_PROBE + "“ " + width + " breit");
        }
        ctx.log("Ressourcenpaket entfernt, Texte und Schrift wieder normal");
        return StepResult.pass();
    }

    private static StepResult waitForReload(Minecraft mc, Map<String, Object> state) {
        CompletableFuture<?> reload = (CompletableFuture<?>) state.get(RELOAD);
        if (!reload.isDone() || mc.getOverlay() != null) {
            return StepResult.pending();
        }
        if (reload.isCompletedExceptionally()) {
            return StepResult.fail("Neuladen der Ressourcen fehlgeschlagen: " + reload.exceptionNow());
        }
        return StepResult.pass();
    }

    private interface Pixels {
        int width();

        int height();

        int rgb(int x, int y);
    }

    private record ImagePixels(NativeImage image) implements Pixels {
        @Override
        public int width() {
            return this.image.getWidth();
        }

        @Override
        public int height() {
            return this.image.getHeight();
        }

        @Override
        public int rgb(int x, int y) {
            int abgr = this.image.getPixelRGBA(x, y);
            return (abgr & 0xFF) << 16 | (abgr >> 8 & 0xFF) << 8 | abgr >> 16 & 0xFF;
        }
    }

    private record FramePixels(PreviewWindow.Frame frame) implements Pixels {
        @Override
        public int width() {
            return this.frame.width();
        }

        @Override
        public int height() {
            return this.frame.height();
        }

        @Override
        public int rgb(int x, int y) {
            return this.frame.get(x, y);
        }
    }

    private record PixelCheck(int ink, int inkOk, int shadow, int shadowOk, int width, int height, PreviewStamp.Placement at, int probeRgb) {
        private boolean matches() {
            return this.ink > 0 && this.inkOk == this.ink && this.shadowOk == this.shadow;
        }

        private boolean probeDiscarded() {
            int r = this.probeRgb >> 16 & 0xFF;
            int g = this.probeRgb >> 8 & 0xFF;
            int b = this.probeRgb & 0xFF;
            return Math.min(r, Math.min(g, b)) >= PROBE_DISCARDED_MIN && Math.max(r, Math.max(g, b)) <= PROBE_DISCARDED_MAX;
        }

        @Override
        public String toString() {
            return "Schrift " + this.inkOk + "/" + this.ink + " hell, Schatten " + this.shadowOk + "/" + this.shadow + " dunkel, " + this.width
                    + "x" + this.height + " ab " + this.at.left() + "," + this.at.top() + " mit " + this.at.scale() + " Bildpunkten je Schriftpunkt"
                    + (this.probeRgb == NO_PROBE ? "" : ", Probe " + String.format("%06X", this.probeRgb & 0xFFFFFF)
                    + (this.probeDiscarded() ? " (Paket-Shader verwirft sie)" : " (Paket-Shader wirkt nicht)"));
        }
    }

    private enum Scene {
        HUD("im Spiel", "preview_ingame", 20),
        HIDDEN_HUD("im Spiel mit F1", null, 20),
        MENU("im Pausenmenü", null, 40),
        PACK("im Spiel mit Ressourcenpaket ohne Texte und Schrift, GUI-Shader verwirft Wasserzeichen-Farben, Blit magenta", "preview_resourcepack", 20),
        TITLE("im Titelbildschirm", "preview_title", 40);

        private final String label;
        private final @Nullable String shot;
        private final int settleTicks;

        Scene(String label, @Nullable String shot, int settleTicks) {
            this.label = label;
            this.shot = shot;
            this.settleTicks = settleTicks;
        }

        private long count() {
            return switch (this) {
                case HUD, HIDDEN_HUD, PACK -> PreviewMark.drawn();
                case MENU -> PreviewMark.drawnOnScreen();
                case TITLE -> PreviewMark.drawnOnTitle();
            };
        }

        private boolean holds(Minecraft mc) {
            Screen screen = mc.screen;
            return switch (this) {
                case HUD, PACK -> screen == null && !mc.options.hideGui;
                case HIDDEN_HUD -> screen == null && mc.options.hideGui;
                case MENU -> screen instanceof PauseScreen;
                case TITLE -> screen instanceof TitleScreen;
            };
        }
    }
}
