package de.lardtom.propwash.dev.client;

import com.mojang.blaze3d.platform.Window;
import de.lardtom.propwash.content.ContentBlocks;
import de.lardtom.propwash.dev.SelfTest;
import de.lardtom.propwash.guide.client.GuideOpener;
import de.lardtom.propwash.platform.Services;
import de.lardtom.propwash.ui.client.config.ConfigTabs;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

public final class CompareShots {
    private static final int TARGET_WIDTH = 1920;
    private static final int TARGET_HEIGHT = 1080;
    private static final int GUI_SCALE = 3;
    private static final int SETTLE = 30;
    private static final List<String> VIEWS = List.of("overview", "osd", "receiver", "configuration", "world_rules", "workbench", "school");
    private static int[] savedWindow;
    private static String savedLanguage;

    private CompareShots() {
    }

    public static void register() {
        SelfTest.step("gui: Vergleich – Fenster 1920x1080, GUI-Skala 3", 80, CompareShots::resize);
        SelfTest.step("gui: Vergleich – Sprache Englisch", 400, ctx -> language(ctx, "en_us"));
        SelfTest.step("gui: Vergleich – Ansichten Englisch", VIEWS.size() * (SETTLE + 10) + 40, ctx -> views(ctx, "en"));
        SelfTest.step("gui: Vergleich – OSD im Flug Englisch", 400, ctx -> OsdSelfTests.flight(ctx, "cmp_osd_flight_en.png"));
        SelfTest.step("gui: Vergleich – Sprache Deutsch", 400, ctx -> language(ctx, "de_de"));
        SelfTest.step("gui: Vergleich – Ansichten Deutsch", VIEWS.size() * (SETTLE + 10) + 40, ctx -> views(ctx, "de"));
        SelfTest.step("gui: Vergleich – Sprache zurück", 400, CompareShots::restoreLanguage);
        SelfTest.step("gui: Vergleich – Fenster zurück", 5, CompareShots::restoreWindow);
    }

    private static SelfTest.StepResult resize(SelfTest.StepContext ctx) {
        Minecraft mc = Minecraft.getInstance();
        Window window = mc.getWindow();
        if (ctx.tick() == 0) {
            float density = Math.max(1.0F, (float) window.getWidth() / Math.max(1, window.getScreenWidth()));
            savedWindow = new int[]{window.getScreenWidth(), window.getScreenHeight(), mc.options.guiScale().get()};
            window.setWindowed(Math.round(TARGET_WIDTH / density), Math.round(TARGET_HEIGHT / density));
            return SelfTest.StepResult.pending();
        }
        boolean sized = window.getWidth() >= TARGET_WIDTH && window.getHeight() >= TARGET_HEIGHT;
        if (!sized && ctx.tick() < 60) {
            return SelfTest.StepResult.pending();
        }
        mc.options.guiScale().set(GUI_SCALE);
        mc.resizeDisplay();
        ctx.log("Fenster " + window.getWidth() + "x" + window.getHeight() + ", GUI " + window.getGuiScaledWidth() + "x" + window.getGuiScaledHeight());
        return SelfTest.StepResult.pass();
    }

    private static SelfTest.StepResult restoreWindow(SelfTest.StepContext ctx) {
        Minecraft mc = Minecraft.getInstance();
        if (savedWindow != null) {
            mc.options.guiScale().set(savedWindow[2]);
            mc.getWindow().setWindowed(savedWindow[0], savedWindow[1]);
            mc.resizeDisplay();
            savedWindow = null;
        }
        return SelfTest.StepResult.pass();
    }

