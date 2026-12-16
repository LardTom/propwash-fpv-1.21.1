package de.lardtom.propwash.dev.client.render;

import com.mojang.blaze3d.platform.NativeImage;
import de.lardtom.propwash.bp.render.pass.FpvPasses;
import de.lardtom.propwash.bp.render.pass.HeadlightFeed;
import de.lardtom.propwash.bp.render.pass.LevelView;
import de.lardtom.propwash.bp.render.pass.PassShaders;
import de.lardtom.propwash.bp.render.pass.Readback;
import de.lardtom.propwash.bp.render.pass.VideoFeed;
import de.lardtom.propwash.dev.SelfTest;
import de.lardtom.propwash.video.EffectParams;
import de.lardtom.propwash.video.FeedLook;
import de.lardtom.propwash.video.FisheyeLens;
import de.lardtom.propwash.video.FovMath;
import de.lardtom.propwash.video.HeadlightCheck;
import de.lardtom.propwash.video.HeadlightMath;
import de.lardtom.propwash.video.ImageArea;
import de.lardtom.propwash.video.VideoCheck;
import de.lardtom.propwash.video.client.FpvLens;
import de.lardtom.propwash.video.client.HeadlightPass;
import de.lardtom.propwash.video.client.VideoConfig;
import de.lardtom.propwash.video.client.VideoPass;
import de.lardtom.propwash.video.client.VideoSettings;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.server.MinecraftServer;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;

public final class PassChecks {
    private static final int SETTLE = 20;
    private static final int MIN_FRAMES = 5;
    private static final float LEVEL_PITCH = 25.0F;
    private static final float SKY_PITCH = -35.0F;
    private static final float GROUND_PITCH = 60.0F;
    private static final long NIGHT = 18000L;
    private static final TestFeed FEED = new TestFeed();
    private static final TestLight LIGHT = new TestLight();
    private static VideoConfig.@Nullable EffectRenderer savedRenderer;
    private static long savedTime = -1L;
    private static @Nullable VideoFeed savedVideo;
    private static @Nullable HeadlightFeed savedLight;

    private PassChecks() {
    }

