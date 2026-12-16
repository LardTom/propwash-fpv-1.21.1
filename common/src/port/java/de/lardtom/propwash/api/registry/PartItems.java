package de.lardtom.propwash.api.registry;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.Optional;
import java.util.function.UnaryOperator;

public interface PartItems {
    int registerItems(String namespace);

    void registerItem(ResourceLocation partId, UnaryOperator<Item.Properties> properties);

    Optional<Item> item(ResourceLocation partId);

    Optional<ResourceLocation> partOf(ItemStack stack);

    ItemStack stack(ResourceLocation partId);

    default ItemStack stack(ResourceLocation partId, float charge) {
        return this.stack(partId);
    }
}
