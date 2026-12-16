package de.lardtom.propwash.api.input;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;

public interface AddonAxis {
    ResourceLocation id();

    AxisSpec spec();

    double value(Entity drone);
}
