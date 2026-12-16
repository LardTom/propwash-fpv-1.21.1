package de.lardtom.propwash.dev.client;

import de.lardtom.propwash.Constants;
import de.lardtom.propwash.bp.gui.HudLayers;
import de.lardtom.propwash.dev.SelfTest;
import de.lardtom.propwash.platform.Services;
import de.lardtom.propwash.registry.client.HudVisibility;
import de.lardtom.propwash.registry.client.VanillaHudLayer;
import de.lardtom.propwash.ui.client.theme.ThemeStats;
import net.minecraft.client.Minecraft;
import net.minecraft.server.MinecraftServer;
import net.minecraft.client.Screenshot;
import org.spongepowered.asm.mixin.MixinEnvironment;

import com.mojang.brigadier.ParseResults;
import net.minecraft.commands.CommandSourceStack;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

public final class GuiSelfTests {
    private static final List<ThemeStats.Kind> THEMED = List.of(ThemeStats.Kind.BUTTON, ThemeStats.Kind.CHECKBOX, ThemeStats.Kind.CYCLE,
            ThemeStats.Kind.EDIT_BOX, ThemeStats.Kind.SLIDER);

    private static final AtomicInteger WITH_HUD = new AtomicInteger();
    private static final AtomicInteger ALWAYS = new AtomicInteger();
    private static final AtomicInteger CROSSHAIR_ASKED = new AtomicInteger();
    private static volatile boolean hudProbe;

    private GuiSelfTests() {
    }

    private static final String PW3 = "PW3-EHLnypnqZNwoVbqH8KmXnE0rHpxeoX61bTFAAgbGT9IqeYDYwBEsQdbq2w4mpfZOJElgDYhkSUbolwBCgEnfqIm8v";

