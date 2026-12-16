package de.lardtom.propwash.bp.gui.scene;

import com.mojang.blaze3d.vertex.PoseStack;
import de.lardtom.propwash.bp.render.submit.ImmediateCollector;
import de.lardtom.propwash.bp.render.submit.SubmitNodeCollector;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

public final class BlockModelRenderState {
    private @Nullable BlockState state;

    void set(@Nullable BlockState state) {
        this.state = state;
    }

    public boolean isEmpty() {
        return this.state == null;
    }

    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int lightCoords, int overlayCoords, int outlineColor) {
        BlockState shown = this.state;
        if (shown == null || !(collector instanceof ImmediateCollector immediate)) {
            return;
        }
        Minecraft.getInstance().getBlockRenderer().renderSingleBlock(shown, poseStack, immediate.buffers(), lightCoords, overlayCoords);
        SceneBlockExtras.render(shown, poseStack, immediate.buffers(), lightCoords, overlayCoords);
    }
}