    public static void register() {
        SelfTest.step("render: Bild-Pass Shader geladen (video_feed, video_feed_simple, fpv_lens, fpv_headlight)", 5, ctx -> {
            if (PassShaders.reloads() == 0) {
                return SelfTest.StepResult.fail("Shader nie geladen (reloadShaders-Mixin nicht gelaufen)");
            }
            if (PassShaders.videoFeed() == null || PassShaders.videoFeedSimple() == null || PassShaders.fpvLens() == null
                    || PassShaders.fpvHeadlight() == null) {
                return SelfTest.StepResult.fail("Shader fehlen: " + PassShaders.failures() + " Fehler beim Laden, siehe Log");
            }
            ctx.log("4 Shader geladen, " + PassShaders.reloads() + " Ladevorgänge");
            return SelfTest.StepResult.pass();
        });
        SelfTest.step("render: Bild-Pass Video-Effekt (analog, Rauschen, Zeilen, Vignette) mit Bildprüfung, Bildschirmfoto", 900, ctx -> {
            Minecraft mc = Minecraft.getInstance();
            Map<String, Object> state = ctx.state();
            if (ctx.tick() == 1) {
                cleanup(mc);
                pose(mc, LEVEL_PITCH);
                return SelfTest.StepResult.pending();
            }
            pose(mc, LEVEL_PITCH);
            if (ctx.tick() < SETTLE) {
                return SelfTest.StepResult.pending();
            }
            if (!state.containsKey("off")) {
                state.put("off", photo(mc, "video-aus"));
                FEED.start(analog());
                state.put("frames", VideoPass.INSTANCE.framesDrawn());
                return SelfTest.StepResult.pending();
            }
            FEED.tick();
            if (VideoPass.INSTANCE.checkRunning() || VideoPass.INSTANCE.checkOutcome() == VideoCheck.Outcome.PENDING
                    || VideoPass.INSTANCE.framesDrawn() - (long) state.get("frames") < MIN_FRAMES) {
                return SelfTest.StepResult.pending();
            }
            Photo off = (Photo) state.get("off");
            Photo on = photo(mc, "video-an");
            String check = VideoPass.INSTANCE.checkOutcome() + " (" + VideoPass.INSTANCE.checkDetail() + ")";
            String report = String.format(Locale.ROOT, "Abweichung %.1f, Helligkeit %.1f → %.1f, Streuung %.1f, %d Bilder, Bildprüfung %s, "
                            + "Rücklesen GPU %d / klassisch %d", on.diff(off), off.luma(), on.luma(), on.spread(), VideoPass.INSTANCE.framesDrawn(), check,
                    Readback.gpuReads(), Readback.classicReads());
            cleanup(mc);
            if (VideoPass.INSTANCE.failure() != null) {
                return SelfTest.StepResult.fail("Video-Pass ausgefallen: " + VideoPass.INSTANCE.failure() + " " + VideoPass.INSTANCE.failureDetail());
            }
            if (VideoPass.INSTANCE.checkOutcome() != VideoCheck.Outcome.PASS) {
                return SelfTest.StepResult.fail("Bildprüfung nicht bestanden: " + report);
            }
            String problem = visible(on, off, 12.0);
            if (problem != null) {
                return SelfTest.StepResult.fail(problem + ": " + report);
            }
            ctx.log(report + ", Fotos " + off.file() + " und " + on.file());
            return SelfTest.StepResult.pass();
        });
        SelfTest.step("render: Bild-Pass Fisheye-Objektiv (Stärke wie eingestellt), Bildschirmfoto", 600, ctx -> {
            Minecraft mc = Minecraft.getInstance();
            Map<String, Object> state = ctx.state();
            if (ctx.tick() == 1) {
                cleanup(mc);
                pose(mc, LEVEL_PITCH);
                return SelfTest.StepResult.pending();
            }
            pose(mc, LEVEL_PITCH);
            if (ctx.tick() < SETTLE) {
                return SelfTest.StepResult.pending();
            }
            int width = mc.getMainRenderTarget().width;
            int height = mc.getMainRenderTarget().height;
            if (!state.containsKey("off")) {
                FisheyeLens lens = matchingLens(ImageArea.full(width, height));
                if (lens == null) {
                    cleanup(mc);
                    return SelfTest.StepResult.fail("FpvLens liefert kein Objektiv (Stärke " + FpvLens.INSTANCE.strengthPercent() + " %, bereit "
                            + VideoPass.INSTANCE.lensReady(Util.getNanos()) + ", Stufe " + VideoPass.INSTANCE.level() + ")");
                }
                state.put("off", photo(mc, "fisheye-aus"));
                state.put("lens", lens);
                FpvLens.INSTANCE.latch(lens);
                state.put("frames", VideoPass.INSTANCE.lensFramesDrawn());
                return SelfTest.StepResult.pending();
            }
            if (VideoPass.INSTANCE.lensFramesDrawn() - (long) state.get("frames") < MIN_FRAMES) {
                return SelfTest.StepResult.pending();
            }
            Photo off = (Photo) state.get("off");
            Photo on = photo(mc, "fisheye-an");
            FisheyeLens lens = (FisheyeLens) state.get("lens");
            double corner = on.cornerLuma();
            String report = String.format(Locale.ROOT, "Abweichung %.1f, Helligkeit %.1f → %.1f, Ecken %.1f, Streuung %.1f, Stärke %d %%, "
                            + "Sichtfeld %.1f° (gerendert %.1f° senkrecht), Kreis %.0f px, ganzes Bild %s, %d Bilder", on.diff(off), off.luma(), on.luma(), corner,
                    on.spread(), lens.percent(), lens.horizontalDeg(), lens.renderVerticalDeg(), lens.circleRadius(), lens.fullImage(),
                    VideoPass.INSTANCE.lensFramesDrawn());
            cleanup(mc);
            if (VideoPass.INSTANCE.lensFailure() != null) {
                return SelfTest.StepResult.fail("Fisheye ausgefallen: " + VideoPass.INSTANCE.lensFailure() + " " + VideoPass.INSTANCE.lensFailureDetail());
            }
            String problem = visible(on, off, 8.0);
            if (problem != null) {
                return SelfTest.StepResult.fail(problem + ": " + report);
            }
            if (!lens.fullImage() && corner > 6.0) {
                return SelfTest.StepResult.fail("Ecken außerhalb des Bildkreises nicht schwarz: " + report);
            }
            ctx.log(report + ", Fotos " + off.file() + " und " + on.file());
            return SelfTest.StepResult.pass();
        });
        SelfTest.step("render: Bild-Pass einfacher Feed (Einstellung Einfach, video_feed_simple hält das Bild), Bildschirmfoto", 600, ctx -> {
            Minecraft mc = Minecraft.getInstance();
            Map<String, Object> state = ctx.state();
            if (ctx.tick() == 1) {
                cleanup(mc);
                pose(mc, GROUND_PITCH);
                return SelfTest.StepResult.pending();
            }
            int phase = (int) state.getOrDefault("phase", 0);
            switch (phase) {
                case 0 -> {
                    pose(mc, GROUND_PITCH);
                    if (ctx.tick() >= SETTLE) {
                        state.put("ground", photo(mc, "einfach-boden-aus"));
                        state.put("phase", 1);
                        state.put("at", ctx.tick());
                    }
                    return SelfTest.StepResult.pending();
                }
                case 1 -> {
                    pose(mc, SKY_PITCH);
                    if (ctx.tick() - (int) state.get("at") >= SETTLE) {
                        state.put("sky", photo(mc, "einfach-himmel-aus"));
                        savedRenderer = VideoSettings.get().renderer;
                        VideoSettings.get().renderer = VideoConfig.EffectRenderer.OVERLAY;
                        EffectParams held = new EffectParams();
                        held.continuous = false;
                        held.frameAdvanced = false;
                        FEED.start(held);
                        state.put("frames", VideoPass.INSTANCE.simpleFramesDrawn());
                        state.put("phase", 2);
                    }
                    return SelfTest.StepResult.pending();
                }
                case 2 -> {
                    pose(mc, SKY_PITCH);
                    if (VideoPass.INSTANCE.simpleFramesDrawn() - (long) state.get("frames") >= MIN_FRAMES) {
                        state.put("phase", 3);
                        state.put("at", ctx.tick());
                    }
                    return SelfTest.StepResult.pending();
                }
                default -> {
                    pose(mc, GROUND_PITCH);
                    if (ctx.tick() - (int) state.get("at") < SETTLE) {
                        return SelfTest.StepResult.pending();
                    }
                }
            }
            Photo ground = (Photo) state.get("ground");
            Photo sky = (Photo) state.get("sky");
            Photo on = photo(mc, "einfach-an");
            String report = String.format(Locale.ROOT, "Stufe %s, Abweichung zum Boden ohne Pass %.1f, zum gehaltenen Himmel %.1f, Helligkeit %.1f, "
                            + "Streuung %.1f, %d gehaltene Bilder", VideoPass.INSTANCE.level(), on.diff(ground), on.diff(sky), on.luma(), on.spread(),
                    VideoPass.INSTANCE.simpleFramesDrawn());
            cleanup(mc);
            if (VideoPass.INSTANCE.failure() != null) {
                return SelfTest.StepResult.fail("Video-Pass ausgefallen: " + VideoPass.INSTANCE.failure() + " " + VideoPass.INSTANCE.failureDetail());
            }
            String problem = visible(on, ground, 12.0);
            if (problem != null) {
                return SelfTest.StepResult.fail(problem + ": " + report);
            }
            if (on.diff(sky) * 3.0 > on.diff(ground)) {
                return SelfTest.StepResult.fail("gehaltenes Bild gleicht nicht dem Himmel: " + report);
            }
            ctx.log(report + ", Fotos " + ground.file() + ", " + sky.file() + " und " + on.file());
            return SelfTest.StepResult.pass();
        });
        SelfTest.step("render: Bild-Pass Scheinwerfer bei Nacht (ohne Schatten) mit Bildprüfung, Bildschirmfoto", 900, ctx -> {
            Minecraft mc = Minecraft.getInstance();
            Map<String, Object> state = ctx.state();
            if (ctx.tick() == 1) {
                cleanup(mc);
                pose(mc, LEVEL_PITCH);
                MinecraftServer server = ctx.server();
                if (server == null || mc.level == null) {
                    return SelfTest.StepResult.fail("kein eingebauter Server");
                }
                savedTime = mc.level.getDayTime();
                server.execute(() -> server.overworld().setDayTime(NIGHT));
                return SelfTest.StepResult.pending();
            }
            pose(mc, LEVEL_PITCH);
            if (ctx.tick() < SETTLE * 3 || mc.level == null || mc.level.getDayTime() % 24000L != NIGHT) {
                return SelfTest.StepResult.pending();
            }
            if (!state.containsKey("off")) {
                state.put("off", photo(mc, "scheinwerfer-aus"));
                float[] tint = HeadlightMath.tint(1.0F, 1.0F, 1.0F);
                LIGHT.set(tint, (float) HeadlightMath.gain(1.0, HeadlightMath.darkness(4, mc.options.gamma().get())));
                FEED.start(new EffectParams());
                FpvPasses.install(FEED, LIGHT);
                state.put("frames", HeadlightPass.INSTANCE.framesDrawn());
                state.put("checks", HeadlightPass.INSTANCE.checksPassed());
                return SelfTest.StepResult.pending();
            }
            if (HeadlightPass.INSTANCE.framesDrawn() - (long) state.get("frames") < MIN_FRAMES
                    || HeadlightPass.INSTANCE.checksPassed() + HeadlightPass.INSTANCE.checksFailed() <= (int) state.get("checks")) {
                return SelfTest.StepResult.pending();
            }
            Photo off = (Photo) state.get("off");
            Photo on = photo(mc, "scheinwerfer-an");
            HeadlightCheck.Result check = HeadlightPass.INSTANCE.lastCheck();
            String report = String.format(Locale.ROOT, "Verstärkung %.2f, heller %.1f %%, dunkler %.2f %%, Mitte %.1f → %.1f, Helligkeit %.1f → %.1f, "
                            + "%d Bilder, Prüfung %s (bestanden %d, durchgefallen %d)", LIGHT.gain(), on.brighter(off, 12) * 100.0,
                    on.darker(off, 12) * 100.0, off.centreLuma(), on.centreLuma(), off.luma(), on.luma(), HeadlightPass.INSTANCE.framesDrawn(), check,
                    HeadlightPass.INSTANCE.checksPassed(), HeadlightPass.INSTANCE.checksFailed());
            cleanup(mc);
            if (HeadlightPass.INSTANCE.failure() != null) {
                return SelfTest.StepResult.fail("Scheinwerfer ausgefallen: " + HeadlightPass.INSTANCE.failure() + " "
                        + HeadlightPass.INSTANCE.failureDetail());
            }
            if (check == null || check.verdict() != HeadlightCheck.Verdict.PASS) {
                return SelfTest.StepResult.fail("Bildprüfung des Scheinwerfers nicht bestanden: " + report);
            }
            if (on.brighter(off, 12) < 0.03 || on.darker(off, 12) > 0.005 || on.centreLuma() < off.centreLuma() + 10.0 || on.luma() < 4.0) {
                return SelfTest.StepResult.fail("Lichtkegel nicht sichtbar: " + report);
            }
            ctx.log(report + ", Fotos " + off.file() + " und " + on.file());
            return SelfTest.StepResult.pass();
        });
    }

