package de.lardtom.propwash.dev.client;

import de.lardtom.propwash.api.PropwashApi;
import de.lardtom.propwash.bp.content.BuiltinContent;
import de.lardtom.propwash.dev.SelfTest;
import de.lardtom.propwash.platform.Services;
import de.lardtom.propwash.server.AddonWorldRules;
import de.lardtom.propwash.server.client.AddonRuleSections;
import de.lardtom.propwash.server.client.WorldRulesTab;
import de.lardtom.propwash.ui.client.ConfiguratorScreen;
import de.lardtom.propwash.ui.client.config.ConfigTab;
import de.lardtom.propwash.ui.client.config.ConfigTabs;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.TreeSet;

public final class NameSelfTests {
    private static final Map<String, String> NAMES = Map.of(
            BuiltinContent.JUST_MORE_PARTS, "Just More Parts",
            BuiltinContent.CAMERA_DRONES, "Camera Drones",
            BuiltinContent.MOB_DEFENSE, "Mob Defense");
    private static final List<String> LANGUAGES = List.of("en_us", "de_de");
    private static final String JEI_CHECKS = "de.lardtom.propwash.dev.loader.JeiChecks";

    private NameSelfTests() {
    }

    public static void register() {
        SelfTest.step("namen: eingebaute Add-ons mit Namen statt Kennung (Mod-Name, Herkunft, JEI), Regel-Fenster-Überschriften wie in der Sprachdatei, englisch und deutsch",
                600, NameSelfTests::tick);
    }

    private static SelfTest.StepResult tick(SelfTest.StepContext ctx) {
        Minecraft minecraft = Minecraft.getInstance();
        Map<String, Object> state = ctx.state();
        if (minecraft.player == null || minecraft.level == null) {
            return SelfTest.StepResult.fail("keine Welt");
        }
        if (ctx.tick() == 0) {
            String failure = names(minecraft);
            if (failure != null) {
                return SelfTest.StepResult.fail(failure);
            }
            state.put("original", minecraft.getLanguageManager().getSelected());
            state.put("index", 0);
            state.put("since", 1);
            switchLanguage(minecraft, LANGUAGES.get(0));
            ConfigTabs.open(null, WorldRulesTab.ID);
            return SelfTest.StepResult.pending();
        }
        int index = (int) state.get("index");
        int since = (int) state.get("since");
        if (ctx.tick() - since < 10) {
            return SelfTest.StepResult.pending();
        }
        String language = LANGUAGES.get(index);
        List<String> titles;
        try {
            titles = titles(minecraft);
        } catch (ReflectiveOperationException e) {
            return finish(minecraft, state, SelfTest.StepResult.fail("Überschriften nicht lesbar: " + e));
        }
        if (titles == null) {
            return ctx.tick() - since < 200 ? SelfTest.StepResult.pending()
                    : finish(minecraft, state, SelfTest.StepResult.fail(language + ": Tab Welt-Regeln nicht offen (" + minecraft.screen + ")"));
        }
        String failure = checkHeadings(language, titles);
        if (failure != null) {
            return finish(minecraft, state, SelfTest.StepResult.fail(failure));
        }
        ctx.log(language + ": " + titles);
        minecraft.setScreen(null);
        if (index + 1 >= LANGUAGES.size()) {
            return finish(minecraft, state, SelfTest.StepResult.pass());
        }
        state.put("index", index + 1);
        state.put("since", ctx.tick() + 1);
        switchLanguage(minecraft, LANGUAGES.get(index + 1));
        ConfigTabs.open(null, WorldRulesTab.ID);
        return SelfTest.StepResult.pending();
    }

    private static SelfTest.StepResult finish(Minecraft minecraft, Map<String, Object> state, SelfTest.StepResult result) {
        minecraft.setScreen(null);
        Object original = state.get("original");
        if (original instanceof String code && !code.equals(minecraft.getLanguageManager().getSelected())) {
            switchLanguage(minecraft, code);
        }
        return result;
    }

    private static void switchLanguage(Minecraft minecraft, String code) {
        if (!code.equals(minecraft.getLanguageManager().getSelected())) {
            minecraft.getLanguageManager().setSelected(code);
            minecraft.getLanguageManager().onResourceManagerReload(minecraft.getResourceManager());
        }
    }

