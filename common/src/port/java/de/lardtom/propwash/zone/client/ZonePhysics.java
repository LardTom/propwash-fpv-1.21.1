package de.lardtom.propwash.zone.client;

import de.lardtom.propwash.server.client.ClientPersonalRules;
import de.lardtom.propwash.zone.ZoneField;
import net.minecraft.world.level.Level;

import java.util.List;

public final class ZonePhysics {
    private ZonePhysics() {
    }

    public static boolean update(ZoneField field, Level level, double x, double y, double z, double seconds) {
        return field.update(List.of(), level.dimension().location().toString(), ClientPersonalRules.INSTANCE.base(), x, y, z, seconds);
    }
}
