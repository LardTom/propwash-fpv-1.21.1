package de.lardtom.propwash.fabric.bp.gui;

import de.lardtom.propwash.registry.client.ClientRegistrar;
import de.lardtom.propwash.registry.client.MenuScreenFactory;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.MenuAccess;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.fabricmc.fabric.api.resource.IdentifiableResourceReloadListener;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.PreparableReloadListener;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.profiling.ProfilerFiller;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

public final class FabricGui {
    private FabricGui() {
    }

    public static void init() {
        ClientRegistrar.flushReloadListeners((id, listener) -> ResourceManagerHelper.get(PackType.CLIENT_RESOURCES)
                .registerReloadListener(new IdentifiableResourceReloadListener() {
                    @Override
                    public ResourceLocation getFabricId() {
                        return id;
                    }

                    @Override
                    public CompletableFuture<Void> reload(PreparableReloadListener.PreparationBarrier barrier, ResourceManager manager,
                                                          ProfilerFiller prepare, ProfilerFiller apply, Executor background, Executor game) {
                        return listener.reload(barrier, manager, prepare, apply, background, game);
                    }
                }));
        ClientRegistrar.flushMenuScreens(new ClientRegistrar.MenuScreenSink() {
            @Override
            public <M extends AbstractContainerMenu, U extends Screen & MenuAccess<M>> void register(MenuType<? extends M> type,
                                                                                                   MenuScreenFactory<M, U> factory) {
                MenuScreens.<M, U>register(type, factory::create);
            }
        });
    }
}
