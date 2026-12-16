package de.lardtom.propwash.bp.content;

import de.lardtom.propwash.registry.PropwashRegistries;
import de.lardtom.propwash.registry.RegHolder;
import net.minecraft.world.item.Item;

public final class BackportItems {
    public static final RegHolder<Item> COPPER_NUGGET = PropwashRegistries.item("copper_nugget", p -> p);

    private BackportItems() {
    }

    static void bootstrap() {
    }
}
