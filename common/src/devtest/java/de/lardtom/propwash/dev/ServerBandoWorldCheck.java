package de.lardtom.propwash.dev;

import com.mojang.datafixers.util.Pair;
import de.lardtom.propwash.Constants;
import de.lardtom.propwash.bando.BandoModule;
import de.lardtom.propwash.bp.content.BandoMaps;
import de.lardtom.propwash.bp.content.BandoTrade;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.item.component.MapDecorations;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

final class ServerBandoWorldCheck {
    static final int RUN_TICK = 80;
    private static final List<String> FAMILIES = List.of("coast", "desert", "field", "jungle", "mountain", "snow", "swamp");
    private static final int SEARCH_CHUNKS = 96;
    private static final int REQUIRED_FAMILIES = 3;
    private static @Nullable String result;

    private ServerBandoWorldCheck() {
    }

    static void tick(MinecraftServer server, int ticks) {
        if (ticks != RUN_TICK || result != null) {
            return;
        }
        try {
            result = run(server);
        } catch (RuntimeException e) {
            Constants.LOG.error("[Server-Rauchtest] Bandos in der Normalwelt", e);
            result = e.toString();
        }
    }

    static @Nullable String result() {
        return result;
    }

    private static String run(MinecraftServer server) {
        ServerLevel level = server.overworld();
        BlockPos spawn = level.getSharedSpawnPos();
        List<String> found = new ArrayList<>();
        List<String> missing = new ArrayList<>();
        for (String family : FAMILIES) {
            ResourceKey<Structure> key = ResourceKey.create(Registries.STRUCTURE, Constants.id("bando/" + family));
            Optional<Holder.Reference<Structure>> holder = level.registryAccess().registryOrThrow(Registries.STRUCTURE).getHolder(key);
            if (holder.isEmpty()) {
                return "Struktur " + key.location() + " fehlt";
            }
            Pair<BlockPos, Holder<Structure>> near = level.getChunkSource().getGenerator()
                    .findNearestMapStructure(level, HolderSet.direct(holder.get()), spawn, SEARCH_CHUNKS, false);
            if (near == null) {
                missing.add(family);
                continue;
            }
            BlockPos pos = near.getFirst();
            for (int cx = (pos.getX() >> 4) - 2; cx <= (pos.getX() >> 4) + 2; cx++) {
                for (int cz = (pos.getZ() >> 4) - 2; cz <= (pos.getZ() >> 4) + 2; cz++) {
                    level.getChunk(cx, cz);
                }
            }
            StructureStart start = level.structureManager().getStructureAt(pos.atY(level.getHeight(Heightmap.Types.WORLD_SURFACE, pos.getX(), pos.getZ())),
                    holder.get().value());
            if (!start.isValid() || start.getPieces().isEmpty()) {
                StructureStart any = level.structureManager().startsForStructure(new net.minecraft.world.level.ChunkPos(pos), s -> s == holder.get().value())
                        .stream().findFirst().orElse(StructureStart.INVALID_START);
                if (!any.isValid() || any.getPieces().isEmpty()) {
                    return "Bando " + family + " bei " + pos.toShortString() + " ohne Bauteile";
                }
            }
            found.add(family + "@" + pos.getX() + "," + pos.getZ());
        }
        if (found.size() < REQUIRED_FAMILIES) {
            return "nur " + found.size() + " Bando-Familien im Umkreis: " + found + ", fehlen " + missing;
        }
        Optional<ItemStack> map = BandoMaps.create(level, spawn);
        if (map.isEmpty() || !map.get().has(DataComponents.MAP_ID)
                || map.get().getOrDefault(DataComponents.MAP_DECORATIONS, MapDecorations.EMPTY).decorations().isEmpty()) {
            return "Bando-Karte ohne Ziel: " + map;
        }
        Villager trader = EntityType.VILLAGER.create(level);
        if (trader == null) {
            return "kein Dorfbewohner";
        }
        trader.moveTo(spawn.getX() + 0.5, spawn.getY(), spawn.getZ() + 0.5);
        MerchantOffer offer = new BandoTrade().getOffer(trader, level.getRandom());
        if (offer == null || !offer.getResult().is(BandoModule.MAP.get())) {
            return "Kartograf bietet keine Bando-Karte an";
        }
        Constants.LOG.info("[Server-Rauchtest] Bandos (Normalwelt): {} gefunden, {} nicht im Umkreis von {} Chunks; Karte {} mit Ziel, Kartograf {} Smaragde",
                found, missing, SEARCH_CHUNKS, map.get().get(DataComponents.MAP_ID), offer.getBaseCostA().getCount());
        return "";
    }
}
