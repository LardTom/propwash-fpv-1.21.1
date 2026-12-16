package de.lardtom.propwash.api.client;

import net.minecraft.resources.ResourceLocation;

public interface WorkbenchExtension {
    ResourceLocation id();

    default int order() {
        return 1000;
    }

    void init(WorkbenchContext context);
}
