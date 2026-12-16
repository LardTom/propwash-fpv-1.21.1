package de.lardtom.propwash.dev.client;

import de.lardtom.propwash.bp.content.ComboGoggles;
import de.lardtom.propwash.bp.content.flash.FlashSetup;
import de.lardtom.propwash.bp.content.flash.FlashSticks;
import de.lardtom.propwash.build.DroneBuild;
import de.lardtom.propwash.build.DronePaint;
import de.lardtom.propwash.content.ContentBlocks;
import de.lardtom.propwash.content.DroneAssembly;
import de.lardtom.propwash.content.DroneWorkbenchMenu;
import de.lardtom.propwash.content.client.DroneWorkbenchScreen;
import de.lardtom.propwash.content.client.paint.PaintScreen;
import de.lardtom.propwash.core.CoreComponents;
import de.lardtom.propwash.dev.FlashStickCheck;
import de.lardtom.propwash.dev.SelfTest;
import de.lardtom.propwash.dev.SelfTest.StepResult;
import de.lardtom.propwash.guide.GuideScenes;
import de.lardtom.propwash.guide.client.GuideOpener;
import de.lardtom.propwash.guide.client.HoldToOpen;
import de.lardtom.propwash.guide.client.screen.SceneIndexScreen;
import de.lardtom.propwash.guide.client.screen.SceneScreen;
import de.lardtom.propwash.guide.scene.Scene;
import de.lardtom.propwash.guide.scenes.SceneKit;
import de.lardtom.propwash.platform.Services;
import de.lardtom.propwash.ui.TuneKeys;
import de.lardtom.propwash.ui.client.ConfiguratorScreen;
import de.lardtom.propwash.ui.client.DroneContext;
import de.lardtom.propwash.ui.client.UiClient;
import de.lardtom.propwash.ui.client.widget.FlatButton;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import org.lwjgl.glfw.GLFW;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public final class CreateGuideWalkSelfTests {
    private static final String NS = "propwash_create:";
    private static final String CLIENT = "de.lardtom.propwash.neoforge.bp.content.FlashStickClient";
    private static final int STICK_SLOT = 9;
    private static final int SECOND_SLOT = 10;
    private static final int OUT_SLOT = 20;
    private static final int WAIT = 100;

    private CreateGuideWalkSelfTests() {
    }

    private record Probe(String name, ItemStack stack, String scene, boolean direct) {
    }

    public static void register() {
        SelfTest.step("flugschule-create: M über Flash-Stick, Werkstück, Ladegerät, Kombibrille, Spray und Rahmen öffnet die passende Szene, "
                + "Kapitel zusammen am Ende der Übersicht", 20 * 60, CreateGuideWalkSelfTests::hold);
        SelfTest.step("flugschule-create: Ablauf der Szene Einstellen und lackieren im echten Client (Konfigurator in der Hand und als Vorlage, "
                + "Drohnen-Werkbank, Lackierung, Taste F, drei Stick-Knöpfe), Bildschirmfotos", 20 * 90, CreateGuideWalkSelfTests::walk);
    }

    private static ItemStack item(String id) {
        return new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(id)));
    }

    private static List<Probe> probes() {
        return List.of(
                new Probe("Flash-Stick", item("propwash:flash_stick"), NS + "finish", true),
                new Probe("Werkstück", item("propwash:incomplete_drone"), NS + "line", true),
                new Probe("Spray", item("propwash:waterproof_spray"), NS + "line", true),
                new Probe("Kombibrille", ComboGoggles.withLens(item(SceneKit.GOGGLES_ANALOG)), NS + "goggles", true),
                new Probe("Ladegerät", item(SceneKit.CHARGER), NS + "charger", false),
                new Probe("Rahmen", item(SceneKit.part(DroneBuild.FREESTYLE.frame())), NS + "line", false));
    }

    @SuppressWarnings("unchecked")
    private static StepResult hold(SelfTest.StepContext ctx) {
        Minecraft mc = Minecraft.getInstance();
        Map<String, Object> state = ctx.state();
        if (mc.player == null) {
            return StepResult.fail("kein Spieler");
        }
        if (!ComboGoggles.createLoaded()) {
            ctx.log("ohne Create: keine Create-Szenen");
            return StepResult.pass();
        }
        if (ctx.tick() == 0) {
            List<String> ids = GuideScenes.all().stream().map(Scene::id).toList();
            List<String> chapter = List.of(NS + "overview", NS + "parts", NS + "charger", NS + "line", NS + "finish", NS + "goggles");
            int first = ids.indexOf(chapter.getFirst());
            if (first < 0 || first + chapter.size() > ids.size() || !ids.subList(first, first + chapter.size()).equals(chapter)) {
                return StepResult.fail("Kapitel nicht zusammen in dieser Reihenfolge: " + ids);
            }
            if (first + chapter.size() != ids.size()) {
                return StepResult.fail("nach dem Kapitel folgen noch " + ids.subList(first + chapter.size(), ids.size()));
            }
            ItemStack plain = item(SceneKit.GOGGLES_ANALOG);
            if (GuideOpener.scenesFor(plain).stream().anyMatch(s -> s.id().equals(NS + "goggles"))) {
                return StepResult.fail("normale FPV-Brille zeigt die Kombibrillen-Szene");
            }
            state.put("index", 0);
            state.put("since", 1);
            state.put("found", new ArrayList<String>());
            ctx.log("Kapitel mit " + chapter.size() + " Szenen am Ende der Übersicht (Platz " + (first + 1) + " bis " + ids.size() + ")");
            return StepResult.pending();
        }
        List<Probe> probes = probes();
        int index = (int) state.get("index");
        List<String> found = (List<String>) state.get("found");
        if (index >= probes.size()) {
            HoldToOpen.testOverride(null, null);
            mc.player.closeContainer();
            ctx.log(String.join("; ", found));
            return StepResult.pass();
        }
        Probe probe = probes.get(index);
        int since = ctx.tick() - (int) state.get("since");
        if (since == 0) {
            mc.setScreen(new InventoryScreen(mc.player));
            HoldToOpen.testOverride(probe.stack(), true);
            return StepResult.pending();
        }
        Screen screen = mc.screen;
        String opened = null;
        if (screen instanceof SceneScreen scene) {
            opened = scene.scene().id().equals(probe.scene()) && probe.direct() ? "Szene" : null;
            if (opened == null) {
                return fail(mc, probe.name() + " öffnet " + scene.scene().id() + " statt " + probe.scene());
            }
        } else if (screen instanceof SceneIndexScreen list) {
            List<String> shown = list.shownScenes().stream().map(Scene::id).toList();
            if (probe.direct() || !shown.contains(probe.scene())) {
                return fail(mc, probe.name() + " öffnet die Liste " + shown + " statt " + probe.scene());
            }
            opened = "Liste mit " + shown.size() + " Szenen";
        }
        if (opened == null) {
            return since < WAIT ? StepResult.pending() : fail(mc, probe.name() + ": M öffnet nichts (" + screen + ")");
        }
        found.add(probe.name() + " → " + probe.scene().substring(NS.length()) + " (" + opened + ")");
        HoldToOpen.testOverride(null, null);
        mc.player.closeContainer();
        state.put("index", index + 1);
        state.put("since", ctx.tick() + 2);
        return StepResult.pending();
    }

    private static StepResult fail(Minecraft mc, String message) {
        HoldToOpen.testOverride(null, null);
        if (mc.player != null) {
            mc.player.closeContainer();
        }
        return StepResult.fail(message);
    }

    private static void shot(Minecraft mc, String name) {
        Screenshot.grab(Services.PLATFORM.getGameDir().toFile(), "s11-walk-" + name + ".png", mc.getMainRenderTarget(), message -> {
        });
    }

    private static String text(String key) {
        return Component.translatable(key).getString();
    }

    private static List<AbstractWidget> widgets(Screen screen) {
        List<AbstractWidget> out = new ArrayList<>();
        for (GuiEventListener child : screen.children()) {
            if (child instanceof AbstractWidget widget) {
                out.add(widget);
            }
        }
        return out;
    }

    private static AbstractWidget labelled(Screen screen, String key) {
        String label = text(key);
        List<AbstractWidget> candidates = new ArrayList<>(widgets(screen));
        for (Class<?> type = screen.getClass(); type != null && type != Screen.class; type = type.getSuperclass()) {
            for (java.lang.reflect.Field field : type.getDeclaredFields()) {
                if (java.lang.reflect.Modifier.isStatic(field.getModifiers())) {
                    continue;
                }
                try {
                    field.setAccessible(true);
                    Object value = field.get(screen);
                    if (value instanceof AbstractWidget widget) {
                        candidates.add(widget);
                    } else if (value instanceof Iterable<?> list) {
                        for (Object entry : list) {
                            if (entry instanceof AbstractWidget widget) {
                                candidates.add(widget);
                            }
                        }
                    }
                } catch (ReflectiveOperationException | RuntimeException e) {
                    continue;
                }
            }
        }
        for (AbstractWidget widget : candidates) {
            if (widget.getMessage().getString().equals(label)) {
                return widget;
            }
        }
        return null;
    }

    private static void press(AbstractWidget widget) {
        if (widget instanceof FlatButton button) {
            button.press();
        } else if (widget instanceof AbstractButton button) {
            button.onPress();
        } else {
            widget.onClick(widget.getX() + 1, widget.getY() + 1);
        }
    }

    private static Object call(String className, String method) {
        try {
            Method m = Class.forName(className).getMethod(method);
            return m.invoke(null);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(className + "." + method + ": " + e);
        }
    }

    private static ServerPlayer serverPlayer(MinecraftServer server) {
        return server.getPlayerList().getPlayers().get(0);
    }

    private static void prepare(MinecraftServer server, Map<String, Object> state) {
        ServerPlayer player = serverPlayer(server);
        Inventory inventory = player.getInventory();
        List<ItemStack> saved = new ArrayList<>();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            saved.add(inventory.getItem(i).copy());
        }
        state.put("saved", saved);
        state.put("mode", player.gameMode.getGameModeForPlayer());
        inventory.clearContent();
        player.setGameMode(GameType.SURVIVAL);
        inventory.selected = 0;
        inventory.setItem(0, DroneAssembly.preset(DroneBuild.WHOOP));
        inventory.setItem(STICK_SLOT, item("propwash:flash_stick"));
        inventory.setItem(SECOND_SLOT, DroneAssembly.preset(DroneBuild.WHOOP));
        int slot = 11;
        for (ItemStack dye : List.of(new ItemStack(Items.RED_DYE, 64), new ItemStack(Items.BLACK_DYE, 64), new ItemStack(Items.WHITE_DYE, 64),
                new ItemStack(Items.GRAY_DYE, 64), new ItemStack(Items.LIGHT_GRAY_DYE, 64), new ItemStack(Items.BLUE_DYE, 64))) {
            inventory.setItem(slot++, dye);
        }
        BlockPos bench = player.blockPosition().offset(0, 0, 2);
        state.put("bench", bench);
        player.serverLevel().setBlockAndUpdate(bench, ContentBlocks.DRONE_WORKBENCH.block().get().defaultBlockState());
        player.inventoryMenu.broadcastChanges();
    }

    @SuppressWarnings("unchecked")
    private static void restore(MinecraftServer server, Map<String, Object> state) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            mc.player.closeContainer();
        }
        if (!state.containsKey("saved")) {
            return;
        }
        List<ItemStack> saved = (List<ItemStack>) state.remove("saved");
        BlockPos bench = (BlockPos) state.get("bench");
        GameType mode = (GameType) state.get("mode");
        server.execute(() -> {
            ServerPlayer player = serverPlayer(server);
            Inventory inventory = player.getInventory();
            for (int i = 0; i < saved.size(); i++) {
                inventory.setItem(i, saved.get(i));
            }
            player.setGameMode(mode == null ? GameType.CREATIVE : mode);
            player.serverLevel().setBlockAndUpdate(bench, Blocks.AIR.defaultBlockState());
            player.inventoryMenu.broadcastChanges();
        });
    }

    private static StepResult stop(MinecraftServer server, Map<String, Object> state, String message) {
        restore(server, state);
        return StepResult.fail(message);
    }

    private static void openBench(MinecraftServer server, BlockPos pos) {
        ServerPlayer player = serverPlayer(server);
        ServerLevel level = player.serverLevel();
        player.openMenu(level.getBlockState(pos).getMenuProvider(level, pos));
    }

    private static void click(Minecraft mc, int slot, int button, ClickType type) {
        mc.gameMode.handleInventoryMouseClick(mc.player.containerMenu.containerId, slot, button, type, mc.player);
    }

    private static String stage(Map<String, Object> state) {
        return (String) state.getOrDefault("stage", "start");
    }

    private static void next(SelfTest.StepContext ctx, Map<String, Object> state, String stage) {
        state.put("stage", stage);
        state.put("at", ctx.tick());
    }

    private static int since(SelfTest.StepContext ctx, Map<String, Object> state) {
        return ctx.tick() - (int) state.getOrDefault("at", 0);
    }

    @SuppressWarnings("unchecked")
    private static StepResult walk(SelfTest.StepContext ctx) {
        Minecraft mc = Minecraft.getInstance();
        MinecraftServer server = ctx.server();
        Map<String, Object> state = ctx.state();
        if (mc.player == null || server == null) {
            return StepResult.fail("keine Welt oder kein integrierter Server");
        }
        if (!FlashStickCheck.available()) {
            ctx.log("ohne Create: kein Flash-Stick");
            return StepResult.pass();
        }
        List<String> log = (List<String>) state.computeIfAbsent("log", k -> new ArrayList<String>());
        int since = since(ctx, state);
        switch (stage(state)) {
            case "start" -> {
                ResourceLocation stickId = FlashSticks.ID;
                boolean recipe = server.getRecipeManager().getRecipes().stream().anyMatch(holder -> holder.value().getType()
                        == net.minecraft.world.item.crafting.RecipeType.CRAFTING && holder.value().getResultItem(server.registryAccess()).is(
                        BuiltInRegistries.ITEM.get(stickId)) && holder.value().getIngredients().stream().filter(i -> !i.isEmpty()).count() == 3
                        && holder.value().getIngredients().get(0).test(new ItemStack(Items.IRON_NUGGET))
                        && holder.value().getIngredients().get(1).test(item("create:electron_tube"))
                        && holder.value().getIngredients().get(2).test(item("create:brass_sheet")));
                if (!recipe) {
                    return StepResult.fail("Rezept Flash-Stick nicht wie beschrieben (Werkbank: Eisennugget, Elektronenröhre, Messingblech senkrecht)");
                }
                log.add("Rezept in der Werkbank wie beschrieben");
                server.execute(() -> prepare(server, state));
                next(ctx, state, "hand");
            }
            case "hand" -> {
                if (!DroneAssembly.isDrone(mc.player.getMainHandItem()) || !FlashSticks.isStick(mc.player.getInventory().getItem(STICK_SLOT))) {
                    return since < WAIT ? StepResult.pending() : stop(server, state, "Ausrüstung kommt nicht an");
                }
                state.put("tuneBefore", Objects.toString(mc.player.getMainHandItem().get(CoreComponents.FLIGHT_TUNE.get())));
                KeyMapping.click(InputConstants.getKey(UiClient.configuratorKey().saveString()));
                next(ctx, state, "configurator");
            }
            case "configurator" -> {
                if (!(mc.screen instanceof ConfiguratorScreen screen)) {
                    return since < WAIT ? StepResult.pending() : stop(server, state, "Konfigurator-Taste öffnet nichts: " + mc.screen);
                }
                if (since < 10) {
                    return StepResult.pending();
                }
                if (screen.context().source() != DroneContext.Source.HELD) {
                    return stop(server, state, "Konfigurator mit Drohne in der Hand nicht im Modus IN DER HAND: " + screen.context().source());
                }
                screen.tune().step(TuneKeys.RC_DEADBAND, 3);
                if (since < 16) {
                    return StepResult.pending();
                }
                AbstractWidget save = labelled(screen, "propwash.ui.button.save");
                if (save == null) {
                    return stop(server, state, "Knopf „" + text("propwash.ui.button.save") + "“ fehlt");
                }
                shot(mc, "1-konfigurator-hand");
                state.put("saveLabel", save.getMessage().getString());
                next(ctx, state, "configurator-save");
            }
            case "configurator-save" -> {
                if (since == 4 && mc.screen instanceof ConfiguratorScreen screen) {
                    screen.saveAndClose();
                }
                String tune = Objects.toString(mc.player.getMainHandItem().get(CoreComponents.FLIGHT_TUNE.get()));
                if (mc.screen != null || tune.equals(state.get("tuneBefore"))) {
                    return since < WAIT ? StepResult.pending() : stop(server, state, "„Speichern & schließen“ ändert die Drohne in der Hand nicht");
                }
                log.add("Konfigurator mit Drohne in der Haupthand (IN DER HAND), „" + state.get("saveLabel") + "“ speichert in die Drohne");
                state.put("tuned", tune);
                mc.player.getInventory().selected = 1;
                next(ctx, state, "template");
            }
            case "template" -> {
                if (since == 4) {
                    KeyMapping.click(InputConstants.getKey(UiClient.configuratorKey().saveString()));
                }
                if (!(mc.screen instanceof ConfiguratorScreen screen) || since < 16) {
                    return since < WAIT ? StepResult.pending() : stop(server, state, "Konfigurator ohne Drohne öffnet nicht");
                }
                if (screen.context().hasDrone()) {
                    return stop(server, state, "Konfigurator ohne Drohne in der Hand zeigt eine Drohne");
                }
                shot(mc, "2-konfigurator-vorlage");
                log.add("ohne Drohne in der Hand: Vorlage für neue Drohnen");
                screen.onClose();
                mc.player.getInventory().selected = 0;
                next(ctx, state, "bench-open");
            }
            case "bench-open" -> {
                if (since == 6) {
                    BlockPos bench = (BlockPos) state.get("bench");
                    server.execute(() -> openBench(server, bench));
                }
                if (!(mc.screen instanceof DroneWorkbenchScreen screen) || since < 20) {
                    return since < WAIT ? StepResult.pending() : stop(server, state, "Drohnen-Werkbank öffnet nicht");
                }
                click(mc, DroneWorkbenchMenu.HOTBAR_START, 0, ClickType.PICKUP);
                click(mc, DroneWorkbenchMenu.SALVAGE_SLOT, 0, ClickType.PICKUP);
                next(ctx, state, "salvage");
            }
            case "salvage" -> {
                if (!(mc.screen instanceof DroneWorkbenchScreen screen) || screen.getMenu().resultPreview().isEmpty() || since < 10) {
                    return since < WAIT ? StepResult.pending() : stop(server, state, "Drohne im Zerlege-Slot füllt die Werkbank nicht");
                }
                List<Button> buttons = (List<Button>) call(CLIENT, "buttons");
                if (buttons.stream().anyMatch(b -> b.visible && b.active)) {
                    return stop(server, state, "Stick-Knöpfe aktiv ohne Stick in der Zweithand");
                }
                shot(mc, "3-werkbank-zerlegt");
                AbstractWidget paint = labelled(screen, "propwash.paint.open");
                if (paint == null || !paint.visible || !paint.active) {
                    return stop(server, state, "Knopf „" + text("propwash.paint.open") + "“ fehlt in der Drohnen-Werkbank");
                }
                log.add("Drohne im Zerlege-Slot: Teile in den Slots, rechts die fertige Drohne");
                press(paint);
                next(ctx, state, "paint");
            }
            case "paint" -> {
                if (!(mc.screen instanceof PaintScreen screen) || since < 14) {
                    return since < WAIT ? StepResult.pending() : stop(server, state, "„Lackierung“ öffnet das Lackier-Fenster nicht");
                }
                AbstractWidget apply = labelled(screen, "propwash.paint.apply");
                AbstractWidget copy = labelled(screen, "propwash.paint.copy");
                if (apply == null || copy == null) {
                    return stop(server, state, "Lackier-Fenster ohne „" + text("propwash.paint.apply") + "“ oder „" + text("propwash.paint.copy") + "“");
                }
                shot(mc, "4-lackierung");
                mc.keyboardHandler.setClipboard("");
                press(copy);
                if (DronePaint.fromText(mc.keyboardHandler.getClipboard()).isEmpty()) {
                    return stop(server, state, "„" + text("propwash.paint.copy") + "“ legt keinen Lack-Code in die Zwischenablage");
                }
                log.add("„Lackierung“ mit „Übernehmen“ und „Kopieren“ (Lack-Code in der Zwischenablage)");
                screen.onClose();
                server.execute(() -> {
                    ServerPlayer player = serverPlayer(server);
                    if (player.containerMenu instanceof DroneWorkbenchMenu menu) {
                        state.put("painted", menu.applyPaint(player, FlashStickCheck.PLAN).toString());
                        menu.broadcastChanges();
                    }
                });
                next(ctx, state, "swap");
            }
            case "swap" -> {
                if (!(mc.screen instanceof DroneWorkbenchScreen) || !state.containsKey("painted") || since < 10) {
                    return since < WAIT ? StepResult.pending() : stop(server, state, "zurück in der Drohnen-Werkbank nicht lackiert: " + state.get("painted"));
                }
                if (mc.options.keySwapOffhand.getDefaultKey().getValue() != GLFW.GLFW_KEY_F) {
                    return stop(server, state, "Taste „Gegenstand mit Zweithand tauschen“ ist nicht F");
                }
                click(mc, DroneWorkbenchMenu.INV_START + STICK_SLOT - 9, Inventory.SLOT_OFFHAND, ClickType.SWAP);
                next(ctx, state, "buttons");
            }
            case "buttons" -> {
                List<Button> buttons = (List<Button>) call(CLIENT, "buttons");
                boolean ready = FlashSticks.isStick(mc.player.getOffhandItem()) && buttons.size() == 3 && buttons.get(0).visible && buttons.get(0).active
                        && !buttons.get(1).active && !buttons.get(2).active;
                if (!ready || since < 10) {
                    return since < WAIT ? StepResult.pending() : stop(server, state, "F bringt den Stick nicht in die Zweithand oder Knöpfe falsch");
                }
                List<String> labels = buttons.stream().map(b -> b.getMessage().getString()).toList();
                List<String> expected = List.of(text("propwash.flash_stick.button.save"), text("propwash.flash_stick.button.load"),
                        text("propwash.flash_stick.button.paste"));
                if (!labels.equals(expected)) {
                    return stop(server, state, "Knöpfe heißen " + labels);
                }
                if (mc.screen instanceof DroneWorkbenchScreen bench) {
                    AbstractWidget paint = labelled(bench, "propwash.paint.open");
                    for (Button b : buttons) {
                        if (paint != null && b.getX() < paint.getX() + paint.getWidth() && paint.getX() < b.getX() + b.getWidth()
                                && b.getY() < paint.getY() + paint.getHeight() && paint.getY() < b.getY() + b.getHeight()) {
                            return stop(server, state, "Stick-Knopf „" + b.getMessage().getString() + "“ verdeckt „" + text("propwash.paint.open") + "“");
                        }
                    }
                }
                shot(mc, "5-knoepfe");
                log.add("F legt den Stick in die Zweithand, rechts drei Knöpfe " + labels + ", nur „Auf Stick speichern“ aktiv");
                buttons.get(0).onPress();
                next(ctx, state, "saved");
            }
            case "saved" -> {
                FlashSetup setup = FlashSticks.setup(mc.player.getOffhandItem()).orElse(null);
                List<Button> buttons = (List<Button>) call(CLIENT, "buttons");
                if (setup == null || !buttons.get(1).active || !buttons.get(2).active) {
                    return since < WAIT ? StepResult.pending() : stop(server, state, "„Auf Stick speichern“ beschreibt den Stick nicht");
                }
                if (!setup.paint().equals(FlashStickCheck.PLAN)) {
                    return stop(server, state, "Stick mit falschem Lackierplan " + setup.paint());
                }
                state.put("setup", setup);
                shot(mc, "6-gespeichert");
                click(mc, DroneWorkbenchMenu.RESULT_SLOT, 0, ClickType.PICKUP);
                click(mc, DroneWorkbenchMenu.INV_START + OUT_SLOT - 9, 0, ClickType.PICKUP);
                next(ctx, state, "taken");
            }
            case "taken" -> {
                ItemStack out = mc.player.getInventory().getItem(OUT_SLOT);
                if (!DroneAssembly.isDrone(out) || since < 6) {
                    return since < WAIT ? StepResult.pending() : stop(server, state, "fertige Drohne rechts nicht entnehmbar");
                }
                if (!Objects.toString(out.get(CoreComponents.FLIGHT_TUNE.get())).equals(state.get("tuned"))) {
                    return stop(server, state, "entnommene Drohne ohne die Einstellungen aus dem Konfigurator");
                }
                FlashSetup setup = (FlashSetup) state.get("setup");
                log.add("„Auf Stick speichern“: " + setup.tune().values().size() + " Einstellungen, " + setup.paint().count()
                        + " Lack-Plätze; Drohne rechts entnommen, Einstellungen bleiben");
                click(mc, DroneWorkbenchMenu.INV_START + SECOND_SLOT - 9, 0, ClickType.PICKUP);
                click(mc, DroneWorkbenchMenu.SALVAGE_SLOT, 0, ClickType.PICKUP);
                next(ctx, state, "second");
            }
            case "second" -> {
                List<Button> buttons = (List<Button>) call(CLIENT, "buttons");
                if (!(mc.screen instanceof DroneWorkbenchScreen screen) || screen.getMenu().resultPreview().isEmpty() || !buttons.get(1).active
                        || since < 10) {
                    return since < WAIT ? StepResult.pending() : stop(server, state, "zweite Drohne: „Vom Stick laden“ nicht aktiv");
                }
                state.put("dyesBefore", dyes(mc));
                buttons.get(1).onPress();
                next(ctx, state, "loaded");
            }
            case "loaded" -> {
                if (since < 20) {
                    return StepResult.pending();
                }
                int used = (int) state.get("dyesBefore") - dyes(mc);
                if (used <= 0) {
                    return since < WAIT ? StepResult.pending() : stop(server, state, "„Vom Stick laden“ verbraucht keinen Farbstoff");
                }
                click(mc, DroneWorkbenchMenu.RESULT_SLOT, 0, ClickType.PICKUP);
                click(mc, DroneWorkbenchMenu.INV_START + OUT_SLOT + 1 - 9, 0, ClickType.PICKUP);
                state.put("used", used);
                next(ctx, state, "second-taken");
            }
            case "second-taken" -> {
                ItemStack out = mc.player.getInventory().getItem(OUT_SLOT + 1);
                if (!DroneAssembly.isDrone(out) || since < 6) {
                    return since < WAIT ? StepResult.pending() : stop(server, state, "zweite Drohne nicht entnehmbar");
                }
                if (!Objects.toString(out.get(CoreComponents.FLIGHT_TUNE.get())).equals(state.get("tuned"))) {
                    return stop(server, state, "„Vom Stick laden“ überträgt die Einstellungen nicht");
                }
                log.add("„Vom Stick laden“ auf eine zweite Drohne mit demselben Rahmen: Einstellungen übernommen, " + state.get("used")
                        + " Farbstoff verbraucht");
                mc.keyboardHandler.setClipboard(DronePaint.DEFAULT.toText());
                List<Button> buttons = (List<Button>) call(CLIENT, "buttons");
                buttons.get(2).onPress();
                next(ctx, state, "pasted");
            }
            case "pasted" -> {
                FlashSetup setup = FlashSticks.setup(mc.player.getOffhandItem()).orElse(null);
                if (setup == null || !setup.paint().equals(DronePaint.DEFAULT) || since < 6) {
                    return since < WAIT ? StepResult.pending() : stop(server, state, "„Lack-Code auf Stick“ ersetzt den Plan nicht");
                }
                shot(mc, "7-lack-code");
                log.add("„Lack-Code auf Stick“ ersetzt den Lackierplan auf dem beschriebenen Stick, Einstellungen bleiben (" + setup.tune().values().size() + ")");
                restore(server, state);
                ctx.log(String.join("; ", log));
                return StepResult.pass();
            }
            default -> {
                return stop(server, state, "unbekannter Schritt " + stage(state));
            }
        }
        return StepResult.pending();
    }

    private static int dyes(Minecraft mc) {
        int count = 0;
        Inventory inventory = mc.player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            if (BuiltInRegistries.ITEM.getKey(inventory.getItem(i).getItem()).getPath().endsWith("_dye")) {
                count += inventory.getItem(i).getCount();
            }
        }
        return count;
    }
}
