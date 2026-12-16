package de.lardtom.propwash.bp.shim.data;

import net.minecraft.core.component.DataComponentType;

public record TooltipDisplay(boolean hideTooltip) {
    public static final TooltipDisplay DEFAULT = new TooltipDisplay(false);

    public boolean shows(DataComponentType<?> type) {
        return !this.hideTooltip;
    }
}
