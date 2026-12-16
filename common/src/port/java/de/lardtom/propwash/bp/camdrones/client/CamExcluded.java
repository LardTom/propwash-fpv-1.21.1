package de.lardtom.propwash.bp.camdrones.client;

import de.lardtom.camdrones.planner.model.WaypointField;

public final class CamExcluded {
    private CamExcluded() {
    }

    public static boolean autoShots() {
        return false;
    }

    public static boolean cameraView() {
        return false;
    }

    public static boolean waypointField(WaypointField field) {
        return field != WaypointField.ACTION && field != WaypointField.LIGHT;
    }
}
