package de.lardtom.propwash.dev.loader;

import de.lardtom.propwash.Constants;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;

import java.util.List;

public final class LoaderNamespaceProbe {
    private LoaderNamespaceProbe() {
    }

    public static String register(List<ResourceLocation> ids) {
        for (ResourceLocation id : ids) {
            Registry.register(BuiltInRegistries.ITEM, id, new Item(new Item.Properties()));
        }
        return Constants.MOD_ID;
    }
}
