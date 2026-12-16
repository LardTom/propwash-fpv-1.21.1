package de.lardtom.propwash.drone.client.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import de.lardtom.propwash.Constants;
import de.lardtom.propwash.bp.render.submit.CameraRenderState;
import de.lardtom.propwash.bp.render.submit.ImmediateCollector;
import de.lardtom.propwash.bp.render.submit.ItemModelResolver;
import de.lardtom.propwash.bp.render.submit.SubmitNodeCollector;
import de.lardtom.propwash.compat.flashback.client.ReplayView;
import de.lardtom.propwash.compat.iris.client.IrisCompat;
import de.lardtom.propwash.drone.QuadcopterEntity;
import de.lardtom.propwash.drone.client.FpvView;
import de.lardtom.propwash.drone.client.PilotSession;
import de.lardtom.propwash.drone.operator.client.GimbalHead;
import de.lardtom.propwash.video.client.SpectateSession;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;

import java.util.Map;
import java.util.WeakHashMap;
import org.jspecify.annotations.Nullable;

public class QuadcopterRenderer extends EntityRenderer<QuadcopterEntity> {
    public static final float SHADOW_STRENGTH = 0.55F;

    private static int fpvShadowBodies;
    private static @Nullable QuadcopterRenderer current;

    private final ItemModelResolver itemModelResolver;
    private final Map<QuadcopterEntity, DroneRenderState> states = new WeakHashMap<>();
    private final CameraRenderState camera = new CameraRenderState();

    public QuadcopterRenderer(EntityRendererProvider.Context context) {
        super(context);
        current = this;
        this.itemModelResolver = ItemModelResolver.INSTANCE;
        this.shadowRadius = 0.3F;
        this.shadowStrength = SHADOW_STRENGTH;
        try {
            DroneRenderResources.INSTANCE.onResourceManagerReload(context.getResourceManager());
        } catch (RuntimeException e) {
            Constants.LOG.error("Drohnen-Renderer: Laden der Render-Ressourcen fehlgeschlagen", e);
        }
    }

    public DroneRenderState createRenderState() {
        return new DroneRenderState();
    }

    @Override
    public ResourceLocation getTextureLocation(QuadcopterEntity entity) {
        return TextureAtlas.LOCATION_BLOCKS;
    }

    @Override
    public boolean shouldRender(QuadcopterEntity entity, Frustum culler, double camX, double camY, double camZ) {
        boolean shadowPass = IrisCompat.renderingShadowPass();
        if (shadowPass && !DroneRenderConfig.get().shadow) {
            return false;
        }
        if (isOwnFpvDrone(entity)) {
            return shadowPass || FpvProps.enabled() || AccessoryDisplayState.shownInOwnFpv(entity);
        }
        if (ReplayView.hides(entity, camX, camY, camZ, Minecraft.getInstance().gameRenderer.getMainCamera().getLookVector())) {
            return false;
        }
        double dx = entity.getX() - camX;
        double dy = entity.getY() - camY;
        double dz = entity.getZ() - camZ;
        double range = DroneRenderConfig.get().renderDistance * Entity.getViewScale();
        if (dx * dx + dy * dy + dz * dz > range * range) {
            return false;
        }
        AABB box = cullingBox(entity).inflate(0.5);
        if (box.hasNaN() || box.getSize() == 0.0) {
            return true;
        }
        return culler.isVisible(box);
    }

    public static boolean isOwnFpvDrone(QuadcopterEntity entity) {
        PilotSession session = PilotSession.INSTANCE;
        return (session.isFpv() && session.drone() == entity) || (FpvView.spectating() && SpectateSession.INSTANCE.drone() == entity);
    }

    public static @Nullable QuadcopterRenderer current() {
        return current;
    }

    private static AABB cullingBox(QuadcopterEntity entity) {
        AABB box = entity.getBoundingBoxForCulling();
        float radius = DroneVisuals.estimatedRadiusBlocks(entity.build()) * entity.scale();
        return box.inflate(radius, radius, radius);
    }

