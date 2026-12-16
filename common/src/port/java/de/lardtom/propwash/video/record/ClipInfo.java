package de.lardtom.propwash.video.record;

import java.util.Locale;

public final class ClipInfo {
    private ClipInfo() {
    }

    public static String duration(long seconds) {
        long s = Math.max(0L, seconds);
        if (s >= 3600L) {
            return String.format(Locale.ROOT, "%d:%02d:%02d", s / 3600L, s / 60L % 60L, s % 60L);
        }
        return String.format(Locale.ROOT, "%d:%02d", s / 60L, s % 60L);
    }
}
