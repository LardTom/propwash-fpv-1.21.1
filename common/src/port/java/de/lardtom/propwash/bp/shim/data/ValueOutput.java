package de.lardtom.propwash.bp.shim.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;

public final class ValueOutput {
    private final CompoundTag tag;
    private final HolderLookup.Provider registries;
    private final DynamicOps<Tag> ops;

    private ValueOutput(CompoundTag tag, HolderLookup.Provider registries) {
        this.tag = tag;
        this.registries = registries;
        this.ops = registries == null ? NbtOps.INSTANCE : registries.createSerializationContext(NbtOps.INSTANCE);
    }

    public static ValueOutput of(CompoundTag tag, HolderLookup.Provider registries) {
        return new ValueOutput(tag, registries);
    }

    public CompoundTag tag() {
        return this.tag;
    }

    public HolderLookup.Provider registries() {
        return this.registries;
    }

    public <T> void store(String key, Codec<T> codec, T value) {
        codec.encodeStart(this.ops, value).resultOrPartial(error -> {
        }).ifPresent(encoded -> this.tag.put(key, encoded));
    }

    public <T> void storeNullable(String key, Codec<T> codec, T value) {
        if (value != null) {
            this.store(key, codec, value);
        }
    }

    public <T> void store(MapCodec<T> codec, T value) {
        codec.codec().encodeStart(this.ops, value).resultOrPartial(error -> {
        }).ifPresent(encoded -> {
            if (encoded instanceof CompoundTag compound) {
                this.tag.merge(compound);
            }
        });
    }

    public ValueOutput child(String key) {
        CompoundTag child = new CompoundTag();
        this.tag.put(key, child);
        return new ValueOutput(child, this.registries);
    }

    public void discard(String key) {
        this.tag.remove(key);
    }

    public void putBoolean(String key, boolean value) {
        this.tag.putBoolean(key, value);
    }

    public void putByte(String key, byte value) {
        this.tag.putByte(key, value);
    }

    public void putShort(String key, short value) {
        this.tag.putShort(key, value);
    }

    public void putInt(String key, int value) {
        this.tag.putInt(key, value);
    }

    public void putLong(String key, long value) {
        this.tag.putLong(key, value);
    }

    public void putFloat(String key, float value) {
        this.tag.putFloat(key, value);
    }

    public void putDouble(String key, double value) {
        this.tag.putDouble(key, value);
    }

    public void putString(String key, String value) {
        this.tag.putString(key, value);
    }

    public void putIntArray(String key, int[] value) {
        this.tag.putIntArray(key, value);
    }
}
