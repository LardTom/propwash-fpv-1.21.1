package de.lardtom.propwash.video.client.record;

import de.lardtom.propwash.video.record.RecordingFormat;
import de.lardtom.propwash.video.record.RecordingJob;

import java.util.List;

public final class ActionCamRecorder {
    public static final ActionCamRecorder INSTANCE = new ActionCamRecorder();
    public static final int REC_ACCENT = 0xFFE53935;
    private static final RecordingFormat NO_FORMAT = new RecordingFormat(0, 0, 0);

    private ActionCamRecorder() {
    }

    public Phase phase() {
        return Phase.IDLE;
    }

    public boolean paused() {
        return false;
    }

    public long recordedNanos() {
        return 0L;
    }

    public List<RecordingJob.Progress> saving() {
        return List.of();
    }

    public RecordingFormat replayFormat() {
        return NO_FORMAT;
    }

    public enum Phase {
        IDLE,
        RECORDING,
        STOPPING
    }
}
