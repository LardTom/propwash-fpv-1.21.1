package de.lardtom.propwash.gpucompat.client;

import de.lardtom.propwash.gpucompat.GpuPaths;

public final class GpuPathCheck {
    private GpuPathCheck() {
    }

    public static GpuPaths.Health health() {
        return GpuPaths.Health.UNKNOWN;
    }

    public static int runs() {
        return 0;
    }

    public static boolean announced() {
        return false;
    }

    public static GpuPaths.Health ensure() {
        return GpuPaths.Health.UNKNOWN;
    }

    public static GpuPaths.Health recheck() {
        return GpuPaths.Health.UNKNOWN;
    }

    public static void announceBroken() {
    }
}
