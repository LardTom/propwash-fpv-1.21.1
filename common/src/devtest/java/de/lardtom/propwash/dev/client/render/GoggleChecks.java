package de.lardtom.propwash.dev.client.render;

import com.mojang.blaze3d.platform.NativeImage;
import de.lardtom.propwash.dev.SelfTest;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public final class GoggleChecks {
    private static final String[] IDS = {"propwash:goggles_analog", "propwash:goggles_digital", "propwash:goggles_creative", "propwash:battery_charger"};
    private static final int X = 20;
    private static final int Y = 20;
    private static final int STEP = 40;
    private static final int SCALE = 2;

    private GoggleChecks() {
    }

    public static void register() {
        SelfTest.step("render: Goggles und Ladegerät als Item im Inventar ohne Fehlermodell, Bildschirmfoto", 200, ctx -> {
            Minecraft mc = Minecraft.getInstance();
            if (ctx.tick() == 1) {
                StringBuilder diag = new StringBuilder();
                for (String id : IDS) {
                    ItemStack stack = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(id)));
                    net.minecraft.client.resources.model.BakedModel model = mc.getItemRenderer().getModel(stack, null, null, 0);
                    boolean missing = model == mc.getModelManager().getMissingModel();
                    java.util.List<de.lardtom.propwash.bp.render.mesh.MeshQuad> quads = de.lardtom.propwash.bp.render.client.MeshResources.INSTANCE.quads(
                            "propwash:item/" + ResourceLocation.parse(id).getPath());
                    String sprite = quads.isEmpty() ? "-" : quads.get(0).texture().sprite();
                    String atlas = quads.isEmpty() ? "-" : de.lardtom.propwash.bp.render.client.MeshResources.blockSprite(sprite).contents().name().toString();
                    diag.append(id).append(" Modell ").append(missing ? "FEHLT" : model.isCustomRenderer() ? "builtin/entity" : "vanilla")
                            .append(", Mesh ").append(quads.size()).append(" Flächen, Sprite ").append(sprite).append(" -> ").append(atlas).append("; ");
                }
                ctx.log(diag.toString());
                mc.setScreen(new ItemScreen());
                return SelfTest.StepResult.pending();
            }
            if (ctx.tick() < 30 || !(mc.screen instanceof ItemScreen screen) || screen.frames < 5) {
                return SelfTest.StepResult.pending();
            }
            int scale = (int) Math.round(mc.getWindow().getGuiScale());
            try (NativeImage image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
                Path out = mc.gameDirectory.toPath().resolve("screenshots/s2-goggles.png");
                Files.createDirectories(out.getParent());
                image.writeToFile(out);
                StringBuilder report = new StringBuilder();
                String failure = null;
                for (int i = 0; i < IDS.length; i++) {
                    int magenta = 0;
                    int drawn = 0;
                    int size = 16 * SCALE * scale;
                    int x0 = (X + i * STEP) * scale;
                    int y0 = Y * scale;
                    for (int y = y0; y < y0 + size; y++) {
                        for (int x = x0; x < x0 + size; x++) {
                            int abgr = image.getPixelRGBA(x, y);
                            int r = abgr & 0xFF;
                            int g = abgr >> 8 & 0xFF;
                            int b = abgr >> 16 & 0xFF;
                            if (r > 200 && g < 40 && b > 200) {
                                magenta++;
                            }
                            if (Math.abs(r - 0x20) + Math.abs(g - 0x30) + Math.abs(b - 0x40) > 24) {
                                drawn++;
                            }
                        }
                    }
                    report.append(IDS[i]).append(": ").append(drawn).append(" Pixel, Fehlertextur ").append(magenta).append("; ");
                    if (magenta > 0 && failure == null) {
                        failure = IDS[i] + " zeigt die Fehlertextur";
                    }
                    if (drawn < 20 && failure == null) {
                        failure = IDS[i] + " ist leer";
                    }
                }
                mc.setScreen(null);
                if (failure != null) {
                    return SelfTest.StepResult.fail(failure + " (" + report + out + ")");
                }
                ctx.log(report + "Foto " + out);
                return SelfTest.StepResult.pass();
            } catch (IOException e) {
                mc.setScreen(null);
                return SelfTest.StepResult.fail("Bildschirmfoto: " + e);
            }
        });
    }

    static final class ItemScreen extends Screen {
        int frames;

        ItemScreen() {
            super(Component.literal("Propwash Items"));
        }

        @Override
        public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            graphics.fill(0, 0, this.width, this.height, RenderChecks.BACKGROUND);
            for (int i = 0; i < IDS.length; i++) {
                ItemStack stack = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(IDS[i])));
                graphics.pose().pushPose();
                graphics.pose().translate(X + i * STEP, Y, 0.0F);
                graphics.pose().scale(SCALE, SCALE, 1.0F);
                graphics.renderItem(stack, 0, 0);
                graphics.pose().popPose();
            }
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
