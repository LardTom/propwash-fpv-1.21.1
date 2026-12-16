package de.lardtom.propwash.neoforge.bp.gui;

import de.lardtom.propwash.Constants;
import de.lardtom.propwash.bp.gui.HudLayers;
import de.lardtom.propwash.registry.client.ClientRegistrar;
import de.lardtom.propwash.registry.client.HudVisibility;
import de.lardtom.propwash.registry.client.MenuScreenFactory;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.MenuAccess;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import de.lardtom.propwash.registry.client.VanillaHudLayer;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.common.NeoForge;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class NeoForgeGui {
    private static final Map<ResourceLocation, VanillaHudLayer> VANILLA = new HashMap<>();

    private NeoForgeGui() {
    }

    public static void init() {
        for (VanillaHudLayer layer : VanillaHudLayer.values()) {
            for (ResourceLocation id : vanillaIds(layer)) {
                VANILLA.put(id, layer);
            }
        }
        IEventBus bus = ModList.get().getModContainerById(Constants.MOD_ID).orElseThrow().getEventBus();
        bus.addListener(NeoForgeGui::layers);
        bus.addListener(NeoForgeGui::menuScreens);
        bus.addListener(NeoForgeGui::reloadListeners);
        NeoForge.EVENT_BUS.addListener(NeoForgeGui::hideVanilla);
    }

    private static void layers(RegisterGuiLayersEvent event) {
        event.registerBelow(VanillaGuiLayers.CHAT, ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, "hud"),
                (graphics, deltaTracker) -> HudLayers.render(graphics, deltaTracker, HudVisibility.WITH_HUD));
        event.registerAbove(VanillaGuiLayers.SLEEP_OVERLAY, ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, "hud_always"),
                (graphics, deltaTracker) -> HudLayers.render(graphics, deltaTracker, HudVisibility.ALWAYS));
    }

    private static void reloadListeners(RegisterClientReloadListenersEvent event) {
        ClientRegistrar.flushReloadListeners((id, listener) -> event.registerReloadListener(listener));
    }

    private static void menuScreens(RegisterMenuScreensEvent event) {
        ClientRegistrar.flushMenuScreens(new ClientRegistrar.MenuScreenSink() {
            @Override
            public <M extends AbstractContainerMenu, U extends Screen & MenuAccess<M>> void register(MenuType<? extends M> type,
                                                                                                   MenuScreenFactory<M, U> factory) {
                event.<M, U>register(type, factory::create);
            }
        });
    }

    private static void hideVanilla(RenderGuiLayerEvent.Pre event) {
        VanillaHudLayer layer = VANILLA.get(event.getName());
        if (layer != null && HudLayers.hidden(layer)) {
            event.setCanceled(true);
        }
    }

    static List<ResourceLocation> vanillaIds(VanillaHudLayer layer) {
        return switch (layer) {
            case CAMERA_OVERLAYS -> List.of(VanillaGuiLayers.CAMERA_OVERLAYS);
            case CROSSHAIR -> List.of(VanillaGuiLayers.CROSSHAIR);
            case HOTBAR -> List.of(VanillaGuiLayers.HOTBAR);
            case HEALTH -> List.of(VanillaGuiLayers.PLAYER_HEALTH);
            case ARMOR -> List.of(VanillaGuiLayers.ARMOR_LEVEL);
            case FOOD -> List.of(VanillaGuiLayers.FOOD_LEVEL);
            case AIR -> List.of(VanillaGuiLayers.AIR_LEVEL);
            case VEHICLE_HEALTH -> List.of(VanillaGuiLayers.VEHICLE_HEALTH);
            case EXPERIENCE_LEVEL -> List.of(VanillaGuiLayers.EXPERIENCE_LEVEL);
            case INFO_BAR -> List.of(VanillaGuiLayers.EXPERIENCE_BAR, VanillaGuiLayers.JUMP_METER);
            case HELD_ITEM_NAME -> List.of(VanillaGuiLayers.SELECTED_ITEM_NAME);
            case EFFECTS -> List.of(VanillaGuiLayers.EFFECTS);
            case BOSS_BAR -> List.of(VanillaGuiLayers.BOSS_OVERLAY);
            case SCOREBOARD -> List.of(VanillaGuiLayers.SCOREBOARD_SIDEBAR);
            case OVERLAY_MESSAGE -> List.of(VanillaGuiLayers.OVERLAY_MESSAGE);
            case TITLE -> List.of(VanillaGuiLayers.TITLE);
            case CHAT -> List.of(VanillaGuiLayers.CHAT);
            case PLAYER_LIST -> List.of(VanillaGuiLayers.TAB_LIST);
        };
    }
}
