package de.lardtom.propwash.dev.client.render;

import com.mojang.blaze3d.platform.NativeImage;
import de.lardtom.propwash.bp.gui.HudLayers;
import de.lardtom.propwash.content.ContentIds;
import de.lardtom.propwash.dev.SelfTest;
import de.lardtom.propwash.drone.client.PilotSession;
import de.lardtom.propwash.input.client.InputSelfTests;
import de.lardtom.propwash.ui.client.ConfiguratorScreen;
import de.lardtom.propwash.ui.client.config.ConfigTab;
import de.lardtom.propwash.ui.client.config.ConfigTabs;
import de.lardtom.propwash.video.ImageArea;
import de.lardtom.propwash.video.ImageFormat;
import de.lardtom.propwash.video.client.ChannelTab;
import de.lardtom.propwash.video.client.FpvImage;
import de.lardtom.propwash.video.client.SpectateHud;
import de.lardtom.propwash.video.client.VideoConfig;
import de.lardtom.propwash.video.client.VideoConfigTab;
import de.lardtom.propwash.video.client.VideoOverlay;
import de.lardtom.propwash.video.client.VideoPass;
import de.lardtom.propwash.video.client.VideoSettings;
import de.lardtom.propwash.video.client.VideoState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class VideoChecks {
    private static final int SETTLE = 20;
    private static final float CLEAN = 1.0F;
    private static final float WEAK = 0.2F;
    private static final int SKY = 0x5E9BD6;
    private static VideoConfig.@Nullable EffectRenderer savedRenderer;
    private static @Nullable ImageFormat savedFormat;

    private VideoChecks() {
    }

    public static void register() {
        SelfTest.step("render: Video Ersatz-Overlay bei abgeschalteten Bild-Pässen (Rauschen, Vignette, 4:3-Balken), Bildschirmfotos", 900,
                VideoChecks::overlay);
        SelfTest.step("render: Video Tabs Video und Kanal im K-Menü (Störstufen-Vorschau), HUD-Ebenen angemeldet, Bildschirmfotos", 400,
                VideoChecks::tabs);
    }

    private static SelfTest.StepResult overlay(SelfTest.StepContext ctx) {
        Minecraft mc = Minecraft.getInstance();
        MinecraftServer server = ctx.server();
        Map<String, Object> state = ctx.state();
        if (server == null || mc.player == null || mc.level == null) {
            return SelfTest.StepResult.fail("keine Welt oder kein integrierter Server");
        }
        if (ctx.tick() == 0) {
            mc.options.hideGui = true;
            mc.player.setYRot(0.0F);
            mc.player.yRotO = 0.0F;
            mc.player.setXRot(10.0F);
            mc.player.xRotO = 10.0F;
            return SelfTest.StepResult.pending();
        }
        if (ctx.tick() < SETTLE) {
            return SelfTest.StepResult.pending();
        }
        if (!state.containsKey("started")) {
            state.put("started", Boolean.TRUE);
            savedRenderer = VideoSettings.get().renderer;
            savedFormat = VideoSettings.get().imageFormat;
            InputSelfTests.plugRadio();
            server.execute(() -> FpvChecks.start(server, state));
            return SelfTest.StepResult.pending();
        }
        Object id = state.get("drone");
        if (id instanceof String problem) {
            return end(mc, server, state, SelfTest.StepResult.fail(problem));
        }
        if (!(id instanceof Integer)) {
            return SelfTest.StepResult.pending();
        }
        PilotSession session = PilotSession.INSTANCE;
        if (!session.isActive() || !session.isFpv() || VideoState.INSTANCE.status() != VideoState.LinkStatus.CONNECTED) {
            if (ctx.tick() > 300) {
                return end(mc, server, state, SelfTest.StepResult.fail("FPV startet nicht: aktiv " + session.isActive() + ", FPV " + session.isFpv()
                        + ", Video " + VideoState.INSTANCE.status()));
            }
            return SelfTest.StepResult.pending();
        }
        int phase = (int) state.getOrDefault("phase", 0);
        int at = (int) state.getOrDefault("at", 0);
        switch (phase) {
            case 0 -> {
                VideoSettings.get().renderer = VideoConfig.EffectRenderer.OVERLAY;
                VideoSettings.get().imageFormat = ImageFormat.WIDE;
                quality(CLEAN);
                state.put("frames", VideoPass.INSTANCE.framesDrawn());
                next(ctx, state, 1);
                return SelfTest.StepResult.pending();
            }
            case 1 -> {
                if (ctx.tick() - at < SETTLE) {
                    return SelfTest.StepResult.pending();
                }
                state.put("fallback", VideoPass.INSTANCE.overlayFallback());
                state.put("clean", photo(mc, "overlay-sauber"));
                quality(WEAK);
                next(ctx, state, 2);
                return SelfTest.StepResult.pending();
            }
            case 2 -> {
                if (ctx.tick() - at < SETTLE) {
                    return SelfTest.StepResult.pending();
                }
                state.put("noise", photo(mc, "overlay-rauschen"));
                state.put("feedFrames", VideoPass.INSTANCE.framesDrawn() - (long) state.get("frames"));
                VideoSettings.get().imageFormat = ImageFormat.FOUR_THREE;
                quality(CLEAN);
                state.put("bars", VideoOverlay.barsDrawn());
                next(ctx, state, 3);
                return SelfTest.StepResult.pending();
            }
            default -> {
                if (ctx.tick() - at < SETTLE) {
                    return SelfTest.StepResult.pending();
                }
            }
        }
        Photo clean = (Photo) state.get("clean");
        Photo noise = (Photo) state.get("noise");
        Photo boxed = photo(mc, "overlay-balken");
        ImageArea area = FpvImage.area(boxed.width, boxed.height);
        long bars = VideoOverlay.barsDrawn() - (long) state.get("bars");
        boolean fallback = (boolean) state.get("fallback");
        long feedFrames = (long) state.get("feedFrames");
        double grainClean = clean.grain();
        double grainNoise = noise.grain();
        double left = clean.band(0.0, 0.01) / Math.max(1.0, clean.band(0.10, 0.13));
        double right = clean.band(0.99, 1.0) / Math.max(1.0, clean.band(0.87, 0.90));
        double barLuma = area.pillarboxed() ? Math.max(boxed.band(0.0, area.x() * 0.9 / boxed.width),
                boxed.band(1.0 - area.x() * 0.9 / boxed.width, 1.0)) : -1.0;
        double inside = boxed.band(0.45, 0.55);
        String report = String.format(Locale.ROOT, "Ersatz aktiv %s, Effekt-Pass-Bilder %d, Körnung %.1f → %.1f, Vignette links %.2f rechts %.2f, "
                        + "4:3-Bild x %d Breite %d von %d, Balken %d gezeichnet, Balken-Helligkeit %.1f, Bildmitte %.1f, Fotos %s, %s, %s", fallback,
                feedFrames, grainClean, grainNoise, left, right, area.x(), area.width(), area.screenWidth(), bars, barLuma, inside, clean.file,
                noise.file, boxed.file);
        ctx.log(report);
        if (!fallback) {
            return end(mc, server, state, SelfTest.StepResult.fail("Bild-Pässe nicht abgeschaltet: " + report));
        }
        if (feedFrames != 0L) {
            return end(mc, server, state, SelfTest.StepResult.fail("Effekt-Pass zeichnet trotz Ersatz: " + report));
        }
        if (clean.spread() < 3.0 || clean.luma() < 4.0) {
            return end(mc, server, state, SelfTest.StepResult.fail("FPV-Bild leer: " + report));
        }
        if (grainNoise < grainClean * 1.5 + 3.0) {
            return end(mc, server, state, SelfTest.StepResult.fail("kein Rauschen bei schwachem Signal: " + report));
        }
        if (left > 0.93 || right > 0.93) {
            return end(mc, server, state, SelfTest.StepResult.fail("keine Vignette am Rand: " + report));
        }
        if (area.full() || bars <= 0L || barLuma < 0.0 || barLuma > 2.0 || inside < 4.0) {
            return end(mc, server, state, SelfTest.StepResult.fail("4:3-Balken fehlen: " + report));
        }
        return end(mc, server, state, SelfTest.StepResult.pass());
    }

    private static SelfTest.StepResult tabs(SelfTest.StepContext ctx) {
        Minecraft mc = Minecraft.getInstance();
        MinecraftServer server = ctx.server();
        Map<String, Object> state = ctx.state();
        if (server == null || mc.player == null) {
            return SelfTest.StepResult.fail("keine Welt oder kein integrierter Server");
        }
        int phase = (int) state.getOrDefault("phase", 0);
        int at = (int) state.getOrDefault("at", 0);
        switch (phase) {
            case 0 -> {
                Set<ResourceLocation> ids = new HashSet<>();
                for (HudLayers.Entry entry : HudLayers.layers()) {
                    ids.add(entry.id());
                }
                List<String> missing = new ArrayList<>();
                for (ResourceLocation wanted : List.of(ResourceLocation.parse("propwash:video_feed"), ResourceLocation.parse("propwash:video_link"),
                        SpectateHud.ID)) {
                    if (!ids.contains(wanted)) {
                        missing.add(wanted.toString());
                    }
                }
                List<String> tabs = new ArrayList<>();
                for (ConfigTab tab : ConfigTabs.create()) {
                    tabs.add(tab.id());
                }
                if (!tabs.contains("video") || !tabs.contains(ChannelTab.ID)) {
                    missing.add("Tabs video/" + ChannelTab.ID + " (" + tabs + ")");
                }
                if (!missing.isEmpty()) {
                    return SelfTest.StepResult.fail("nicht angemeldet: " + missing);
                }
                server.execute(() -> server.getPlayerList().getPlayers().get(0).setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY));
                next(ctx, state, 1);
                return SelfTest.StepResult.pending();
            }
            case 1 -> {
                if (VideoState.INSTANCE.goggles(mc.player) != null) {
                    return ctx.tick() - at < 100 ? SelfTest.StepResult.pending()
                            : closeTabs(mc, server, SelfTest.StepResult.fail("Kopf wird nicht frei (Brille aus dem Schritt davor)"));
                }
                server.execute(() -> server.getPlayerList().getPlayers().get(0)
                        .setItemSlot(EquipmentSlot.HEAD, new ItemStack(BuiltInRegistries.ITEM.get(ContentIds.GOGGLES_ANALOG))));
                next(ctx, state, 2);
                return SelfTest.StepResult.pending();
            }
            case 2 -> {
                if (VideoState.INSTANCE.goggles(mc.player) == null) {
                    return ctx.tick() - at < 100 ? SelfTest.StepResult.pending() : closeTabs(mc, server, SelfTest.StepResult.fail("Goggles kommen nicht an"));
                }
                ConfigTabs.open(null, "video");
                next(ctx, state, 3);
                return SelfTest.StepResult.pending();
            }
            case 3 -> {
                if (ctx.tick() - at < SETTLE) {
                    return SelfTest.StepResult.pending();
                }
                ConfigTab active = mc.screen instanceof ConfiguratorScreen screen ? screen.activeTab() : null;
                if (!(active instanceof VideoConfigTab) || !(mc.screen instanceof ConfiguratorScreen screen)) {
                    return closeTabs(mc, server, SelfTest.StepResult.fail("Video-Tab nicht offen: " + mc.screen + " / " + active));
                }
                mc.getToasts().clear();
                for (int i = 0; i < 60; i++) {
                    screen.mouseScrolled(screen.width * 0.65, screen.height * 0.5, 0.0, -1.0);
                }
                next(ctx, state, 4);
                return SelfTest.StepResult.pending();
            }
            case 4 -> {
                if (ctx.tick() - at < 10) {
                    return SelfTest.StepResult.pending();
                }
                state.put("video", photo(mc, "tab-video"));
                ConfigTabs.open(null, ChannelTab.ID);
                next(ctx, state, 5);
                return SelfTest.StepResult.pending();
            }
            default -> {
                if (ctx.tick() - at < SETTLE) {
                    return SelfTest.StepResult.pending();
                }
            }
        }
        ConfigTab active = mc.screen instanceof ConfiguratorScreen screen ? screen.activeTab() : null;
        if (!(active instanceof ChannelTab)) {
            return closeTabs(mc, server, SelfTest.StepResult.fail("Kanal-Tab nicht offen: " + mc.screen + " / " + active));
        }
        Photo video = (Photo) state.get("video");
        Photo channel = photo(mc, "tab-kanal");
        double sky = video.share(SKY, 40);
        String report = String.format(Locale.ROOT, "Video-Tab Streuung %.1f, Himmel der Vorschau %.2f %%, Kanal-Tab Streuung %.1f, Fotos %s und %s",
                video.spread(), sky * 100.0, channel.spread(), video.file, channel.file);
        ctx.log(report);
        if (video.spread() < 3.0 || channel.spread() < 3.0) {
            return closeTabs(mc, server, SelfTest.StepResult.fail("Tab leer: " + report));
        }
        if (sky < 0.0005) {
            return closeTabs(mc, server, SelfTest.StepResult.fail("Störstufen-Vorschau fehlt: " + report));
        }
        return closeTabs(mc, server, SelfTest.StepResult.pass());
    }

    private static SelfTest.StepResult closeTabs(Minecraft mc, MinecraftServer server, SelfTest.StepResult result) {
        mc.setScreen(null);
        server.execute(() -> server.getPlayerList().getPlayers().get(0).setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY));
        return result;
    }

    private static void next(SelfTest.StepContext ctx, Map<String, Object> state, int phase) {
        state.put("phase", phase);
        state.put("at", ctx.tick());
    }

    private static SelfTest.StepResult end(Minecraft mc, MinecraftServer server, Map<String, Object> state, SelfTest.StepResult result) {
        if (savedRenderer != null) {
            VideoSettings.get().renderer = savedRenderer;
            savedRenderer = null;
        }
        if (savedFormat != null) {
            VideoSettings.get().imageFormat = savedFormat;
            savedFormat = null;
        }
        quality(Float.NaN);
        return FpvChecks.finish(mc, server, state, result);
    }

    private static void quality(float value) {
        try {
            Method method = VideoState.class.getDeclaredMethod("overrideTestQuality", float.class);
            method.setAccessible(true);
            method.invoke(VideoState.INSTANCE, value);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("VideoState.overrideTestQuality nicht erreichbar", e);
        }
    }

    private static Photo photo(Minecraft mc, String name) {
        Path out = mc.gameDirectory.toPath().resolve("screenshots/s2-" + name + ".png");
        try (NativeImage image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            Files.createDirectories(out.getParent());
            image.writeToFile(out);
            int width = image.getWidth();
            int height = image.getHeight();
            int[] rgb = new int[width * height];
            for (int y = 0; y < height; y++) {
                for (int x = 0; x < width; x++) {
                    int abgr = image.getPixelRGBA(x, y);
                    rgb[y * width + x] = (abgr & 0xFF) << 16 | (abgr >> 8 & 0xFF) << 8 | (abgr >> 16 & 0xFF);
                }
            }
            return new Photo(width, height, rgb, out);
        } catch (IOException e) {
            throw new IllegalStateException("Bildschirmfoto " + out + " nicht geschrieben", e);
        }
    }

    private record Photo(int width, int height, int[] rgb, Path file) {
        static double luma(int value) {
            return 0.299 * (value >> 16 & 0xFF) + 0.587 * (value >> 8 & 0xFF) + 0.114 * (value & 0xFF);
        }

        double luma() {
            double sum = 0.0;
            for (int value : this.rgb) {
                sum += luma(value);
            }
            return sum / this.rgb.length;
        }

        double spread() {
            double sum = 0.0;
            double squares = 0.0;
            for (int value : this.rgb) {
                double l = luma(value);
                sum += l;
                squares += l * l;
            }
            double mean = sum / this.rgb.length;
            return Math.sqrt(Math.max(0.0, squares / this.rgb.length - mean * mean));
        }

        double grain() {
            double sum = 0.0;
            int count = 0;
            for (int y = this.height / 10; y < this.height * 9 / 10; y++) {
                for (int x = this.width / 10; x < this.width * 9 / 10 - 1; x++) {
                    sum += Math.abs(luma(this.rgb[y * this.width + x]) - luma(this.rgb[y * this.width + x + 1]));
                    count++;
                }
            }
            return count == 0 ? 0.0 : sum / count;
        }

        double band(double x0, double x1) {
            int from = (int) Math.floor(this.width * Math.max(0.0, x0));
            int to = Math.max(from + 1, (int) Math.ceil(this.width * Math.min(1.0, x1)));
            double sum = 0.0;
            int count = 0;
            for (int y = this.height / 4; y < this.height * 3 / 4; y++) {
                for (int x = from; x < Math.min(to, this.width); x++) {
                    sum += luma(this.rgb[y * this.width + x]);
                    count++;
                }
            }
            return count == 0 ? 0.0 : sum / count;
        }

        double share(int color, int tolerance) {
            int hits = 0;
            for (int value : this.rgb) {
                int d = Math.abs((value >> 16 & 0xFF) - (color >> 16 & 0xFF)) + Math.abs((value >> 8 & 0xFF) - (color >> 8 & 0xFF))
                        + Math.abs((value & 0xFF) - (color & 0xFF));
                if (d <= tolerance) {
                    hits++;
                }
            }
            return hits / (double) this.rgb.length;
        }
    }
}
