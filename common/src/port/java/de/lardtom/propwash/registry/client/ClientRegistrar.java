package de.lardtom.propwash.registry.client;

import com.mojang.blaze3d.platform.InputConstants;
import de.lardtom.propwash.Constants;
import de.lardtom.propwash.bp.gui.HudLayers;
import de.lardtom.propwash.platform.client.ClientServices;
import net.minecraft.client.KeyMapping;
import net.minecraft.server.packs.resources.PreparableReloadListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.MenuAccess;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.resources.ResourceLocation;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

public final class ClientRegistrar {
    public static final ResourceLocation KEY_CATEGORY_ID = Constants.id("main");

    private static @Nullable String keyCategory;
    private static final List<KeyMapping> KEY_MAPPINGS = new ArrayList<>();
    private static boolean keysFrozen;

    private ClientRegistrar() {
    }

    public static synchronized String keyCategory() {
        if (keyCategory == null) {
            keyCategory = ClientServices.PLATFORM.createKeyCategory(KEY_CATEGORY_ID);
        }
        return keyCategory;
    }

    public static KeyMapping keyMapping(String name, int defaultKey) {
        return keyMapping(name, InputConstants.Type.KEYSYM, defaultKey);
    }

    public static KeyMapping keyMapping(String name, InputConstants.Type type, int defaultValue) {
        checkOpen(keysFrozen, "Tastenbelegung " + name);
        KeyMapping mapping = new KeyMapping("key." + Constants.MOD_ID + "." + name, type, defaultValue, keyCategory());
        KEY_MAPPINGS.add(mapping);
        return mapping;
    }

    public static KeyMapping registerKeyMapping(KeyMapping mapping) {
        checkOpen(keysFrozen, "Tastenbelegung " + mapping.getName());
        KEY_MAPPINGS.add(mapping);
        return mapping;
    }

    public static List<KeyMapping> keyMappings() {
        return Collections.unmodifiableList(KEY_MAPPINGS);
    }

    public static List<KeyMapping> freezeKeyMappings() {
        keysFrozen = true;
        return keyMappings();
    }

    public static @Nullable String createdKeyCategory() {
        return keyCategory;
    }

    private static void checkOpen(boolean frozen, String what) {
        if (frozen) {
            throw new IllegalStateException(what + " zu spät registriert (nur in der Client-init() des Moduls)");
        }
    }

    private static @Nullable ConfigScreenFactory configScreen;

    public static void hudLayer(ResourceLocation id, HudLayer layer) {
        hudLayer(id, layer, HudVisibility.WITH_HUD);
    }

    public static void hudLayer(ResourceLocation id, HudLayer layer, HudVisibility visibility) {
        HudLayers.register(id, layer, visibility);
    }

    public static void hideVanillaHud(VanillaHudLayer layer, BooleanSupplier hideWhen) {
        HudLayers.hide(layer, hideWhen);
    }

    public static synchronized void configScreen(ConfigScreenFactory factory) {
        if (configScreen != null) {
            throw new IllegalStateException("Konfigurations-Fenster schon registriert");
        }
        configScreen = factory;
    }

    public static synchronized @Nullable ConfigScreenFactory configScreenFactory() {
        return configScreen;
    }

    private static final List<MenuScreenEntry<?, ?>> MENU_SCREENS = new ArrayList<>();
    private static boolean screensFrozen;

    public static synchronized <M extends AbstractContainerMenu, U extends Screen & MenuAccess<M>> void menuScreen(
            Supplier<? extends MenuType<? extends M>> type, MenuScreenFactory<M, U> factory) {
        if (screensFrozen) {
            throw new IllegalStateException("Menü-Screen zu spät registriert (nur in der Client-init() des Moduls)");
        }
        MENU_SCREENS.add(new MenuScreenEntry<>(type, factory));
    }

    public static synchronized void flushMenuScreens(MenuScreenSink sink) {
        screensFrozen = true;
        for (MenuScreenEntry<?, ?> entry : MENU_SCREENS) {
            entry.registerTo(sink);
        }
    }

    public interface MenuScreenSink {
        <M extends AbstractContainerMenu, U extends Screen & MenuAccess<M>> void register(MenuType<? extends M> type, MenuScreenFactory<M, U> factory);
    }

    private record MenuScreenEntry<M extends AbstractContainerMenu, U extends Screen & MenuAccess<M>>(
            Supplier<? extends MenuType<? extends M>> type, MenuScreenFactory<M, U> factory) {
        void registerTo(MenuScreenSink sink) {
            sink.register(this.type.get(), this.factory);
        }
    }

    private static final List<ReloadEntry> RELOAD_LISTENERS = new ArrayList<>();
    private static boolean reloadFrozen;

    public static synchronized void reloadListener(ResourceLocation id, PreparableReloadListener listener) {
        if (reloadFrozen) {
            throw new IllegalStateException("Reload-Listener " + id + " zu spät registriert (nur in der Client-init() des Moduls)");
        }
        RELOAD_LISTENERS.add(new ReloadEntry(id, listener));
    }

    public static synchronized void flushReloadListeners(BiConsumer<ResourceLocation, PreparableReloadListener> sink) {
        reloadFrozen = true;
        for (ReloadEntry entry : RELOAD_LISTENERS) {
            sink.accept(entry.id(), entry.listener());
        }
    }

    private record ReloadEntry(ResourceLocation id, PreparableReloadListener listener) {
    }
}
