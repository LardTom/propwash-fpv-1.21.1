package de.lardtom.propwash.neoforge.bp.jei;

import com.mojang.serialization.JsonOps;
import de.lardtom.propwash.Constants;
import de.lardtom.propwash.api.part.PartKind;
import de.lardtom.propwash.bp.content.ComboGoggles;
import de.lardtom.propwash.bp.content.flash.FlashSticks;
import de.lardtom.propwash.bp.content.line.DroneLine;
import de.lardtom.propwash.build.DroneBuild;
import de.lardtom.propwash.build.PartIndex;
import de.lardtom.propwash.build.PartInfo;
import de.lardtom.propwash.content.ContentIds;
import de.lardtom.propwash.content.ContentItems;
import de.lardtom.propwash.core.CoreComponents;
import de.lardtom.propwash.core.DroneBuildCodecs;
import java.util.ArrayList;
import java.util.List;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.ingredients.subtypes.ISubtypeInterpreter;
import mezz.jei.api.ingredients.subtypes.UidContext;
import mezz.jei.api.registration.IIngredientAliasRegistration;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.registration.ISubtypeRegistration;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

@JeiPlugin
public final class PropwashJeiPlugin implements IModPlugin {
    public static final ResourceLocation UID = Constants.id("jei");
    public static final String LENS_SUBTYPE = "create_lens";
    public static final List<String> COMBO_ALIASES = List.of("Kombibrille", "Combo Goggles");
    public static final ResourceLocation DEPLOYER = ResourceLocation.fromNamespaceAndPath("create", "deployer");
    public static final ResourceLocation BELT = ResourceLocation.fromNamespaceAndPath("create", "belt_connector");
    public static final ResourceLocation DEPOT = ResourceLocation.fromNamespaceAndPath("create", "depot");

    @Override
    public ResourceLocation getPluginUid() {
        return UID;
    }

    @Override
    public void registerItemSubtypes(ISubtypeRegistration registration) {
        for (Item goggles : goggles()) {
            registration.registerSubtypeInterpreter(VanillaTypes.ITEM_STACK, goggles, LensSubtype.INSTANCE);
        }
        ContentIds.item(ContentIds.DRONE).ifPresent(drone -> registration.registerSubtypeInterpreter(VanillaTypes.ITEM_STACK, drone,
                BuildSubtype.INSTANCE));
    }

    @Override
    public void registerIngredientAliases(IIngredientAliasRegistration registration) {
        if (!ComboGoggles.createLoaded()) {
            return;
        }
        for (Item goggles : goggles()) {
            registration.addAliases(VanillaTypes.ITEM_STACK, ComboGoggles.withLens(new ItemStack(goggles)), COMBO_ALIASES);
        }
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        if (!ComboGoggles.createLoaded()) {
            return;
        }
        ItemStack icon = BuiltInRegistries.ITEM.getOptional(DEPLOYER).map(ItemStack::new)
                .orElseGet(() -> ContentIds.item(ContentIds.DRONE).map(ItemStack::new).orElse(ItemStack.EMPTY));
        registration.addRecipeCategories(new DroneLineCategory(registration.getJeiHelpers().getGuiHelper(), icon));
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        if (!ComboGoggles.createLoaded()) {
            return;
        }
        for (ResourceLocation id : List.of(DEPLOYER, BELT, DEPOT)) {
            BuiltInRegistries.ITEM.getOptional(id).ifPresent(item -> registration.addRecipeCatalyst(item, DroneLineCategory.TYPE));
        }
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        if (ComboGoggles.createLoaded()) {
            registration.addRecipes(DroneLineCategory.TYPE, DroneLine.examples());
            registration.addItemStackInfo(lineParts(), Component.translatable(DroneLine.KEY + "jei.info"));
        }
        if (!BuiltInRegistries.ITEM.containsKey(FlashSticks.ID)) {
            return;
        }
        registration.addIngredientInfo(new ItemStack(BuiltInRegistries.ITEM.get(FlashSticks.ID)), VanillaTypes.ITEM_STACK,
                Component.translatable(FlashSticks.KEY + "jei.stick"), Component.translatable(FlashSticks.KEY + "jei.flash"),
                Component.translatable(FlashSticks.KEY + "jei.paint"));
    }

    public static List<ItemStack> lineParts() {
        List<ItemStack> parts = new ArrayList<>();
        for (PartKind kind : PartKind.values()) {
            for (PartInfo part : PartIndex.all(kind)) {
                ItemStack stack = ContentItems.stack(part);
                if (!stack.isEmpty()) {
                    parts.add(stack);
                }
            }
        }
        return parts;
    }

    public static List<Item> goggles() {
        return List.of(ContentItems.GOGGLES_ANALOG.get(), ContentItems.GOGGLES_DIGITAL.get(), ContentItems.GOGGLES_CREATIVE.get());
    }

    public static @Nullable String buildKey(ItemStack stack) {
        DroneBuild build = stack.get(CoreComponents.DRONE_BUILD.get());
        return build == null ? null : DroneBuildCodecs.CODEC.encodeStart(JsonOps.INSTANCE, build).result().map(Object::toString).orElse(null);
    }

    private enum BuildSubtype implements ISubtypeInterpreter<ItemStack> {
        INSTANCE;

        @Override
        public @Nullable Object getSubtypeData(ItemStack stack, UidContext context) {
            return buildKey(stack);
        }

        @Override
        public String getLegacyStringSubtypeInfo(ItemStack stack, UidContext context) {
            String key = buildKey(stack);
            return key == null ? "" : key;
        }
    }

    private enum LensSubtype implements ISubtypeInterpreter<ItemStack> {
        INSTANCE;

        @Override
        public @Nullable Object getSubtypeData(ItemStack stack, UidContext context) {
            return ComboGoggles.hasLens(stack) ? LENS_SUBTYPE : null;
        }

        @Override
        public String getLegacyStringSubtypeInfo(ItemStack stack, UidContext context) {
            return ComboGoggles.hasLens(stack) ? LENS_SUBTYPE : "";
        }
    }
}
