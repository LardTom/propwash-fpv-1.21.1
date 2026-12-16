package de.lardtom.propwash.dev;

import de.lardtom.propwash.Constants;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.stream.Collectors;

public final class NamespaceProbe {
    public static final List<String> NAMESPACES = List.of("justmoreparts", "camdrones", "mobdefense");
    public static final String PATH = "namespace_probe";
    private static final String LOADER = "de.lardtom.propwash.dev.loader.LoaderNamespaceProbe";
    private static @Nullable String registeredBy;

    private NamespaceProbe() {
    }

    public static List<ResourceLocation> ids() {
        return NAMESPACES.stream().map(namespace -> ResourceLocation.fromNamespaceAndPath(namespace, PATH)).toList();
    }

    public static void register() {
        try {
            registeredBy = (String) Class.forName(LOADER).getMethod("register", List.class).invoke(null, ids());
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Namensraum-Probe: " + LOADER + " fehlt oder scheitert", e);
        }
        Constants.LOG.info("[Namensraum-Probe] {} angemeldet von Mod {}", summary(), registeredBy);
    }

    public static @Nullable String check() {
        if (!Constants.MOD_ID.equals(registeredBy)) {
            return "angemeldet von " + registeredBy + " statt " + Constants.MOD_ID;
        }
        for (ResourceLocation id : ids()) {
            if (!BuiltInRegistries.ITEM.containsKey(id)) {
                return "Item " + id + " fehlt in der Registry";
            }
            Item item = BuiltInRegistries.ITEM.get(id);
            ResourceLocation key = BuiltInRegistries.ITEM.getKey(item);
            if (!id.equals(key)) {
                return "Item " + id + " steht als " + key + " in der Registry";
            }
            if (item.getDefaultInstance().isEmpty()) {
                return "Item " + id + " ergibt einen leeren Stapel";
            }
        }
        return null;
    }

    public static String summary() {
        return ids().stream().map(ResourceLocation::toString).collect(Collectors.joining(", "));
    }
}
