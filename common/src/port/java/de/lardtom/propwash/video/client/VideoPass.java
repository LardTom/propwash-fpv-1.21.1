package de.lardtom.propwash.video.client;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import de.lardtom.propwash.Constants;
import de.lardtom.propwash.bp.render.pass.FpvPasses;
import de.lardtom.propwash.bp.render.pass.LevelView;
import de.lardtom.propwash.bp.render.pass.PassDraw;
import de.lardtom.propwash.bp.render.pass.PassShaders;
import de.lardtom.propwash.bp.render.pass.PassTarget;
import de.lardtom.propwash.bp.render.pass.ShaderPacks;
import de.lardtom.propwash.bp.render.pass.VideoFeed;
import de.lardtom.propwash.video.EffectParams;
import de.lardtom.propwash.video.FisheyeLens;
import de.lardtom.propwash.video.ImageArea;
import de.lardtom.propwash.video.VideoCheck;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import org.jspecify.annotations.Nullable;

public final class VideoPass {
    public static final VideoPass INSTANCE = new VideoPass();

    private static final long HOOK_TIMEOUT_NANOS = 1_000_000_000L;

    private @Nullable TextureTarget frame;
    private @Nullable TextureTarget history;
    private boolean frameStale = true;
    private boolean historyValid;
    private @Nullable Failure failure;
    private @Nullable String failureDetail;
    private boolean hookSeen;
    private long lastHookNanos;
    private long framesDrawn;
    private long lensFramesDrawn;
    private boolean hookWarningLogged;
    private @Nullable Failure lensFailure;
    private @Nullable String lensFailureDetail;
    private final VideoSelfCheck check = new VideoSelfCheck();
    private Fault fault = Fault.NONE;
    private long copies;
    private long simpleFramesDrawn;
    private VideoCheck.Level shownLevel = VideoCheck.Level.FULL;

    private VideoPass() {
    }

    public void apply(RenderTarget main) {
        long now = Util.getNanos();
        this.hookSeen = true;
        this.lastHookNanos = now;
        Minecraft minecraft = Minecraft.getInstance();
        GpuInfo.logOnce(minecraft, minecraft.getTimer());
        VideoFeed state = FpvPasses.video();
        EffectParams params = state.params();
        boolean shaderPack = ShaderPacks.active(now);
        int filter = main.filterMode;
        try {
            if (state.active() && !shaderPack) {
                this.check.maybeRun(this, now);
            }
            VideoCheck.Level level = this.level();
            if (level != this.shownLevel) {
                this.shownLevel = level;
                this.release();
            }
            FisheyeLens lens = this.lensFailure == null && level == VideoCheck.Level.FULL ? FpvLens.INSTANCE.rendered() : null;
            Failure reason = this.overlayReason(now);
            boolean effects = state.active() && this.failure == null && reason == null;
            boolean hold = !effects && !shaderPack && state.active() && this.failure == null && level == VideoCheck.Level.SIMPLE && !params.continuous
                    && (reason == Failure.CONFIG || reason == Failure.CHECK);
            if (!effects && lens == null && !hold) {
                if (this.holdsResources()) {
                    this.release();
                }
                return;
            }
            if (hold) {
                this.hold(main, params);
                return;
            }
            boolean pass = effects && params.needsPass();
            if (!pass) {
                if (params.frameAdvanced) {
                    this.frameStale = true;
                }
                if (lens == null) {
                    return;
                }
            }
            try {
                this.draw(main, params, pass, lens);
            } catch (RuntimeException exception) {
                if (pass) {
                    this.fail(Failure.ERROR, exception);
                }
                if (lens != null) {
                    this.failLens(Failure.ERROR, exception);
                }
                this.release();
            }
        } finally {
            PassDraw.finish(main, filter);
        }
    }

    public boolean lensReady(long now) {
        return this.lensFailure == null && this.hookSeen && now - this.lastHookNanos <= HOOK_TIMEOUT_NANOS && this.level() == VideoCheck.Level.FULL;
    }

    public VideoCheck.Level level() {
        return VideoSettings.get().renderer.level(this.check.outcome());
    }

    public VideoCheck.Outcome checkOutcome() {
        return this.check.outcome();
    }

    public @Nullable String checkDetail() {
        return this.check.detail();
    }

    public int checkRuns() {
        return this.check.runs();
    }

    public boolean checkRunning() {
        return this.check.running();
    }

    public boolean checkSimplified() {
        return this.check.outcome().simplifies() && this.level() != VideoCheck.Level.FULL;
    }