    private static String checkHeadings(String language, List<String> titles) {
        TreeSet<String> namespaces = new TreeSet<>();
        for (var rule : AddonWorldRules.registered()) {
            namespaces.add(rule.id().getNamespace());
        }
        if (!namespaces.contains(BuiltinContent.CAMERA_DRONES) || !namespaces.contains(BuiltinContent.MOB_DEFENSE)) {
            return language + ": Add-on-Regeln nur aus " + namespaces;
        }
        List<String> problems = new ArrayList<>();
        Language lang = Language.getInstance();
        for (String namespace : namespaces) {
            String key = AddonRuleSections.sectionKey(namespace);
            if (!lang.has(key)) {
                problems.add(key + " fehlt in " + language);
                continue;
            }
            String expected = lang.getOrDefault(key);
            if (!titles.contains(expected)) {
                problems.add("Überschrift „" + expected + "“ fehlt");
            }
            if (titles.contains(namespace)) {
                problems.add("Kennung „" + namespace + "“ als Überschrift");
            }
        }
        return problems.isEmpty() ? null : language + ": " + String.join(", ", problems) + " in " + titles;
    }

    @SuppressWarnings("unchecked")
    private static List<String> titles(Minecraft minecraft) throws ReflectiveOperationException {
        if (!(minecraft.screen instanceof ConfiguratorScreen screen)) {
            return null;
        }
        ConfigTab tab = screen.activeTab();
        if (!(tab instanceof WorldRulesTab rules)) {
            return null;
        }
        Field field = WorldRulesTab.class.getDeclaredField("sections");
        field.setAccessible(true);
        List<Object> sections = (List<Object>) field.get(rules);
        if (sections.isEmpty()) {
            return null;
        }
        List<String> titles = new ArrayList<>();
        for (Object section : sections) {
            Method title = section.getClass().getDeclaredMethod("title");
            title.setAccessible(true);
            titles.add(((Component) title.invoke(section)).getString());
        }
        return titles;
    }

    private static String names(Minecraft minecraft) {
        List<String> problems = new ArrayList<>();
        for (String namespace : BuiltinContent.NAMESPACES) {
            String expected = NAMES.get(namespace);
            Optional<String> modName = Services.PLATFORM.getModName(namespace);
            if (modName.isEmpty()) {
                problems.add("getModName(" + namespace + ") leer");
            }
            String shown = AddonRuleSections.modName(namespace);
            if (!expected.equals(shown)) {
                problems.add("Mod-Name " + namespace + " = „" + shown + "“");
            }
            ItemStack stack = firstItem(namespace);
            if (stack.isEmpty()) {
                problems.add("kein Item im Namensraum " + namespace);
                continue;
            }
            String origin = Component.translatable(BuiltinContent.originKey(namespace)).getString();
            List<String> lines = stack.getTooltipLines(Item.TooltipContext.of(minecraft.level), minecraft.player, TooltipFlag.NORMAL).stream()
                    .map(Component::getString).toList();
            if (!lines.contains(origin)) {
                problems.add(BuiltInRegistries.ITEM.getKey(stack.getItem()) + " ohne „" + origin + "“");
            }
            String capitalized = namespace.substring(0, 1).toUpperCase(Locale.ROOT) + namespace.substring(1);
            if (lines.contains(namespace) || lines.contains(capitalized)) {
                problems.add(BuiltInRegistries.ITEM.getKey(stack.getItem()) + " zeigt die Kennung im Tooltip");
            }
            String creator = creatorModId(stack);
            if (creator != null && !creator.equals("propwash")) {
                problems.add(BuiltInRegistries.ITEM.getKey(stack.getItem()) + " Ersteller-Mod " + creator);
            }
        }
        if (Services.PLATFORM.isModLoaded("jei")) {
            try {
                Object report = Class.forName(JEI_CHECKS).getMethod("modNames").invoke(null);
                if (report != null) {
                    problems.add("JEI: " + report);
                }
            } catch (InvocationTargetException e) {
                problems.add("JEI: " + e.getCause());
            } catch (ReflectiveOperationException e) {
                problems.add("JEI: " + e);
            }
        }
        return problems.isEmpty() ? null : String.join("; ", problems);
    }

    private static ItemStack firstItem(String namespace) {
        for (ResourceLocation id : BuiltInRegistries.ITEM.keySet()) {
            if (id.getNamespace().equals(namespace) && !id.getPath().equals("namespace_probe")) {
                ItemStack part = PropwashApi.partItems().stack(id);
                return part.isEmpty() ? new ItemStack(BuiltInRegistries.ITEM.get(id)) : part;
            }
        }
        return ItemStack.EMPTY;
    }

    private static String creatorModId(ItemStack stack) {
        try {
            Method method = stack.getItem().getClass().getMethod("getCreatorModId", ItemStack.class);
            return String.valueOf(method.invoke(stack.getItem(), stack));
        } catch (NoSuchMethodException e) {
            return null;
        } catch (ReflectiveOperationException e) {
            return "Fehler " + e;
        }
    }
}