    private static @Nullable FisheyeLens matchingLens(ImageArea area) {
        float rendered = LevelView.fov();
        double low = FovMath.MIN_HORIZONTAL_DEGREES;
        double high = FovMath.DEFAULT_ANALOG_DEGREES;
        FisheyeLens widest = FpvLens.INSTANCE.lens(high, area);
        if (widest == null || rendered <= 1.0F || widest.renderVerticalDeg() <= rendered) {
            return widest;
        }
        for (int i = 0; i < 40; i++) {
            double mid = (low + high) * 0.5;
            FisheyeLens lens = FpvLens.INSTANCE.lens(mid, area);
            if (lens != null && lens.renderVerticalDeg() <= rendered) {
                low = mid;
            } else {
                high = mid;
            }
        }
        return FpvLens.INSTANCE.lens(low, area);
    }

    private static EffectParams analog() {
        EffectParams params = new EffectParams();
        params.clearEffects();
        params.mode = FeedLook.ANALOG.shaderMode();
        params.noise = 0.35F;
        params.chromaNoise = 0.1F;
        params.scanlines = 0.3F;
        params.vignette = 0.6F;
        params.bleedPx = 2.0F;
        params.desaturation = 0.3F;
        params.lineJitter = 0.002F;
        return params;
    }

    private static @Nullable String visible(Photo on, Photo off, double minDiff) {
        if (on.luma() < 4.0 || on.darkShare() > 0.9) {
            return "Bild schwarz";
        }
        if (on.spread() < 3.0) {
            return "Bild leer (eine Farbe)";
        }
        if (on.diff(off) < minDiff) {
            return "keine deutliche Abweichung zum Bild ohne Pass";
        }
        return null;
    }

