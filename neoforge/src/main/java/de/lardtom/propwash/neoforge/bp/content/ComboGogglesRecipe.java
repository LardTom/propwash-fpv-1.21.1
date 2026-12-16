package de.lardtom.propwash.neoforge.bp.content;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import de.lardtom.propwash.bp.content.ComboGoggles;
import de.lardtom.propwash.content.ContentIds;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.Unit;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.crafting.DataComponentIngredient;

public final class ComboGogglesRecipe extends ShapelessRecipe {
    public static final String NAME = "combo_goggles";
    public static final MapCodec<ComboGogglesRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            BuiltInRegistries.ITEM.byNameCodec().validate(ComboGogglesRecipe::validGoggles).fieldOf("goggles").forGetter(ComboGogglesRecipe::goggles),
            Codec.BOOL.optionalFieldOf("split", false).forGetter(ComboGogglesRecipe::split)
    ).apply(instance, ComboGogglesRecipe::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, ComboGogglesRecipe> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.registry(Registries.ITEM), ComboGogglesRecipe::goggles,
            ByteBufCodecs.BOOL.<ByteBuf>cast(), ComboGogglesRecipe::split,
            ComboGogglesRecipe::new);
    public static final RecipeSerializer<ComboGogglesRecipe> SERIALIZER = new RecipeSerializer<>() {
        @Override
        public MapCodec<ComboGogglesRecipe> codec() {
            return CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, ComboGogglesRecipe> streamCodec() {
            return STREAM_CODEC;
        }
    };

    private final Item goggles;
    private final boolean split;

    public ComboGogglesRecipe(Item goggles, boolean split) {
        super(NAME, CraftingBookCategory.EQUIPMENT, result(goggles, split), ingredients(goggles, split));
        this.goggles = goggles;
        this.split = split;
    }

    private static DataResult<Item> validGoggles(Item item) {
        return ContentIds.isGoggles(new ItemStack(item)) ? DataResult.success(item)
                : DataResult.error(() -> "keine FPV-Brille: " + BuiltInRegistries.ITEM.getKey(item));
    }

    private static ItemStack result(Item goggles, boolean split) {
        ItemStack plain = new ItemStack(goggles);
        return split ? plain : ComboGoggles.withLens(plain);
    }

    private static NonNullList<Ingredient> ingredients(Item goggles, boolean split) {
        if (split) {
            return NonNullList.of(Ingredient.EMPTY, DataComponentIngredient.of(false, ComboGoggles.CREATE_LENS.get(), Unit.INSTANCE, goggles));
        }
        return NonNullList.of(Ingredient.EMPTY, Ingredient.of(goggles), Ingredient.of(lens()));
    }

    private static Item lens() {
        return BuiltInRegistries.ITEM.get(ComboGoggles.LENS);
    }

    public Item goggles() {
        return this.goggles;
    }

    public boolean split() {
        return this.split;
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        int slot = this.gogglesSlot(input);
        return slot >= 0 && ComboGoggles.hasLens(input.getItem(slot)) == this.split && super.matches(input, level);
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        int slot = this.gogglesSlot(input);
        if (slot < 0) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = input.getItem(slot);
        return this.split ? ComboGoggles.withoutLens(stack) : ComboGoggles.withLens(stack);
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingInput input) {
        NonNullList<ItemStack> remaining = super.getRemainingItems(input);
        int slot = this.gogglesSlot(input);
        if (this.split && slot >= 0) {
            remaining.set(slot, new ItemStack(lens()));
        }
        return remaining;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return SERIALIZER;
    }

    private int gogglesSlot(CraftingInput input) {
        for (int i = 0; i < input.size(); i++) {
            if (input.getItem(i).is(this.goggles)) {
                return i;
            }
        }
        return -1;
    }
}
