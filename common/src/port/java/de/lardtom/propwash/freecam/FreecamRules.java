package de.lardtom.propwash.freecam;

public final class FreecamRules {
    public enum Denial {
        NO_WORLD;

        public boolean allowed() {
            return false;
        }

        public String translationKey() {
            return "";
        }

        public boolean ruleRelated() {
            return false;
        }
    }

    private FreecamRules() {
    }
}
