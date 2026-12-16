package de.lardtom.propwash.dev;

import de.lardtom.propwash.Constants;
import de.lardtom.propwash.bp.content.ComboGoggles;
import de.lardtom.propwash.build.VideoSystem;
import de.lardtom.propwash.content.ContentIds;
import de.lardtom.propwash.drone.coating.CoatingComponents;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

public final class ComboGogglesCheck {
    public static final String GOGGLES_ITEM = "com.simibubi.create.content.equipment.goggles.GogglesItem";
    public static final List<ResourceLocation> GOGGLES = List.of(ContentIds.GOGGLES_ANALOG, ContentIds.GOGGLES_DIGITAL, ContentIds.GOGGLES_CREATIVE);
    public static final int RECIPES = GOGGLES.size() * 2;
    private static @Nullable String summary;

    private ComboGogglesCheck() {
    }

    public static @Nullable String summary() {
        return summary;
    }

    public static int recipes(RecipeManager manager) {
        int count = 0;
        for (RecipeHolder<?> holder : manager.getRecipes()) {
            if (Constants.MOD_ID.equals(holder.id().getNamespace()) && holder.id().getPath().startsWith(ComboGoggles.MODEL_FOLDER)) {
                count++;
            }
        }
        return count;
    }

    public static ResourceLocation recipeId(ResourceLocation goggles, boolean split) {
        return Constants.id(ComboGoggles.MODEL_FOLDER + goggles.getPath().replace("goggles_", "") + (split ? "_split" : ""));
    }

    public static ItemStack combo(ResourceLocation goggles) {
        return ComboGoggles.withLens(new ItemStack(BuiltInRegistries.ITEM.get(goggles)));
    }

    public static boolean wearing(Player player) {
        try {
            Class<?> goggles = Class.forName(GOGGLES_ITEM, true, ComboGogglesCheck.class.getClassLoader());
            Method method = goggles.getMethod("isWearingGoggles", Player.class);
            return (boolean) method.invoke(null, player);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(GOGGLES_ITEM + ".isWearingGoggles", e);
        }
    }

    public static @Nullable String check(MinecraftServer server) {
        boolean create = ComboGoggles.createLoaded();
        RecipeManager manager = server.getRecipeManager();
        int recipes = recipes(manager);
        if (recipes != (create ? RECIPES : 0)) {
            return "Kombibrillen-Rezepte " + recipes + " statt " + (create ? RECIPES : 0);
        }
        if (!create) {
            summary = "ohne Create keine Kombibrillen-Rezepte";
            return null;
        }
        ServerLevel level = server.overworld();
        Item lens = BuiltInRegistries.ITEM.get(ComboGoggles.LENS);
        List<String> wrong = new ArrayList<>();
        for (ResourceLocation id : GOGGLES) {
            ItemStack goggles = new ItemStack(BuiltInRegistries.ITEM.get(id));
            goggles.set(DataComponents.CUSTOM_NAME, Component.literal("Testbrille " + id.getPath()));
            goggles.set(DataComponents.REPAIR_COST, 3);
            goggles.set(CoatingComponents.COATING.get(), 42);
            List<ItemStack> grid = new ArrayList<>(List.of(new ItemStack(lens), ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, goggles.copy(),
                    ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY));
            CraftingInput together = CraftingInput.of(3, 3, grid);
            Optional<RecipeHolder<CraftingRecipe>> combine = manager.getRecipeFor(RecipeType.CRAFTING, together, level);
            if (combine.isEmpty() || !combine.get().id().equals(recipeId(id, false))) {
                wrong.add(id.getPath() + " + Ingenieursbrille: Rezept " + combine.map(RecipeHolder::id).orElse(null));
                continue;
            }
            ItemStack combo = combine.get().value().assemble(together, server.registryAccess());
            if (!ComboGoggles.hasLens(combo) || combo.getCount() != 1 || !ItemStack.isSameItemSameComponents(ComboGoggles.withoutLens(combo), goggles)) {
                wrong.add(id.getPath() + ": Kombibrille ohne Linse oder Komponenten verloren: " + combo.getComponentsPatch());
                continue;
            }
            if (!ContentIds.isGoggles(combo) || ContentIds.gogglesSystem(combo).isEmpty()) {
                wrong.add(id.getPath() + ": Kombibrille gilt nicht als FPV-Brille");
            }
            Optional<RecipeHolder<CraftingRecipe>> twice = manager.getRecipeFor(RecipeType.CRAFTING,
                    CraftingInput.of(2, 1, List.of(combo.copy(), new ItemStack(lens))), level);
            if (twice.isPresent()) {
                wrong.add(id.getPath() + ": Kombibrille + Ingenieursbrille ergibt " + twice.get().id());
            }
            CraftingInput alone = CraftingInput.of(1, 1, List.of(combo.copy()));
            Optional<RecipeHolder<CraftingRecipe>> split = manager.getRecipeFor(RecipeType.CRAFTING, alone, level);
            if (split.isEmpty() || !split.get().id().equals(recipeId(id, true))) {
                wrong.add(id.getPath() + " zurückbauen: Rezept " + split.map(RecipeHolder::id).orElse(null));
                continue;
            }
            ItemStack back = split.get().value().assemble(alone, server.registryAccess());
            List<ItemStack> rest = split.get().value().getRemainingItems(alone);
            if (!ItemStack.isSameItemSameComponents(back, goggles) || rest.size() != 1 || !rest.get(0).is(lens)) {
                wrong.add(id.getPath() + " zurückbauen: " + back.getComponentsPatch() + ", Rest " + rest);
            }
            if (manager.getRecipeFor(RecipeType.CRAFTING, CraftingInput.of(1, 1, List.of(goggles.copy())), level).isPresent()) {
                wrong.add(id.getPath() + " ohne Linse allein ergibt ein Rezept");
            }
        }
        ServerPlayer player = TestPilots.join(server, level, "PropwashCombo", Vec3.atBottomCenterOf(level.getSharedSpawnPos().above(2)));
        try {
            boolean bare = wearing(player);
            player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(BuiltInRegistries.ITEM.get(ContentIds.GOGGLES_ANALOG)));
            boolean plain = wearing(player);
            List<String> systems = new ArrayList<>();
            for (ResourceLocation id : GOGGLES) {
                player.setItemSlot(EquipmentSlot.HEAD, combo(id));
                Optional<VideoSystem> system = ContentIds.wornGogglesSystem(player);
                if (!wearing(player) || ContentIds.wornGoggles(player).isEmpty() || system.isEmpty()) {
                    wrong.add(id.getPath() + " aufgesetzt: Create " + wearing(player) + ", FPV-Brille " + system);
                }
                systems.add(system.map(Enum::name).orElse("-"));
            }
            player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(lens));
            boolean engineer = wearing(player);
            if (bare || plain || !engineer) {
                wrong.add("isWearingGoggles: ohne " + bare + ", FPV-Brille " + plain + ", Ingenieursbrille " + engineer);
            }
            summary = String.format(Locale.ROOT, "%d Kombibrillen-Rezepte, drei Brillen kombiniert und zurückgebaut mit allen Komponenten, "
                    + "aufgesetzt isWearingGoggles true und FPV-Brille (%s)", recipes, String.join(", ", systems));
        } finally {
            TestPilots.leave(player);
        }
        return wrong.isEmpty() ? null : String.join("; ", wrong);
    }
}
