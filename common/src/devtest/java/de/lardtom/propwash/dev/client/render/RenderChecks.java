package de.lardtom.propwash.dev.client.render;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import de.lardtom.propwash.bp.render.client.MeshDraw;
import de.lardtom.propwash.bp.render.client.MeshResources;
import de.lardtom.propwash.bp.render.gui.GuiModels;
import de.lardtom.propwash.bp.render.gui.PipRenderer;
import de.lardtom.propwash.bp.render.mesh.MeshQuad;
import de.lardtom.propwash.dev.SelfTest;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

public final class RenderChecks {
    static final int BACKGROUND = 0xFF203040;
    static final int SIZE = 72;
    static final int[][] RECTS = {{10, 10}, {92, 10}, {174, 10}};

    private RenderChecks() {
    }

    public static void register() {
        SelfTest.step("render: Mesh-Lader und Item-Interpreter backen Teile, Gates und Blöcke im Spiel", 5, ctx -> {
            String[] ids = {"propwash:part/frame/freestyle_5", "propwash:gate/medium_lights", "propwash:block/battery_charger_charging",
                    "justmoreparts:part/prop/p330_60_3b_cfn", "camdrones:part/accessory/gimbal_cine", "mobdefense:part/accessory/dispenser_mount"};
            StringBuilder counts = new StringBuilder();
            for (String id : ids) {
                List<MeshQuad> quads = MeshResources.INSTANCE.quads(id);
                if (quads.isEmpty()) {
                    return SelfTest.StepResult.fail("keine Flächen für " + id);
                }
                counts.append(id).append('=').append(quads.size()).append(' ');
            }
            ctx.log(counts.toString().trim());
            return SelfTest.StepResult.pass();
        });
        SelfTest.step("render: 3D im Fenster über PipRenderer (Drohnen-Teil, Block-Mesh, Vanilla-Item), Bildschirmfoto", 200, ctx -> {
            Minecraft mc = Minecraft.getInstance();
            if (ctx.tick() == 1) {
                mc.setScreen(new PipScreen());
                return SelfTest.StepResult.pending();
            }
            if (ctx.tick() < 30 || !(mc.screen instanceof PipScreen screen) || screen.frames < 5) {
                return SelfTest.StepResult.pending();
            }
            int scale = (int) Math.round(mc.getWindow().getGuiScale());
            try (NativeImage image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
                Path out = mc.gameDirectory.toPath().resolve("screenshots/s2-pip.png");
                Files.createDirectories(out.getParent());
                image.writeToFile(out);
                StringBuilder report = new StringBuilder();
                for (int i = 0; i < RECTS.length; i++) {
                    int changed = 0;
                    int total = 0;
                    for (int y = RECTS[i][1] * scale; y < (RECTS[i][1] + SIZE) * scale; y++) {
                        for (int x = RECTS[i][0] * scale; x < (RECTS[i][0] + SIZE) * scale; x++) {
                            total++;
                            int abgr = image.getPixelRGBA(x, y);
                            int rgb = (abgr & 0xFF) << 16 | (abgr >> 8 & 0xFF) << 8 | (abgr >> 16 & 0xFF);
                            if (Math.abs((rgb >> 16) - 0x20) + Math.abs((rgb >> 8 & 0xFF) - 0x30) + Math.abs((rgb & 0xFF) - 0x40) > 24) {
                                changed++;
                            }
                        }
                    }
                    float share = changed / (float) total;
                    report.append(String.format("Feld %d: %.1f %% ", i + 1, share * 100.0F));
                    if (share < 0.02F) {
                        mc.setScreen(null);
                        return SelfTest.StepResult.fail("Feld " + (i + 1) + " leer: " + report + "(" + out + ")");
                    }
                }
                ctx.log(report + "Foto " + out);
            } catch (IOException e) {
                mc.setScreen(null);
                return SelfTest.StepResult.fail("Bildschirmfoto: " + e);
            }
            mc.setScreen(null);
            return SelfTest.StepResult.pass();
        });
        PassChecks.register();
        DroneChecks.register();
        GateChecks.register();
        PreviewChecks.register();
        FpvChecks.register();
        WashBodyChecks.register();
        GpuCompatChecks.register();
        RaceChecks.register();
        RaceRunChecks.register();
        GoggleChecks.register();
        VideoChecks.register();
        HintChecks.register();
        ItemPoseChecks.register();
        WorkpieceChecks.register();
    }

    record Scene(int kind) {
    }

    static final class Pip extends PipRenderer<Scene> {
        @Override
        protected void renderToTexture(Scene scene, PoseStack poseStack, MultiBufferSource buffers) {
            GuiModels.entityLighting();
            poseStack.scale(1.0F, -1.0F, -1.0F);
            poseStack.mulPose(Axis.XP.rotationDegrees(30.0F));
            poseStack.mulPose(Axis.YP.rotationDegrees(225.0F));
            switch (scene.kind) {
                case 0 -> GuiModels.itemModel(ResourceLocation.parse("propwash:drone_render/frame/freestyle_5"), () -> "none", poseStack, buffers,
                        GuiModels.FULL_BRIGHT);
                case 1 -> {
                    poseStack.translate(-0.5F, -0.5F, -0.5F);
                    MeshDraw.draw(MeshResources.INSTANCE.quads("propwash:block/battery_charger_charging"), poseStack.last(), buffers,
                            GuiModels.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, null);
                }
                default -> GuiModels.stack(new ItemStack(Items.DIAMOND_PICKAXE), ItemDisplayContext.FIXED, poseStack, buffers, GuiModels.FULL_BRIGHT);
            }
        }

        @Override
        protected float translateY(int height, int guiScale) {
            return height / 2.0F;
        }
    }

    static final class PipScreen extends Screen {
        private final Pip[] pips = {new Pip(), new Pip(), new Pip()};
        int frames;

        PipScreen() {
            super(Component.literal("Propwash PIP"));
        }

        @Override
        public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            graphics.fill(0, 0, this.width, this.height, BACKGROUND);
            for (int i = 0; i < this.pips.length; i++) {
                this.pips[i].draw(graphics, RECTS[i][0], RECTS[i][1], RECTS[i][0] + SIZE, RECTS[i][1] + SIZE, 32.0F, new Scene(i));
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
