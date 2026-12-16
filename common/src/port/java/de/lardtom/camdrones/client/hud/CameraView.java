package de.lardtom.camdrones.client.hud;

import de.lardtom.camdrones.CamDrones;
import de.lardtom.propwash.api.client.hud.HudContext;
import de.lardtom.propwash.api.client.hud.HudElement;
import de.lardtom.propwash.bp.gui.Gfx;

public final class CameraView implements HudElement {
    public static final String ID = CamDrones.MOD_ID + ":camera_view";

    @Override
    public boolean active(HudContext context) {
        return false;
    }

    @Override
    public void render(Gfx graphics, HudContext context) {
    }
}
