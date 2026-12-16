package de.lardtom.propwash.zone;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.List;

public final class ZoneData extends SavedData {
    private static final String NAME = "propwash_zones";
    private static final String RELEASE = "release";
    private static final SavedData.Factory<ZoneData> FACTORY = new SavedData.Factory<>(ZoneData::new, ZoneData::load, null);

    private ZoneRelease release = ZoneRelease.DEFAULT;
    private int version;

    private ZoneData() {
    }

    private static ZoneData load(CompoundTag tag, HolderLookup.Provider registries) {
        ZoneData data = new ZoneData();
        if (tag.contains(RELEASE)) {
            data.release = ZoneRelease.CODEC.parse(NbtOps.INSTANCE, tag.get(RELEASE)).result().orElse(ZoneRelease.DEFAULT);
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ZoneRelease.CODEC.encodeStart(NbtOps.INSTANCE, this.release).result().ifPresent(value -> tag.put(RELEASE, value));
        return tag;
    }

    public static ZoneData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, NAME);
    }

    public List<Zone> in(String dimension) {
        return List.of();
    }

    public ZoneRelease release() {
        return this.release;
    }

    public boolean setRelease(ZoneRelease value) {
        if (value.equals(this.release)) {
            return false;
        }
        this.release = value;
        this.version++;
        this.setDirty();
        return true;
    }

    public int version() {
        return this.version;
    }
}
