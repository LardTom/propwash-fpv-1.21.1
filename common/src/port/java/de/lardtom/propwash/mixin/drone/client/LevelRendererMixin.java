package de.lardtom.propwash.mixin.drone.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import de.lardtom.propwash.drone.client.FpvView;
import de.lardtom.propwash.drone.client.render.FpvProps;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;

@Mixin(LevelRenderer.class)
public abstract class LevelRendererMixin {
    @WrapOperation(method = "renderLevel", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/entity/EntityRenderDispatcher;shouldRender(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/client/renderer/culling/Frustum;DDD)Z"),
            require = 1)
    private boolean propwash$hidePilotBodyAtLens(EntityRenderDispatcher dispatcher, Entity entity, Frustum frustum, double camX, double camY, double camZ,
                                                 Operation<Boolean> original) {
        return !FpvView.hidesBody(entity, camX, camY, camZ) && original.call(dispatcher, entity, frustum, camX, camY, camZ);
    }

    @ModifyExpressionValue(method = "renderLevel", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;isDetached()Z"), require = 1)
    private boolean propwash$extractCameraDroneForFpvProps(boolean detached, @Local Entity entity) {
        return detached || FpvProps.extractsCameraDrone(entity);
    }

    @WrapOperation(method = "renderLevel", constant = @Constant(classValue = LocalPlayer.class), require = 1)
    private boolean propwash$showPilotBody(Object entity, Operation<Boolean> original) {
        return original.call(entity) && !FpvView.active();
    }
}
