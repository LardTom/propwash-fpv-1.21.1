package de.lardtom.propwash.bp.render.pass;

import com.mojang.blaze3d.pipeline.RenderTarget;

public record PassTarget(int framebuffer, int width, int height) {
    public static PassTarget of(RenderTarget target) {
        return new PassTarget(target.frameBufferId, target.width, target.height);
    }
}
