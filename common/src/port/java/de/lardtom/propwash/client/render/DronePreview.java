package de.lardtom.propwash.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import de.lardtom.propwash.Constants;
import de.lardtom.propwash.bp.gui.Gfx;
import de.lardtom.propwash.bp.render.gui.GuiModels;
import de.lardtom.propwash.bp.render.gui.PipRenderer;
import de.lardtom.propwash.bp.render.submit.CameraRenderState;
import de.lardtom.propwash.bp.render.submit.DeferredCollector;
import de.lardtom.propwash.build.DroneBuild;
import de.lardtom.propwash.build.DronePaint;
import de.lardtom.propwash.build.PartWear;
import de.lardtom.propwash.drone.client.render.DroneRenderState;
import de.lardtom.propwash.drone.client.render.DroneVisuals;
import de.lardtom.propwash.drone.client.render.QuadcopterRenderer;
import de.lardtom.propwash.drone.led.LedSettings;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.MultiBufferSource;
import org.joml.Quaternionf;
import org.jspecify.annotations.Nullable;

public final class DronePreview {
    private static final Pip PIP = new Pip();
    private static boolean warned;

    private DronePreview() {
    }

    public static void render(Gfx graphics, DroneBuild build, int x0, int y0, int x1, int y1, float yawDegrees) {
        render(graphics, build, PartWear.PRISTINE, x0, y0, x1, y1, yawDegrees, null, false, 0.0);
    }

    public static void render(Gfx graphics, DroneBuild build, PartWear wear, int x0, int y0, int x1, int y1, float yawDegrees) {
        render(graphics, build, wear, x0, y0, x1, y1, yawDegrees, null, false, 0.0);
    }

    public static void render(Gfx graphics, DroneBuild build, int x0, int y0, int x1, int y1, float yawDegrees, @Nullable LedSettings leds,
                              boolean armed, double seconds) {
        render(graphics, build, PartWear.PRISTINE, x0, y0, x1, y1, yawDegrees, leds, armed, seconds);
    }

    public static void render(Gfx graphics, DroneBuild build, PartWear wear, DronePaint paint, int x0, int y0, int x1, int y1, float yawDegrees) {
        render(graphics, build, wear, paint, x0, y0, x1, y1, yawDegrees, null, false, 0.0);
    }

    public static void render(Gfx graphics, DroneBuild build, PartWear wear, int x0, int y0, int x1, int y1, float yawDegrees,
                              @Nullable LedSettings leds, boolean armed, double seconds) {
        render(graphics, build, wear, DronePaint.DEFAULT, x0, y0, x1, y1, yawDegrees, leds, armed, seconds);
    }

    public static void renderAtScale(Gfx graphics, DroneBuild build, PartWear wear, DronePaint paint, int x0, int y0, int x1, int y1,
                                     float yawDegrees, float pixelsPerMillimetre) {
        if (graphics == null || build == null || x1 - x0 < 8 || y1 - y0 < 8 || !(pixelsPerMillimetre > 0.0F)) {
            return;
        }
        try {
            DroneRenderState state = DroneVisuals.previewState(build, wear, paint);
            if (state == null || renderer() == null) {
                return;
            }
            submit(graphics, state, DroneVisuals.scaleForPixelsPerMillimetre(state, pixelsPerMillimetre), yawDegrees, x0, y0, x1, y1);
        } catch (RuntimeException e) {
            warn(e);
        }
    }

    public static Quaternionf rotation(float yawDegrees) {
        float yaw = Float.isFinite(yawDegrees) ? (float) Math.toRadians(yawDegrees) : 0.0F;
        return new Quaternionf().rotationXYZ(DroneVisuals.PREVIEW_TILT_RADIANS, 0.0F, (float) Math.PI).rotateY(yaw);
    }

    public static void render(Gfx graphics, DroneBuild build, PartWear wear, DronePaint paint, int x0, int y0, int x1, int y1, float yawDegrees,
                              @Nullable LedSettings leds, boolean armed, double seconds) {
        render(graphics, build, wear, paint, Float.NaN, x0, y0, x1, y1, yawDegrees, leds, armed, seconds);
    }

    public static void render(Gfx graphics, DroneBuild build, PartWear wear, DronePaint paint, float cameraTiltDegrees, int x0, int y0, int x1,
                              int y1, float yawDegrees) {
        render(graphics, build, wear, paint, cameraTiltDegrees, x0, y0, x1, y1, yawDegrees, null, false, 0.0);
    }

    private static void render(Gfx graphics, DroneBuild build, PartWear wear, DronePaint paint, float cameraTiltDegrees, int x0, int y0, int x1,
                               int y1, float yawDegrees, @Nullable LedSettings leds, boolean armed, double seconds) {
        if (graphics == null || build == null || x1 - x0 < 8 || y1 - y0 < 8) {
            return;
        }
        try {
            DroneRenderState state = leds == null ? DroneVisuals.previewState(build, wear, paint, cameraTiltDegrees)
                    : DroneVisuals.ledPreviewState(build, leds, armed, seconds);
            if (state == null || renderer() == null) {
                return;
            }
            submit(graphics, state, DroneVisuals.previewScale(state, x1 - x0, y1 - y0), yawDegrees, x0, y0, x1, y1);
        } catch (RuntimeException e) {
            warn(e);
        }
    }

    private static void submit(Gfx graphics, DroneRenderState state, float scale, float yawDegrees, int x0, int y0, int x1, int y1) {
        state.lightCoords = GuiModels.FULL_BRIGHT;
        ScreenRectangle placed = graphics.transformAxisAligned(new ScreenRectangle(x0, y0, x1 - x0, y1 - y0));
        Quaternionf rotation = rotation(yawDegrees);
        graphics.addGuiElement(raw -> {
            PoseStack pose = raw.pose();
            pose.pushPose();
            pose.setIdentity();
            try {
                PIP.draw(raw, placed.left(), placed.top(), placed.right(), placed.bottom(), scale, new Scene(state, rotation));
            } catch (RuntimeException e) {
                warn(e);
            } finally {
                pose.popPose();
            }
        });
    }

    private static @Nullable QuadcopterRenderer renderer() {
        return QuadcopterRenderer.current();
    }

    private static void warn(RuntimeException e) {
        if (!warned) {
            warned = true;
            Constants.LOG.error("Drohnen-Vorschau konnte nicht gezeichnet werden", e);
        }
    }

    private record Scene(DroneRenderState state, Quaternionf rotation) {
    }

    private static final class Pip extends PipRenderer<Scene> {
        @Override
        protected void renderToTexture(Scene scene, PoseStack poseStack, MultiBufferSource buffers) {
            QuadcopterRenderer renderer = renderer();
            if (renderer == null) {
                return;
            }
            GuiModels.entityLighting();
            poseStack.mulPose(scene.rotation());
            DeferredCollector collector = new DeferredCollector(buffers);
            renderer.submit(scene.state(), poseStack, collector, new CameraRenderState());
            collector.flush();
        }

        @Override
        protected float translateY(int height, int guiScale) {
            return height / 2.0F;
        }
    }
}
