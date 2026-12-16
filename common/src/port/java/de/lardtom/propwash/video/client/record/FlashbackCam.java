package de.lardtom.propwash.video.client.record;

import org.jspecify.annotations.Nullable;

public final class FlashbackCam {
    public static final FlashbackCam INSTANCE = new FlashbackCam();

    private FlashbackCam() {
    }

    public boolean recording() {
        return false;
    }

    public boolean paused() {
        return false;
    }

    public double recordedSeconds() {
        return 0.0;
    }

    public @Nullable Budget budget() {
        return null;
    }

    public record Budget(double fill, boolean limit) {
    }
}
