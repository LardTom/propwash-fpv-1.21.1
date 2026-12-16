package de.lardtom.propwash.bp.render.pass;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import de.lardtom.propwash.Constants;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceProvider;
import org.jspecify.annotations.Nullable;

import java.io.IOException;

public final class PassShaders {
    public static final String VIDEO_FEED = "video_feed";
    public static final String VIDEO_FEED_SIMPLE = "video_feed_simple";
    public static final String FPV_LENS = "fpv_lens";
    public static final String FPV_HEADLIGHT = "fpv_headlight";
    private static final String CORE = "shaders/core/";
    private static final String PREFIX = Constants.MOD_ID + "/";

    private static @Nullable ShaderInstance videoFeed;
    private static @Nullable ShaderInstance videoFeedSimple;
    private static @Nullable ShaderInstance fpvLens;
    private static @Nullable ShaderInstance fpvHeadlight;
    private static int reloads;
    private static int failures;

    private PassShaders() {
    }

    public static void reload(ResourceProvider resources) {
        close();
        ResourceProvider provider = location -> resources.getResource(redirect(location));
        failures = 0;
        videoFeed = load(provider, VIDEO_FEED);
        videoFeedSimple = load(provider, VIDEO_FEED_SIMPLE);
        fpvLens = load(provider, FPV_LENS);
        fpvHeadlight = load(provider, FPV_HEADLIGHT);
        reloads++;
    }

    public static ResourceLocation redirect(ResourceLocation location) {
        String path = location.getPath();
        if (ResourceLocation.DEFAULT_NAMESPACE.equals(location.getNamespace()) && path.startsWith(CORE + PREFIX)) {
            return Constants.id(CORE + path.substring(CORE.length() + PREFIX.length()));
        }
        return location;
    }

    public static @Nullable ShaderInstance videoFeed() {
        return videoFeed;
    }

    public static @Nullable ShaderInstance videoFeedSimple() {
        return videoFeedSimple;
    }

    public static @Nullable ShaderInstance fpvLens() {
        return fpvLens;
    }

    public static @Nullable ShaderInstance fpvHeadlight() {
        return fpvHeadlight;
    }

    public static int reloads() {
        return reloads;
    }

    public static int failures() {
        return failures;
    }

    public static String location(String name) {
        return Constants.MOD_ID + ":" + CORE + name;
    }

    private static @Nullable ShaderInstance load(ResourceProvider provider, String name) {
        try {
            return new ShaderInstance(provider, PREFIX + name, DefaultVertexFormat.BLIT_SCREEN);
        } catch (IOException | RuntimeException exception) {
            failures++;
            Constants.LOG.error("Bild-Pass: Shader {} nicht ladbar", location(name), exception);
            return null;
        }
    }

    private static void close() {
        for (ShaderInstance shader : new ShaderInstance[]{videoFeed, videoFeedSimple, fpvLens, fpvHeadlight}) {
            if (shader != null) {
                shader.close();
            }
        }
        videoFeed = null;
        videoFeedSimple = null;
        fpvLens = null;
        fpvHeadlight = null;
    }
}
