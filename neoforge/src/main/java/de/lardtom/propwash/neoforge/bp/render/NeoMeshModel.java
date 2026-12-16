package de.lardtom.propwash.neoforge.bp.render;

import de.lardtom.propwash.bp.render.client.MeshBlockModel;
import de.lardtom.propwash.bp.render.mesh.MeshModel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.joml.Matrix4fc;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

final class NeoMeshModel extends MeshBlockModel {
    private final ChunkRenderTypeSet types;

    NeoMeshModel(MeshModel model, Matrix4fc state, Function<String, TextureAtlasSprite> sprites) {
        super(model, state, sprites);
        if (this.hasTranslucent && this.hasSolid) {
            this.types = ChunkRenderTypeSet.of(RenderType.cutout(), RenderType.translucent());
        } else if (this.hasTranslucent) {
            this.types = ChunkRenderTypeSet.of(RenderType.translucent());
        } else {
            this.types = ChunkRenderTypeSet.of(RenderType.cutout());
        }
    }

    @Override
    public ChunkRenderTypeSet getRenderTypes(BlockState state, RandomSource random, ModelData data) {
        return this.types;
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource random, ModelData data,
                                    @Nullable RenderType type) {
        if (type == null || !(this.hasTranslucent && this.hasSolid)) {
            return this.getQuads(state, side, random);
        }
        boolean translucent = type == RenderType.translucent();
        List<BakedQuad> found = new ArrayList<>();
        for (Quad quad : this.quads) {
            if (quad.translucent() == translucent && quad.cull() == side) {
                found.add(quad.quad());
            }
        }
        return found;
    }
}
