package de.lardtom.propwash.dev.loader;

import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModLoadingContext;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;
import java.util.Objects;

public final class LoaderNamespaceProbe {
    private LoaderNamespaceProbe() {
    }

    public static String register(List<ResourceLocation> ids) {
        ModContainer container = ModLoadingContext.get().getActiveContainer();
        IEventBus bus = Objects.requireNonNull(container.getEventBus(), "Mod-Bus von " + container.getModId());
        for (ResourceLocation id : ids) {
            DeferredRegister.Items items = DeferredRegister.createItems(id.getNamespace());
            items.registerSimpleItem(id.getPath());
            items.register(bus);
        }
        return container.getModId();
    }
}
