package de.lardtom.propwash.mixin.create;

import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;

@Pseudo
@Mixin(targets = "com.simibubi.create.content.kinetics.deployer.DeployerFakePlayer")
public interface DeployerFakePlayerAccessor {
    @Accessor("spawnedItemEffects")
    void propwash$setSpawnedItemEffects(ItemStack stack);
}
