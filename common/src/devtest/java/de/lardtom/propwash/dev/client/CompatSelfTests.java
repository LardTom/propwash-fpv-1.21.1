package de.lardtom.propwash.dev.client;

import de.lardtom.propwash.Constants;
import de.lardtom.propwash.bp.content.ExcludedParts;
import de.lardtom.propwash.dev.SelfTest;
import de.lardtom.propwash.dev.loader.LoaderConfigScreen;
import de.lardtom.propwash.platform.Services;
import de.lardtom.propwash.registry.client.ClientRegistrar;
import de.lardtom.propwash.registry.client.ConfigScreenFactory;
import de.lardtom.propwash.input.client.KeyDefaults;
import de.lardtom.propwash.ui.client.ConfiguratorScreen;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;

import java.util.ArrayList;
import java.util.List;

public final class CompatSelfTests {
    private CompatSelfTests() {
    }

    public static void register() {
        SelfTest.step("compat: LED-Streifen und Action-Cam ohne Item, Rezept, Fortschritt, Kreativ-Eintrag und Taste", 20, ctx -> {
            MinecraftServer server = ctx.server();
            Minecraft minecraft = Minecraft.getInstance();
            if (server == null || minecraft.player == null || minecraft.level == null) {
                return SelfTest.StepResult.fail("keine Welt");
            }
            List<String> found = new ArrayList<>();
            for (String key : ExcludedParts.KEYS) {
                if (BuiltInRegistries.ITEM.containsKey(ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, key))) {
                    found.add("Item " + key);
                }
            }
            for (RecipeHolder<?> recipe : server.getRecipeManager().getRecipes()) {
                ItemStack result = recipe.value().getResultItem(server.registryAccess());
                if (ExcludedParts.excluded(recipe.id()) || ExcludedParts.excluded(BuiltInRegistries.ITEM.getKey(result.getItem()))) {
                    found.add("Rezept " + recipe.id());
                }
            }
            for (AdvancementHolder advancement : server.getAdvancements().getAllAdvancements()) {
                boolean icon = advancement.value().display().map(display -> ExcludedParts.excluded(BuiltInRegistries.ITEM.getKey(display.getIcon().getItem()))).orElse(false);
                if (icon || ExcludedParts.KEYS.stream().anyMatch(key -> advancement.id().getPath().contains(key) && Constants.MOD_ID.equals(advancement.id().getNamespace()))) {
                    found.add("Fortschritt " + advancement.id());
                }
            }
            CreativeModeTabs.tryRebuildTabContents(minecraft.player.connection.enabledFeatures(), true, minecraft.level.registryAccess());
            int stacks = 0;
            for (CreativeModeTab tab : BuiltInRegistries.CREATIVE_MODE_TAB) {
                for (ItemStack stack : tab.getDisplayItems()) {
                    stacks++;
                    if (ExcludedParts.excluded(BuiltInRegistries.ITEM.getKey(stack.getItem()))) {
                        found.add("Kreativ " + BuiltInRegistries.CREATIVE_MODE_TAB.getKey(tab));
                    }
                }
            }
            for (KeyMapping mapping : minecraft.options.keyMappings) {
                if (mapping.getName().equals(KeyDefaults.ACTION_CAM_RECORD.mappingName())) {
                    found.add("Taste " + mapping.getName());
                }
            }
            if (!found.isEmpty()) {
                return SelfTest.StepResult.fail(String.join(", ", found));
            }
            ctx.log("keine Spur von " + ExcludedParts.KEYS + " (" + server.getRecipeManager().getRecipes().size() + " Rezepte, "
                    + server.getAdvancements().getAllAdvancements().size() + " Fortschritte, " + stacks + " Kreativ-Stapel)");
            return SelfTest.StepResult.pass();
        });
        SelfTest.step("compat: Modliste zeigt Propwash, Konfig-Knopf öffnet das K-Menü (Mod Menu, NeoForge)", 120, ctx -> {
            Minecraft minecraft = Minecraft.getInstance();
            String listName = LoaderConfigScreen.modListName();
            if (ctx.tick() == 0) {
                ConfigScreenFactory factory = ClientRegistrar.configScreenFactory();
                if (factory == null) {
                    return SelfTest.StepResult.fail("kein Konfigurations-Fenster registriert");
                }
                if (listName == null) {
                    Screen screen = factory.create(new PauseScreen(true));
                    minecraft.setScreen(null);
                    ctx.log("ohne Mod Menu: Fabrik liefert " + screen.getClass().getSimpleName());
                    return SelfTest.StepResult.check(screen instanceof ConfiguratorScreen, "Fabrik liefert " + screen.getClass().getName());
                }
                minecraft.setScreen(LoaderConfigScreen.modList(new PauseScreen(true)));
                return SelfTest.StepResult.pending();
            }
            if (ctx.tick() == 30) {
                if (minecraft.screen == null || !LoaderConfigScreen.listsMod()) {
                    return SelfTest.StepResult.fail(listName + ": Propwash fehlt, Fenster " + minecraft.screen);
                }
                Screenshot.grab(Services.PLATFORM.getGameDir().toFile(), "compat-modliste.png", minecraft.getMainRenderTarget(), message -> {
                });
                Screen config = LoaderConfigScreen.configScreen(minecraft.screen);
                if (config == null) {
                    return SelfTest.StepResult.fail(listName + ": kein Konfig-Knopf für Propwash");
                }
                minecraft.setScreen(config);
                return SelfTest.StepResult.pending();
            }
            if (ctx.tick() == 60) {
                if (!(minecraft.screen instanceof ConfiguratorScreen)) {
                    return SelfTest.StepResult.fail(listName + ": Konfig-Knopf öffnet " + minecraft.screen);
                }
                Screenshot.grab(Services.PLATFORM.getGameDir().toFile(), "compat-konfig.png", minecraft.getMainRenderTarget(), message -> {
                });
                return SelfTest.StepResult.pending();
            }
            if (ctx.tick() == 70) {
                minecraft.setScreen(null);
                ctx.log(listName + ": Propwash gelistet, Konfig-Knopf öffnet das K-Menü");
                return SelfTest.StepResult.pass();
            }
            return SelfTest.StepResult.pending();
        });
    }
}
