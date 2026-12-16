package de.lardtom.propwash.dev;

import de.lardtom.propwash.Constants;
import de.lardtom.propwash.bando.BandoModule;
import de.lardtom.propwash.bp.content.BandoTrade;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

final class ServerBandoCheck {
    static final int RUN_TICK = 80;
    private static final List<String> FAMILIES = List.of("coast", "desert", "field", "jungle", "mountain", "snow", "swamp");
    private static final List<String> FLAT = List.of("desert", "field", "jungle", "snow");
    private static final int SPACING = 192;
    private static final int ATTEMPTS = 6;
    private static final int REACH = 32;
    private static @Nullable String result;

    private ServerBandoCheck() {
    }

    static void tick(MinecraftServer server, int ticks) {
        if (ticks != RUN_TICK || result != null) {
            return;
        }
        try {
            result = run(server);
        } catch (RuntimeException e) {
            Constants.LOG.error("[Server-Rauchtest] Bandos", e);
            result = e.toString();
        }
    }

    static @Nullable String result() {
        return result;
    }

    private static String run(MinecraftServer server) {
        ServerLevel level = server.overworld();
        CommandSourceStack source = server.createCommandSourceStack().withSuppressedOutput().withPermission(4).withLevel(level);
        List<String> placed = new ArrayList<>();
        for (int i = 0; i < FAMILIES.size(); i++) {
            String family = FAMILIES.get(i);
            String error = null;
            int added = 0;
            int attempt = 0;
            for (; attempt < ATTEMPTS; attempt++) {
                int x = 4096 + i * SPACING;
                int z = 4096 + attempt * SPACING;
                for (int cx = (x - REACH * 2) >> 4; cx <= (x + REACH * 2) >> 4; cx++) {
                    for (int cz = (z - REACH * 2) >> 4; cz <= (z + REACH * 2) >> 4; cz++) {
                        level.getChunk(cx, cz);
                    }
                }
                int y = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
                int before = solid(level, x, y, z);
                error = null;
                try {
                    server.getCommands().getDispatcher().execute(String.format(Locale.ROOT, "place structure propwash:bando/%s %d %d %d", family, x, y, z), source);
                } catch (CommandSyntaxException e) {
                    error = e.getMessage();
                }
                added = solid(level, x, y, z) - before;
                if (error == null) {
                    break;
                }
            }
            placed.add(family + " " + (error == null ? added + " Blöcke im " + (attempt + 1) + ". Versuch" : error));
            if (error != null && FLAT.contains(family)) {
                return "Bando " + family + " in " + ATTEMPTS + " Versuchen nicht gesetzt: " + error;
            }
            if (error == null && added < 20) {
                return "Bando " + family + " setzt nur " + added + " Blöcke";
            }
        }
        LootTable table = server.reloadableRegistries().getLootTable(BandoModule.LOOT);
        LootParams params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, new Vec3(4096, 0, 4096)).create(LootContextParamSets.CHEST);
        List<ItemStack> loot = table.getRandomItems(params);
        if (loot.isEmpty()) {
            return "Bando-Truhe leer";
        }
        Villager trader = EntityType.VILLAGER.create(level);
        if (trader == null) {
            return "kein Dorfbewohner";
        }
        trader.moveTo(4096.5, level.getHeight(Heightmap.Types.WORLD_SURFACE, 4096, 4096), 4096.5);
        MerchantOffer offer = new BandoTrade().getOffer(trader, level.getRandom());
        Constants.LOG.info("[Server-Rauchtest] Bandos: {} (neue Blöcke je Familie), Truhe {} Stapel, Kartograf-Angebot {}", placed, loot.size(),
                offer == null ? "keins (Flachwelt ohne Bando-Platzierung)" : offer.getResult().getItem());
        return "";
    }

    private static int solid(ServerLevel level, int x, int y, int z) {
        int count = 0;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int dx = -REACH; dx <= REACH; dx += 2) {
            for (int dz = -REACH; dz <= REACH; dz += 2) {
                for (int dy = -4; dy <= 24; dy++) {
                    if (!level.getBlockState(pos.set(x + dx, y + dy, z + dz)).isAir()) {
                        count++;
                    }
                }
            }
        }
        return count;
    }
}
