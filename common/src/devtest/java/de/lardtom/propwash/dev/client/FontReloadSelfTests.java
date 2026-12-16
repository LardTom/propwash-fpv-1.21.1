package de.lardtom.propwash.dev.client;

import com.mojang.blaze3d.vertex.PoseStack;
import de.lardtom.propwash.dev.SelfTest;
import de.lardtom.propwash.mixin.dev.client.FontManagerAccessor;
import de.lardtom.propwash.mixin.dev.client.MinecraftFontAccessor;
import de.lardtom.propwash.ui.client.config.ConfigTabs;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.font.FontSet;
import net.minecraft.client.renderer.MultiBufferSource;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicLong;

public final class FontReloadSelfTests {
    private static final List<String> ROUNDS = List.of("swap", "swap", "reload", "swap", "swap");
    private static final int SETTLE = 5;
    private static final int WINDOW = 10;
    private static volatile boolean hammering;
    private static final AtomicLong hammered = new AtomicLong();

    private FontReloadSelfTests() {
    }

    public static void register() {
        SelfTest.step("gui: Schrift nach Neuladen – 5× Sprache wechseln bzw. F3+T mit Schrift-Zugriffen aus einem Hintergrund-Thread, "
                + "Schrift-Cache aktuell, neue Zeichen und K-Menü zeichnen", 3000, FontReloadSelfTests::run);
    }

    private static SelfTest.StepResult run(SelfTest.StepContext ctx) {
        Minecraft mc = Minecraft.getInstance();
        Map<String, Object> state = ctx.state();
        if (!state.containsKey("saved")) {
            state.put("saved", mc.getLanguageManager().getSelected());
            state.put("round", 0);
            state.put("log", new ArrayList<String>());
            startHammer();
        }
        int round = (int) state.get("round");
        @SuppressWarnings("unchecked")
        List<String> log = (List<String>) state.get("log");
        if (round >= ROUNDS.size()) {
            stopHammer();
            ctx.log(String.join("; ", log) + "; Schrift-Zugriffe aus dem Hintergrund " + hammered.get());
            return SelfTest.StepResult.pass();
        }
        if (!state.containsKey("reload")) {
            String saved = (String) state.get("saved");
            String current = mc.getLanguageManager().getSelected();
            if ("swap".equals(ROUNDS.get(round))) {
                String code = current.equals(saved) ? ("de_de".equals(saved) ? "en_us" : "de_de") : saved;
                mc.getLanguageManager().setSelected(code);
                mc.options.languageCode = code;
            }
            mc.setScreen(null);
            state.put("reload", mc.reloadResourcePacks());
            return SelfTest.StepResult.pending();
        }
        CompletableFuture<?> reload = (CompletableFuture<?>) state.get("reload");
        if (!reload.isDone() || mc.getOverlay() != null) {
            return SelfTest.StepResult.pending();
        }
        if (reload.isCompletedExceptionally()) {
            return fail("Neuladen in Runde " + (round + 1) + " fehlgeschlagen");
        }
        if (!state.containsKey("done")) {
            state.put("done", ctx.tick());
            return SelfTest.StepResult.pending();
        }
        int since = ctx.tick() - (int) state.get("done");
        if (since < SETTLE) {
            return SelfTest.StepResult.pending();
        }
        if (since == SETTLE) {
            String stale = stale(mc);
            if (stale != null) {
                return fail("Runde " + (round + 1) + " (" + ROUNDS.get(round) + "): " + stale);
            }
            String baked = bake(mc, round);
            if (baked != null) {
                return fail("Runde " + (round + 1) + ": " + baked);
            }
            ConfigTabs.open(null, "overview");
            return SelfTest.StepResult.pending();
        }
        if (since < SETTLE + WINDOW) {
            return SelfTest.StepResult.pending();
        }
        log.add((round + 1) + " " + ROUNDS.get(round) + " " + mc.getLanguageManager().getSelected() + ": "
                + (mc.screen == null ? "kein Fenster" : mc.screen.getClass().getSimpleName()));
        mc.setScreen(null);
        state.remove("reload");
        state.remove("done");
        state.put("round", round + 1);
        return SelfTest.StepResult.pending();
    }

    private static SelfTest.StepResult fail(String message) {
        stopHammer();
        return SelfTest.StepResult.fail(message);
    }

    private static @Nullable String stale(Minecraft mc) {
        FontManagerAccessor fonts = (FontManagerAccessor) ((MinecraftFontAccessor) mc).propwash$fontManager();
        mc.font.width("Propwash");
        FontSet cached = fonts.propwash$lastFontSetCache();
        if (cached == null) {
            return null;
        }
        FontSet current = fonts.propwash$fontSets().get(cached.name());
        return current == null || current == cached ? null
                : "Schrift-Cache hält den geschlossenen Schriftsatz " + cached.name() + " aus dem letzten Neuladen";
    }

    private static @Nullable String bake(Minecraft mc, int round) {
        StringBuilder fresh = new StringBuilder();
        for (int i = 0; i < 24; i++) {
            fresh.appendCodePoint(0x4E00 + round * 97 + i * 3);
        }
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        try {
            mc.font.drawInBatch(fresh.toString(), 0.0F, 0.0F, -1, false, new PoseStack().last().pose(), buffers, Font.DisplayMode.NORMAL, 0, 0xF000F0);
            buffers.endBatch();
            return null;
        } catch (IllegalStateException e) {
            buffers.endBatch();
            return "neue Zeichen nicht zeichenbar: " + e.getMessage();
        }
    }

    private static void startHammer() {
        hammering = true;
        hammered.set(0);
        Thread thread = new Thread(() -> {
            Minecraft mc = Minecraft.getInstance();
            while (hammering) {
                mc.font.width("Kombibrille " + (hammered.incrementAndGet() % 10));
            }
        }, "propwash-selftest-font");
        thread.setDaemon(true);
        thread.start();
    }

    private static void stopHammer() {
        hammering = false;
    }
}
