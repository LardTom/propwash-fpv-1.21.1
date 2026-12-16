package de.lardtom.propwash.dev.loader;

import de.lardtom.propwash.Constants;
import net.minecraft.client.gui.screens.Screen;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.client.gui.ModListScreen;
import org.jspecify.annotations.Nullable;

public final class LoaderConfigScreen {
    private LoaderConfigScreen() {
    }

    public static @Nullable String modListName() {
        return "NeoForge-Modliste";
    }

    public static Screen modList(Screen parent) {
        return new ModListScreen(parent);
    }

    public static boolean listsMod() {
        return ModList.get().getModContainerById(Constants.MOD_ID).isPresent();
    }

    public static @Nullable Screen configScreen(Screen parent) {
        ModContainer container = ModList.get().getModContainerById(Constants.MOD_ID).orElseThrow();
        return IConfigScreenFactory.getForMod(container.getModInfo()).map(factory -> factory.createScreen(container, parent)).orElse(null);
    }
}