    private static void pose(Minecraft mc, float pitch) {
        LocalPlayer player = mc.player;
        if (player == null) {
            return;
        }
        mc.options.hideGui = true;
        player.setYRot(0.0F);
        player.yRotO = 0.0F;
        player.setXRot(pitch);
        player.xRotO = pitch;
    }

    private static void remember() {
        if (savedVideo == null && FpvPasses.video() != FEED && FpvPasses.headlight() != LIGHT) {
            savedVideo = FpvPasses.video();
            savedLight = FpvPasses.headlight();
        }
    }

    private static void cleanup(Minecraft mc) {
        FEED.stop();
        LIGHT.set(new float[]{1.0F, 1.0F, 1.0F}, 0.0F);
        remember();
        if (savedVideo != null && savedLight != null) {
            FpvPasses.install(savedVideo, savedLight);
        } else {
            FpvPasses.reset();
        }
        FpvLens.INSTANCE.clear();
        if (savedRenderer != null) {
            VideoSettings.get().renderer = savedRenderer;
            savedRenderer = null;
        }
        if (savedTime >= 0L) {
            long time = savedTime;
            savedTime = -1L;
            MinecraftServer server = mc.getSingleplayerServer();
            if (server != null) {
                server.execute(() -> server.overworld().setDayTime(time));
            }
        }
        mc.options.hideGui = false;
    }