    public void extractRenderState(QuadcopterEntity entity, DroneRenderState state, float partialTicks) {
        state.entityType = entity.getType();
        state.x = Mth.lerp(partialTicks, entity.xOld, entity.getX());
        state.y = Mth.lerp(partialTicks, entity.yOld, entity.getY());
        state.z = Mth.lerp(partialTicks, entity.zOld, entity.getZ());
        state.isInvisible = entity.isInvisible();
        state.ageInTicks = entity.tickCount + partialTicks;
        state.boundingBoxWidth = entity.getBbWidth();
        state.boundingBoxHeight = entity.getBbHeight();
        state.eyeHeight = entity.getEyeHeight();
        state.isDiscrete = entity.isDiscrete();
        state.displayFireAnimation = entity.displayFireAnimation();
        state.nameTag = this.shouldShowName(entity) ? entity.getDisplayName() : null;
        state.distanceToCameraSq = this.entityRenderDispatcher.distanceToSqr(entity);
        DroneVisuals.fillFromEntity(state, entity, partialTicks);
        boolean own = isOwnFpvDrone(entity);
        state.shadowPass = IrisCompat.renderingShadowPass();
        state.hidden = own;
        state.fpvGeometry = null;
        state.fpvGuards = FpvGuardMesh.EMPTY;
        FpvProps.clearArms(state);
        if (own && state.shadowPass && DroneVisuals.placeAtDisplayedPose(state, entity)) {
            state.hidden = false;
            fpvShadowBodies++;
        }
        ItemStack cargo = entity.cargoDisplay();
        state.hasCargo = !cargo.isEmpty() && !state.hidden;
        if (state.hasCargo) {
            this.itemModelResolver.updateForNonLiving(state.cargo, cargo, ItemDisplayContext.GROUND, entity);
        } else {
            state.cargo.clear();
        }
        state.accessoryDisplay.extract(entity, state, this.itemModelResolver);
        GimbalHead.extract(entity, state);
        if (own) {
            state.nameTag = null;
            state.shadowPieces.clear();
            state.leashStates = null;
            state.displayFireAnimation = false;
        }
        if (state.hidden) {
            FpvProps.prepare(state, entity);
        }
    }

    public static int fpvShadowBodies() {
        return fpvShadowBodies;
    }

    @Override
    protected float getShadowRadius(QuadcopterEntity entity) {
        DroneRenderState state = this.states.get(entity);
        if (!DroneRenderConfig.get().shadow || state == null || state.hidden) {
            return 0.0F;
        }
        float scale = state.entityScale;
        return Math.max(0.12F * scale, Math.min(0.7F * scale, state.visualRadius * 0.75F));
    }

    @Override
    public void render(QuadcopterEntity entity, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light) {
        DroneRenderState state = this.states.computeIfAbsent(entity, e -> this.createRenderState());
        this.extractRenderState(entity, state, partialTick);
        state.lightCoords = light;
        this.camera.set(Minecraft.getInstance().gameRenderer.getMainCamera(), RenderSystem.getProjectionMatrix(), partialTick);
        this.submit(state, poseStack, new ImmediateCollector(buffers), this.camera);
        if (!state.hidden && state.nameTag != null) {
            super.render(entity, yaw, partialTick, poseStack, buffers, light);
        }
    }

    public void submit(DroneRenderState state, PoseStack poseStack, SubmitNodeCollector submitNodeCollector, CameraRenderState camera) {
        if (state.hidden) {
            if (!FpvPropPass.take(state)) {
                FpvProps.submit(state, poseStack, submitNodeCollector, camera);
                state.accessoryDisplay.submitAtLens(state, poseStack, submitNodeCollector, camera);
            }
            return;
        }
        DroneVisuals.submit(state, poseStack, submitNodeCollector);
        state.accessoryDisplay.submit(state, poseStack, submitNodeCollector);
    }
}
