package de.lardtom.propwash.video.client;

import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlDebug;
import com.mojang.blaze3d.platform.NativeImage;
import de.lardtom.propwash.Constants;
import de.lardtom.propwash.bp.render.pass.PassDraw;
import de.lardtom.propwash.bp.render.pass.PassShaders;
import de.lardtom.propwash.bp.render.pass.PassTarget;
import de.lardtom.propwash.bp.render.pass.Readback;
import de.lardtom.propwash.video.EffectParams;
import de.lardtom.propwash.video.FeedLook;
import de.lardtom.propwash.video.FisheyeLens;
import de.lardtom.propwash.video.ImageArea;
import de.lardtom.propwash.video.ImageFormat;
import de.lardtom.propwash.video.VideoCheck;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;
import org.lwjgl.opengl.GL;

import java.util.ArrayList;
import java.util.List;

final class VideoSelfCheck {
    private static final String DEBUG_EXTENSION = "GL_KHR_debug";
    private static final long TIMEOUT_NANOS = 10_000_000_000L;
    private static boolean announced;

    private @Nullable ShaderInstance checkedFeed;
    private @Nullable ShaderInstance checkedLens;
    private @Nullable ShaderInstance checkedSimple;
    private VideoCheck.Outcome outcome = VideoCheck.Outcome.PENDING;
    private @Nullable String detail;
    private @Nullable Run run;
    private int runs;
    private int generation;
    private boolean requested;

    VideoCheck.Outcome outcome() {
        return this.outcome;
    }

    @Nullable String detail() {
        return this.detail;
    }

    int runs() {
        return this.runs;
    }

    boolean running() {
        return this.run != null;
    }

    static boolean announced() {
        return announced;
    }

    void restart() {
        this.generation++;
        this.requested = true;
        this.checkedFeed = null;
        this.checkedLens = null;
        this.checkedSimple = null;
        this.outcome = VideoCheck.Outcome.PENDING;
        this.detail = null;
        Run pending = this.run;
        if (pending != null) {
            pending.close();
            this.run = null;
        }
    }

    void maybeRun(VideoPass pass, long now) {
        Run pending = this.run;
        if (pending != null) {
            if (now - pending.started > TIMEOUT_NANOS) {
                pending.close();
                this.run = null;
                this.finish(VideoCheck.Outcome.UNAVAILABLE, "keine Antwort der Grafikkarte nach " + TIMEOUT_NANOS / 1_000_000_000L + " s", null);
            }
            return;
        }
        ShaderInstance feed = PassShaders.videoFeed();
        ShaderInstance lens = PassShaders.fpvLens();
        ShaderInstance simple = PassShaders.videoFeedSimple();
        if (feed == null || lens == null || simple == null) {
            return;
        }
        if (feed == this.checkedFeed && lens == this.checkedLens && simple == this.checkedSimple) {
            return;
        }
        String reason = this.requested ? "erneut angestoßen" : this.checkedFeed != null ? "nach Neuladen der Shader" : "erstes FPV-Bild";
        this.requested = false;
        this.checkedFeed = feed;
        this.checkedLens = lens;
        this.checkedSimple = simple;
        this.start(pass, feed, lens, simple, now, reason);
    }

    private void start(VideoPass pass, ShaderInstance feed, ShaderInstance lensShader, ShaderInstance simple, long now, String reason) {
        this.runs++;
        List<String> before = debugMessages();
        Run created = new Run(now, this.generation, before);
        try {
            created.prepare();
            FisheyeLens lens = VideoCheck.lens();
            ImageArea area = ImageArea.of(ImageFormat.WIDE, VideoCheck.WIDTH, VideoCheck.HEIGHT);
            pass.copy(simple, created.source(), created.output(Run.A));
            VideoPass.lensUniforms(lensShader, lens, VideoCheck.WIDTH, VideoCheck.HEIGHT, area, lens.tanX(), lens.tanY());
            VideoPass.drawLens(lensShader, created.target(Run.A), created.output(Run.B));
            VideoPass.feedUniforms(feed, cleanParams(), VideoCheck.WIDTH, VideoCheck.HEIGHT, area);
            pass.drawFeed(feed, created.target(Run.B), created.target(Run.B), created.output(Run.FULL), true);
            VideoPass.feedUniforms(feed, noisyParams(), VideoCheck.WIDTH, VideoCheck.HEIGHT, area);
            pass.drawFeed(feed, created.target(Run.B), created.target(Run.B), created.output(Run.NOISY), true);
            pass.copy(simple, created.target(Run.A), created.output(Run.SIMPLE));
            this.run = created;
            Constants.LOG.info("Video-Bildprüfung gestartet ({}, Fehlerausgabe {}, Grafik: {})", reason, debugState(), GpuInfo.describe());
            created.readBack(this);
        } catch (RuntimeException exception) {
            created.close();
            if (this.run == created) {
                this.run = null;
            }
            this.finish(VideoCheck.Outcome.UNAVAILABLE, "Fehler beim Prüfen: " + exception, before);
        }
    }

