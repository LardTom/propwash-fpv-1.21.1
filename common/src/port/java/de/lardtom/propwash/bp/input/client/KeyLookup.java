package de.lardtom.propwash.bp.input.client;

import de.lardtom.propwash.registry.client.ClientRegistrar;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import org.jspecify.annotations.Nullable;

public final class KeyLookup {
    private KeyLookup() {
    }

    public static @Nullable KeyMapping get(String name) {
        for (KeyMapping mapping : ClientRegistrar.keyMappings()) {
            if (mapping.getName().equals(name)) {
                return mapping;
            }
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft == null || minecraft.options == null) {
            return null;
        }
        for (KeyMapping mapping : minecraft.options.keyMappings) {
            if (mapping.getName().equals(name)) {
                return mapping;
            }
        }
        return null;
    }
}
