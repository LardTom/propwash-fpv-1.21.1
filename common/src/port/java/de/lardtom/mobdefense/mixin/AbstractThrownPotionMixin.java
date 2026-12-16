package de.lardtom.mobdefense.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import de.lardtom.mobdefense.payload.PotionPayloads;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(ThrownPotion.class)
public abstract class AbstractThrownPotionMixin {
    @WrapMethod(method = "onHit")
    private void mobdefense$shieldPlayers(HitResult hit, Operation<Void> original) {
        ThrownPotion potion = (ThrownPotion) (Object) this;
        if (potion.level() instanceof ServerLevel level) {
            PotionPayloads.onHit(potion, level, potion.getItem(), hit, () -> original.call(hit));
        } else {
            original.call(hit);
        }
    }
}
