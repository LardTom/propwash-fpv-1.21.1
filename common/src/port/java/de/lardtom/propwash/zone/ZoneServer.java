package de.lardtom.propwash.zone;

import de.lardtom.propwash.server.PersonalRulesServer;
import de.lardtom.propwash.server.rules.RuleSpec;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

public final class ZoneServer {
    private ZoneServer() {
    }

    public static String dimension(Level level) {
        return level.dimension().location().toString();
    }

    public static List<Zone> zones(Level level) {
        return List.of();
    }

    public static ZoneResolution resolve(Level level, @Nullable UUID player, double x, double y, double z) {
        return ZoneResolution.world(PersonalRulesServer.base(level.getServer(), player));
    }

    public static int release(MinecraftServer server, Map<String, Boolean> changes, Component by, String byName) {
        ZoneData data = ZoneData.get(server);
        ZoneRelease next = data.release();
        int changed = 0;
        for (Map.Entry<String, Boolean> entry : new TreeMap<>(changes).entrySet()) {
            RuleSpec spec = ZoneRelease.spec(entry.getKey());
            boolean on = entry.getValue();
            if (spec == null || next.released(spec) == on) {
                continue;
            }
            next = next.with(spec.id(), on);
            changed++;
        }
        return data.setRelease(next) ? changed : 0;
    }
}