    public long copies() {
        return this.copies;
    }

    public long simpleFramesDrawn() {
        return this.simpleFramesDrawn;
    }

    public @Nullable Failure lensFailure() {
        return this.lensFailure;
    }

    public @Nullable String lensFailureDetail() {
        return this.lensFailureDetail;
    }

    public long lensFramesDrawn() {
        return this.lensFramesDrawn;
    }

    public Status status() {
        if (this.failure != null) {
            return Status.FAILED;
        }
        if (VideoSettings.get().renderer == VideoConfig.EffectRenderer.OVERLAY) {
            return Status.DISABLED;
        }
        if (ShaderPacks.active(Util.getNanos())) {
            return Status.SHADER_PACK;
        }
        if (this.framesDrawn > 0L) {
            return Status.ACTIVE;
        }
        return Status.READY;
    }

    public boolean overlayFallback() {
        return this.overlayReason(Util.getNanos()) != null || this.failure != null;
    }

    public @Nullable Failure failure() {
        return this.failure;
    }

    public @Nullable String failureDetail() {
        return this.failureDetail;
    }

    public long framesDrawn() {
        return this.framesDrawn;
    }

    public boolean hookSeen() {
        return this.hookSeen;
    }

    public void retry() {
        this.failure = null;
        this.failureDetail = null;
        this.lensFailure = null;
        this.lensFailureDetail = null;
        this.hookWarningLogged = false;
    }

    public void retryAll() {
        this.retry();
        this.check.restart();
    }

    void recheck() {
        this.check.restart();
    }

    void simulateFault(Fault value) {
        this.fault = value;
    }

    void retryAfterCompileFailure() {
        if (this.failure == Failure.COMPILE || this.lensFailure == Failure.COMPILE) {
            this.retry();
        }
    }

    public void release() {
        if (this.frame != null) {
            PassDraw.destroy(this.frame);
            this.frame = null;
        }
        if (this.history != null) {
            PassDraw.destroy(this.history);
            this.history = null;
        }
        this.frameStale = true;
        this.historyValid = false;
    }

    public boolean holdsResources() {
        return this.frame != null || this.history != null;
    }

    @Nullable Failure overlayReason(long now) {
        VideoConfig.EffectRenderer renderer = VideoSettings.get().renderer;
        if (renderer == VideoConfig.EffectRenderer.OVERLAY) {
            return Failure.CONFIG;
        }
        if (ShaderPacks.active(now)) {
            return Failure.SHADER_PACK;
        }
        if (renderer.level(this.check.outcome()) != VideoCheck.Level.FULL) {
            return Failure.CHECK;
        }
        VideoFeed state = FpvPasses.video();
        if (state.active() && now - state.activeSinceNanos() > HOOK_TIMEOUT_NANOS
                && (!this.hookSeen || now - this.lastHookNanos > HOOK_TIMEOUT_NANOS)) {
            if (!this.hookWarningLogged) {
                this.hookWarningLogged = true;
                Constants.LOG.warn("Video-Effekt: Render-Hook läuft nicht (anderer Renderer?), nutze das Ersatz-Overlay");
            }
            return Failure.HOOK;
        }
        return null;
    }

    private void draw(RenderTarget main, EffectParams params, boolean effectPass, @Nullable FisheyeLens wanted) {
        if (main.width <= 0 || main.height <= 0) {
            return;
        }
        PassTarget output = PassTarget.of(main);
        boolean pass = effectPass;
        ShaderInstance feed = null;
        if (pass) {
            feed = PassShaders.videoFeed();
            if (feed == null) {
                this.fail(Failure.COMPILE, null);
                pass = false;
            }
        }
        ShaderInstance simple = PassShaders.videoFeedSimple();
        FisheyeLens lens = wanted;
        ShaderInstance dewarp = null;
        if (lens != null) {
            dewarp = PassShaders.fpvLens();
            if (dewarp == null) {
                this.failLens(Failure.COMPILE, null);
                lens = null;
            }
        }
        if (!pass && lens == null) {
            return;
        }
        boolean fresh = this.ensureTargets(main.width, main.height);
        if (this.frame == null || this.history == null) {
            return;
        }
        if (!pass) {
            this.copy(simple, main, this.frame);
            this.frameStale = true;
            this.historyValid = false;
            this.dewarp(dewarp, this.frame, output, lens, main.width, main.height);
            return;
        }
        try {
            if (fresh || this.frameStale) {
                this.capture(main, this.frame, simple, dewarp, lens);
                this.historyValid = false;
                this.frameStale = false;
            } else if (params.frameAdvanced) {
                TextureTarget shown = this.frame;
                this.frame = this.history;
                this.history = shown;
                this.capture(main, this.frame, simple, dewarp, lens);
                this.historyValid = true;
            }
            this.feed(main, output, feed, params);
        } catch (RuntimeException exception) {
            this.fail(Failure.ERROR, exception);
            this.release();
        }
    }

