package de.lardtom.propwash.api.drone;

import com.mojang.serialization.Codec;
import net.minecraft.resources.ResourceLocation;

public interface DroneDataKey<T> {
    enum Sync {
        NONE,
        TRACKING
    }

    ResourceLocation id();

    Codec<T> codec();

    T defaultValue();

    Sync sync();
}
