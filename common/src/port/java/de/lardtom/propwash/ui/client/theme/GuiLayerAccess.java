package de.lardtom.propwash.ui.client.theme;

import de.lardtom.propwash.bp.gui.Gfx;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import org.jspecify.annotations.Nullable;

public interface GuiLayerAccess {
    Gfx propwash$renderState();

    @Nullable ScreenRectangle propwash$scissor();
}
