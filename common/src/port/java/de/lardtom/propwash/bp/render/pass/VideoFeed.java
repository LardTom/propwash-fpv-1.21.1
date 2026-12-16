package de.lardtom.propwash.bp.render.pass;

import de.lardtom.propwash.video.EffectParams;
import de.lardtom.propwash.video.ImageArea;

public interface VideoFeed {
    boolean active();

    long activeSinceNanos();

    EffectParams params();

    default ImageArea area(int width, int height) {
        return ImageArea.full(width, height);
    }
}
