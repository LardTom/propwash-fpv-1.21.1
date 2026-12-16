package de.lardtom.propwash.bp.gui;

import de.lardtom.propwash.mixin.ui.client.GameRendererFovInvoker;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;

public final class GuiCamera {
    private GuiCamera() {
    }

    public static float fov(Minecraft minecraft, Camera camera) {
        float partialTick = minecraft.getTimer().getGameTimeDeltaPartialTick(true);
        return (float) ((GameRendererFovInvoker) minecraft.gameRenderer).propwash$getFov(camera, partialTick, true);
    }
}
