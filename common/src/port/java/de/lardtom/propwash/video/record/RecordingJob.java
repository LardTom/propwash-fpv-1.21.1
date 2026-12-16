package de.lardtom.propwash.video.record;

public final class RecordingJob {
    private RecordingJob() {
    }

    public record Progress(float fraction) {
    }
}
