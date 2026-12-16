package de.lardtom.camdrones.part;

import de.lardtom.camdrones.CamDrones;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Optional;

public final class LensItems {
    public static final List<Lens> ALL = List.of();

    private LensItems() {
    }

    public static List<ItemStack> stacks() {
        return List.of();
    }

    public static Optional<Lens> lensOf(ItemStack stack) {
        return Optional.empty();
    }

    public record Lens(String path, int focalMm, double grams) {
        public ResourceLocation id() {
            return CamDrones.id(this.path);
        }
    }
}
