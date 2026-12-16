package de.lardtom.propwash.bp.drone;

import de.lardtom.propwash.Constants;
import de.lardtom.propwash.bp.content.BuiltinContent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

public final class CreativeHits {
    public static final int DESTROY_DELAY = 5;

    private CreativeHits() {
    }

    public static boolean delaysBreaking(Player player, Entity target) {
        if (!player.getAbilities().instabuild) {
            return false;
        }
        String namespace = BuiltInRegistries.ENTITY_TYPE.getKey(target.getType()).getNamespace();
        return Constants.MOD_ID.equals(namespace) || BuiltinContent.NAMESPACES.contains(namespace);
    }
}
