package de.lardtom.propwash.mixin.guide.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import de.lardtom.propwash.bp.gui.Gfx;
import de.lardtom.propwash.guide.client.HoldToOpen;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.Slot;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(AbstractContainerScreen.class)
public abstract class AbstractContainerScreenMixin {
    @Shadow
    protected @Nullable Slot hoveredSlot;

    @Shadow
    protected int leftPos;

    @Shadow
    protected int topPos;

    @Shadow
    protected int imageWidth;

    @Inject(method = "renderTooltip", at = @At("HEAD"))
    private void propwash$flightSchoolHold(GuiGraphics graphics, int mouseX, int mouseY, CallbackInfo ci) {
        Gfx gfx = Gfx.of(graphics);
        HoldToOpen.containerFrame((AbstractContainerScreen<?>) (Object) this, gfx, this.hoveredSlot, this.leftPos, this.topPos, this.imageWidth,
                mouseX, mouseY);
        gfx.flush();
    }

    @ModifyExpressionValue(method = "renderTooltip", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screens/inventory/AbstractContainerScreen;getTooltipFromContainerItem(Lnet/minecraft/world/item/ItemStack;)Ljava/util/List;"))
    private List<Component> propwash$flightSchoolLine(List<Component> lines) {
        return HoldToOpen.withHint(lines);
    }
}
