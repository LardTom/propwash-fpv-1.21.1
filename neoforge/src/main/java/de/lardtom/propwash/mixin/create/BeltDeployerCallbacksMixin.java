package de.lardtom.propwash.mixin.create;

import com.llamalad7.mixinextras.sugar.Local;
import de.lardtom.propwash.neoforge.bp.content.DeployOperation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Pseudo
@Mixin(targets = "com.simibubi.create.content.kinetics.deployer.BeltDeployerCallbacks")
public abstract class BeltDeployerCallbacksMixin {
    @ModifyVariable(method = "activate", at = @At("STORE"), ordinal = 0)
    private static boolean propwash$keepHeld(boolean keepHeld, @Local(argsOnly = true) Recipe<?> recipe, @Local(ordinal = 1) ItemStack held) {
        return DeployOperation.keepHeld(keepHeld, recipe, held);
    }
}
