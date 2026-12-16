package de.lardtom.propwash.bp.shim.data;

import com.mojang.serialization.Codec;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import org.jspecify.annotations.Nullable;

import java.util.function.Supplier;

public record SavedDataType<T extends SavedData>(ResourceLocation id, Supplier<T> constructor, Codec<T> codec, @Nullable Object fixType) {
    public String fileName() {
        return this.id.getNamespace() + "_" + this.id.getPath().replace('/', '_');
    }

    public SavedData.Factory<T> factory() {
        return new SavedData.Factory<>(this.constructor, this::load, null);
    }

    public T load(CompoundTag tag, HolderLookup.Provider registries) {
        return this.codec.parse(registries.createSerializationContext(NbtOps.INSTANCE), tag).resultOrPartial(error -> {
        }).orElseGet(this.constructor);
    }

    public CompoundTag save(T value, CompoundTag tag, HolderLookup.Provider registries) {
        Tag encoded = this.codec.encodeStart(registries.createSerializationContext(NbtOps.INSTANCE), value).resultOrPartial(error -> {
        }).orElse(null);
        if (encoded instanceof CompoundTag compound) {
            tag.merge(compound);
        }
        return tag;
    }

    public T get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(this.factory(), this.fileName());
    }

    public T get(MinecraftServer server) {
        return this.get(server.overworld());
    }
}
