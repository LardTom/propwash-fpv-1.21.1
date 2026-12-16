package de.lardtom.propwash.race.client;

import de.lardtom.propwash.race.ReplayExport;
import de.lardtom.propwash.video.record.RecordingJob;
import net.minecraft.client.Minecraft;
import org.jspecify.annotations.Nullable;

public final class ReplayVideo {
    public static final ReplayVideo INSTANCE = new ReplayVideo();

    public enum Stage {
        IDLE,
        RECORDING,
        SAVING,
        SAVED,
        CANCELLED,
        FAILED
    }

    private ReplayVideo() {
    }

    public Stage stage() {
        return Stage.IDLE;
    }

    public boolean recording() {
        return false;
    }

    public ReplayExport.Block block(Minecraft minecraft) {
        return ReplayExport.Block.LOADING;
    }

    public boolean start(Minecraft minecraft) {
        return false;
    }

    public void cancel() {
    }

    public void forget() {
    }

    public void onFrame(Minecraft minecraft) {
    }

    public RecordingJob.@Nullable Progress saving() {
        return null;
    }

    public String savedName() {
        return "";
    }

    public String error() {
        return "";
    }
}
