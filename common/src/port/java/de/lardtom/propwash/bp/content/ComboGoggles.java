package de.lardtom.propwash.bp.content;

import com.mojang.serialization.Codec;
import de.lardtom.propwash.Constants;
import de.lardtom.propwash.content.ContentIds;
import de.lardtom.propwash.platform.Services;
import de.lardtom.propwash.registry.PropwashRegistries;
import de.lardtom.propwash.registry.RegHolder;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

public final class ComboGoggles {
    public static final String CREATE = "create";
    public static final ResourceLocation LENS = ResourceLocation.fromNamespaceAndPath(CREATE, "goggles");
    public static final String MODEL_FOLDER = "combo_goggles/";
    public static final RegHolder<DataComponentType<Unit>> CREATE_LENS = PropwashRegistries.component("create_lens",
            builder -> builder.persistent(Codec.unit(Unit.INSTANCE)).networkSynchronized(StreamCodec.unit(Unit.INSTANCE)));

    private ComboGoggles() {
    }

    static void bootstrap() {
    }

    public static boolean createLoaded() {
        return Services.PLATFORM.isModLoaded(CREATE);
    }

    public static boolean hasLens(ItemStack stack) {
        return ContentIds.isGoggles(stack) && stack.has(CREATE_LENS.get());
    }

    public static boolean wearsLens(LivingEntity entity) {
        return hasLens(entity.getItemBySlot(EquipmentSlot.HEAD));
    }

    public static boolean isLens(ItemStack stack) {
        return !stack.isEmpty() && LENS.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()));
    }

    public static ItemStack withLens(ItemStack goggles) {
        ItemStack combo = goggles.copyWithCount(1);
        combo.set(CREATE_LENS.get(), Unit.INSTANCE);
        return combo;
    }

    public static ItemStack withoutLens(ItemStack combo) {
        ItemStack goggles = combo.copyWithCount(1);
        goggles.remove(CREATE_LENS.get());
        return goggles;
    }

    public static @Nullable ResourceLocation modelVariant(ItemStack stack) {
        if (!hasLens(stack)) {
            return null;
        }
        return Constants.id(MODEL_FOLDER + BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath());
    }
}