    private static SelfTest.StepResult language(SelfTest.StepContext ctx, String code) {
        Minecraft mc = Minecraft.getInstance();
        Map<String, Object> state = ctx.state();
        if (!state.containsKey("reload")) {
            String current = mc.getLanguageManager().getSelected();
            if (savedLanguage == null) {
                savedLanguage = current;
            }
            if (code.equals(current)) {
                return SelfTest.StepResult.pass();
            }
            mc.setScreen(null);
            mc.getLanguageManager().setSelected(code);
            mc.options.languageCode = code;
            state.put("reload", mc.reloadResourcePacks());
            return SelfTest.StepResult.pending();
        }
        CompletableFuture<?> reload = (CompletableFuture<?>) state.get("reload");
        if (!reload.isDone() || mc.getOverlay() != null) {
            return SelfTest.StepResult.pending();
        }
        return reload.isCompletedExceptionally() ? SelfTest.StepResult.fail("Sprache " + code) : SelfTest.StepResult.pass();
    }

    private static SelfTest.StepResult restoreLanguage(SelfTest.StepContext ctx) {
        if (savedLanguage == null) {
            return SelfTest.StepResult.pass();
        }
        SelfTest.StepResult result = language(ctx, savedLanguage);
        if (result.status() != SelfTest.Status.PENDING) {
            savedLanguage = null;
        }
        return result;
    }

    private static SelfTest.StepResult views(SelfTest.StepContext ctx, String lang) {
        Minecraft mc = Minecraft.getInstance();
        int slot = SETTLE + 10;
        int index = ctx.tick() / slot;
        if (index >= VIEWS.size()) {
            close(mc);
            return SelfTest.StepResult.pass();
        }
        String view = VIEWS.get(index);
        int local = ctx.tick() % slot;
        if (local == 0) {
            close(mc);
            parkMouse(mc);
            clearOverlays(mc);
            String problem = open(ctx, mc, view);
            if (problem != null) {
                return SelfTest.StepResult.fail(view + ": " + problem);
            }
            return SelfTest.StepResult.pending();
        }
        if (local == 2) {
            parkMouse(mc);
        }
        if (local == SETTLE) {
            if (mc.screen == null) {
                return SelfTest.StepResult.fail(view + ": kein Fenster offen");
            }
            Screenshot.grab(Services.PLATFORM.getGameDir().toFile(), "cmp_" + view + "_" + lang + ".png", mc.getMainRenderTarget(), message -> {
            });
            ctx.log(view + " " + lang + ": " + mc.screen.getClass().getSimpleName());
        }
        return SelfTest.StepResult.pending();
    }

    private static String open(SelfTest.StepContext ctx, Minecraft mc, String view) {
        switch (view) {
            case "workbench" -> {
                MinecraftServer server = ctx.server();
                if (server == null || mc.player == null) {
                    return "kein Server";
                }
                ServerPlayer player = server.getPlayerList().getPlayer(mc.player.getUUID());
                if (player == null) {
                    return "kein Spieler";
                }
                ServerLevel level = player.serverLevel();
                BlockPos pos = player.blockPosition().above(3);
                BlockState state = ContentBlocks.DRONE_WORKBENCH.block().get().defaultBlockState();
                server.execute(() -> {
                    level.setBlockAndUpdate(pos, state);
                    MenuProvider provider = state.getMenuProvider(level, pos);
                    if (provider != null) {
                        player.openMenu(provider);
                    }
                });
            }
            case "school" -> GuideOpener.openIndex(null, ItemStack.EMPTY);
            default -> ConfigTabs.open(null, view);
        }
        return null;
    }

    private static void close(Minecraft mc) {
        if (mc.player != null && mc.player.containerMenu != mc.player.inventoryMenu) {
            mc.player.closeContainer();
        }
        mc.setScreen(null);
    }

    private static void parkMouse(Minecraft mc) {
        ((de.lardtom.propwash.mixin.dev.client.MouseHandlerInvoker) mc.mouseHandler).propwash$onMove(mc.getWindow().getWindow(), 1.0, 1.0);
    }

    private static void clearOverlays(Minecraft mc) {
        mc.gui.getChat().clearMessages(false);
        mc.gui.setOverlayMessage(Component.empty(), false);
        mc.gui.clear();
        mc.getToasts().clear();
    }
}
