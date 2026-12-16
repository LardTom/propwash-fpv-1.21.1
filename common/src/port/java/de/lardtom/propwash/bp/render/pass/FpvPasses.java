package de.lardtom.propwash.bp.render.pass;

import de.lardtom.propwash.video.EffectParams;

public final class FpvPasses {
    public static final VideoFeed NO_VIDEO = new VideoFeed() {
        private final EffectParams idle = new EffectParams();

        @Override
        public boolean active() {
            return false;
        }

        @Override
        public long activeSinceNanos() {
            return 0L;
        }

        @Override
        public EffectParams params() {
            return this.idle;
        }
    };
    public static final HeadlightFeed NO_HEADLIGHT = new HeadlightFeed() {
        @Override
        public boolean active() {
            return false;
        }

        @Override
        public float red() {
            return 1.0F;
        }

        @Override
        public float green() {
            return 1.0F;
        }

        @Override
        public float blue() {
            return 1.0F;
        }

        @Override
        public float gain() {
            return 0.0F;
        }
    };

    private static volatile VideoFeed video = NO_VIDEO;
    private static volatile HeadlightFeed headlight = NO_HEADLIGHT;

    private FpvPasses() {
    }

    public static void install(VideoFeed videoFeed, HeadlightFeed headlightFeed) {
        video = videoFeed;
        headlight = headlightFeed;
    }

    public static void video(VideoFeed feed) {
        video = feed;
    }

    public static void headlight(HeadlightFeed feed) {
        headlight = feed;
    }

    public static void reset() {
        video = NO_VIDEO;
        headlight = NO_HEADLIGHT;
    }

    public static VideoFeed video() {
        return video;
    }

    public static HeadlightFeed headlight() {
        return headlight;
    }
}