    private void arrived(Run done) {
        if (this.run != done) {
            done.close();
            return;
        }
        this.run = null;
        byte[][] data = done.data;
        done.close();
        if (done.generation != this.generation) {
            return;
        }
        for (byte[] bytes : data) {
            if (bytes == null) {
                this.finish(VideoCheck.Outcome.UNAVAILABLE, "Rücklesen fehlgeschlagen", done.before);
                return;
            }
        }
        VideoCheck.Result evaluated = VideoCheck.evaluate(data[0], data[1], data[2], data[3]);
        this.finish(evaluated.outcome(), done.classic ? evaluated.detail() + "; Rücklesen klassisch" : evaluated.detail(), done.before);
    }

    private void finish(VideoCheck.Outcome value, String text, @Nullable List<String> before) {
        this.outcome = value;
        this.detail = text;
        VideoConfig.EffectRenderer renderer = VideoSettings.get().renderer;
        VideoCheck.Level level = renderer.level(value);
        String messages = newDebugMessages(before);
        switch (value) {
            case PASS -> Constants.LOG.info("Video-Bildprüfung bestanden: {}{}", text, messages);
            case UNAVAILABLE -> Constants.LOG.warn("Video-Bildprüfung nicht auswertbar, Videoeffekte bleiben, wie eingestellt: {}{} (Grafik: {})", text, messages,
                    GpuInfo.describe());
            default -> {
                String shown = level == VideoCheck.Level.FULL ? "volle Effekte" : level == VideoCheck.Level.SIMPLE ? "einfacher Ersatz-Shader" : "ohne Shader";
                if (renderer == VideoConfig.EffectRenderer.AUTO) {
                    Constants.LOG.warn("Videoeffekte auf dieser Grafikkarte vereinfacht ({}): {}{} (Grafik: {})", shown, text, messages, GpuInfo.describe());
                    this.announce();
                } else {
                    Constants.LOG.warn("Video-Bildprüfung: {}{} – Einstellung „{}“, also {} (Grafik: {})", text, messages,
                            renderer == VideoConfig.EffectRenderer.FULL ? "Voll" : "Einfach", shown, GpuInfo.describe());
                }
            }
        }
    }

