package de.lardtom.propwash.bp.gui;

import de.lardtom.propwash.registry.client.HudLayer;
import de.lardtom.propwash.registry.client.HudVisibility;
import de.lardtom.propwash.registry.client.VanillaHudLayer;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BooleanSupplier;

public final class HudLayers {
    private static final List<Entry> LAYERS = new CopyOnWriteArrayList<>();
    private static final Set<ResourceLocation> IDS = new HashSet<>();
    private static final Map<VanillaHudLayer, List<BooleanSupplier>> HIDDEN = new EnumMap<>(VanillaHudLayer.class);

    private HudLayers() {
    }

    public static synchronized void register(ResourceLocation id, HudLayer layer, HudVisibility visibility) {
        Objects.requireNonNull(layer, "layer");
        Objects.requireNonNull(visibility, "visibility");
        if (!IDS.add(id)) {
            throw new IllegalArgumentException("Doppelte HUD-Ebene " + id);
        }
        LAYERS.add(new Entry(id, layer, visibility));
    }

    public static synchronized void hide(VanillaHudLayer layer, BooleanSupplier hideWhen) {
        HIDDEN.computeIfAbsent(layer, k -> new CopyOnWriteArrayList<>()).add(Objects.requireNonNull(hideWhen, "hideWhen"));
    }

    public static boolean hidden(VanillaHudLayer layer) {
        List<BooleanSupplier> when = HIDDEN.get(layer);
        if (when == null) {
            return false;
        }
        for (BooleanSupplier supplier : when) {
            if (supplier.getAsBoolean()) {
                return true;
            }
        }
        return false;
    }

    public static List<Entry> layers() {
        return List.copyOf(LAYERS);
    }

    public static void render(GuiGraphics graphics, DeltaTracker deltaTracker, HudVisibility visibility) {
        if (LAYERS.isEmpty()) {
            return;
        }
        boolean hudHidden = Minecraft.getInstance().options.hideGui;
        if (visibility == HudVisibility.WITH_HUD && hudHidden) {
            return;
        }
        List<Entry> due = new ArrayList<>();
        for (Entry entry : LAYERS) {
            if (entry.visibility() == visibility) {
                due.add(entry);
            }
        }
        if (due.isEmpty()) {
            return;
        }
        Gfx gfx = Gfx.of(graphics);
        for (Entry entry : due) {
            entry.layer().extract(gfx, deltaTracker);
            gfx.flush();
        }
    }

    public record Entry(ResourceLocation id, HudLayer layer, HudVisibility visibility) {
    }
}
