package de.lardtom.propwash.api.part;

import net.minecraft.resources.ResourceLocation;

public sealed interface PartDefinition permits FrameDefinition, StackDefinition, MotorDefinition, PropDefinition, BatteryDefinition,
        VideoDefinition, AccessoryDefinition {
    ResourceLocation id();

    PartKind kind();

    PartBasics basics();

    default double massGrams() {
        return this.basics().massGrams();
    }
}
