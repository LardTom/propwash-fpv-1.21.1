package de.lardtom.propwash.freecam.client;

import de.lardtom.propwash.ui.client.config.ConfigTabs;

public final class FreecamTab {
    public static final String ID = ConfigTabs.FREECAM_TAB;

    private FreecamTab() {
    }

    public static boolean offered() {
        return false;
    }
}
