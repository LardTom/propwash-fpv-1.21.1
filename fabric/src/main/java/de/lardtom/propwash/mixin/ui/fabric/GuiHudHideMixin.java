package de.lardtom.propwash.mixin.ui.fabric;

import de.lardtom.propwash.bp.gui.HudLayers;
import de.lardtom.propwash.registry.client.HudVisibility;
import de.lardtom.propwash.registry.client.VanillaHudLayer;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.Gui;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Gui.class)
public abstract class GuiHudHideMixin {
    @Inject(method = "renderCameraOverlays", at = @At("HEAD"), cancellable = true)
    private void propwash$hideCameraOverlays(CallbackInfo ci) {
        if (HudLayers.hidden(VanillaHudLayer.CAMERA_OVERLAYS)) {
            ci.cancel();
        }
    }

    @Inject(method = "renderCrosshair", at = @At("HEAD"), cancellable = true)
    private void propwash$hideCrosshair(CallbackInfo ci) {
        if (HudLayers.hidden(VanillaHudLayer.CROSSHAIR)) {
            ci.cancel();
        }
    }

    @Inject(method = "renderItemHotbar", at = @At("HEAD"), cancellable = true)
    private void propwash$hideItemHotbar(CallbackInfo ci) {
        if (HudLayers.hidden(VanillaHudLayer.HOTBAR)) {
            ci.cancel();
        }
    }

    @Inject(method = "renderHearts", at = @At("HEAD"), cancellable = true)
    private void propwash$hideHearts(CallbackInfo ci) {
        if (HudLayers.hidden(VanillaHudLayer.HEALTH)) {
            ci.cancel();
        }
    }

    @Inject(method = "renderArmor", at = @At("HEAD"), cancellable = true)
    private static void propwash$hideArmor(CallbackInfo ci) {
        if (HudLayers.hidden(VanillaHudLayer.ARMOR)) {
            ci.cancel();
        }
    }

    @Inject(method = "renderFood", at = @At("HEAD"), cancellable = true)
    private void propwash$hideFood(CallbackInfo ci) {
        if (HudLayers.hidden(VanillaHudLayer.FOOD)) {
            ci.cancel();
        }
    }

    @Inject(method = "renderVehicleHealth", at = @At("HEAD"), cancellable = true)
    private void propwash$hideVehicleHealth(CallbackInfo ci) {
        if (HudLayers.hidden(VanillaHudLayer.VEHICLE_HEALTH)) {
            ci.cancel();
        }
    }

    @Inject(method = "renderExperienceLevel", at = @At("HEAD"), cancellable = true)
    private void propwash$hideExperienceLevel(CallbackInfo ci) {
        if (HudLayers.hidden(VanillaHudLayer.EXPERIENCE_LEVEL)) {
            ci.cancel();
        }
    }

    @Inject(method = "renderExperienceBar", at = @At("HEAD"), cancellable = true)
    private void propwash$hideExperienceBar(CallbackInfo ci) {
        if (HudLayers.hidden(VanillaHudLayer.INFO_BAR)) {
            ci.cancel();
        }
    }

    @Inject(method = "renderJumpMeter", at = @At("HEAD"), cancellable = true)
    private void propwash$hideJumpMeter(CallbackInfo ci) {
        if (HudLayers.hidden(VanillaHudLayer.INFO_BAR)) {
            ci.cancel();
        }
    }

    @Inject(method = "renderSelectedItemName", at = @At("HEAD"), cancellable = true)
    private void propwash$hideSelectedItemName(CallbackInfo ci) {
        if (HudLayers.hidden(VanillaHudLayer.HELD_ITEM_NAME)) {
            ci.cancel();
        }
    }

    @Inject(method = "renderEffects", at = @At("HEAD"), cancellable = true)
    private void propwash$hideEffects(CallbackInfo ci) {
        if (HudLayers.hidden(VanillaHudLayer.EFFECTS)) {
            ci.cancel();
        }
    }

    @Inject(method = "renderScoreboardSidebar", at = @At("HEAD"), cancellable = true)
    private void propwash$hideScoreboardSidebar(CallbackInfo ci) {
        if (HudLayers.hidden(VanillaHudLayer.SCOREBOARD)) {
            ci.cancel();
        }
    }

    @Inject(method = "renderOverlayMessage", at = @At("HEAD"), cancellable = true)
    private void propwash$hideOverlayMessage(CallbackInfo ci) {
        if (HudLayers.hidden(VanillaHudLayer.OVERLAY_MESSAGE)) {
            ci.cancel();
        }
    }

    @Inject(method = "renderTitle", at = @At("HEAD"), cancellable = true)
    private void propwash$hideTitle(CallbackInfo ci) {
        if (HudLayers.hidden(VanillaHudLayer.TITLE)) {
            ci.cancel();
        }
    }

    @Inject(method = "renderChat", at = @At("HEAD"), cancellable = true)
    private void propwash$hideChat(GuiGraphics graphics, DeltaTracker deltaTracker, CallbackInfo ci) {
        HudLayers.render(graphics, deltaTracker, HudVisibility.WITH_HUD);
        if (HudLayers.hidden(VanillaHudLayer.CHAT)) {
            ci.cancel();
        }
    }

    @Inject(method = "renderSleepOverlay", at = @At("RETURN"))
    private void propwash$alwaysLayers(GuiGraphics graphics, DeltaTracker deltaTracker, CallbackInfo ci) {
        HudLayers.render(graphics, deltaTracker, HudVisibility.ALWAYS);
    }

    @Inject(method = "renderTabList", at = @At("HEAD"), cancellable = true)
    private void propwash$hideTabList(CallbackInfo ci) {
        if (HudLayers.hidden(VanillaHudLayer.PLAYER_LIST)) {
            ci.cancel();
        }
    }
}
