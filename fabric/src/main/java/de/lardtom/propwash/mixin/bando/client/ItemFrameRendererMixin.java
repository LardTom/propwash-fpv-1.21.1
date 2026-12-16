package de.lardtom.propwash.mixin.bando.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import de.lardtom.propwash.bando.BandoMapItem;
import net.minecraft.client.renderer.entity.ItemFrameRenderer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ItemFrameRenderer.class)
public abstract class ItemFrameRendererMixin {
    @WrapOperation(method = "getFrameModelResourceLoc", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;is(Lnet/minecraft/world/item/Item;)Z"))
    private boolean propwash$bandoMapIsMap(ItemStack stack, Item item, Operation<Boolean> original) {
        return original.call(stack, item) || item == Items.FILLED_MAP && stack.getItem() instanceof BandoMapItem;
    }
}
