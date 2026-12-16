package de.lardtom.propwash.neoforge.bp.content;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import de.lardtom.propwash.Constants;
import de.lardtom.propwash.bp.gui.scene.SceneBlockExtras;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Property;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import org.joml.Quaternionf;

@EventBusSubscriber(modid = Constants.MOD_ID, value = Dist.CLIENT)
public final class CreateSceneBlocks {
    public static final ResourceLocation DEPLOYER = create("deployer");
    public static final ResourceLocation PRESS = create("mechanical_press");
    public static final ResourceLocation MIXER = create("mechanical_mixer");
    public static final ResourceLocation BELT = create("belt");
    private static volatile boolean registered;

    private CreateSceneBlocks() {
    }

    public static boolean registered() {
        return registered;
    }

    private static ResourceLocation create(String path) {
        return ResourceLocation.fromNamespaceAndPath(CreateBridge.CREATE, path);
    }

    @SubscribeEvent
    static void setup(FMLClientSetupEvent event) {
        if (!CreateBridge.createLoaded()) {
            return;
        }
        SceneBlockExtras.register(DEPLOYER, CreateSceneBlocks::deployer);
        SceneBlockExtras.register(PRESS, CreateSceneBlocks::press);
        SceneBlockExtras.register(MIXER, CreateSceneBlocks::mixer);
        SceneBlockExtras.register(BELT, CreateSceneBlocks::belt);
        registered = true;
    }

    private static void deployer(BlockState state, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        Direction facing = state.getOptionalValue(BlockStateProperties.FACING).orElse(Direction.DOWN);
        float y = horizontalAngle(facing);
        float x = facing == Direction.UP ? 270.0F : facing == Direction.DOWN ? 90.0F : 0.0F;
        boolean along = state.getProperties().stream().filter(property -> property.getName().equals("axis_along_first")).findFirst()
                .map(property -> Boolean.TRUE.equals(state.getValue(property))).orElse(false);
        float z = along ^ facing.getAxis() == Direction.Axis.Z ? 90.0F : 0.0F;
        pose.pushPose();
        centered(pose, Axis.YP.rotationDegrees(y), Axis.XP.rotationDegrees(x));
        draw(pose, buffers, state, "deployer/hand_pointing", light, overlay);
        centered(pose, Axis.ZP.rotationDegrees(z));
        draw(pose, buffers, state, "deployer/pole", light, overlay);
        pose.popPose();
    }

    private static void press(BlockState state, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        Direction facing = state.getOptionalValue(BlockStateProperties.HORIZONTAL_FACING).orElse(Direction.NORTH);
        pose.pushPose();
        centered(pose, Axis.YP.rotationDegrees(horizontalAngle(facing)));
        draw(pose, buffers, state, "mechanical_press/head", light, overlay);
        pose.popPose();
    }

    private static void mixer(BlockState state, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        draw(pose, buffers, state, "mechanical_mixer/pole", light, overlay);
        draw(pose, buffers, state, "mechanical_mixer/head", light, overlay);
    }

    private static void belt(BlockState state, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        Direction facing = state.getOptionalValue(BlockStateProperties.HORIZONTAL_FACING).orElse(Direction.EAST);
        String part = value(state, "part");
        String piece = part.equals("start") || part.equals("end") ? part : "middle";
        pose.pushPose();
        centered(pose, Axis.YP.rotationDegrees(horizontalAngle(facing)));
        for (String suffix : List.of("", "_bottom")) {
            draw(pose, buffers, state, "belt/" + piece + suffix, light, overlay);
        }
        pose.popPose();
        if (!piece.equals("middle")) {
            Direction pulley = facing.getClockWise();
            pose.pushPose();
            if (pulley.getAxis() == Direction.Axis.X) {
                centered(pose, Axis.YP.rotationDegrees(90.0F), Axis.XP.rotationDegrees(90.0F));
            } else {
                centered(pose, Axis.XP.rotationDegrees(90.0F));
            }
            draw(pose, buffers, state, "belt_pulley", light, overlay);
            pose.popPose();
        }
    }

    private static String value(BlockState state, String name) {
        for (Property<?> property : state.getProperties()) {
            if (property.getName().equals(name)) {
                return state.getValue(property).toString().toLowerCase(Locale.ROOT);
            }
        }
        return "";
    }

    private static float horizontalAngle(Direction facing) {
        if (facing.getAxis().isVertical()) {
            return 0.0F;
        }
        float angle = facing.toYRot();
        return facing.getAxis() == Direction.Axis.X ? -angle : angle;
    }

    private static void centered(PoseStack pose, Quaternionf... rotations) {
        pose.translate(0.5F, 0.5F, 0.5F);
        for (Quaternionf rotation : rotations) {
            pose.mulPose(rotation);
        }
        pose.translate(-0.5F, -0.5F, -0.5F);
    }

    private static void draw(PoseStack pose, MultiBufferSource buffers, BlockState state, String path, int light, int overlay) {
        Minecraft minecraft = Minecraft.getInstance();
        BakedModel model = minecraft.getModelManager().getModel(ModelResourceLocation.standalone(create("block/" + path)));
        if (model == minecraft.getModelManager().getMissingModel()) {
            return;
        }
        minecraft.getBlockRenderer().getModelRenderer().renderModel(pose.last(), buffers.getBuffer(Sheets.cutoutBlockSheet()), state, model,
                1.0F, 1.0F, 1.0F, light, overlay);
    }
}
