package de.lardtom.propwash.api.input;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;

public interface AddonSwitch {
    ResourceLocation id();

    SwitchSpec spec();

    boolean active(Entity drone);
}
