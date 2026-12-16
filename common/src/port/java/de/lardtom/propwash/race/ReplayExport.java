package de.lardtom.propwash.race;

public final class ReplayExport {
    private ReplayExport() {
    }

    public enum Block {
        NONE("tooltip"),
        LOADING("loading");

        private final String key;

        Block(String key) {
            this.key = key;
        }

        public String translationKey() {
            return "propwash.race.replay.video." + this.key;
        }
    }

    public static long time(long begin, long end, long elapsedNanos) {
        return Math.min(end, begin + Math.max(0L, elapsedNanos));
    }
}
