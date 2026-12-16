package de.lardtom.propwash.drone.client.render;

import de.lardtom.propwash.Constants;
import de.lardtom.propwash.bp.render.item.ItemModelData;
import de.lardtom.propwash.build.PartWear;
import de.lardtom.propwash.core.CoreComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

public final class PropDamageProperty {
    public static final ResourceLocation ID = Constants.id("prop_damage");

    private PropDamageProperty() {
    }

    public static PropDamage stage(ItemStack stack) {
        Float stored = stack.get(CoreComponents.PART_CONDITION.get());
        return stored == null ? PropDamage.NONE : PropDamage.of(PartWear.quantize(stored));
    }

    public static void register() {
        ItemModelData.range(ID.toString(), (stack, params) -> stage(stack).ordinal());
    }
}
