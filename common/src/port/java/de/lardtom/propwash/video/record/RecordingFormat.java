package de.lardtom.propwash.video.record;

public record RecordingFormat(int width, int height, int fps) {
    public String label() {
        return this.height + "p" + this.fps;
    }
}
