package de.lardtom.propwash.bp.render.mesh;

import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Map;

public record MeshModel(String id, List<MeshElement> elements, Map<String, MeshTexture> textures, Map<String, MeshTransform> display,
                        String guiLight, boolean generated, boolean ambientOcclusion) {
    public static final String GIMBAL_HEAD = "gimbal_head";

    public @Nullable MeshTexture texture(String reference) {
        if (reference.startsWith("#")) {
            return this.textures.get(reference.substring(1));
        }
        return new MeshTexture(MeshModels.normalize(reference), false);
    }

    public @Nullable MeshTexture particle() {
        return this.textures.get("particle");
    }

    public MeshTransform display(String context) {
        return this.display.getOrDefault(context, MeshTransform.NONE);
    }

    public boolean sideLit() {
        return !"front".equals(this.guiLight);
    }

    public @Nullable MeshElement head() {
        MeshElement found = null;
        for (MeshElement element : this.elements) {
            if (GIMBAL_HEAD.equals(element.name())) {
                if (found != null) {
                    return null;
                }
                found = element;
            }
        }
        return found;
    }

    public List<MeshTexture> layers() {
        java.util.ArrayList<MeshTexture> layers = new java.util.ArrayList<>();
        for (int i = 0; this.textures.containsKey("layer" + i); i++) {
            layers.add(this.textures.get("layer" + i));
        }
        return layers;
    }
}
