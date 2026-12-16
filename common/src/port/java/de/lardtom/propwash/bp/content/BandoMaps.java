package de.lardtom.propwash.bp.content;

import de.lardtom.propwash.bando.BandoModule;
import de.lardtom.propwash.registry.PropwashRegistries;
import de.lardtom.propwash.registry.RegHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import net.minecraft.world.level.storage.loot.functions.LootItemFunctionType;

import java.util.Optional;

public final class BandoMaps {
    public static final int SEARCH_RADIUS = 16;
    public static final byte ZOOM = 2;
    public static final RegHolder<LootItemFunctionType<BandoMapFunction>> FUNCTION = PropwashRegistries.list(Registries.LOOT_FUNCTION_TYPE)
            .add(BandoModule.MAP_NAME, key -> new LootItemFunctionType<>(BandoMapFunction.CODEC));

    private BandoMaps() {
    }

    static void bootstrap() {
    }

    public static Optional<ItemStack> create(ServerLevel level, BlockPos origin) {
        BlockPos target = level.findNearestMapStructure(BandoModule.TAG, origin, SEARCH_RADIUS, true);
        if (target == null) {
            return Optional.empty();
        }
        ItemStack map = MapItem.create(level, target.getX(), target.getZ(), ZOOM, true, true).transmuteCopy(BandoModule.MAP.get(), 1);
        MapItem.renderBiomePreviewMap(level, map);
        MapItemSavedData.addTargetDecoration(map, target, "+", BuiltInRegistries.MAP_DECORATION_TYPE.wrapAsHolder(BandoModule.MAP_DECORATION.get()));
        return Optional.of(map);
    }
}
