package de.lardtom.propwash.dev.loader;

import com.terraformersmc.modmenu.ModMenu;
import com.terraformersmc.modmenu.gui.ModsScreen;
import de.lardtom.propwash.Constants;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.screens.Screen;
import org.jspecify.annotations.Nullable;

public final class LoaderConfigScreen {
    private LoaderConfigScreen() {
    }

    public static @Nullable String modListName() {
        return FabricLoader.getInstance().isModLoaded("modmenu") ? "Mod Menu" : null;
    }

    public static Screen modList(Screen parent) {
        return ModMenuAccess.modList(parent);
    }

    public static boolean listsMod() {
        return ModMenuAccess.listsMod();
    }

    public static @Nullable Screen configScreen(Screen parent) {
        return ModMenuAccess.configScreen(parent);
    }

    private static final class ModMenuAccess {
        static Screen modList(Screen parent) {
            return new ModsScreen(parent);
        }

        static boolean listsMod() {
            return ModMenu.MODS.containsKey(Constants.MOD_ID);
        }

        static @Nullable Screen configScreen(Screen parent) {
            return ModMenu.getConfigScreen(Constants.MOD_ID, parent);
        }
    }
}
