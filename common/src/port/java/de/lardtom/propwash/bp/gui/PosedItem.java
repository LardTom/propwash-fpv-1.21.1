package de.lardtom.propwash.bp.gui;

import com.mojang.blaze3d.vertex.PoseStack;
import de.lardtom.propwash.bp.render.gui.GuiModels;
import de.lardtom.propwash.drone.client.render.RemoteGimbalRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

public final class PosedItem {
    private ItemStack stack = ItemStack.EMPTY;
    private RemoteGimbalRenderer.@Nullable Pose pose;

    public void capture(ItemStack stack, RemoteGimbalRenderer.@Nullable Pose pose) {
        this.stack = stack.copy();
        this.pose = pose;
    }

    public boolean isEmpty() {
        return this.stack.isEmpty();
    }

    public void render(PoseStack poseStack, MultiBufferSource buffers, int light) {
        ItemStack shown = this.stack;
        RemoteGimbalRenderer.Pose shownPose = this.pose;
        if (shown.isEmpty()) {
            return;
        }
        if (shownPose == null) {
            GuiModels.stack(shown, ItemDisplayContext.NONE, poseStack, buffers, light);
            return;
        }
        RemoteGimbalRenderer.extractPosed(shown, shownPose, () -> GuiModels.stack(shown, ItemDisplayContext.NONE, poseStack, buffers, light));
    }
}
