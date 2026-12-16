package de.lardtom.propwash.fabric.bp.render;

import de.lardtom.propwash.bp.render.client.MeshBlockModel;
import de.lardtom.propwash.bp.render.mesh.MeshModel;
import net.fabricmc.fabric.api.renderer.v1.Renderer;
import net.fabricmc.fabric.api.renderer.v1.RendererAccess;
import net.fabricmc.fabric.api.renderer.v1.material.BlendMode;
import net.fabricmc.fabric.api.renderer.v1.material.RenderMaterial;
import net.fabricmc.fabric.api.renderer.v1.mesh.QuadEmitter;
import net.fabricmc.fabric.api.renderer.v1.render.RenderContext;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Matrix4fc;

import java.util.function.Function;
import java.util.function.Supplier;

final class FabricMeshModel extends MeshBlockModel {
    private final RenderMaterial cutout;
    private final RenderMaterial translucent;

    FabricMeshModel(MeshModel model, Matrix4fc state, Function<String, TextureAtlasSprite> sprites) {
        super(model, state, sprites);
        Renderer renderer = RendererAccess.INSTANCE.getRenderer();
        this.cutout = renderer.materialFinder().blendMode(BlendMode.CUTOUT).find();
        this.translucent = renderer.materialFinder().blendMode(BlendMode.TRANSLUCENT).find();
    }

    @Override
    public boolean isVanillaAdapter() {
        return false;
    }

    @Override
    public void emitBlockQuads(BlockAndTintGetter level, BlockState state, BlockPos pos, Supplier<RandomSource> random, RenderContext context) {
        QuadEmitter emitter = context.getEmitter();
        for (Quad quad : this.quads) {
            emitter.fromVanilla(quad.quad(), quad.translucent() ? this.translucent : this.cutout, quad.cull());
            int light = quad.emission() > 0 ? LightTexture.pack(quad.emission(), 0) : 0;
            for (int i = 0; i < 4; i++) {
                emitter.lightmap(i, light);
            }
            emitter.emit();
        }
    }
}