    private static Photo photo(Minecraft mc, String name) {
        Path out = mc.gameDirectory.toPath().resolve("screenshots/s2-pass-" + name + ".png");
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
        } catch (IOException exception) {
            throw new IllegalStateException("Bildschirmfoto " + out + ": " + exception, exception);
        }
    }

    private record Photo(int width, int height, int[] rgb, Path file) {
        private static final int STEP = 2;

        static double luma(int rgb) {
            return 0.299 * (rgb >> 16 & 0xFF) + 0.587 * (rgb >> 8 & 0xFF) + 0.114 * (rgb & 0xFF);
        }

        double luma() {
            return this.lumaIn(0, 0, this.width, this.height);
        }

        double centreLuma() {
            return this.lumaIn(this.width * 3 / 8, this.height * 3 / 8, this.width * 5 / 8, this.height * 5 / 8);
        }

        double cornerLuma() {
            int w = Math.max(1, this.width / 16);
            int h = Math.max(1, this.height / 16);
            return (this.lumaIn(0, 0, w, h) + this.lumaIn(this.width - w, 0, this.width, h) + this.lumaIn(0, this.height - h, w, this.height)
                    + this.lumaIn(this.width - w, this.height - h, this.width, this.height)) / 4.0;
        }

        double lumaIn(int x0, int y0, int x1, int y1) {
            double sum = 0.0;
            int count = 0;
            for (int y = y0; y < y1; y += STEP) {
                for (int x = x0; x < x1; x += STEP) {
                    sum += luma(this.rgb[y * this.width + x]);
                    count++;
                }
            }
            return count == 0 ? 0.0 : sum / count;
        }

        double spread() {
            double mean = this.luma();
            double sum = 0.0;
            int count = 0;
            for (int y = 0; y < this.height; y += STEP) {
                for (int x = 0; x < this.width; x += STEP) {
                    double d = luma(this.rgb[y * this.width + x]) - mean;
                    sum += d * d;
                    count++;
                }
            }
            return count == 0 ? 0.0 : Math.sqrt(sum / count);
        }

        double darkShare() {
            int dark = 0;
            int count = 0;
            for (int y = 0; y < this.height; y += STEP) {
                for (int x = 0; x < this.width; x += STEP) {
                    if (luma(this.rgb[y * this.width + x]) < 8.0) {
                        dark++;
                    }
                    count++;
                }
            }
            return count == 0 ? 1.0 : dark / (double) count;
        }

        double diff(Photo other) {
            if (other.width != this.width || other.height != this.height) {
                return Double.POSITIVE_INFINITY;
            }
            double sum = 0.0;
            int count = 0;
            for (int y = 0; y < this.height; y += STEP) {
                for (int x = 0; x < this.width; x += STEP) {
                    int a = this.rgb[y * this.width + x];
                    int b = other.rgb[y * this.width + x];
                    sum += (Math.abs((a >> 16 & 0xFF) - (b >> 16 & 0xFF)) + Math.abs((a >> 8 & 0xFF) - (b >> 8 & 0xFF)) + Math.abs((a & 0xFF) - (b & 0xFF)))
                            / 3.0;
                    count++;
                }
            }
            return count == 0 ? 0.0 : sum / count;
        }

        double brighter(Photo before, int threshold) {
            return this.changed(before, threshold, true);
        }

        double darker(Photo before, int threshold) {
            return this.changed(before, threshold, false);
        }

        private double changed(Photo before, int threshold, boolean up) {
            if (before.width != this.width || before.height != this.height) {
                return 0.0;
            }
            int hits = 0;
            int count = 0;
            for (int y = 0; y < this.height; y += STEP) {
                for (int x = 0; x < this.width; x += STEP) {
                    double d = luma(this.rgb[y * this.width + x]) - luma(before.rgb[y * this.width + x]);
                    if (up ? d > threshold : d < -threshold) {
                        hits++;
                    }
                    count++;
                }
            }
            return count == 0 ? 0.0 : hits / (double) count;
        }
    }

    private static final class TestFeed implements VideoFeed {
        private EffectParams params = new EffectParams();
        private boolean active;
        private long since;

        void start(EffectParams value) {
            remember();
            this.params = value;
            this.active = true;
            this.since = Util.getNanos();
            FpvPasses.video(this);
        }

        void tick() {
            this.params.timeSeconds += 0.05F;
            this.params.seed = (this.params.seed + 1.0F) % 997.0F;
        }

        void stop() {
            this.active = false;
            this.params = new EffectParams();
        }

        @Override
        public boolean active() {
            return this.active;
        }

        @Override
        public long activeSinceNanos() {
            return this.since;
        }

        @Override
        public EffectParams params() {
            return this.params;
        }
    }

    private static final class TestLight implements HeadlightFeed {
        private float[] tint = {1.0F, 1.0F, 1.0F};
        private float gain;

        void set(float[] value, float strength) {
            this.tint = value;
            this.gain = strength;
        }

        @Override
        public boolean active() {
            return this.gain > 0.0F;
        }

        @Override
        public float red() {
            return this.tint[0];
        }

        @Override
        public float green() {
            return this.tint[1];
        }

        @Override
        public float blue() {
            return this.tint[2];
        }

        @Override
        public float gain() {
            return this.gain;
        }
    }
}
