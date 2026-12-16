package de.lardtom.propwash.drone.client;

import de.lardtom.propwash.drone.PilotBodyRules;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.SectionPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;

public final class PilotBody {
    private static long heldTicks;
    private static boolean lastHeld;

    private PilotBody() {
    }

    public static boolean idle(Object entity) {
        return FpvView.isPilotBody(entity);
    }

    public static void clearInput(LocalPlayer player) {
        Input input = player.input;
        input.up = false;
        input.down = false;
        input.left = false;
        input.right = false;
        input.jumping = false;
        input.shiftKeyDown = false;
        input.leftImpulse = 0.0F;
        input.forwardImpulse = 0.0F;
        player.xxa = 0.0F;
        player.yya = 0.0F;
        player.zza = 0.0F;
        player.setJumping(false);
    }

    public static boolean held(Object entity) {
        if (!(entity instanceof Entity body) || !FpvView.isPilotBody(entity)) {
            return false;
        }
        boolean held = !surroundingsLoaded(body);
        lastHeld = held;
        if (held) {
            heldTicks++;
        }
        return held;
    }

    public static boolean reportsPosition(LocalPlayer player) {
        return FpvView.isPilotBody(player) && surroundingsLoaded(player);
    }

    public static boolean surroundingsLoaded(Entity body) {
        Level level = body.level();
        int cx = SectionPos.blockToSectionCoord(body.getBlockX());
        int cz = SectionPos.blockToSectionCoord(body.getBlockZ());
        for (int dx = -PilotBodyRules.LOADED_RADIUS; dx <= PilotBodyRules.LOADED_RADIUS; dx++) {
            for (int dz = -PilotBodyRules.LOADED_RADIUS; dz <= PilotBodyRules.LOADED_RADIUS; dz++) {
                if (!level.getChunkSource().hasChunk(cx + dx, cz + dz)) {
                    return false;
                }
            }
        }
        return true;
    }

    public static long heldTicks() {
        return heldTicks;
    }

    public static boolean lastHeld() {
        return lastHeld;
    }
}
