package de.lardtom.propwash.dev.loader;

import de.lardtom.propwash.Constants;
import de.lardtom.propwash.bp.content.BuiltinContent;
import de.lardtom.propwash.bp.content.ComboGoggles;
import de.lardtom.propwash.bp.content.line.DroneLine;
import de.lardtom.propwash.neoforge.bp.jei.DroneLineCategory;
import de.lardtom.propwash.neoforge.bp.jei.PropwashJeiPlugin;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.ingredients.IIngredientHelper;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

@JeiPlugin
public final class JeiChecks implements IModPlugin {
    private static volatile @Nullable IJeiRuntime runtime;

    @Override
    public ResourceLocation getPluginUid() {
        return Constants.id("devtest_jei");
    }

    @Override
    public void onRuntimeAvailable(IJeiRuntime jeiRuntime) {
        runtime = jeiRuntime;
    }

    @Override
    public void onRuntimeUnavailable() {
        runtime = null;
    }

    public static boolean ready() {
        return runtime != null;
    }

    public static void filter(String text) {
        require().getIngredientFilter().setFilterText(text);
    }

    public static String combo() {
        IJeiRuntime jei = require();
        List<String> report = new ArrayList<>();
        List<ItemStack> all = new ArrayList<>(jei.getIngredientManager().getAllItemStacks());
        for (Item goggles : PropwashJeiPlugin.goggles()) {
            long plain = all.stream().filter(stack -> stack.is(goggles) && !ComboGoggles.hasLens(stack)).count();
            long combo = all.stream().filter(stack -> stack.is(goggles) && ComboGoggles.hasLens(stack)).count();
            if (plain != 1 || combo != 1) {
                throw new IllegalStateException(key(goggles) + ": " + plain + " FPV-Brillen und " + combo + " Kombibrillen in der JEI-Liste");
            }
        }
        report.add("Liste: 3 FPV-Brillen und 3 Kombibrillen getrennt");
        for (String text : List.of("Kombi", "Combo")) {
            jei.getIngredientFilter().setFilterText(text);
            long found = jei.getIngredientFilter().getFilteredItemStacks().stream().filter(ComboGoggles::hasLens).count();
            if (found != PropwashJeiPlugin.goggles().size()) {
                throw new IllegalStateException("Suche „" + text + "“ findet " + found + " Kombibrillen");
            }
            report.add("Suche „" + text + "“ " + found);
        }
        jei.getIngredientFilter().setFilterText("");
        ItemStack lens = new ItemStack(BuiltInRegistries.ITEM.get(ComboGoggles.LENS));
        Set<String> lensUses = lookup(jei, RecipeIngredientRole.INPUT, lens);
        for (Item goggles : PropwashJeiPlugin.goggles()) {
            String path = ComboGoggles.MODEL_FOLDER + key(goggles).replace("goggles_", "");
            String split = path + "_split";
            ItemStack plain = new ItemStack(goggles);
            ItemStack combo = ComboGoggles.withLens(plain);
            expect(key(goggles) + " R Kombibrille", lookup(jei, RecipeIngredientRole.OUTPUT, combo), path, split);
            expect(key(goggles) + " U FPV-Brille", lookup(jei, RecipeIngredientRole.INPUT, plain), path, split);
            expect(key(goggles) + " U Kombibrille (Rückbau)", lookup(jei, RecipeIngredientRole.INPUT, combo), split, path);
            expect(key(goggles) + " R FPV-Brille (Rückbau)", lookup(jei, RecipeIngredientRole.OUTPUT, plain), split, path);
            expect(key(goggles) + " U Ingenieursbrille", lensUses, path, split);
        }
        report.add("R/U je Brille, U Ingenieursbrille " + lensUses.stream().filter(id -> id.startsWith(ComboGoggles.MODEL_FOLDER)).count() + " Kombi-Rezepte");
        return String.join(", ", report);
    }

    public static @Nullable String modNames() {
        IJeiRuntime jei = require();
        IIngredientHelper<ItemStack> helper = jei.getIngredientManager().getIngredientHelper(VanillaTypes.ITEM_STACK);
        List<ItemStack> all = new ArrayList<>(jei.getIngredientManager().getAllItemStacks());
        List<String> problems = new ArrayList<>();
        for (String namespace : BuiltinContent.NAMESPACES) {
            ItemStack stack = all.stream().filter(entry -> BuiltInRegistries.ITEM.getKey(entry.getItem()).getNamespace().equals(namespace)).findFirst()
                    .orElse(ItemStack.EMPTY);
            if (stack.isEmpty()) {
                problems.add("kein JEI-Eintrag aus " + namespace);
                continue;
            }
            String name = jei.getJeiHelpers().getModIdHelper().getModNameForModId(helper.getDisplayModId(stack));
            if (!Constants.MOD_NAME.equals(name)) {
                problems.add(BuiltInRegistries.ITEM.getKey(stack.getItem()) + " zeigt „" + name + "“");
            }
        }
        return problems.isEmpty() ? null : String.join(", ", problems);
    }

