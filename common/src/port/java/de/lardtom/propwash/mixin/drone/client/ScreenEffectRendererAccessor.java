package de.lardtom.propwash.mixin.drone.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.ScreenEffectRenderer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(ScreenEffectRenderer.class)
public interface ScreenEffectRendererAccessor {
    @Invoker("renderTex")
    static void propwash$renderTex(TextureAtlasSprite sprite, PoseStack poseStack) {
        throw new AssertionError();
    }
}
