package de.lardtom.propwash.bp.render.submit;

import java.util.ArrayList;
import java.util.List;

public record ItemQuads(List<BakedQuad> all, List<BakedQuad> solid, List<BakedQuad> translucent) {
    public static final ItemQuads EMPTY = new ItemQuads(List.of(), List.of(), List.of());

    public static ItemQuads split(List<BakedQuad> quads) {
        List<BakedQuad> solid = new ArrayList<>();
        List<BakedQuad> translucent = new ArrayList<>();
        for (BakedQuad quad : quads) {
            (quad.materialInfo().translucent() ? translucent : solid).add(quad);
        }
        return new ItemQuads(List.copyOf(quads), List.copyOf(solid), List.copyOf(translucent));
    }

    public boolean isEmpty() {
        return this.all.isEmpty();
    }
}
