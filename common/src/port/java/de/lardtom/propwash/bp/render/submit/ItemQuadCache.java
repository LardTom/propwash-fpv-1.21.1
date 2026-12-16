package de.lardtom.propwash.bp.render.submit;

import de.lardtom.propwash.bp.render.client.MeshDraw;
import de.lardtom.propwash.bp.render.client.MeshResources;
import de.lardtom.propwash.bp.render.mesh.MeshQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class ItemQuadCache {
    public record Entry(ItemQuads quads, Vector3fc[] extents) {
    }

    private static final Map<String, Entry> CACHE = new ConcurrentHashMap<>();
    private static int generation = Integer.MIN_VALUE;

    private ItemQuadCache() {
    }

    public static Entry get(String model) {
        int current = MeshResources.INSTANCE.generation();
        if (current != generation) {
            CACHE.clear();
            generation = current;
        }
        return CACHE.computeIfAbsent(model, ItemQuadCache::build);
    }

    private static Entry build(String model) {
        List<MeshQuad> mesh = MeshResources.INSTANCE.quads(model);
        List<BakedQuad> quads = new ArrayList<>(mesh.size());
        float[] box = {Float.MAX_VALUE, Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE};
        for (MeshQuad quad : mesh) {
            quads.add(convert(quad));
            for (int i = 0; i < 4; i++) {
                box[0] = Math.min(box[0], quad.x(i));
                box[1] = Math.min(box[1], quad.y(i));
                box[2] = Math.min(box[2], quad.z(i));
                box[3] = Math.max(box[3], quad.x(i));
                box[4] = Math.max(box[4], quad.y(i));
                box[5] = Math.max(box[5], quad.z(i));
            }
        }
        Vector3fc[] extents = mesh.isEmpty() ? new Vector3fc[0] : new Vector3fc[]{new Vector3f(box[0], box[1], box[2]), new Vector3f(box[3], box[4], box[5])};
        return new Entry(ItemQuads.split(quads), extents);
    }

    public static BakedQuad convert(MeshQuad quad) {
        TextureAtlasSprite sprite = MeshResources.blockSprite(quad.texture().sprite());
        long[] uv = new long[4];
        for (int i = 0; i < 4; i++) {
            uv[i] = UVPair.pack(sprite.getU(quad.u(i)), sprite.getV(quad.v(i)));
        }
        return new BakedQuad(new Vector3f(quad.x(0), quad.y(0), quad.z(0)), new Vector3f(quad.x(1), quad.y(1), quad.z(1)),
                new Vector3f(quad.x(2), quad.y(2), quad.z(2)), new Vector3f(quad.x(3), quad.y(3), quad.z(3)), uv[0], uv[1], uv[2], uv[3],
                Direction.byName(quad.face().key()), new BakedQuad.MaterialInfo(sprite, MeshDraw.translucent(quad), quad.tintIndex(), quad.lightEmission(),
                quad.shade()));
    }
}
