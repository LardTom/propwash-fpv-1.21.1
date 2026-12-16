package de.lardtom.propwash.content;

import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;

public final class RecycleRecipes {
    private static final Map<Item, Optional<Recycling.Materials>> CACHE = new HashMap<>();
    private static @Nullable RecipeManager cachedFor;

    private RecycleRecipes() {
    }

    public static synchronized Optional<Recycling.Materials> find(RecipeManager recipes, Item item) {
        if (cachedFor != recipes) {
            CACHE.clear();
            cachedFor = recipes;
        }
        return CACHE.computeIfAbsent(item, key -> scan(recipes.getRecipes(), key).map(Found::materials));
    }

    public static Optional<Found> scan(Collection<RecipeHolder<?>> holders, Item item) {
        List<RecipeHolder<?>> sorted = new ArrayList<>(holders);
        sorted.sort(Comparator.comparing(holder -> holder.id().toString()));
        for (RecipeHolder<?> holder : sorted) {
            if (!(holder.value() instanceof CraftingRecipe crafting)) {
                continue;
            }
            OptionalInt count = resultCount(crafting, item);
            if (count.isEmpty() || count.getAsInt() < 1) {
                continue;
            }
            List<ResourceLocation> ingredients = ingredients(crafting, item);
            if (!ingredients.isEmpty()) {
                return Optional.of(new Found(holder.id(), Recycling.Materials.of(ingredients, count.getAsInt())));
            }
        }
        return Optional.empty();
    }

    static OptionalInt resultCount(CraftingRecipe recipe, Item item) {
        if (!(recipe instanceof ShapedRecipe) && !(recipe instanceof ShapelessRecipe)) {
            return OptionalInt.empty();
        }
        ItemStack result = recipe.getResultItem(RegistryAccess.EMPTY);
        if (result.isEmpty() || result.getItem() != item) {
            return OptionalInt.empty();
        }
        return OptionalInt.of(result.getCount());
    }

    static List<ResourceLocation> ingredients(CraftingRecipe recipe, Item result) {
        List<ResourceLocation> out = new ArrayList<>();
        for (Ingredient ingredient : recipe.getIngredients()) {
            if (ingredient.isEmpty()) {
                continue;
            }
            ItemStack[] items = ingredient.getItems();
            if (items.length == 0) {
                return List.of();
            }
            for (ItemStack stack : items) {
                if (stack.getItem() == result) {
                    return List.of();
                }
            }
            Item item = items[0].getItem();
            if (!item.hasCraftingRemainingItem()) {
                out.add(BuiltInRegistries.ITEM.getKey(item));
            }
        }
        return out;
    }

    public record Found(ResourceLocation recipe, Recycling.Materials materials) {
    }
}
