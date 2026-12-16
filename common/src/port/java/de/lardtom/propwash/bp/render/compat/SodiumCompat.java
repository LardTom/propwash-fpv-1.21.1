package de.lardtom.propwash.bp.render.compat;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

public final class SodiumCompat {
    private static final Logger LOG = LoggerFactory.getLogger("propwash/sodium");
    private static final String[] RENDERERS = {
            "net.caffeinemc.mods.sodium.client.render.SodiumWorldRenderer",
            "org.embeddedt.embeddium.impl.render.EmbeddiumWorldRenderer"
    };
    private static final boolean PRESENT = detect();
    private static @Nullable MethodHandle instance;
    private static @Nullable MethodHandle schedule;
    private static boolean resolved;
    private static boolean failed;

    private SodiumCompat() {
    }

    public static boolean present() {
        return PRESENT;
    }

    public static void scheduleTerrainUpdate() {
        if (!PRESENT || failed) {
            return;
        }
        try {
            if (!resolved) {
                resolve();
            }
            if (instance == null || schedule == null) {
                return;
            }
            Object renderer = instance.invoke();
            if (renderer != null) {
                schedule.invoke(renderer);
            }
        } catch (Throwable e) {
            failed = true;
            LOG.warn("Sodium: Terrain-Aktualisierung im FPV nicht möglich: {}", e.toString());
        }
    }

    private static boolean detect() {
        ClassLoader loader = SodiumCompat.class.getClassLoader();
        for (String name : RENDERERS) {
            if (loader.getResource(name.replace('.', '/') + ".class") != null) {
                return true;
            }
        }
        return false;
    }

    private static void resolve() throws ReflectiveOperationException {
        resolved = true;
        MethodHandles.Lookup lookup = MethodHandles.publicLookup();
        for (String name : RENDERERS) {
            Class<?> type;
            try {
                type = Class.forName(name);
            } catch (ClassNotFoundException e) {
                continue;
            }
            instance = lookup.findStatic(type, "instanceNullable", MethodType.methodType(type));
            schedule = lookup.findVirtual(type, "scheduleTerrainUpdate", MethodType.methodType(void.class));
            return;
        }
    }
}
