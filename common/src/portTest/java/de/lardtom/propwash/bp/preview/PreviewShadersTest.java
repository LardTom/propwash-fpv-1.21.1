package de.lardtom.propwash.bp.preview;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PreviewShadersTest {
    private static String source(ResourceLocation location) throws IOException {
        Optional<Resource> resource = PreviewShaders.SOURCE.getResource(location);
        assertTrue(resource.isPresent(), "eigene Quelle antwortet nicht für " + location);
        assertEquals(PreviewShaders.SOURCE_ID, resource.get().sourcePackId());
        try (InputStream in = resource.get().open()) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private static ResourceLocation core(String name) {
        return ResourceLocation.withDefaultNamespace("shaders/core/" + name);
    }

    @Test
    void sourceAnswersOnlyForTheOwnShader() {
        List<ResourceLocation> own = PreviewShaders.locations();
        assertEquals(3, own.size());
        for (String extension : List.of(".json", ".vsh", ".fsh")) {
            assertTrue(own.contains(core(PreviewShaders.MARK + extension)), PreviewShaders.MARK + extension);
        }
        for (ResourceLocation foreign : List.of(core("position_color.json"), core("position_color.fsh"), core("rendertype_gui.json"),
                core("rendertype_gui.fsh"), core("blit_screen.json"), core("blit_screen.vsh"), core("blit_screen.fsh"),
                ResourceLocation.fromNamespaceAndPath("propwash", "shaders/core/" + PreviewShaders.MARK + ".json"),
                ResourceLocation.fromNamespaceAndPath("propwash", "shaders/core/preview_mark.fsh"),
                ResourceLocation.fromNamespaceAndPath("propwash", "shaders/include/" + PreviewShaders.MARK + ".glsl"),
                ResourceLocation.withDefaultNamespace("shaders/include/fog.glsl"))) {
            assertFalse(PreviewShaders.SOURCE.getResource(foreign).isPresent(), "eigene Quelle antwortet für " + foreign);
        }
    }

    @Test
    void shadersAreCodeWithoutIncludesOrDiscard() throws IOException {
        for (ResourceLocation location : PreviewShaders.locations()) {
            String text = source(location);
            assertFalse(text.contains("#moj_import"), location + " mit #moj_import");
            assertFalse(text.contains("#include"), location + " mit #include");
            assertFalse(text.contains("discard"), location + " mit discard");
        }
        String markVertex = source(core(PreviewShaders.MARK + ".vsh"));
        String markFragment = source(core(PreviewShaders.MARK + ".fsh"));
        assertFalse(markVertex.contains("uniform"), "Vertex-Shader des Wasserzeichens mit Uniform");
        assertFalse(markFragment.contains("uniform"), "Fragment-Shader des Wasserzeichens mit Uniform");
        assertTrue(markVertex.contains("gl_Position = vec4(Position.xy, 0.0, 1.0);"), "Wasserzeichen nicht in Fensterkoordinaten");
        assertTrue(markFragment.contains("fragColor = vertexColor;"), "Farbe des Wasserzeichens nicht unverändert");
    }

    @Test
    void jsonNamesOnlyOwnPrograms() throws IOException {
        String mark = source(core(PreviewShaders.MARK + ".json"));
        assertTrue(mark.contains("\"vertex\": \"" + PreviewShaders.MARK + "\""));
        assertTrue(mark.contains("\"fragment\": \"" + PreviewShaders.MARK + "\""));
        assertTrue(mark.contains("\"samplers\": []") && mark.contains("\"uniforms\": []"), "Wasserzeichen-Shader mit Samplern oder Uniforms");
    }
}
