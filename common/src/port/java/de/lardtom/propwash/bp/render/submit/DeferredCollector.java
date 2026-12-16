package de.lardtom.propwash.bp.render.submit;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;

import java.util.ArrayList;
import java.util.List;

public class DeferredCollector extends ImmediateCollector {
    private final List<Runnable> later = new ArrayList<>();
    private final ImmediateCollector deferred;

    public DeferredCollector(MultiBufferSource buffers) {
        super(buffers);
        this.deferred = new ImmediateCollector(buffers) {
            @Override
            public void submitCustomGeometry(PoseStack poseStack, RenderType renderType, CustomGeometryRenderer customGeometryRenderer) {
                PoseStack.Pose pose = poseStack.last().copy();
                DeferredCollector.this.later.add(() -> customGeometryRenderer.render(pose, this.buffers.getBuffer(renderType)));
            }
        };
    }

    @Override
    public OrderedSubmitNodeCollector order(int order) {
        return order > 0 ? this.deferred : this;
    }

    public void flush() {
        for (Runnable submission : this.later) {
            submission.run();
        }
        this.later.clear();
    }
}