    private void announce() {
        if (announced) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null) {
            return;
        }
        announced = true;
        minecraft.gui.getChat().addMessage(Component.translatable("propwash.video.simplified.chat",
                Component.translatable("propwash.video.config.renderer")));
    }

    static String debugState() {
        try {
            if (!GL.getCapabilities().GL_KHR_debug) {
                return DEBUG_EXTENSION + " nicht verfügbar (OpenGL)";
            }
            int verbosity = Minecraft.getInstance().options.glDebugVerbosity;
            return DEBUG_EXTENSION + " an, Stufe " + verbosity + " (glDebugVerbosity)";
        } catch (RuntimeException exception) {
            return "unbekannt (" + exception.getClass().getSimpleName() + ")";
        }
    }

    static List<String> debugMessages() {
        try {
            return new ArrayList<>(GlDebug.getLastOpenGlDebugMessages());
        } catch (RuntimeException exception) {
            return List.of();
        }
    }

    private static String newDebugMessages(@Nullable List<String> before) {
        if (before == null) {
            return "";
        }
        List<String> after = debugMessages();
        List<String> fresh = new ArrayList<>(after);
        fresh.removeAll(before);
        return fresh.isEmpty() ? "" : "; OpenGL-Meldungen: " + String.join(" | ", fresh);
    }

    static EffectParams cleanParams() {
        EffectParams params = new EffectParams();
        params.clearEffects();
        params.mode = FeedLook.CLEAN.shaderMode();
        return params;
    }

    static EffectParams noisyParams() {
        EffectParams params = cleanParams();
        params.mode = FeedLook.ANALOG.shaderMode();
        params.noise = VideoCheck.NOISE;
        params.chromaNoise = VideoCheck.NOISE * 0.3F;
        params.seed = 7.0F;
        params.timeSeconds = 1.0F;
        return params;
    }

    private static int abgr(int argb) {
        return argb & 0xFF00FF00 | (argb >> 16) & 0xFF | (argb & 0xFF) << 16;
    }

    private static final class Run {
        private static final int A = 0;
        private static final int B = 1;
        private static final int FULL = 2;
        private static final int NOISY = 3;
        private static final int SIMPLE = 4;
        private static final String[] NAMES = {"a", "b", "full", "noisy", "simple"};
        private final long started;
        private final int generation;
        private final List<String> before;
        private final byte[][] data = new byte[4][];
        private final @Nullable TextureTarget[] targets = new TextureTarget[NAMES.length];
        private @Nullable TextureTarget source;
        private int pending = 4;
        private boolean classic;
        private boolean closed;

        private Run(long started, int generation, List<String> before) {
            this.started = started;
            this.generation = generation;
            this.before = before;
        }

        private void prepare() {
            TextureTarget created = blank();
            this.source = created;
            try (NativeImage image = new NativeImage(VideoCheck.WIDTH, VideoCheck.HEIGHT, false)) {
                for (int y = 0; y < VideoCheck.HEIGHT; y++) {
                    for (int x = 0; x < VideoCheck.WIDTH; x++) {
                        image.setPixelRGBA(x, y, abgr(VideoCheck.expectedArgb(x, y)));
                    }
                }
                PassDraw.upload(created, image);
            }
            for (int i = 0; i < NAMES.length; i++) {
                this.targets[i] = blank();
            }
        }

        private TextureTarget source() {
            TextureTarget target = this.source;
            if (target == null) {
                throw new IllegalStateException("Testbild fehlt");
            }
            return target;
        }

        private TextureTarget target(int index) {
            TextureTarget target = this.targets[index];
            if (target == null) {
                throw new IllegalStateException("Prüfziel " + NAMES[index] + " fehlt");
            }
            return target;
        }

        private PassTarget output(int index) {
            return PassTarget.of(this.target(index));
        }

        private static TextureTarget blank() {
            TextureTarget target = PassDraw.target(VideoCheck.WIDTH, VideoCheck.HEIGHT);
            PassDraw.clear(PassTarget.of(target), 0.0F, 0.0F, 0.0F, 1.0F);
            return target;
        }

        private void readBack(VideoSelfCheck owner) {
            TextureTarget[] sources = {this.source(), this.target(FULL), this.target(NOISY), this.target(SIMPLE)};
            this.classic = Readback.gpuBroken();
            for (int i = 0; i < sources.length; i++) {
                int index = i;
                Readback.read(sources[i], 0, 0, VideoCheck.WIDTH, VideoCheck.HEIGHT, bytes -> this.read(owner, index, bytes));
            }
        }

        private void read(VideoSelfCheck owner, int index, byte @Nullable [] bytes) {
            this.data[index] = !this.closed && bytes != null && bytes.length >= VideoCheck.bytes() ? bytes : null;
            this.pending--;
            if (this.pending == 0) {
                owner.arrived(this);
            }
        }

        private void close() {
            if (this.closed) {
                return;
            }
            this.closed = true;
            for (int i = this.targets.length - 1; i >= 0; i--) {
                TextureTarget target = this.targets[i];
                if (target != null) {
                    PassDraw.destroy(target);
                    this.targets[i] = null;
                }
            }
            if (this.source != null) {
                PassDraw.destroy(this.source);
                this.source = null;
            }
        }
    }
}
