package de.lardtom.propwash.bp.gui.scene;

import net.minecraft.client.resources.model.ModelManager;
import net.minecraft.world.level.block.state.BlockState;

public final class BlockModelResolver {
    public BlockModelResolver(ModelManager models) {
    }

    public void update(BlockModelRenderState model, BlockState state, BlockDisplayContext context) {
        model.set(state);
    }
}
