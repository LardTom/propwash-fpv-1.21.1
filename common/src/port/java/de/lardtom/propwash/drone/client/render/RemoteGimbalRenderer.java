package de.lardtom.propwash.drone.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.serialization.MapCodec;
import de.lardtom.propwash.Constants;
import de.lardtom.propwash.bp.render.client.MeshResources;
import de.lardtom.propwash.bp.render.submit.SpecialModelRenderer;
import de.lardtom.propwash.bp.render.submit.SubmitNodeCollector;
import de.lardtom.propwash.input.InputConfig;
import de.lardtom.propwash.input.RadioState;
import de.lardtom.propwash.input.StickMode;
import de.lardtom.propwash.input.StickPositions;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

import java.util.function.Consumer;

public class RemoteGimbalRenderer implements SpecialModelRenderer<RemoteGimbalRenderer.Pose> {
    public static final ResourceLocation TYPE = Constants.id("remote_gimbals");
    public static final ResourceLocation TEXTURE = Constants.id("textures/entity/remote/gimbal.png");
    public static final ResourceLocation FALLBACK_TEXTURE = ResourceLocation.withDefaultNamespace("textures/block/gray_concrete.png");
    public static final Pose NEUTRAL = new Pose(0.0F, -1.0F, 0.0F, 0.0F);
    private static final float STEPS = 32.0F;

    private static @Nullable ItemStack posedStack;
    private static @Nullable Pose posedPose;

    private final RemoteGimbalModel model;
    private int checked = -1;
    private boolean textured;

    public RemoteGimbalRenderer(RemoteGimbalModel model) {
        this.model = model;
    }

    public record Pose(float leftX, float leftY, float rightX, float rightY, Controls controls) {
        public Pose(float leftX, float leftY, float rightX, float rightY) {
            this(leftX, leftY, rightX, rightY, Controls.NEUTRAL);
        }

        public Pose {
            controls = controls == null ? Controls.NEUTRAL : controls;
        }

        public static Pose of(StickPositions sticks) {
            return of(sticks, InputConfig.get().stickMode());
        }

        public static Pose of(StickPositions sticks, StickMode mode) {
            StickPositions s = sticks.clamped();
            StickMode.Sticks placed = StickMode.orDefault(mode).place(s.roll(), s.pitch(), s.yaw(), s.throttle() * 2.0F - 1.0F);
            return new Pose(quantize(placed.leftX()), quantize(placed.leftY()), quantize(placed.rightX()), quantize(placed.rightY()));
        }

        public static Pose ofMode2(float leftX, float leftY, float rightX, float rightY, StickMode mode) {
            StickMode.Sticks placed = StickMode.orDefault(mode).fromMode2(leftX, leftY, rightX, rightY);
            return new Pose(placed.leftX(), placed.leftY(), placed.rightX(), placed.rightY());
        }
    }

    public record Controls(float switch0, float switch1, float switch2, float switch3, float button0, float button1, float button2) {
        public static final Controls NEUTRAL = new Controls(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F);

        public float switchPosition(int index) {
            return switch (index) {
                case 0 -> this.switch0;
                case 1 -> this.switch1;
                case 2 -> this.switch2;
                case 3 -> this.switch3;
                default -> 0.0F;
            };
        }

        public float buttonPress(int index) {
            return switch (index) {
                case 0 -> this.button0;
                case 1 -> this.button1;
                case 2 -> this.button2;
                default -> 0.0F;
            };
        }
    }

    public static void extractPosed(ItemStack stack, Pose pose, Runnable extract) {
        posedStack = stack;
        posedPose = pose;
        try {
            extract.run();
        } finally {
            posedStack = null;
            posedPose = null;
        }
    }

    static float quantize(float value) {
        if (Float.isNaN(value)) {
            return 0.0F;
        }
        return Math.round(Math.max(-1.0F, Math.min(1.0F, value)) * STEPS) / STEPS;
    }

    @Override
    public void submit(@Nullable Pose argument, PoseStack poseStack, SubmitNodeCollector submitNodeCollector, int lightCoords,
                       int overlayCoords, boolean hasFoil, int outlineColor) {
        Pose pose = argument != null ? argument : NEUTRAL;
        ResourceLocation texture = this.textured() ? TEXTURE : FALLBACK_TEXTURE;
        submitNodeCollector.submitModel(this.model, pose, poseStack, texture, lightCoords, overlayCoords, outlineColor);
    }

    private boolean textured() {
        int generation = MeshResources.INSTANCE.generation();
        if (generation != this.checked) {
            this.checked = generation;
            try {
                this.textured = Minecraft.getInstance().getResourceManager().getResource(TEXTURE).isPresent();
            } catch (RuntimeException e) {
                this.textured = false;
            }
        }
        return this.textured;
    }

    @Override
    public void getExtents(Consumer<Vector3fc> output) {
        this.model.setupAnim(NEUTRAL);
        this.model.root().visit(new PoseStack(), (pose, path, index, cube) -> {
            for (int corner = 0; corner < 8; corner++) {
                float x = ((corner & 1) == 0 ? cube.minX : cube.maxX) / 16.0F;
                float y = ((corner & 2) == 0 ? cube.minY : cube.maxY) / 16.0F;
                float z = ((corner & 4) == 0 ? cube.minZ : cube.maxZ) / 16.0F;
                output.accept(pose.pose().transformPosition(x, y, z, new Vector3f()));
            }
        });
    }

    @Override
    public @Nullable Pose extractArgument(ItemStack stack) {
        if (posedStack != null && stack == posedStack) {
            return posedPose;
        }
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || stack != player.getMainHandItem()) {
            return null;
        }
        RadioState radio = RadioState.INSTANCE;
        if (!radio.connected()) {
            return null;
        }
        return Pose.of(radio.sticks());
    }

    public record Unbaked() implements SpecialModelRenderer.Unbaked<Pose> {
        public static final MapCodec<Unbaked> MAP_CODEC = MapCodec.unit(new Unbaked());

        @Override
        public @Nullable SpecialModelRenderer<Pose> bake(SpecialModelRenderer.BakingContext context) {
            return new RemoteGimbalRenderer(new RemoteGimbalModel(RemoteGimbalModel.createLayer().bakeRoot()));
        }

        @Override
        public MapCodec<Unbaked> type() {
            return MAP_CODEC;
        }
    }
}
