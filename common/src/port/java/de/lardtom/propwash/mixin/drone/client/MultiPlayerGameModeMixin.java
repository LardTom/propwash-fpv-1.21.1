package de.lardtom.propwash.mixin.drone.client;

import de.lardtom.propwash.bp.drone.CreativeHits;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MultiPlayerGameMode.class)
public abstract class MultiPlayerGameModeMixin {
    @Shadow
    private int destroyDelay;

    @Inject(method = "attack", at = @At("TAIL"), require = 1)
    private void propwash$creativeHitDelay(Player player, Entity target, CallbackInfo ci) {
        if (CreativeHits.delaysBreaking(player, target)) {
            this.destroyDelay = CreativeHits.DESTROY_DELAY;
        }
    }
}
