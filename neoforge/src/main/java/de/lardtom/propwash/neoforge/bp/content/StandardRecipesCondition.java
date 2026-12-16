package de.lardtom.propwash.neoforge.bp.content;

import com.mojang.serialization.MapCodec;
import de.lardtom.propwash.core.CoreConfig;
import net.neoforged.neoforge.common.conditions.ICondition;

/**
 * {@code {"type": "propwash:standard_recipes"}} (Backport-Plan 4.6): falsch, wenn {@code createOnlyRecipes} an und
 * Create geladen ist. Ohne Create sperrt sich niemand aus. Steht in den normalen Rezepten mit Create-Weg und in den
 * Fortschritten, die sie freischalten; gesetzt vom Daten-Konverter über {@code create_bridge.py --apply-conditions}.
 */
public record StandardRecipesCondition() implements ICondition {
    public static final String NAME = "standard_recipes";
    public static final StandardRecipesCondition INSTANCE = new StandardRecipesCondition();
    public static final MapCodec<StandardRecipesCondition> CODEC = MapCodec.unit(INSTANCE);

    @Override
    public boolean test(IContext context) {
        return !(CreateBridge.createLoaded() && createOnlyRecipes());
    }

    static boolean createOnlyRecipes() {
        // Gelesen vor dem ersten Laden der Datapacks; lädt der Mod-Start die Kern-Config schon, bleibt es dabei.
        if (!CoreConfig.CONFIG.isLoaded()) {
            CoreConfig.CONFIG.load();
        }
        return CoreConfig.get().createOnlyRecipes;
    }

    @Override
    public MapCodec<? extends ICondition> codec() {
        return CODEC;
    }

    @Override
    public String toString() {
        return "propwash:" + NAME;
    }
}
