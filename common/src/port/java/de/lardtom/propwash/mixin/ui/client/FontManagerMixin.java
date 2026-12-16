package de.lardtom.propwash.mixin.ui.client;

import net.minecraft.client.gui.font.FontManager;
import net.minecraft.client.gui.font.FontSet;
import net.minecraft.resources.ResourceLocation;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Map;

@Mixin(FontManager.class)
public abstract class FontManagerMixin {
    @Shadow
    @Final
    private Map<ResourceLocation, FontSet> fontSets;

    @Shadow
    private volatile @Nullable FontSet lastFontSetCache;

    @Inject(method = "getFontSetCached", at = @At("HEAD"))
    private void propwash$dropClosedFontSet(ResourceLocation id, CallbackInfoReturnable<FontSet> cir) {
        FontSet cached = this.lastFontSetCache;
        if (cached != null && id.equals(cached.name()) && this.fontSets.get(id) != cached) {
            this.lastFontSetCache = null;
        }
    }
}
