package de.lardtom.propwash.bp.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;

public final class GuiSprites {
    private GuiSprites() {
    }

    public static boolean exists(ResourceLocation id) {
        TextureAtlasSprite sprite = Minecraft.getInstance().getGuiSprites().getSprite(id);
        return !MissingTextureAtlasSprite.getLocation().equals(sprite.contents().name());
    }
}
