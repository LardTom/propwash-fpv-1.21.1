package de.lardtom.propwash.dev.client;

import de.lardtom.justmoreparts.preset.JmpPresets;
import de.lardtom.propwash.api.PropwashApi;
import de.lardtom.propwash.api.build.DronePreset;
import com.mojang.blaze3d.platform.NativeImage;
import de.lardtom.propwash.bp.content.BuiltinContent;
import de.lardtom.propwash.bp.content.ComboGoggles;
import de.lardtom.propwash.content.ContentIds;
import de.lardtom.propwash.content.ContentTab;
import de.lardtom.propwash.Constants;
import de.lardtom.propwash.dev.SelfTest;
import de.lardtom.propwash.platform.Services;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public final class ContentSelfTests {
    private static final List<String> INCOMPLETE = List.of("incomplete_motor", "incomplete_stack", "incomplete_video", "incomplete_battery",
            "incomplete_drone");

    private static final String JEI_CHECKS = "de.lardtom.propwash.dev.loader.JeiChecks";
    private static final String JEI_SEARCH = "Kombi";
    private static final int JEI_SETTLE = 20;

    private ContentSelfTests() {
    }

    public static void register() {
        SelfTest.step("inhalte: JMP-Teile mit Herkunftszeile, beide JMP-Presets angemeldet", 5, ctx -> {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.player == null || minecraft.level == null) {
                return SelfTest.StepResult.fail("keine Welt");
            }
            String origin = Component.translatable(BuiltinContent.originKey(BuiltinContent.JUST_MORE_PARTS)).getString();
            for (JmpPresets.Entry entry : JmpPresets.ALL) {
                ItemStack frame = PropwashApi.partItems().stack(ResourceLocation.fromNamespaceAndPath(BuiltinContent.JUST_MORE_PARTS, entry.frame()));
                List<Component> lines = frame.getTooltipLines(Item.TooltipContext.of(minecraft.level), minecraft.player, TooltipFlag.NORMAL);
                if (lines.stream().noneMatch(line -> line.getString().equals(origin))) {
                    return SelfTest.StepResult.fail(entry.frame() + " ohne Herkunftszeile „" + origin + "“: " + lines.stream().map(Component::getString).toList());
                }
            }
            List<ResourceLocation> presets = PropwashApi.builds().presets().stream().map(DronePreset::id)
                    .filter(id -> BuiltinContent.JUST_MORE_PARTS.equals(id.getNamespace())).toList();
            if (presets.size() != 2) {
                return SelfTest.StepResult.fail("JMP-Presets " + presets);
            }
            ctx.log("Herkunftszeile „" + origin + "“, Presets " + presets);
            return SelfTest.StepResult.pass();
        });
        SelfTest.step("inhalte: Create-Bridge mit Create Zwischen-Items mit Namen und Modell, Rezepte am Client; ohne Create keine", 5, ctx -> {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.getConnection() == null) {
                return SelfTest.StepResult.fail("keine Verbindung");
            }
            boolean create = Services.PLATFORM.isModLoaded("create");
            if (create != Boolean.getBoolean("propwash.create")) {
                return SelfTest.StepResult.fail("Create geladen " + create + ", erwartet " + Boolean.getBoolean("propwash.create"));
            }
            int recipes = 0;
            for (RecipeHolder<?> holder : minecraft.getConnection().getRecipeManager().getRecipes()) {
                if (Constants.MOD_ID.equals(holder.id().getNamespace()) && holder.id().getPath().startsWith("create/")) {
                    recipes++;
                }
            }
            BakedModel missing = minecraft.getModelManager().getMissingModel();
            int items = 0;
            for (String name : INCOMPLETE) {
                ResourceLocation id = Constants.id(name);
                if (!BuiltInRegistries.ITEM.containsKey(id)) {
                    continue;
                }
                items++;
                Item item = BuiltInRegistries.ITEM.get(id);
                if (!I18n.exists(item.getDescriptionId())) {
                    return SelfTest.StepResult.fail(id + " ohne Namen");
                }
                if (minecraft.getItemRenderer().getModel(new ItemStack(item), minecraft.level, minecraft.player, 0) == missing) {
                    return SelfTest.StepResult.fail(id + " ohne Modell");
                }
            }
            if (items != (create ? INCOMPLETE.size() : 0) || (create ? recipes < 70 : recipes != 0)) {
                return SelfTest.StepResult.fail("Create " + create + ": " + items + " Zwischen-Items, " + recipes + " Bridge-Rezepte am Client");
            }
            ctx.log("Create " + (create ? "da" : "fehlt") + ": " + items + " Zwischen-Items, " + recipes + " Bridge-Rezepte am Client");
            return SelfTest.StepResult.pass();
        });
        SelfTest.step("inhalte: Kombibrille sichtbar – mit Create im Kreativ-Tab direkt hinter jeder FPV-Brille, ohne Create keine; "
                + "mit JEI eigene Einträge, Suche „Kombi“/„Combo“, R/U mit Rückbau, Bildschirmfoto der Suche; Drohnen-Linie in JEI: "
                + "8 Beispiel-Drohnen als eigene Einträge, R je Drohne, U auf Rahmen und Teile", 600, ContentSelfTests::comboVisible);
    }

    private static SelfTest.StepResult comboVisible(SelfTest.StepContext ctx) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null) {
            return SelfTest.StepResult.fail("keine Welt");
        }
        Map<String, Object> state = ctx.state();
        if (!state.containsKey("tab")) {
            String problem = creativeTab(minecraft);
            if (problem != null) {
                return SelfTest.StepResult.fail(problem);
            }
            state.put("tab", true);
            ctx.log(ComboGoggles.createLoaded() ? "Kreativ-Tab: drei Kombibrillen je hinter ihrer FPV-Brille" : "Kreativ-Tab ohne Create: keine Kombibrille");
            if (!ComboGoggles.createLoaded() || !Services.PLATFORM.isModLoaded("jei")) {
                return SelfTest.StepResult.pass();
            }
        }
        try {
            if (!state.containsKey("jei")) {
                if (!(boolean) jei("ready")) {
                    return ctx.tick() < 400 ? SelfTest.StepResult.pending() : SelfTest.StepResult.fail("JEI-Laufzeit kommt nicht");
                }
                ctx.log("JEI: " + jei("combo"));
                ctx.log("JEI Drohnen-Linie: " + jei("drones"));
                minecraft.setScreen(minecraft.gameMode != null && minecraft.gameMode.hasInfiniteItems()
                        ? new CreativeModeInventoryScreen(minecraft.player, minecraft.player.connection.enabledFeatures(), true)
                        : new InventoryScreen(minecraft.player));
                jei("search", JEI_SEARCH);
                state.put("jei", ctx.tick());
                return SelfTest.StepResult.pending();
            }
            if (ctx.tick() - (int) state.get("jei") < JEI_SETTLE) {
                return SelfTest.StepResult.pending();
            }
            if (!state.containsKey("search")) {
                boolean listed = (boolean) jei("listDisplayed");
                int visible = (int) jei("visibleCombos");
                Path photo = photo(minecraft, "s9-jei-kombi");
                ctx.log("JEI-Liste sichtbar " + listed + ", Suche „" + JEI_SEARCH + "“ zeigt " + visible + " Kombibrillen, Foto " + photo.getFileName());
                if (!listed || visible != 3) {
                    jei("search", "");
                    close(minecraft);
                    return SelfTest.StepResult.fail("JEI-Liste sichtbar " + listed + ", " + visible + " Kombibrillen sichtbar");
                }
                showPropwashTab(minecraft);
                state.put("search", ctx.tick());
                return SelfTest.StepResult.pending();
            }
            if (!state.containsKey("tab-photo")) {
                if (ctx.tick() - (int) state.get("search") < JEI_SETTLE) {
                    return SelfTest.StepResult.pending();
                }
                ctx.log("Kreativ-Tab Propwash, Foto " + photo(minecraft, "s9-kreativ-tab").getFileName());
                jei("search", "");
                jei("showRecipe");
                state.put("tab-photo", ctx.tick());
                return SelfTest.StepResult.pending();
            }
            if (ctx.tick() - (int) state.get("tab-photo") < JEI_SETTLE) {
                return SelfTest.StepResult.pending();
            }
            if (!state.containsKey("line")) {
                String screen = minecraft.screen == null ? "kein Fenster" : minecraft.screen.getClass().getSimpleName();
                ctx.log("JEI R auf Kombibrille (Analog): " + screen + ", Foto " + photo(minecraft, "s9-jei-rezept").getFileName());
                if (!screen.startsWith("RecipesGui")) {
                    close(minecraft);
                    return SelfTest.StepResult.fail("JEI-Rezeptfenster Kombibrille " + screen);
                }
                jei("showLine");
                state.put("line", ctx.tick());
                return SelfTest.StepResult.pending();
            }
            if (ctx.tick() - (int) state.get("line") < JEI_SETTLE) {
                return SelfTest.StepResult.pending();
            }
            String screen = minecraft.screen == null ? "kein Fenster" : minecraft.screen.getClass().getSimpleName();
            ctx.log("JEI R auf die erste Beispiel-Drohne (Drohnen-Linie): " + screen + ", Foto " + photo(minecraft, "s10-jei-linie").getFileName());
            close(minecraft);
            boolean closed = minecraft.screen == null && minecraft.player.containerMenu == minecraft.player.inventoryMenu;
            return SelfTest.StepResult.check(screen.startsWith("RecipesGui") && closed, "JEI-Rezeptfenster " + screen + ", danach Fenster "
                    + minecraft.screen + ", Menü " + minecraft.player.containerMenu.getClass().getSimpleName());
        } catch (IllegalStateException e) {
            close(minecraft);
            return SelfTest.StepResult.fail(e.getMessage());
        }
    }

    private static String creativeTab(Minecraft minecraft) {
        CreativeModeTabs.tryRebuildTabContents(minecraft.player.connection.enabledFeatures(), true, minecraft.level.registryAccess());
        List<ItemStack> items = new ArrayList<>(ContentTab.MAIN.get().getDisplayItems());
        long combos = items.stream().filter(ComboGoggles::hasLens).count();
        if (!ComboGoggles.createLoaded()) {
            return combos == 0 ? null : combos + " Kombibrillen im Kreativ-Tab ohne Create";
        }
        if (combos != 3) {
            return combos + " Kombibrillen im Kreativ-Tab statt 3";
        }
        for (ResourceLocation id : List.of(ContentIds.GOGGLES_ANALOG, ContentIds.GOGGLES_DIGITAL, ContentIds.GOGGLES_CREATIVE)) {
            Item goggles = BuiltInRegistries.ITEM.get(id);
            int plain = -1;
            for (int i = 0; i < items.size(); i++) {
                if (items.get(i).is(goggles) && !ComboGoggles.hasLens(items.get(i))) {
                    plain = i;
                    break;
                }
            }
            if (plain < 0 || plain + 1 >= items.size() || !items.get(plain + 1).is(goggles) || !ComboGoggles.hasLens(items.get(plain + 1))) {
                return id + ": Kombibrille nicht direkt hinter der FPV-Brille (Stelle " + plain + ")";
            }
        }
        return null;
    }

    private static void showPropwashTab(Minecraft minecraft) {
        if (!(minecraft.screen instanceof CreativeModeInventoryScreen creative)) {
            return;
        }
        try {
            java.lang.reflect.Method select = CreativeModeInventoryScreen.class.getDeclaredMethod("selectTab", CreativeModeTab.class);
            select.setAccessible(true);
            select.invoke(creative, ContentTab.MAIN.get());
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Propwash-Tab nicht wählbar", e);
        }
    }

    private static void close(Minecraft minecraft) {
        if (minecraft.player != null) {
            minecraft.player.closeContainer();
        } else {
            minecraft.setScreen(null);
        }
    }

    private static Object jei(String method, Object... args) {
        try {
            for (java.lang.reflect.Method candidate : Class.forName(JEI_CHECKS).getMethods()) {
                if (candidate.getName().equals(method) && candidate.getParameterCount() == args.length) {
                    return candidate.invoke(null, args);
                }
            }
            throw new IllegalStateException(JEI_CHECKS + "." + method + " fehlt");
        } catch (InvocationTargetException e) {
            throw e.getCause() instanceof IllegalStateException problem ? problem : new IllegalStateException(e.getCause());
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Path photo(Minecraft minecraft, String name) {
        Path out = minecraft.gameDirectory.toPath().resolve("screenshots/" + name + ".png");
        try (NativeImage image = Screenshot.takeScreenshot(minecraft.getMainRenderTarget())) {
            Files.createDirectories(out.getParent());
            image.writeToFile(out);
            return out;
        } catch (IOException e) {
            throw new IllegalStateException("Bildschirmfoto " + out + " nicht geschrieben", e);
        }
    }
}
