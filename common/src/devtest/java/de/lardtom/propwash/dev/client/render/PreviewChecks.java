package de.lardtom.propwash.dev.client.render;

import com.mojang.blaze3d.platform.NativeImage;
import de.lardtom.propwash.bp.gui.Gfx;
import de.lardtom.propwash.build.DroneBuild;
import de.lardtom.propwash.client.render.DronePreview;
import de.lardtom.propwash.dev.SelfTest;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public final class PreviewChecks {
    private static final int X = 20;
    private static final int Y = 20;
    private static final int W = 120;
    private static final int H = 90;

    private PreviewChecks() {
    }

    public static void register() {
        SelfTest.step("render: Drohnen-Vorschau (DronePreview) im Fenster über die GUI-Fassade, Bildschirmfoto", 200, ctx -> {
            Minecraft mc = Minecraft.getInstance();
            if (ctx.tick() == 1) {
                mc.setScreen(new PreviewScreen());
                return SelfTest.StepResult.pending();
            }
            if (ctx.tick() < 30 || !(mc.screen instanceof PreviewScreen screen) || screen.frames < 5) {
                return SelfTest.StepResult.pending();
            }
            int scale = (int) Math.round(mc.getWindow().getGuiScale());
            try (NativeImage image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
                Path out = mc.gameDirectory.toPath().resolve("screenshots/s2-preview.png");
                Files.createDirectories(out.getParent());
                image.writeToFile(out);
                int changed = 0;
                int total = 0;
                for (int y = Y * scale; y < (Y + H) * scale; y++) {
                    for (int x = X * scale; x < (X + W) * scale; x++) {
                        total++;
                        int abgr = image.getPixelRGBA(x, y);
                        int r = abgr & 0xFF;
                        int g = abgr >> 8 & 0xFF;
                        int b = abgr >> 16 & 0xFF;
                        if (Math.abs(r - 0x20) + Math.abs(g - 0x30) + Math.abs(b - 0x40) > 24) {
                            changed++;
                        }
                    }
                }
                mc.setScreen(null);
                float share = changed / (float) total;
                if (share < 0.03F) {
                    return SelfTest.StepResult.fail(String.format("Vorschau leer: %.1f %% (%s)", share * 100.0F, out));
                }
                ctx.log(String.format("Vorschau %.1f %% gezeichnet, Foto %s", share * 100.0F, out));
                return SelfTest.StepResult.pass();
            } catch (IOException e) {
                mc.setScreen(null);
                return SelfTest.StepResult.fail("Bildschirmfoto: " + e);
            }
        });
    }

    static final class PreviewScreen extends Screen {
        int frames;

        PreviewScreen() {
            super(Component.literal("Propwash Vorschau"));
        }

        @Override
        public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            graphics.fill(0, 0, this.width, this.height, RenderChecks.BACKGROUND);
            Gfx gfx = Gfx.of(graphics);
            DronePreview.render(gfx, DroneBuild.FREESTYLE, X, Y, X + W, Y + H, 30.0F);
            gfx.flush();
            this.frames++;
        }

        @Override
        public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        }

        @Override
        public boolean isPauseScreen() {
            return false;
        }
    }
}
