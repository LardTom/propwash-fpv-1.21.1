package de.lardtom.propwash.freecam.client;

import de.lardtom.propwash.freecam.FreecamPreset;

import java.util.Map;

public final class FreecamConfig {
    private static final FreecamConfig INSTANCE = new FreecamConfig();

    public boolean osd;

    private FreecamConfig() {
    }

    public static FreecamConfig get() {
        return INSTANCE;
    }

    public static void save() {
    }

    public Map<String, Float> tune(FreecamPreset preset) {
        return Map.of();
    }

    public void setTune(FreecamPreset preset, Map<String, Float> values) {
    }

    public float uptilt(FreecamPreset preset) {
        return 0.0F;
    }

    public void setUptilt(FreecamPreset preset, float degrees) {
    }

    public float fov() {
        return 120.0F;
    }
}
