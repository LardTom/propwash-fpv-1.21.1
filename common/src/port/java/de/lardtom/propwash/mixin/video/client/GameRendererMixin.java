package de.lardtom.propwash.mixin.video.client;

import de.lardtom.propwash.bp.render.pass.LevelView;
import de.lardtom.propwash.bp.render.pass.PassShaders;
import de.lardtom.propwash.bp.render.pass.Readback;
import de.lardtom.propwash.drone.client.FpvView;
import de.lardtom.propwash.video.client.FpvLens;
import de.lardtom.propwash.video.client.HeadlightPass;
import de.lardtom.propwash.video.client.VideoPass;
import de.lardtom.propwash.video.client.VideoState;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.server.packs.resources.ResourceProvider;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    @Shadow
    private boolean panoramicMode;

    @Unique
    private boolean propwash$fovLatched;

    @Inject(method = "getFov", at = @At("RETURN"), cancellable = true, require = 1)
    private void propwash$fpvFov(Camera camera, float partialTick, boolean useFovSetting, CallbackInfoReturnable<Double> cir) {
        if (this.panoramicMode) {
            FpvLens.INSTANCE.clear();
            return;
        }
        if (!useFovSetting || !this.propwash$fovLatched && !FpvView.active()) {
            return;
        }
        float fov = VideoState.INSTANCE.cameraFov();
        this.propwash$fovLatched = fov > 0.0F;
        if (fov > 0.0F) {
            cir.setReturnValue((double) fov);
        }
    }

    @Inject(method = "render", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/pipeline/RenderTarget;bindWrite(Z)V", ordinal = 0), require = 1)
    private void propwash$videoFeed(CallbackInfo ci) {
        Readback.poll();
        VideoPass.INSTANCE.apply(Minecraft.getInstance().getMainRenderTarget());
    }

    @ModifyArg(method = "renderLevel",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GameRenderer;getProjectionMatrix(D)Lorg/joml/Matrix4f;", ordinal = 0),
            require = 1)
    private double propwash$levelFov(double fov) {
        LevelView.capture(fov);
        return fov;
    }

    @ModifyArg(method = "renderLevel",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GameRenderer;resetProjectionMatrix(Lorg/joml/Matrix4f;)V"),
            require = 1)
    private Matrix4f propwash$levelProjection(Matrix4f projection) {
        HeadlightPass.INSTANCE.captureProjection(projection);
        return projection;
    }

    @Inject(method = "renderLevel",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/LevelRenderer;renderLevel(Lnet/minecraft/client/DeltaTracker;ZLnet/minecraft/client/Camera;Lnet/minecraft/client/renderer/GameRenderer;Lnet/minecraft/client/renderer/LightTexture;Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;)V",
                    shift = At.Shift.AFTER),
            require = 1)
    private void propwash$headlight(CallbackInfo ci) {
        HeadlightPass.INSTANCE.apply(Minecraft.getInstance().getMainRenderTarget());
    }

    @Inject(method = "reloadShaders", at = @At("TAIL"), require = 1)
    private void propwash$passShaders(ResourceProvider provider, CallbackInfo ci) {
        PassShaders.reload(provider);
    }
}
