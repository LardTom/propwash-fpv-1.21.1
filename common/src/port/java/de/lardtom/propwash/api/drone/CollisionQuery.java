package de.lardtom.propwash.api.drone;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

import java.util.Optional;

public interface CollisionQuery {
    enum Side {
        CLIENT,
        SERVER
    }

    Entity drone();

    DroneView view();

    Optional<Player> pilot();

    Side side();

    boolean autonomous();

    boolean switchActive(ResourceLocation id);

    double axis(ResourceLocation id);
}
