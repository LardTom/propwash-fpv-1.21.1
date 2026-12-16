package de.lardtom.propwash.core;

import de.lardtom.propwash.config.JsonConfig;

public final class CoreConfig {
    public static final JsonConfig<CoreConfig> CONFIG = JsonConfig.create("core", CoreConfig.class, CoreConfig::new);

    public boolean debugLogging = false;

    public boolean logPayloads = false;

    /**
     * Backport (Plan 4.6): mit Create nur die Create-Rezepte laden; die normalen Rezepte mit Create-Weg und ihre
     * Fortschritte tragen die Bedingung {@code propwash:standard_recipes}. Ohne Create wirkungslos.
     */
    public boolean createOnlyRecipes = false;

    public static CoreConfig get() {
        return CONFIG.get();
    }
}
