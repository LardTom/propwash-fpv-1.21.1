package de.lardtom.propwash.registry.client;

import net.minecraft.client.DeltaTracker;
import de.lardtom.propwash.bp.gui.Gfx;

@FunctionalInterface
public interface HudLayer {
    void extract(Gfx graphics, DeltaTracker deltaTracker);
}