    private void capture(RenderTarget main, TextureTarget into, @Nullable ShaderInstance simple, @Nullable ShaderInstance dewarp,
                         @Nullable FisheyeLens lens) {
        if (lens == null || dewarp == null) {
            this.copy(simple, main, into);
            return;
        }
        this.dewarp(dewarp, main, PassTarget.of(into), lens, main.width, main.height);
    }

    private void hold(RenderTarget main, EffectParams params) {
        if (params.frameAdvanced) {
            this.frameStale = true;
            return;
        }
        ShaderInstance simple = PassShaders.videoFeedSimple();
        if (simple == null || main.width <= 0 || main.height <= 0) {
            return;
        }
        boolean fresh = this.ensureTargets(main.width, main.height);
        TextureTarget held = this.frame;
        if (held == null) {
            return;
        }
        try {
            if (fresh || this.frameStale) {
                this.copy(simple, main, held);
                this.frameStale = false;
                this.historyValid = false;
            }
            simple(simple, held, PassTarget.of(main));
            this.simpleFramesDrawn++;
        } catch (RuntimeException exception) {
            this.fail(Failure.ERROR, exception);
            this.release();
        }
    }

    private void copy(@Nullable ShaderInstance simple, RenderTarget source, TextureTarget into) {
        if (simple == null) {
            if (this.fault != Fault.COPY_NOOP) {
                PassDraw.blit(source, PassTarget.of(into));
            }
            return;
        }
        this.copy(simple, source, PassTarget.of(into));
    }

    void copy(ShaderInstance simple, RenderTarget from, PassTarget to) {
        if (this.fault == Fault.COPY_NOOP) {
            return;
        }
        simple(simple, from, to);
        this.copies++;
    }

    public static void simple(ShaderInstance shader, RenderTarget source, PassTarget target) {
        PassDraw.sample(source, false);
        shader.setSampler("InSampler", source.getColorTextureId());
        PassDraw.quad(shader, target);
    }

    private void dewarp(@Nullable ShaderInstance shader, RenderTarget source, PassTarget target, @Nullable FisheyeLens lens, int width, int height) {
        if (shader == null || lens == null) {
            return;
        }
        try {
            float fov = LevelView.fov();
            double tanY = fov > 1.0F && fov < 179.0F ? Math.tan(Math.toRadians(fov) * 0.5) : lens.tanY();
            double tanX = tanY * width / height;
            ImageArea area = FpvPasses.video().area(width, height);
            lensUniforms(shader, lens, width, height, area, tanX, tanY);
            drawLens(shader, source, target);
            this.lensFramesDrawn++;
        } catch (RuntimeException exception) {
            this.failLens(Failure.ERROR, exception);
        }
    }

    static void lensUniforms(ShaderInstance shader, FisheyeLens lens, int width, int height, ImageArea area, double tanX, double tanY) {
        shader.safeGetUniform("Size").set((float) width, (float) height, 1.0F / width, 1.0F / height);
        shader.safeGetUniform("Area").set((float) area.x() / area.screenWidth(), (float) area.y() / area.screenHeight(), (float) area.widthShare(),
                (float) area.heightShare());
        shader.safeGetUniform("Lens").set((float) lens.focal(), (float) lens.circleRadius(), (float) tanX, (float) tanY);
        shader.safeGetUniform("Look").set((float) FisheyeLens.EDGE_PX, (float) lens.bend(), 0.0F, 0.0F);
    }

    static void drawLens(ShaderInstance shader, RenderTarget source, PassTarget target) {
        PassDraw.sample(source, true);
        shader.setSampler("InSampler", source.getColorTextureId());
        PassDraw.quad(shader, target);
    }

    private void feed(RenderTarget main, PassTarget output, @Nullable ShaderInstance compiled, EffectParams params) {
        if (compiled == null) {
            return;
        }
        TextureTarget current = this.frame;
        TextureTarget previous = this.historyValid ? this.history : current;
        if (current == null || previous == null) {
            return;
        }
        ImageArea area = FpvPasses.video().area(main.width, main.height);
        feedUniforms(compiled, params, main.width, main.height, area);
        this.drawFeed(compiled, current, previous, output, this.fault != Fault.UNBOUND_HISTORY);
        this.framesDrawn++;
    }

