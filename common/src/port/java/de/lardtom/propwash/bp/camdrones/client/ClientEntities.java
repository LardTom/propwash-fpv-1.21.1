package de.lardtom.propwash.bp.camdrones.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

import java.util.UUID;

public final class ClientEntities {
    private ClientEntities() {
    }

    public static @Nullable Entity byUuid(Level level, @Nullable UUID id) {
        if (id == null || !(level instanceof ClientLevel client)) {
            return null;
        }
        for (Entity entity : client.entitiesForRendering()) {
            if (id.equals(entity.getUUID())) {
                return entity;
            }
        }
        return null;
    }
}
