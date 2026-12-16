package de.lardtom.propwash.bp.shim.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;

import java.util.Optional;

public final class ValueInput {
    private final CompoundTag tag;
    private final HolderLookup.Provider registries;
    private final DynamicOps<Tag> ops;

    private ValueInput(CompoundTag tag, HolderLookup.Provider registries) {
        this.tag = tag;
        this.registries = registries;
        this.ops = registries == null ? NbtOps.INSTANCE : registries.createSerializationContext(NbtOps.INSTANCE);
    }

    public static ValueInput of(CompoundTag tag, HolderLookup.Provider registries) {
        return new ValueInput(tag, registries);
    }

    public CompoundTag tag() {
        return this.tag;
    }

    public HolderLookup.Provider registries() {
        return this.registries;
    }

    public <T> Optional<T> read(String key, Codec<T> codec) {
        Tag value = this.tag.get(key);
        if (value == null) {
            return Optional.empty();
        }
        return codec.parse(this.ops, value).resultOrPartial(error -> {
        });
    }

    public <T> Optional<T> read(MapCodec<T> codec) {
        return codec.codec().parse(this.ops, this.tag).resultOrPartial(error -> {
        });
    }

    public Optional<ValueInput> child(String key) {
        return this.tag.contains(key, Tag.TAG_COMPOUND) ? Optional.of(new ValueInput(this.tag.getCompound(key), this.registries)) : Optional.empty();
    }

    public ValueInput childOrEmpty(String key) {
        return new ValueInput(this.tag.getCompound(key), this.registries);
    }

    public boolean getBooleanOr(String key, boolean fallback) {
        return this.tag.contains(key, Tag.TAG_ANY_NUMERIC) ? this.tag.getBoolean(key) : fallback;
    }

    public int getIntOr(String key, int fallback) {
        return this.tag.contains(key, Tag.TAG_ANY_NUMERIC) ? this.tag.getInt(key) : fallback;
    }

    public long getLongOr(String key, long fallback) {
        return this.tag.contains(key, Tag.TAG_ANY_NUMERIC) ? this.tag.getLong(key) : fallback;
    }

    public float getFloatOr(String key, float fallback) {
        return this.tag.contains(key, Tag.TAG_ANY_NUMERIC) ? this.tag.getFloat(key) : fallback;
    }

    public double getDoubleOr(String key, double fallback) {
        return this.tag.contains(key, Tag.TAG_ANY_NUMERIC) ? this.tag.getDouble(key) : fallback;
    }

    public String getStringOr(String key, String fallback) {
        return this.tag.contains(key, Tag.TAG_STRING) ? this.tag.getString(key) : fallback;
    }

    public Optional<String> getString(String key) {
        return this.tag.contains(key, Tag.TAG_STRING) ? Optional.of(this.tag.getString(key)) : Optional.empty();
    }

    public Optional<Integer> getInt(String key) {
        return this.tag.contains(key, Tag.TAG_ANY_NUMERIC) ? Optional.of(this.tag.getInt(key)) : Optional.empty();
    }
}
