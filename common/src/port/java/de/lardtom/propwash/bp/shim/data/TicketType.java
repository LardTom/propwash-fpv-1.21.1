package de.lardtom.propwash.bp.shim.data;

import net.minecraft.server.level.ChunkLevel;
import net.minecraft.server.level.FullChunkStatus;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;

import java.util.Comparator;

public final class TicketType {
    public static final int FLAG_PERSIST = 1;
    public static final int FLAG_LOADING = 2;
    public static final int FLAG_SIMULATION = 4;
    public static final int FLAG_KEEP_DIMENSION_ACTIVE = 8;
    public static final int FLAG_CAN_EXPIRE_IF_UNLOADED = 16;

    private final String name;
    private final long timeout;
    private final int flags;
    private final net.minecraft.server.level.TicketType<ChunkPos> vanilla;

    public TicketType(String name, long timeout, int flags) {
        this.name = name;
        this.timeout = timeout;
        this.flags = flags;
        this.vanilla = net.minecraft.server.level.TicketType.create(name, Comparator.comparingLong(ChunkPos::toLong), (int) Math.max(0L, timeout));
    }

    public String name() {
        return this.name;
    }

    public long timeout() {
        return this.timeout;
    }

    public int flags() {
        return this.flags;
    }

    public boolean doesSimulate() {
        return (this.flags & FLAG_SIMULATION) != 0;
    }

    public boolean doesLoad() {
        return (this.flags & FLAG_LOADING) != 0;
    }

    public net.minecraft.server.level.TicketType<ChunkPos> vanilla() {
        return this.vanilla;
    }

    public void add(ServerLevel level, ChunkPos center, int radius) {
        if (this.doesSimulate()) {
            level.getChunkSource().addRegionTicket(this.vanilla, center, radius, center);
            return;
        }
        level.getChunkSource().chunkMap.getDistanceManager().addTicket(this.vanilla, center, loadingLevel(radius), center);
    }

    public void remove(ServerLevel level, ChunkPos center, int radius) {
        if (this.doesSimulate()) {
            level.getChunkSource().removeRegionTicket(this.vanilla, center, radius, center);
            return;
        }
        level.getChunkSource().chunkMap.getDistanceManager().removeTicket(this.vanilla, center, loadingLevel(radius), center);
    }

    static int loadingLevel(int radius) {
        return Math.max(0, ChunkLevel.byStatus(FullChunkStatus.FULL) - Math.max(0, radius));
    }

    @Override
    public String toString() {
        return this.name;
    }
}
