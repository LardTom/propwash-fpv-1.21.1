package de.lardtom.propwash.video.record;

import de.lardtom.propwash.build.ActionCamSpec;
import de.lardtom.propwash.build.BatteryType;

public final class CamPower {
    public static final float FULL = 1.0F;

    private CamPower() {
    }

    public static float[] usbCharge(float cameraCharge, float packCharge, ActionCamSpec spec, BatteryType pack, double seconds) {
        return new float[] {cameraCharge, packCharge};
    }
}
