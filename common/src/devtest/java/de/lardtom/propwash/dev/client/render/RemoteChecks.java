package de.lardtom.propwash.dev.client.render;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import de.lardtom.propwash.bp.render.gui.GuiModels;
import de.lardtom.propwash.bp.render.gui.PipRenderer;
import de.lardtom.propwash.bp.render.submit.ItemModelResolver;
import de.lardtom.propwash.dev.SelfTest;
import de.lardtom.propwash.drone.DroneModule;
import de.lardtom.propwash.drone.client.render.RemoteGimbalRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

public final class RemoteChecks {
    private static final int SIZE = 120;
    private static final int[][] RECTS = {{10, 10}, {140, 10}};
    private static final int CHANGED = 40;
    private static final RemoteGimbalRenderer.Pose DEFLECTED = new RemoteGimbalRenderer.Pose(1.0F, 1.0F, -1.0F, -1.0F,
            new RemoteGimbalRenderer.Controls(1.0F, -1.0F, 1.0F, -1.0F, 1.0F, 1.0F, 1.0F));

    private RemoteChecks() {
    }

    public static void register() {
        SelfTest.step("render: Funke mit Gimbals im Fenster (Spezial-Renderer propwash:remote_gimbals), Knüppel in Ruhe und ausgelenkt, Bildschirmfoto",
                200, ctx -> {
                    Minecraft mc = Minecraft.getInstance();
                    if (ctx.tick() == 1) {
                        mc.setScreen(new RemoteScreen());
                        return SelfTest.StepResult.pending();
                    }
                    if (ctx.tick() < 30 || !(mc.screen instanceof RemoteScreen screen) || screen.frames < 5) {
                        return SelfTest.StepResult.pending();
                    }
                    boolean baked = ItemModelResolver.special(RemoteGimbalRenderer.TYPE.toString(), null) != null;
                    int scale = (int) Math.round(mc.getWindow().getGuiScale());
                    Path out = mc.gameDirectory.toPath().resolve("screenshots/s2-funke.png");
                    int drawn = 0;
                    int moved = 0;
                    int total = SIZE * scale * SIZE * scale;
                    try (NativeImage image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
                        Files.createDirectories(out.getParent());
                        image.writeToFile(out);
                        for (int y = 0; y < SIZE * scale; y++) {
                            for (int x = 0; x < SIZE * scale; x++) {
                                int rest = rgb(image, (RECTS[0][0] * scale) + x, (RECTS[0][1] * scale) + y);
                                int posed = rgb(image, (RECTS[1][0] * scale) + x, (RECTS[1][1] * scale) + y);
                                if (distance(rest, RenderChecks.BACKGROUND & 0xFFFFFF) > CHANGED) {
                                    drawn++;
                                }
                                if (distance(rest, posed) > CHANGED) {
                                    moved++;
                                }
                            }
                        }
                    } catch (IOException e) {
                        mc.setScreen(null);
                        return SelfTest.StepResult.fail("Bildschirmfoto: " + e);
                    }
                    mc.setScreen(null);
                    String report = String.format(Locale.ROOT, "Spezial-Renderer gebacken %s, Funke %.1f %% des Felds, Knüppel ausgelenkt %d Pixel anders, Foto %s",
                            baked, drawn * 100.0 / total, moved, out);
                    if (!baked) {
                        return SelfTest.StepResult.fail("Spezial-Renderer fehlt: " + report);
                    }
                    if (drawn < total / 20) {
                        return SelfTest.StepResult.fail("Funke nicht zu sehen: " + report);
                    }
                    if (moved < 30 * scale * scale) {
                        return SelfTest.StepResult.fail("Knüppel bewegen sich nicht: " + report);
                    }
                    ctx.log(report);
                    return SelfTest.StepResult.pass();
                });
    }

    private static int rgb(NativeImage image, int x, int y) {
        int abgr = image.getPixelRGBA(x, y);
        return (abgr & 0xFF) << 16 | (abgr >> 8 & 0xFF) << 8 | (abgr >> 16 & 0xFF);
    }

    private static int distance(int a, int b) {
        return Math.abs((a >> 16 & 0xFF) - (b >> 16 & 0xFF)) + Math.abs((a >> 8 & 0xFF) - (b >> 8 & 0xFF)) + Math.abs((a & 0xFF) - (b & 0xFF));
    }

    record Scene(boolean deflected) {
    }

    static final class Pip extends PipRenderer<Scene> {
        private final ItemStack remote = new ItemStack(DroneModule.REMOTE.get());

        @Override
        protected void renderToTexture(Scene scene, PoseStack poseStack, MultiBufferSource buffers) {
            GuiModels.entityLighting();
            poseStack.scale(1.0F, -1.0F, -1.0F);
            poseStack.mulPose(Axis.XP.rotationDegrees(35.0F));
            poseStack.mulPose(Axis.YP.rotationDegrees(0.0F));
            Runnable draw = () -> GuiModels.stackRaw(this.remote, ItemDisplayContext.FIRST_PERSON_RIGHT_HAND, poseStack, buffers, GuiModels.FULL_BRIGHT);
            if (scene.deflected) {
                RemoteGimbalRenderer.extractPosed(this.remote, DEFLECTED, draw);
            } else {
                draw.run();
            }
        }

        @Override
        protected float translateY(int height, int guiScale) {
            return height / 2.0F;
        }
    }

    static final class RemoteScreen extends Screen {
        private final Pip[] pips = {new Pip(), new Pip()};
        int frames;

        RemoteScreen() {
            super(Component.literal("Propwash Funke"));
        }

        @Override
        public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            graphics.fill(0, 0, this.width, this.height, RenderChecks.BACKGROUND);
            for (int i = 0; i < this.pips.length; i++) {
                this.pips[i].draw(graphics, RECTS[i][0], RECTS[i][1], RECTS[i][0] + SIZE, RECTS[i][1] + SIZE, 90.0F, new Scene(i == 1));
            }
            this.frames++;
        }

        @Override
        public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        }

        @Override
        public void removed() {
            for (Pip pip : this.pips) {
                pip.close();
            }
        }

        @Override
        public boolean isPauseScreen() {
            return false;
        }
    }
}
