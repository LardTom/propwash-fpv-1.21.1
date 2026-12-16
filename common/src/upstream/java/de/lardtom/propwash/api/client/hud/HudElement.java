package de.lardtom.propwash.api.client.hud;

import de.lardtom.propwash.bp.gui.Gfx;

@FunctionalInterface
public interface HudElement {
    void render(Gfx graphics, HudContext context);

    default boolean active(HudContext context) {
        return context.fpv() || context.lineOfSight();
    }

    default boolean replacesOsd(HudContext context) {
        return false;
    }
}
