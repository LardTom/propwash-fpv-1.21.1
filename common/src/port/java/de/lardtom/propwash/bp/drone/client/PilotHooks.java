package de.lardtom.propwash.bp.drone.client;

import de.lardtom.propwash.drone.QuadcopterEntity;
import de.lardtom.propwash.drone.client.FpvView;
import de.lardtom.propwash.drone.operator.client.OperatorClient;
import de.lardtom.propwash.sim.DroneSim;
import de.lardtom.propwash.video.client.ControlLinkScan;
import de.lardtom.propwash.video.client.VideoSettings;
import de.lardtom.propwash.video.client.VideoState;
import de.lardtom.propwash.video.client.VtxRuntime;
import net.minecraft.client.Minecraft;
import org.joml.Quaternionf;
import org.jspecify.annotations.Nullable;

import java.util.Objects;

public class PilotHooks {
    private static volatile PilotHooks current = new PilotHooks();

    public static PilotHooks get() {
        return current;
    }

    public static void install(PilotHooks hooks) {
        current = Objects.requireNonNull(hooks);
    }

    public void operatorFeed(QuadcopterEntity drone, DroneSim sim) {
        OperatorClient.feed(drone, sim);
    }

    public boolean operating() {
        return OperatorClient.operating();
    }

    public double vtxFrame(Minecraft minecraft, QuadcopterEntity drone, DroneSim sim, double dtSeconds) {
        return VtxRuntime.INSTANCE.frame(minecraft, drone, sim, dtSeconds);
    }

    public void videoSimFrame(long inputAgeNanos, long pendingNanos) {
        VideoState.INSTANCE.simFrame(inputAgeNanos, pendingNanos);
    }

    public void videoRecord(long nanos, double x, double y, double z, Quaternionf orientation) {
        VideoState.INSTANCE.record(nanos, x, y, z, orientation);
    }

    public void videoCut(long nanos) {
        VideoState.INSTANCE.cut(nanos);
    }

    public double creativeRangeBlocks() {
        return VideoSettings.get().creativeRangeBlocks;
    }

    public double videoBandLossDb(QuadcopterEntity drone) {
        return ControlLinkScan.INSTANCE.videoBandLossDb(drone);
    }

    public void pilotBody(@Nullable Object body) {
        FpvView.setPilotBody(body);
    }

    public void fpvShake(QuadcopterEntity drone, DroneSim sim, long nanos) {
        FpvView.shake(drone, sim, nanos);
    }
}
