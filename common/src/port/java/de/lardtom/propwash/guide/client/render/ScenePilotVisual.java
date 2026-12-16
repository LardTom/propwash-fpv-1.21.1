package de.lardtom.propwash.guide.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import de.lardtom.propwash.bp.render.gui.GuiModels;
import de.lardtom.propwash.bp.render.submit.ImmediateCollector;
import de.lardtom.propwash.bp.render.submit.SubmitNodeCollector;
import de.lardtom.propwash.guide.scene.ActorState;
import de.lardtom.propwash.guide.scene.ScenePos;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

final class ScenePilotVisual {
    private @Nullable PlayerModel<LivingEntity> model;
    private ItemStack head = ItemStack.EMPTY;
    private ItemStack hand = ItemStack.EMPTY;

    void prepare(ActorState actor, float timeTicks) {
        this.head = SceneAssets.item(actor.headItem());
        this.hand = SceneAssets.item(actor.handItem());
    }

    void submit(ActorState actor, PoseStack ps, SubmitNodeCollector collector) {
        if (!(collector instanceof ImmediateCollector immediate)) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        PlayerModel<LivingEntity> model = this.model;
        if (model == null) {
            model = new PlayerModel<>(minecraft.getEntityModels().bakeLayer(ModelLayers.PLAYER), false);
            this.model = model;
        }
        MultiBufferSource buffers = immediate.buffers();
        int light = LightTexture.FULL_BRIGHT;
        ScenePos pos = actor.position();
        float presence = actor.presence();
        ps.pushPose();
        ps.translate(pos.x(), pos.y(), pos.z());
        ps.scale(presence, presence, presence);
        ps.mulPose(Axis.YP.rotationDegrees(180.0F - actor.yaw()));
        ps.scale(-1.0F, -1.0F, 1.0F);
        ps.translate(0.0F, -1.501F, 0.0F);
        model.young = false;
        model.crouching = actor.crouching();
        model.rightArmPose = this.hand.isEmpty() ? HumanoidModel.ArmPose.EMPTY : HumanoidModel.ArmPose.ITEM;
        model.leftArmPose = HumanoidModel.ArmPose.EMPTY;
        model.head.xRot = actor.headPitch() * Mth.DEG_TO_RAD;
        model.head.yRot = 0.0F;
        model.rightArm.xRot = this.hand.isEmpty() ? 0.0F : -0.31415927F;
        model.rightArm.yRot = 0.0F;
        model.leftArm.xRot = 0.0F;
        model.rightLeg.xRot = 0.0F;
        model.leftLeg.xRot = 0.0F;
        model.hat.copyFrom(model.head);
        model.jacket.copyFrom(model.body);
        model.rightSleeve.copyFrom(model.rightArm);
        model.leftSleeve.copyFrom(model.leftArm);
        model.rightPants.copyFrom(model.rightLeg);
        model.leftPants.copyFrom(model.leftLeg);
        ResourceLocation skin = minecraft.player != null ? minecraft.player.getSkin().texture() : DefaultPlayerSkin.getDefaultTexture();
        model.renderToBuffer(ps, buffers.getBuffer(model.renderType(skin)), light, OverlayTexture.NO_OVERLAY);
        if (!this.hand.isEmpty()) {
            ps.pushPose();
            model.translateToHand(HumanoidArm.RIGHT, ps);
            ps.mulPose(Axis.XP.rotationDegrees(-90.0F));
            ps.mulPose(Axis.YP.rotationDegrees(180.0F));
            ps.translate(1.0F / 16.0F, 0.125F, -0.625F);
            GuiModels.stack(this.hand, ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, ps, buffers, light);
            ps.popPose();
        }
        if (!this.head.isEmpty()) {
            ps.pushPose();
            model.getHead().translateAndRotate(ps);
            ps.translate(0.0F, -0.25F, 0.0F);
            ps.mulPose(Axis.YP.rotationDegrees(180.0F));
            ps.scale(0.625F, -0.625F, -0.625F);
            GuiModels.stack(this.head, ItemDisplayContext.HEAD, ps, buffers, light);
            ps.popPose();
        }
        ps.popPose();
    }
}
