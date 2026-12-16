package de.lardtom.propwash.dev.client.render;

import com.mojang.blaze3d.platform.NativeImage;
import de.lardtom.propwash.build.DroneBuild;
import de.lardtom.propwash.dev.SelfTest;
import de.lardtom.propwash.drone.DroneModule;
import de.lardtom.propwash.drone.QuadcopterEntity;
import de.lardtom.propwash.drone.client.render.DroneAssembly;
import de.lardtom.propwash.drone.client.render.DroneItemRenderer;
import de.lardtom.propwash.drone.client.render.DroneLayout;
import de.lardtom.propwash.drone.client.render.DroneRenderResources;
import de.lardtom.propwash.drone.client.render.PartModel;
import de.lardtom.propwash.drone.client.render.QuadcopterRenderer;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.joml.Quaternionf;

import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class DroneChecks {
    private static final int SETTLE = 20;
    private static final float PITCH = 55.0F;
    private static final double DISTANCE = 0.9;
    private static final int CHANGED = 40;
    private static final double MIN_SHARE = 0.002;
    private static final double MAX_MAGENTA = 0.05;
    private static final String DRONE = "drone";
    private static final int ITEM_X = 20;
    private static final int ITEM_Y = 20;
    private static final int ITEM_SCALE = 4;

    private DroneChecks() {
    }

    public static void register() {
        SelfTest.step("render: Drohne (Preset Freestyle) in der Welt vor der Kamera, Bildschirmfoto mit Pixelprüfung", 600, ctx -> {
            Minecraft mc = Minecraft.getInstance();
            MinecraftServer server = ctx.server();
            Map<String, Object> state = ctx.state();
            if (server == null || mc.player == null || mc.level == null) {
                return SelfTest.StepResult.fail("keine Welt oder kein integrierter Server");
            }
            pose(mc);
            if (ctx.tick() < SETTLE) {
                return SelfTest.StepResult.pending();
            }
            if (!state.containsKey("off")) {
                state.put("off", photo(mc, "drohne-aus"));
                server.execute(() -> spawn(server, state));
                return SelfTest.StepResult.pending();
            }
            Object id = state.get(DRONE);
            if (id instanceof String problem) {
                return SelfTest.StepResult.fail(problem);
            }
            if (!(id instanceof Integer entityId)) {
                return SelfTest.StepResult.pending();
            }
            Entity seen = mc.level.getEntity(entityId);
            if (!(seen instanceof QuadcopterEntity)) {
                return SelfTest.StepResult.pending();
            }
            int since = (int) state.computeIfAbsent("seen", key -> ctx.tick());
            if (ctx.tick() - since < SETTLE) {
                return SelfTest.StepResult.pending();
            }
            Photo off = (Photo) state.get("off");
            Photo on = photo(mc, "drohne-an");
            Object renderer = mc.getEntityRenderDispatcher().getRenderer(seen);
            if (!(renderer instanceof QuadcopterRenderer)) {
                cleanup(mc, server, entityId);
                return SelfTest.StepResult.fail("Renderer der Drohne ist " + renderer.getClass().getName());
            }
            int[] counts = on.changes(off);
            int pixels = on.width() * on.height();
            double share = counts[0] / (double) pixels;
            double magenta = counts[0] == 0 ? 0.0 : counts[1] / (double) counts[0];
            Set<PartModel> missing = DroneRenderResources.INSTANCE.missingModels();
            List<String> shapes = withoutModel(DroneRenderResources.INSTANCE.assembly(DroneBuild.FREESTYLE));
            String report = String.format(Locale.ROOT, "%d Pixel verändert (%.2f %%), davon %.1f %% Magenta, Bereich %s, Teile ohne Modell %s, "
                            + "fehlende Modelle im Paket %d %s, Fotos %s und %s", counts[0], share * 100.0, magenta * 100.0, on.box(off), shapes,
                    missing.size(), missing, off.file(), on.file());
            cleanup(mc, server, entityId);
            if (share < MIN_SHARE) {
                return SelfTest.StepResult.fail("Drohne nicht zu sehen: " + report);
            }
            if (magenta > MAX_MAGENTA) {
                return SelfTest.StepResult.fail("fehlende Texturen: " + report);
            }
            if (!shapes.isEmpty()) {
                return SelfTest.StepResult.fail("Teile ohne Modell: " + report);
            }
            ctx.log(report);
            return SelfTest.StepResult.pass();
        });
        registerItem();
    }

    private static void registerItem() {
        SelfTest.step("render: Drohnen-Item im Fenster (Spezial-Renderer propwash:drone_build), Bildschirmfoto", 200, ctx -> {
            Minecraft mc = Minecraft.getInstance();
            if (ctx.tick() == 1) {
                mc.setScreen(new ItemScreen());
                return SelfTest.StepResult.pending();
            }
            if (ctx.tick() < SETTLE || !(mc.screen instanceof ItemScreen screen) || screen.frames < 5) {
                return SelfTest.StepResult.pending();
            }
            int before = submittedItems();
            Photo photo = photo(mc, "drohne-item");
            mc.setScreen(null);
            int scale = (int) Math.round(mc.getWindow().getGuiScale());
            int changed = photo.changedFrom(RenderChecks.BACKGROUND, ITEM_X * scale, ITEM_Y * scale, (ITEM_X + 16 * ITEM_SCALE) * scale,
                    (ITEM_Y + 16 * ITEM_SCALE) * scale);
            int total = 16 * ITEM_SCALE * scale * 16 * ITEM_SCALE * scale;
            String report = String.format(Locale.ROOT, "%d von %d Pixeln im Item-Feld gezeichnet, %d Drohnen-Items bisher, Foto %s", changed, total,
                    before, photo.file());
            if (before <= 0) {
                return SelfTest.StepResult.fail("Spezial-Renderer nie aufgerufen: " + report);
            }
            if (changed < total / 20) {
                return SelfTest.StepResult.fail("Drohnen-Item nicht zu sehen: " + report);
            }
            ctx.log(report);
            return SelfTest.StepResult.pass();
        });
    }

    private static int submittedItems() {
        try {
            Field field = DroneItemRenderer.class.getDeclaredField("submitted");
            field.setAccessible(true);
            return field.getInt(null);
        } catch (ReflectiveOperationException e) {
            return -1;
        }
    }

    static final class ItemScreen extends Screen {
        int frames;

        ItemScreen() {
            super(Component.literal("Propwash Drohnen-Item"));
        }

        @Override
        public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            graphics.fill(0, 0, this.width, this.height, RenderChecks.BACKGROUND);
            graphics.pose().pushPose();
            graphics.pose().translate(ITEM_X, ITEM_Y, 0.0F);
            graphics.pose().scale(ITEM_SCALE, ITEM_SCALE, 1.0F);
            graphics.renderItem(new ItemStack(DroneModule.DRONE_ITEM.get()), 0, 0);
            graphics.pose().popPose();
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

    private static List<String> withoutModel(DroneAssembly assembly) {
        List<String> shapes = new ArrayList<>();
        check(shapes, "Rahmen", assembly.frame());
        check(shapes, "Stack", assembly.stack());
        check(shapes, "Akku", assembly.battery());
        check(shapes, "Kamera", assembly.video());
        for (int slot = 0; slot < DroneLayout.SLOTS; slot++) {
            check(shapes, "Motor " + slot, assembly.motor(slot));
            check(shapes, "Prop " + slot, assembly.prop(slot));
        }
        return shapes;
    }

    private static void check(List<String> shapes, String name, DroneAssembly.Part part) {
        if (part.item() == null) {
            shapes.add(name);
        }
    }

    private static void spawn(MinecraftServer server, Map<String, Object> state) {
        ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
        ServerLevel level = player.serverLevel();
        QuadcopterEntity drone = DroneModule.DRONE.get().create(level);
        if (drone == null) {
            state.put(DRONE, "keine Drohne");
            return;
        }
        drone.setBuild(DroneBuild.FREESTYLE);
        double x = player.getX();
        double z = player.getZ() + DISTANCE;
        drone.moveTo(x, player.getY(), z, 180.0F, 0.0F);
        drone.setAttitude(new Quaternionf().rotationY((float) (Math.PI - Math.toRadians(180.0))));
        level.addFreshEntity(drone);
        state.put(DRONE, drone.getId());
    }

    private static void pose(Minecraft mc) {
        LocalPlayer player = mc.player;
        if (player == null) {
            return;
        }
        mc.options.hideGui = true;
        mc.options.setCameraType(CameraType.FIRST_PERSON);
        player.setYRot(0.0F);
        player.yRotO = 0.0F;
        player.setXRot(PITCH);
        player.xRotO = PITCH;
    }

    private static void cleanup(Minecraft mc, MinecraftServer server, int entityId) {
        mc.options.hideGui = false;
        server.execute(() -> {
            for (ServerLevel level : server.getAllLevels()) {
                Entity entity = level.getEntity(entityId);
                if (entity != null) {
                    entity.discard();
                }
            }
        });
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
        static int distance(int a, int b) {
            return Math.abs((a >> 16 & 0xFF) - (b >> 16 & 0xFF)) + Math.abs((a >> 8 & 0xFF) - (b >> 8 & 0xFF)) + Math.abs((a & 0xFF) - (b & 0xFF));
        }

        static boolean magenta(int rgb) {
            return (rgb >> 16 & 0xFF) > 200 && (rgb >> 8 & 0xFF) < 60 && (rgb & 0xFF) > 200;
        }

        int[] changes(Photo before) {
            int changed = 0;
            int magenta = 0;
            for (int i = 0; i < this.rgb.length; i++) {
                if (distance(this.rgb[i], before.rgb[i]) > CHANGED) {
                    changed++;
                    if (magenta(this.rgb[i])) {
                        magenta++;
                    }
                }
            }
            return new int[]{changed, magenta};
        }

        int changedFrom(int background, int x0, int y0, int x1, int y1) {
            int changed = 0;
            for (int y = Math.max(0, y0); y < Math.min(this.height, y1); y++) {
                for (int x = Math.max(0, x0); x < Math.min(this.width, x1); x++) {
                    if (distance(this.rgb[y * this.width + x], background & 0xFFFFFF) > CHANGED) {
                        changed++;
                    }
                }
            }
            return changed;
        }

        String box(Photo before) {
            int x0 = this.width;
            int y0 = this.height;
            int x1 = -1;
            int y1 = -1;
            for (int y = 0; y < this.height; y++) {
                for (int x = 0; x < this.width; x++) {
                    if (distance(this.rgb[y * this.width + x], before.rgb[y * this.width + x]) > CHANGED) {
                        x0 = Math.min(x0, x);
                        y0 = Math.min(y0, y);
                        x1 = Math.max(x1, x);
                        y1 = Math.max(y1, y);
                    }
                }
            }
            return x1 < 0 ? "leer" : String.format(Locale.ROOT, "%d,%d–%d,%d von %dx%d", x0, y0, x1, y1, this.width, this.height);
        }
    }
}
