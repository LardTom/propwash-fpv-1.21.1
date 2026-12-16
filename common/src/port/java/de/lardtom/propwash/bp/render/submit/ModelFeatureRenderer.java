package de.lardtom.propwash.bp.render.submit;

import com.mojang.blaze3d.vertex.PoseStack;

public final class ModelFeatureRenderer {
    private ModelFeatureRenderer() {
    }

    public record CrumblingOverlay(int progress, PoseStack.Pose cameraPose) {
    }
}
