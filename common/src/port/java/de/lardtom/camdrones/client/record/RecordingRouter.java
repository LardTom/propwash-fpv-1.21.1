package de.lardtom.camdrones.client.record;

import de.lardtom.camdrones.client.gimbal.model.CameraActions;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;

public final class RecordingRouter {
    private RecordingRouter() {
    }

    public static void init() {
    }

    public static void tick(Minecraft minecraft) {
    }

    public static CameraActions.Camera camera(Entity drone, boolean liveView, CameraActions.Camera direct) {
        return direct;
    }
}
