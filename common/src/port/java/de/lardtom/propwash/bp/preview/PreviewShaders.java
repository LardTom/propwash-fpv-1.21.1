package de.lardtom.propwash.bp.preview;

import com.mojang.blaze3d.shaders.Program;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import de.lardtom.propwash.preview.PreviewFont;
import de.lardtom.propwash.preview.PreviewStamp;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceProvider;
import org.jspecify.annotations.Nullable;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class PreviewShaders {
    public static final String MARK = "propwash_watermark";
    public static final String SOURCE_ID = "propwash:preview";
    private static final String MARK_JSON = """
            {
                "vertex": "propwash_watermark",
                "fragment": "propwash_watermark",
                "samplers": [],
                "uniforms": []
            }
            """;
    private static final String MARK_VERTEX = """
            #version 150

            in vec3 Position;
            in vec4 Color;

            out vec4 vertexColor;

            void main() {
                gl_Position = vec4(Position.xy, 0.0, 1.0);
                vertexColor = Color;
            }
            """;
    private static final String MARK_FRAGMENT = """
            #version 150

            in vec4 vertexColor;

            out vec4 fragColor;

            void main() {
                fragColor = vertexColor;
            }
            """;
    private static final Map<ResourceLocation, String> SOURCES = Map.of(
            core(MARK, ".json"), MARK_JSON,
            core(MARK, ".vsh"), MARK_VERTEX,
            core(MARK, ".fsh"), MARK_FRAGMENT);
    public static final ResourceProvider SOURCE = location -> {
        String text = SOURCES.get(location);
        return text == null ? Optional.empty() : Optional.of(new CodeResource(text));
    };
    private static @Nullable ShaderInstance mark;
    private static long compiles;
    private static long markDraws;

    private PreviewShaders() {
    }

    private static ResourceLocation core(String name, String extension) {
        return ResourceLocation.withDefaultNamespace("shaders/core/" + name + extension);
    }

    public static List<ResourceLocation> locations() {
        return List.copyOf(SOURCES.keySet());
    }

    public static ShaderInstance mark() {
        ShaderInstance known = mark;
        if (known == null) {
            known = compile(MARK, DefaultVertexFormat.POSITION_COLOR);
            mark = known;
        }
        return known;
    }

    private static ShaderInstance compile(String name, VertexFormat format) {
        Program.Type.VERTEX.getPrograms().remove(name);
        Program.Type.FRAGMENT.getPrograms().remove(name);
        try {
            ShaderInstance shader = new ShaderInstance(SOURCE, name, format);
            compiles++;
            return shader;
        } catch (IOException | RuntimeException e) {
            throw new IllegalStateException("Vorschau-Wasserzeichen: eigener Shader " + name + " ließ sich nicht übersetzen", e);
        }
    }

    public static void drawMark(PreviewFont.Raster raster, PreviewStamp.Placement at, int width, int height) {
        ShaderInstance shader = mark();
        RenderSystem.setShader(() -> shader);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableDepthTest();
        RenderSystem.disableCull();
        BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        rects(buffer, raster, at, at.scale(), PreviewStamp.SHADOW_ARGB, width, height);
        rects(buffer, raster, at, 0, PreviewStamp.TEXT_ARGB, width, height);
        BufferUploader.drawWithShader(buffer.buildOrThrow());
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
        markDraws++;
    }

    private static void rects(BufferBuilder buffer, PreviewFont.Raster raster, PreviewStamp.Placement at, int offset, int argb, int width,
                              int height) {
        int scale = at.scale();
        int left = at.left() + offset;
        int top = at.top() + offset;
        for (int i = 0; i < raster.rectCount(); i++) {
            float x1 = ndcX(left + raster.rect(i, 0) * scale, width);
            float y1 = ndcY(top + raster.rect(i, 1) * scale, height);
            float x2 = ndcX(left + raster.rect(i, 2) * scale, width);
            float y2 = ndcY(top + raster.rect(i, 3) * scale, height);
            buffer.addVertex(x1, y1, 0.0F).setColor(argb);
            buffer.addVertex(x1, y2, 0.0F).setColor(argb);
            buffer.addVertex(x2, y2, 0.0F).setColor(argb);
            buffer.addVertex(x2, y1, 0.0F).setColor(argb);
        }
    }

    private static float ndcX(int x, int width) {
        return 2.0F * x / width - 1.0F;
    }

    private static float ndcY(int y, int height) {
        return 1.0F - 2.0F * y / height;
    }

    public static long compiles() {
        return compiles;
    }

    public static long markDraws() {
        return markDraws;
    }

    private static final class CodeResource extends Resource {
        private CodeResource(String text) {
            super(null, () -> new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8)));
        }

        @Override
        public String sourcePackId() {
            return SOURCE_ID;
        }
    }
}
