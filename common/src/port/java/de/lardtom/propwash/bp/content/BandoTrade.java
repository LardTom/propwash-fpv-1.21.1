package de.lardtom.propwash.bp.content;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.npc.VillagerTrades;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import org.jspecify.annotations.Nullable;

import java.util.Optional;

public final class BandoTrade implements VillagerTrades.ItemListing {
    public static final int LEVEL = 3;
    private static final int EMERALDS = 10;
    private static final int MAX_USES = 12;
    private static final int XP = 10;
    private static final float PRICE_MULTIPLIER = 0.2F;

    @Override
    public @Nullable MerchantOffer getOffer(Entity trader, RandomSource random) {
        if (!(trader.level() instanceof ServerLevel level)) {
            return null;
        }
        return BandoMaps.create(level, trader.blockPosition())
                .map(map -> new MerchantOffer(new ItemCost(Items.EMERALD, EMERALDS), Optional.of(new ItemCost(Items.COMPASS)), map, MAX_USES, XP,
                        PRICE_MULTIPLIER))
                .orElse(null);
    }
}