    public static String drones() {
        IJeiRuntime jei = require();
        List<DroneLine.Example> examples = DroneLine.examples();
        if (examples.size() != 8) {
            throw new IllegalStateException(examples.size() + " Beispiele für die Drohnen-Linie statt 8");
        }
        List<ItemStack> all = new ArrayList<>(jei.getIngredientManager().getAllItemStacks());
        List<String> report = new ArrayList<>();
        for (DroneLine.Example example : examples) {
            String key = PropwashJeiPlugin.buildKey(example.drone());
            List<ItemStack> entries = all.stream().filter(stack -> Objects.equals(PropwashJeiPlugin.buildKey(stack), key)).toList();
            if (entries.size() != 1) {
                throw new IllegalStateException(example.id() + ": " + entries.size() + " Einträge in der JEI-Liste statt 1");
            }
            Set<ResourceLocation> found = line(jei, RecipeIngredientRole.OUTPUT, entries.getFirst());
            if (!found.contains(example.id()) || found.stream().anyMatch(id -> !sameBuild(examples, id, key))) {
                throw new IllegalStateException("R auf " + example.id() + " zeigt " + found);
            }
            Set<ResourceLocation> uses = line(jei, RecipeIngredientRole.INPUT, example.frame());
            if (!uses.contains(example.id())) {
                throw new IllegalStateException("U auf den Rahmen " + key(example.frame().getItem()) + " zeigt " + uses + " ohne " + example.id());
            }
            for (ItemStack part : example.parts()) {
                Set<ResourceLocation> partUses = line(jei, RecipeIngredientRole.INPUT, part.copyWithCount(1));
                Set<ResourceLocation> expected = new HashSet<>();
                for (DroneLine.Example other : examples) {
                    if (other.parts().stream().anyMatch(candidate -> candidate.is(part.getItem()))) {
                        expected.add(other.id());
                    }
                }
                if (!partUses.equals(expected)) {
                    throw new IllegalStateException("U auf " + key(part.getItem()) + " zeigt " + partUses + " statt " + expected);
                }
            }
        }
        long drones = all.stream().filter(stack -> PropwashJeiPlugin.buildKey(stack) != null).count();
        report.add(examples.size() + " Beispiel-Drohnen als eigene Einträge (" + drones + " Drohnen in der Liste)");
        report.add("R je Drohne zeigt ihre Linie, U auf Rahmen und Teile zeigt die Beispiele mit dem Teil");
        return String.join(", ", report);
    }

    public static void showLine() {
        IJeiRuntime jei = require();
        ItemStack drone = DroneLine.examples().getFirst().drone();
        jei.getRecipesGui().show(jei.getJeiHelpers().getFocusFactory().createFocus(RecipeIngredientRole.OUTPUT, VanillaTypes.ITEM_STACK, drone));
    }

    private static boolean sameBuild(List<DroneLine.Example> examples, ResourceLocation id, String key) {
        return examples.stream().anyMatch(example -> example.id().equals(id) && Objects.equals(PropwashJeiPlugin.buildKey(example.drone()), key));
    }

    private static Set<ResourceLocation> line(IJeiRuntime jei, RecipeIngredientRole role, ItemStack stack) {
        return jei.getRecipeManager().createRecipeLookup(DroneLineCategory.TYPE)
                .limitFocus(List.of(jei.getJeiHelpers().getFocusFactory().createFocus(role, VanillaTypes.ITEM_STACK, stack)))
                .get()
                .map(DroneLine.Example::id)
                .collect(Collectors.toSet());
    }

    public static void search(String text) {
        require().getIngredientFilter().setFilterText(text);
    }

    public static void showRecipe() {
        IJeiRuntime jei = require();
        ItemStack combo = ComboGoggles.withLens(new ItemStack(PropwashJeiPlugin.goggles().getFirst()));
        jei.getRecipesGui().show(jei.getJeiHelpers().getFocusFactory().createFocus(RecipeIngredientRole.OUTPUT, VanillaTypes.ITEM_STACK, combo));
    }

    public static boolean listDisplayed() {
        return require().getIngredientListOverlay().isListDisplayed();
    }

    public static int visibleCombos() {
        return (int) require().getIngredientListOverlay().getVisibleIngredients(VanillaTypes.ITEM_STACK).stream().filter(ComboGoggles::hasLens).count();
    }

    private static IJeiRuntime require() {
        IJeiRuntime jei = runtime;
        if (jei == null) {
            throw new IllegalStateException("JEI-Laufzeit fehlt");
        }
        return jei;
    }

    private static Set<String> lookup(IJeiRuntime jei, RecipeIngredientRole role, ItemStack stack) {
        return jei.getRecipeManager().createRecipeLookup(RecipeTypes.CRAFTING)
                .limitFocus(List.of(jei.getJeiHelpers().getFocusFactory().createFocus(role, VanillaTypes.ITEM_STACK, stack)))
                .get()
                .filter(holder -> Constants.MOD_ID.equals(holder.id().getNamespace()))
                .map(holder -> holder.id().getPath())
                .collect(Collectors.toSet());
    }

    private static void expect(String what, Set<String> found, String wanted, String unwanted) {
        if (!found.contains(wanted) || found.contains(unwanted)) {
            throw new IllegalStateException(what + ": erwartet " + wanted + " ohne " + unwanted + ", gefunden " + found);
        }
    }

    private static String key(Item item) {
        return BuiltInRegistries.ITEM.getKey(item).getPath();
    }
}