    static void feedUniforms(ShaderInstance shader, EffectParams params, int width, int height, ImageArea area) {
        shader.safeGetUniform("Frame").set(params.timeSeconds, params.seed, width, height);
        shader.safeGetUniform("Mode").set(params.mode, params.brightness, params.noSignal, params.noSignalBlack);
        shader.safeGetUniform("Look").set(params.bleedPx, params.scanlines, params.vignette, params.noiseContrast);
        shader.safeGetUniform("Glitch").set(params.glitch, params.glitchSeed, params.sparkle, params.lineJitter);
        shader.safeGetUniform("Colour").set(params.desaturation, params.chromaBands, params.bandPhase, params.chromaNoise);
        shader.safeGetUniform("Sync").set(params.noise, params.syncShift, params.shiftTop, params.shiftBottom);
        shader.safeGetUniform("Extra").set(params.roll, params.blockSeed, params.resolution, 0.0F);
        shader.safeGetUniform("Digital").set(params.blockiness, params.blockPx, params.blurPx, params.posterize);
        shader.safeGetUniform("Area").set((float) area.x() / area.screenWidth(), (float) area.y() / area.screenHeight(), (float) area.widthShare(),
                (float) area.heightShare());
    }

    void drawFeed(ShaderInstance compiled, RenderTarget current, RenderTarget previous, PassTarget output, boolean bindHistory) {
        if (this.fault == Fault.FEED_BLACK) {
            PassDraw.clear(output, 0.0F, 0.0F, 0.0F, 1.0F);
            return;
        }
        PassDraw.sample(current, true);
        PassDraw.sample(previous, true);
        compiled.setSampler("InSampler", current.getColorTextureId());
        compiled.setSampler("HistorySampler", bindHistory ? previous.getColorTextureId() : null);
        PassDraw.quad(compiled, output);
    }

    private boolean ensureTargets(int width, int height) {
        if (this.frame == null || this.history == null) {
            if (this.frame != null) {
                PassDraw.destroy(this.frame);
            }
            if (this.history != null) {
                PassDraw.destroy(this.history);
            }
            this.frame = PassDraw.target(width, height);
            this.history = PassDraw.target(width, height);
            this.clear(this.frame);
            this.clear(this.history);
            return true;
        }
        if (this.frame.width != width || this.frame.height != height) {
            PassDraw.resize(this.frame, width, height);
            PassDraw.resize(this.history, width, height);
            this.clear(this.frame);
            this.clear(this.history);
            return true;
        }
        return false;
    }

    private void clear(TextureTarget target) {
        PassDraw.clear(PassTarget.of(target), 0.0F, 0.0F, 0.0F, 1.0F);
    }

    private void fail(Failure reason, @Nullable Throwable cause) {
        this.failure = reason;
        this.failureDetail = cause == null ? null : cause.getClass().getSimpleName() + ": " + cause.getMessage();
        if (cause == null) {
            Constants.LOG.warn("Video-Effekt: Shader {} nicht verfügbar, nutze das Ersatz-Overlay", PassShaders.location(PassShaders.VIDEO_FEED));
        } else {
            Constants.LOG.error("Video-Effekt: Fehler im Render-Pass, nutze das Ersatz-Overlay", cause);
        }
    }

    private void failLens(Failure reason, @Nullable Throwable cause) {
        this.lensFailure = reason;
        this.lensFailureDetail = cause == null ? null : cause.getClass().getSimpleName() + ": " + cause.getMessage();
        if (cause == null) {
            Constants.LOG.warn("Fisheye-Objektiv: Shader {} nicht verfügbar, zeichne das FPV-Bild flach", PassShaders.location(PassShaders.FPV_LENS));
        } else {
            Constants.LOG.error("Fisheye-Objektiv: Fehler im Render-Pass, zeichne das FPV-Bild flach", cause);
        }
    }

    enum Fault {
        NONE,
        COPY_NOOP,
        FEED_BLACK,
        UNBOUND_HISTORY
    }

    public enum Status {
        READY,
        ACTIVE,
        DISABLED,
        SHADER_PACK,
        FAILED
    }

    public enum Failure {
        CONFIG("config"),
        SHADER_PACK("shaderpack"),
        HOOK("hook"),
        COMPILE("compile"),
        ERROR("error"),
        CHECK("check");

        private final String key;

        Failure(String key) {
            this.key = key;
        }

        public String translationKey() {
            return "propwash.video.fallback." + this.key;
        }
    }
}
