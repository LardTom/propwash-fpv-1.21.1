package de.lardtom.propwash.bp.render.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import de.lardtom.propwash.bp.render.mesh.MeshBaker;
import de.lardtom.propwash.bp.render.mesh.MeshDir;
import de.lardtom.propwash.bp.render.mesh.MeshElement;
import de.lardtom.propwash.bp.render.mesh.MeshFace;
import de.lardtom.propwash.bp.render.mesh.MeshModel;
import de.lardtom.propwash.bp.render.mesh.MeshModels;
import de.lardtom.propwash.bp.render.mesh.MeshQuad;
import de.lardtom.propwash.bp.render.mesh.MeshTexture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.BlockElement;
import net.minecraft.client.renderer.block.model.BlockElementFace;
import net.minecraft.client.renderer.block.model.BlockModel;
import net.minecraft.client.renderer.block.model.ItemModelGenerator;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.world.inventory.InventoryMenu;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

public final class MeshResources {
    public static final MeshResources INSTANCE = new MeshResources();
    private static final Logger LOG = LoggerFactory.getLogger("propwash/mesh");

    private final MeshModels models = new MeshModels(MeshResources::read);
    private final Map<String, List<MeshQuad>> quads = new ConcurrentHashMap<>();
    private final Set<String> failed = ConcurrentHashMap.newKeySet();
    private int generation;

    private MeshResources() {
    }

    public void reload() {
        this.models.clear();
        this.quads.clear();
        this.failed.clear();
        SpriteAlpha.clear();
        this.generation++;
    }

    public int generation() {
        return this.generation;
    }

    public MeshModels models() {
        return this.models;
    }

    public @Nullable MeshModel model(String id) {
        try {
            return this.models.model(id);
        } catch (RuntimeException e) {
            this.fail(id, e);
            return null;
        }
    }

    public List<MeshQuad> quads(String id) {
        List<MeshQuad> known = this.quads.get(id);
        if (known != null) {
            return known;
        }
        List<MeshQuad> baked = List.of();
        MeshModel model = this.model(id);
        if (model != null) {
            try {
                baked = model.generated() ? generated(model, MeshResources::blockSprite) : MeshBaker.bake(model, new Matrix4f(), p -> this.fail(id, new IllegalStateException(p)));
            } catch (RuntimeException e) {
                this.fail(id, e);
            }
        }
        this.quads.put(id, baked);
        return baked;
    }

    private void fail(String id, RuntimeException e) {
        if (this.failed.add(id)) {
            LOG.warn("Modell {} nicht lesbar: {}", id, e.getMessage());
        }
    }

    public static TextureAtlasSprite blockSprite(String id) {
        return Minecraft.getInstance().getModelManager().getAtlas(InventoryMenu.BLOCK_ATLAS).getSprite(ResourceLocation.parse(id));
    }

    public static List<MeshQuad> generated(MeshModel model, Function<String, TextureAtlasSprite> sprites) {
        Map<String, String> textures = new HashMap<>();
        StringBuilder json = new StringBuilder("{\"textures\":{");
        List<MeshTexture> layers = model.layers();
        for (int i = 0; i < layers.size(); i++) {
            json.append(i == 0 ? "" : ",").append('"').append("layer").append(i).append("\":\"").append(layers.get(i).sprite()).append('"');
            textures.put("layer" + i, layers.get(i).sprite());
        }
        json.append("}}");
        BlockModel generated = new ItemModelGenerator().generateBlockModel(material -> sprites.apply(material.texture().toString()),
                BlockModel.fromString(json.toString()));
        List<MeshElement> elements = new ArrayList<>();
        for (BlockElement element : generated.getElements()) {
            Map<MeshDir, MeshFace> faces = new EnumMap<>(MeshDir.class);
            for (Map.Entry<Direction, BlockElementFace> entry : element.faces.entrySet()) {
                BlockElementFace face = entry.getValue();
                String texture = face.texture().startsWith("#") ? face.texture() : "#" + face.texture();
                faces.put(MeshDir.byKey(entry.getKey().getSerializedName()), new MeshFace(null, face.tintIndex(), texture,
                        face.uv().uvs.clone(), face.uv().rotation / 90));
            }
            elements.add(new MeshElement("", new Vector3f(element.from), new Vector3f(element.to), faces, null, 0, element.shade));
        }
        Map<String, MeshTexture> slots = new HashMap<>(model.textures());
        textures.forEach((slot, sprite) -> slots.putIfAbsent(slot, new MeshTexture(sprite, false)));
        MeshModel flat = new MeshModel(model.id(), List.copyOf(elements), slots, model.display(), model.guiLight(), false, model.ambientOcclusion());
        return MeshBaker.bake(flat);
    }

    private static @Nullable JsonObject read(String id) {
        int colon = id.indexOf(':');
        String ns = id.substring(0, colon);
        String path = id.substring(colon + 1);
        ResourceLocation file = ResourceLocation.fromNamespaceAndPath(ns, ("minecraft".equals(ns) ? "models/" : "mesh/") + path + ".json");
        Optional<Resource> resource = Minecraft.getInstance().getResourceManager().getResource(file);
        if (resource.isEmpty()) {
            return null;
        }
        try (Reader reader = resource.get().openAsReader()) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        } catch (IOException e) {
            return null;
        }
    }
}