    public static void register() {
        SelfTest.step("gui: Flugschul-Training – Fenster öffnen, im FPV-Flug setzt Lektion straight den Kurs, HUD und Welt-Markierungen, Bildschirmfotos", 1200, ctx -> {
            Minecraft minecraft = Minecraft.getInstance();
            MinecraftServer server = ctx.server();
            de.lardtom.propwash.guide.client.training.TrainingSession training = de.lardtom.propwash.guide.client.training.TrainingSession.INSTANCE;
            Map<String, Object> state = ctx.state();
            if (server == null || minecraft.player == null) {
                return SelfTest.StepResult.fail("kein Server oder Spieler");
            }
            if (ctx.tick() == 0) {
                de.lardtom.propwash.guide.client.GuideOpener.openTraining(null);
                return SelfTest.StepResult.pending();
            }
            if (ctx.tick() < 20) {
                return SelfTest.StepResult.pending();
            }
            if (ctx.tick() == 20) {
                if (!(minecraft.screen instanceof de.lardtom.propwash.guide.client.training.TrainingScreen)) {
                    return SelfTest.StepResult.fail("Trainings-Fenster nicht offen: " + minecraft.screen);
                }
                Screenshot.grab(Services.PLATFORM.getGameDir().toFile(), "propwash-training-screen.png", minecraft.getMainRenderTarget(), message -> {
                });
                minecraft.setScreen(null);
                server.execute(() -> OsdSelfTests.start(server, state));
                return SelfTest.StepResult.pending();
            }
            de.lardtom.propwash.drone.client.PilotSession session = de.lardtom.propwash.drone.client.PilotSession.INSTANCE;
            Object id = state.get("drone");
            if (id instanceof String problem) {
                return OsdSelfTests.finish(server, state, SelfTest.StepResult.fail(problem));
            }
            if (!(id instanceof Integer) || !session.isActive() || !session.isFpv()) {
                return ctx.tick() > 400 ? OsdSelfTests.finish(server, state, SelfTest.StepResult.fail("FPV startet nicht")) : SelfTest.StepResult.pending();
            }
            if (training.lesson() == null) {
                training.select(de.lardtom.propwash.guide.training.Curriculum.lesson("straight"));
                return SelfTest.StepResult.pending();
            }
            if (training.phase() != de.lardtom.propwash.guide.client.training.TrainingSession.Phase.ACTIVE || training.course() == null) {
                if (ctx.tick() > 1100) {
                    String phase = training.phase() + " " + training.placement();
                    training.stop();
                    return OsdSelfTests.finish(server, state, SelfTest.StepResult.fail("Kurs nicht gesetzt: " + phase));
                }
                return SelfTest.StepResult.pending();
            }
            Integer ready = (Integer) state.computeIfAbsent("ready", k -> ctx.tick());
            if (ctx.tick() < ready + 40) {
                return SelfTest.StepResult.pending();
            }
            long frames = training.frames();
            Screenshot.grab(Services.PLATFORM.getGameDir().toFile(), "propwash-training-course.png", minecraft.getMainRenderTarget(), message -> {
            });
            training.stop();
            ctx.log("Kurs gesetzt, " + frames + " Trainings-Frames");
            return OsdSelfTests.finish(server, state, frames > 0 ? SelfTest.StepResult.pass() : SelfTest.StepResult.fail("Training zählt keine Frames"));
        });
        SelfTest.step("gui: Creative-Editor – mit Kreativ-Drohne im K-Menü, im Kreativmodus änderbar, im Überleben nur lesbar", 200, ctx -> {
            Minecraft minecraft = Minecraft.getInstance();
            MinecraftServer server = ctx.server();
            if (server == null || minecraft.player == null) {
                return SelfTest.StepResult.fail("kein Server oder Spieler");
            }
            Map<String, Object> state = ctx.state();
            if (ctx.tick() == 0) {
                server.execute(() -> {
                    net.minecraft.server.level.ServerPlayer player = server.getPlayerList().getPlayers().get(0);
                    player.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
                    net.minecraft.world.item.ItemStack drone = new net.minecraft.world.item.ItemStack(de.lardtom.propwash.drone.DroneModule.DRONE_ITEM.get());
                    drone.set(de.lardtom.propwash.core.CoreComponents.DRONE_BUILD.get(), new de.lardtom.propwash.build.DroneBuild(
                            de.lardtom.propwash.build.FrameType.FREESTYLE_5, de.lardtom.propwash.build.StackType.CREATIVE_FC,
                            de.lardtom.propwash.build.MotorType.M2207_1750, de.lardtom.propwash.build.PropType.P51_3B,
                            de.lardtom.propwash.build.VideoType.DIGITAL_HD, de.lardtom.propwash.build.BatteryType.B6S_1300));
                    state.put("previous", player.getMainHandItem().copy());
                    player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, drone);
                });
                return SelfTest.StepResult.pending();
            }
            if (ctx.tick() == 20) {
                de.lardtom.propwash.ui.client.config.ConfigTabs.open(null, de.lardtom.propwash.creative.client.CreativeEditorTab.ID);
                return SelfTest.StepResult.pending();
            }
            if (ctx.tick() == 40) {
                if (!(minecraft.screen instanceof de.lardtom.propwash.ui.client.ConfiguratorScreen screen)) {
                    return restoreCreative(server, state, SelfTest.StepResult.fail("Konfigurator nicht offen: " + minecraft.screen));
                }
                de.lardtom.propwash.ui.client.config.ConfigTab tab = screen.activeTab();
                if (tab == null || !de.lardtom.propwash.creative.client.CreativeEditorTab.ID.equals(tab.id())) {
                    return restoreCreative(server, state, SelfTest.StepResult.fail("Creative-Tab nicht aktiv: " + (tab == null ? null : tab.id())));
                }
                if (!de.lardtom.propwash.creative.client.CreativeEditorTab.editable()) {
                    return restoreCreative(server, state, SelfTest.StepResult.fail("im Kreativmodus nicht änderbar"));
                }
                Screenshot.grab(Services.PLATFORM.getGameDir().toFile(), "propwash-creative-editor.png", minecraft.getMainRenderTarget(), message -> {
                });
                server.execute(() -> server.getPlayerList().getPlayers().get(0).setGameMode(net.minecraft.world.level.GameType.SURVIVAL));
                return SelfTest.StepResult.pending();
            }
            if (ctx.tick() == 70) {
                boolean editable = de.lardtom.propwash.creative.client.CreativeEditorTab.editable();
                minecraft.setScreen(null);
                return restoreCreative(server, state, editable ? SelfTest.StepResult.fail("im Überlebensmodus änderbar")
                        : SelfTest.StepResult.pass());
            }
            return SelfTest.StepResult.pending();
        });
        SelfTest.step("gui: Flugschule – Index öffnen, Szenen in 3D abspielen (PipRenderer), Bildschirmfotos", 300, ctx -> {
            Minecraft minecraft = Minecraft.getInstance();
            Map<String, Object> state = ctx.state();
            if (ctx.tick() == 0) {
                de.lardtom.propwash.guide.GuideScenes.bootstrap();
                de.lardtom.propwash.guide.client.GuideOpener.openIndex(null, net.minecraft.world.item.ItemStack.EMPTY);
                return SelfTest.StepResult.pending();
            }
            if (ctx.tick() == 20) {
                if (!(minecraft.screen instanceof de.lardtom.propwash.guide.client.screen.SceneIndexScreen)) {
                    return SelfTest.StepResult.fail("Flugschul-Index nicht offen: " + minecraft.screen);
                }
                Screenshot.grab(Services.PLATFORM.getGameDir().toFile(), "propwash-guide-index.png", minecraft.getMainRenderTarget(), message -> {
                });
                state.put("frames", de.lardtom.propwash.guide.client.render.SceneRenderer.renderedFrames());
                de.lardtom.propwash.guide.scene.Scene scene = de.lardtom.propwash.guide.GuideScenes.byId(de.lardtom.propwash.guide.scenes.DroneBuildScene.ID);
                if (scene == null) {
                    return SelfTest.StepResult.fail("Szene drone_build fehlt");
                }
                de.lardtom.propwash.guide.client.GuideOpener.openScene(scene, null);
                return SelfTest.StepResult.pending();
            }
            if (ctx.tick() == 120) {
                de.lardtom.propwash.guide.scene.Scene race = de.lardtom.propwash.guide.GuideScenes.byId(de.lardtom.propwash.guide.scenes.RaceScene.ID);
                if (!(minecraft.screen instanceof de.lardtom.propwash.guide.client.screen.SceneScreen)) {
                    return SelfTest.StepResult.fail("Szene nicht offen: " + minecraft.screen);
                }
                Screenshot.grab(Services.PLATFORM.getGameDir().toFile(), "propwash-guide-scene-build.png", minecraft.getMainRenderTarget(), message -> {
                });
                if (race != null) {
                    de.lardtom.propwash.guide.client.GuideOpener.openScene(race, null);
                }
                return SelfTest.StepResult.pending();
            }
            if (ctx.tick() == 260) {
                Screenshot.grab(Services.PLATFORM.getGameDir().toFile(), "propwash-guide-scene-race.png", minecraft.getMainRenderTarget(), message -> {
                });
                long frames = de.lardtom.propwash.guide.client.render.SceneRenderer.renderedFrames() - (Long) state.get("frames");
                long failed = de.lardtom.propwash.guide.client.render.SceneRenderer.failedDrawables();
                minecraft.setScreen(null);
                ctx.log("3D-Bilder " + frames + ", fehlgeschlagene Elemente " + failed);
                if (frames <= 0) {
                    return SelfTest.StepResult.fail("keine 3D-Szene gezeichnet");
                }
                return failed == 0 ? SelfTest.StepResult.pass() : SelfTest.StepResult.fail(failed + " Szenen-Elemente nicht gezeichnet");
            }
            return SelfTest.StepResult.pending();
        });
        OsdSelfTests.register();
        CompareShots.register();
        FontReloadSelfTests.register();
        SelfTest.step("gui: Service-Fenster, Zubehör-Fenster und RX-Fenster öffnen", 200, ctx -> {
            Minecraft minecraft = Minecraft.getInstance();
            if (ctx.server() == null || minecraft.player == null) {
                return SelfTest.StepResult.fail("kein Server oder Spieler");
            }
            Map<String, Object> state = ctx.state();
            int tick = ctx.tick();
            if (tick == 0) {
                net.minecraft.server.MinecraftServer server = ctx.server();
                java.util.UUID uuid = minecraft.player.getUUID();
                server.execute(() -> {
                    net.minecraft.server.level.ServerPlayer player = server.getPlayerList().getPlayer(uuid);
                    if (player == null) {
                        state.put("error", "Spieler nicht auf dem Server");
                        return;
                    }
                    net.minecraft.server.level.ServerLevel level = player.serverLevel();
                    de.lardtom.propwash.drone.QuadcopterEntity drone = de.lardtom.propwash.drone.DroneModule.DRONE.get().create(level);
                    if (drone == null) {
                        state.put("error", "Drohne nicht erzeugt");
                        return;
                    }
                    drone.moveTo(player.getX() + 2.0, player.getY() + 0.5, player.getZ(), 0.0F, 0.0F);
                    drone.setBuild(de.lardtom.propwash.build.DroneBuild.FREESTYLE.withAccessory(de.lardtom.propwash.build.AccessoryType.byId(
                            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("mobdefense", "dispenser_mount")).orElseThrow()));
                    level.addFreshEntity(drone);
                    state.put("drone", drone);
                    de.lardtom.propwash.platform.Services.PLATFORM.openMenu(player, new net.minecraft.world.SimpleMenuProvider(
                            (containerId, inventory, p) -> new de.lardtom.propwash.drone.DroneServiceMenu(containerId, inventory, drone),
                            de.lardtom.propwash.drone.DroneServiceMenu.TITLE), net.minecraft.network.codec.ByteBufCodecs.VAR_INT, drone.getId());
                });
                return SelfTest.StepResult.pending();
            }
            if (state.containsKey("error")) {
                return SelfTest.StepResult.fail((String) state.get("error"));
            }
            if (tick == 40) {
                if (!(minecraft.screen instanceof de.lardtom.propwash.drone.client.DroneServiceScreen)) {
                    return SelfTest.StepResult.fail("Service-Fenster nicht offen: " + minecraft.screen);
                }
                Screenshot.grab(Services.PLATFORM.getGameDir().toFile(), "propwash-service.png", minecraft.getMainRenderTarget(), message -> {
                });
                minecraft.player.closeContainer();
                net.minecraft.server.MinecraftServer server = ctx.server();
                java.util.UUID uuid = minecraft.player.getUUID();
                server.execute(() -> {
                    net.minecraft.server.level.ServerPlayer player = server.getPlayerList().getPlayer(uuid);
                    Object drone = state.get("drone");
                    if (player != null && drone instanceof de.lardtom.propwash.drone.QuadcopterEntity quad) {
                        state.put("accessory", de.lardtom.propwash.accessory.AccessoryModule.openMenu(player, quad));
                    }
                });
                return SelfTest.StepResult.pending();
            }
            if (tick == 80) {
                boolean opened = Boolean.TRUE.equals(state.get("accessory"));
                if (!opened || !(minecraft.screen instanceof de.lardtom.propwash.accessory.client.AccessoryScreen)) {
                    return SelfTest.StepResult.fail("Zubehör-Fenster nicht offen (openMenu " + opened + "): " + minecraft.screen);
                }
                Screenshot.grab(Services.PLATFORM.getGameDir().toFile(), "propwash-accessory.png", minecraft.getMainRenderTarget(), message -> {
                });
                state.put("accessoryShown", opened);
                if (minecraft.player.containerMenu != minecraft.player.inventoryMenu) {
                    minecraft.player.closeContainer();
                }
                net.minecraft.core.BlockPos rxPos = minecraft.player.blockPosition().east(2);
                state.put("rxPos", rxPos);
                net.minecraft.server.MinecraftServer server = ctx.server();
                server.execute(() -> server.overworld().setBlockAndUpdate(rxPos,
                        de.lardtom.propwash.rx.RxModule.RX_BLOCK.block().get().defaultBlockState()));
                return SelfTest.StepResult.pending();
            }
            if (tick == 95) {
                minecraft.setScreen(new de.lardtom.propwash.rx.client.RxScreen((net.minecraft.core.BlockPos) state.get("rxPos"), false));
                return SelfTest.StepResult.pending();
            }
            if (tick == 115) {
                if (!(minecraft.screen instanceof de.lardtom.propwash.rx.client.RxScreen)) {
                    return SelfTest.StepResult.fail("RX-Fenster nicht offen: " + minecraft.screen);
                }
                Screenshot.grab(Services.PLATFORM.getGameDir().toFile(), "propwash-rx.png", minecraft.getMainRenderTarget(), message -> {
                });
                minecraft.setScreen(null);
                Object drone = state.get("drone");
                net.minecraft.server.MinecraftServer server = ctx.server();
                server.execute(() -> {
                    if (drone instanceof de.lardtom.propwash.drone.QuadcopterEntity quad) {
                        quad.discard();
                    }
                });
                ctx.log("Service und RX offen; Zubehör " + (Boolean.TRUE.equals(state.get("accessoryShown")) ? "offen" : "ohne Zubehör nicht angeboten"));
                return SelfTest.StepResult.pass();
            }
            return SelfTest.StepResult.pending();
        });
        SelfTest.step("gui: K-Menü – alle Tabs öffnen und zeichnen, Bildschirmfoto Empfänger-Tab", 400, ctx -> {
            Minecraft minecraft = Minecraft.getInstance();
            Map<String, Object> state = ctx.state();
            @SuppressWarnings("unchecked")
            java.util.List<String> ids = (java.util.List<String>) state.computeIfAbsent("ids", k -> {
                java.util.List<String> list = new java.util.ArrayList<>();
                for (de.lardtom.propwash.ui.client.config.ConfigTab tab : de.lardtom.propwash.ui.client.config.ConfigTabs.create()) {
                    list.add(tab.id());
                }
                return list;
            });
            int index = ctx.tick() / 8;
            if (index >= ids.size()) {
                minecraft.setScreen(null);
                ctx.log(ids.size() + " Tabs: " + String.join(", ", ids));
                return ids.contains(de.lardtom.propwash.input.client.screen.ReceiverTab.ID) ? SelfTest.StepResult.pass()
                        : SelfTest.StepResult.fail("Empfänger-Tab fehlt: " + ids);
            }
            String id = ids.get(index);
            if (ctx.tick() % 8 == 0) {
                de.lardtom.propwash.ui.client.config.ConfigTabs.open(null, id);
                return SelfTest.StepResult.pending();
            }
            if (ctx.tick() % 8 == 6) {
                if (!(minecraft.screen instanceof de.lardtom.propwash.ui.client.ConfiguratorScreen)) {
                    return SelfTest.StepResult.fail("Tab " + id + ": Konfigurator nicht offen (" + minecraft.screen + ")");
                }
                if (de.lardtom.propwash.input.client.screen.ReceiverTab.ID.equals(id) || "world_rules".equals(id) || "osd".equals(id) || "configuration".equals(id)) {
                    Screenshot.grab(Services.PLATFORM.getGameDir().toFile(), "propwash-tab-" + id + ".png", minecraft.getMainRenderTarget(), message -> {
                    });
                }
            }
            return SelfTest.StepResult.pending();
        });
        SelfTest.step("gui: Werkbank öffnet über ihr Menü (ShimContainerScreen, 3D-Vorschau), Bildschirmfoto", 80, ctx -> {
            Minecraft minecraft = Minecraft.getInstance();
            if (ctx.server() == null || minecraft.player == null) {
                return SelfTest.StepResult.fail("kein Server oder Spieler");
            }
            if (ctx.tick() == 0) {
                net.minecraft.server.level.ServerPlayer player = ctx.server().getPlayerList().getPlayer(minecraft.player.getUUID());
                if (player == null) {
                    return SelfTest.StepResult.fail("Spieler nicht auf dem Server");
                }
                net.minecraft.server.level.ServerLevel level = player.serverLevel();
                net.minecraft.core.BlockPos pos = player.blockPosition().above(3);
                net.minecraft.world.level.block.state.BlockState state = de.lardtom.propwash.content.ContentBlocks.DRONE_WORKBENCH.block().get().defaultBlockState();
                level.setBlockAndUpdate(pos, state);
                net.minecraft.world.MenuProvider provider = state.getMenuProvider(level, pos);
                if (provider == null) {
                    return SelfTest.StepResult.fail("Werkbank ohne Menü");
                }
                player.openMenu(provider);
                return SelfTest.StepResult.pending();
            }
            if (ctx.tick() < 30) {
                return SelfTest.StepResult.pending();
            }
            if (!(minecraft.screen instanceof de.lardtom.propwash.content.client.DroneWorkbenchScreen)) {
                return SelfTest.StepResult.fail("Werkbank-Fenster nicht offen: " + minecraft.screen);
            }
            Screenshot.grab(Services.PLATFORM.getGameDir().toFile(), "propwash-workbench.png", minecraft.getMainRenderTarget(), message -> {
            });
            minecraft.player.closeContainer();
            return SelfTest.StepResult.pass();
        });
        SelfTest.step("gui: Konfigurator (K-Menü) öffnet mit Tabs, Bildschirmfoto", 80, ctx -> {
            Minecraft minecraft = Minecraft.getInstance();
            if (ctx.tick() == 0) {
                de.lardtom.propwash.ui.client.config.ConfigTabs.open(null, null);
                return SelfTest.StepResult.pending();
            }
            if (ctx.tick() < 20) {
                return SelfTest.StepResult.pending();
            }
            if (!(minecraft.screen instanceof de.lardtom.propwash.ui.client.ConfiguratorScreen screen)) {
                return SelfTest.StepResult.fail("Konfigurator nicht offen: " + minecraft.screen);
            }
            Screenshot.grab(Services.PLATFORM.getGameDir().toFile(), "propwash-configurator.png", minecraft.getMainRenderTarget(), message -> {
            });
            ctx.log("offen: " + screen.getClass().getSimpleName() + ", " + screen.children().size() + " Elemente");
            minecraft.setScreen(null);
            return SelfTest.StepResult.pass();
        });
        SelfTest.step("share: eingefügter PW3-Code im Chat und in /propwash share stürzt nicht ab, Befehle unbekannt", 40, ctx -> {
            Minecraft minecraft = Minecraft.getInstance();
            if (ctx.server() == null || minecraft.player == null) {
                return SelfTest.StepResult.fail("kein Server oder Spieler");
            }
            if (ctx.tick() == 0) {
                minecraft.player.connection.sendChat(PW3);
                minecraft.player.connection.sendCommand("propwash share import " + PW3);
                return SelfTest.StepResult.pending();
            }
            if (ctx.tick() < 20) {
                return SelfTest.StepResult.pending();
            }
            CommandSourceStack source = ctx.server().createCommandSourceStack();
            for (String command : new String[]{"propwash share import " + PW3, "propwash share export", "propwash webexport"}) {
                ParseResults<CommandSourceStack> parsed = ctx.server().getCommands().getDispatcher().parse(command, source);
                if (!parsed.getReader().canRead() && parsed.getExceptions().isEmpty()) {
                    return SelfTest.StepResult.fail("Befehl ist bekannt: /" + command);
                }
            }
            if (ctx.server().getCommands().getDispatcher().getRoot().getChild("propwash") == null) {
                return SelfTest.StepResult.fail("/propwash fehlt ganz");
            }
            ctx.log("Chat und /propwash share mit PW3-Code ohne Absturz; share und webexport unbekannt");
            return SelfTest.StepResult.pass();
        });
        HudLayers.register(Constants.id("selftest_hud"), (g, dt) -> {
            if (hudProbe) {
                WITH_HUD.incrementAndGet();
                g.fill(2, 2, 6, 6, 0xFFFFB000);
            }
        }, HudVisibility.WITH_HUD);
        HudLayers.register(Constants.id("selftest_hud_always"), (g, dt) -> {
            if (hudProbe) {
                ALWAYS.incrementAndGet();
            }
        }, HudVisibility.ALWAYS);
        HudLayers.hide(VanillaHudLayer.CROSSHAIR, () -> {
            if (!hudProbe) {
                return false;
            }
            CROSSHAIR_ASKED.incrementAndGet();
            return true;
        });
        SelfTest.step("gui: HUD-Ebenen zeichnen über die Fassade, Vanilla-Fadenkreuz ausblendbar", 100, ctx -> {
            if (ctx.tick() == 0) {
                Minecraft.getInstance().setScreen(null);
                WITH_HUD.set(0);
                ALWAYS.set(0);
                CROSSHAIR_ASKED.set(0);
                hudProbe = true;
                return SelfTest.StepResult.pending();
            }
            if (WITH_HUD.get() > 0 && ALWAYS.get() > 0 && CROSSHAIR_ASKED.get() > 0) {
                hudProbe = false;
                ctx.log("Ebenen mit HUD " + WITH_HUD.get() + ", immer " + ALWAYS.get() + ", Fadenkreuz gefragt " + CROSSHAIR_ASKED.get());
                return SelfTest.StepResult.pass();
            }
            if (ctx.tick() >= 99) {
                hudProbe = false;
                return SelfTest.StepResult.fail("mit HUD " + WITH_HUD.get() + ", immer " + ALWAYS.get() + ", Fadenkreuz " + CROSSHAIR_ASKED.get());
            }
            return SelfTest.StepResult.pending();
        });
        SelfTest.step("mixin: alle Mixins angewendet (Audit)", 5, ctx -> {
            try {
                MixinEnvironment.getCurrentEnvironment().audit();
            } catch (Throwable t) {
                return SelfTest.StepResult.fail("Mixin-Audit: " + t);
            }
            return SelfTest.StepResult.pass();
        });
        SelfTest.step("gui: Theme zeichnet Vanilla-Widgets im Propwash-Fenster über die Fassade", 60, ctx -> {
            Minecraft minecraft = Minecraft.getInstance();
            Map<String, Object> state = ctx.state();
            if (ctx.tick() == 0) {
                Map<ThemeStats.Kind, long[]> before = new EnumMap<>(ThemeStats.Kind.class);
                for (ThemeStats.Kind kind : THEMED) {
                    before.put(kind, new long[]{ThemeStats.themedCount(kind), ThemeStats.vanillaCount(kind)});
                }
                state.put("before", before);
                minecraft.setScreen(new ThemeProbeScreen());
                return SelfTest.StepResult.pending();
            }
            if (ctx.tick() < 10) {
                return SelfTest.StepResult.pending();
            }
            if (!(minecraft.screen instanceof ThemeProbeScreen)) {
                return SelfTest.StepResult.fail("Testfenster nicht offen: " + minecraft.screen);
            }
            @SuppressWarnings("unchecked")
            Map<ThemeStats.Kind, long[]> before = (Map<ThemeStats.Kind, long[]>) state.get("before");
            StringBuilder counts = new StringBuilder();
            for (ThemeStats.Kind kind : THEMED) {
                long themed = ThemeStats.themedCount(kind) - before.get(kind)[0];
                long vanilla = ThemeStats.vanillaCount(kind) - before.get(kind)[1];
                counts.append(kind).append(' ').append(themed).append('/').append(vanilla).append(' ');
                if (themed == 0 || vanilla != 0) {
                    minecraft.setScreen(null);
                    return SelfTest.StepResult.fail("Theme greift nicht für " + kind + " (themed/vanilla " + themed + "/" + vanilla + ")");
                }
            }
            ThemeProbeScreen probe = (ThemeProbeScreen) minecraft.screen;
            int cx = probe.width / 2 + 2 + 49;
            probe.mouseClicked(cx, 40 + 144 + 10, 0);
            probe.mouseReleased(cx, 40 + 144 + 10, 0);
            probe.keyPressed(com.mojang.blaze3d.platform.InputConstants.KEY_TAB, 0, 0);
            if (probe.pressed != 1) {
                minecraft.setScreen(null);
                return SelfTest.StepResult.fail("Shim-Knopf nicht ausgelöst: " + probe.pressed);
            }
            Screenshot.grab(Services.PLATFORM.getGameDir().toFile(), "propwash-theme-probe.png", minecraft.getMainRenderTarget(), message -> {
            });
            minecraft.setScreen(null);
            ctx.log(counts.toString().trim());
            return SelfTest.StepResult.pass();
        });
    }

    private static SelfTest.StepResult restoreCreative(MinecraftServer server, Map<String, Object> state, SelfTest.StepResult result) {
        Object previous = state.get("previous");
        server.execute(() -> {
            net.minecraft.server.level.ServerPlayer player = server.getPlayerList().getPlayers().get(0);
            player.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
            if (previous instanceof net.minecraft.world.item.ItemStack stack) {
                player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, stack);
            }
        });
        return result;
    }
}
