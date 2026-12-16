package de.lardtom.propwash.bp.rules;

import com.mojang.serialization.DataResult;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.GameRules;
import org.jspecify.annotations.Nullable;

public final class GameRule<T> {
    private final ResourceLocation id;
    private final ResourceLocation category;
    private final Class<T> type;
    private final T defaultValue;
    private final int min;
    private final int max;
    private final GameRules.Key<?> key;

    GameRule(ResourceLocation id, ResourceLocation category, Class<T> type, T defaultValue, int min, int max, GameRules.Key<?> key) {
        this.id = id;
        this.category = category;
        this.type = type;
        this.defaultValue = defaultValue;
        this.min = min;
        this.max = max;
        this.key = key;
    }

    public ResourceLocation getIdentifier() {
        return this.id;
    }

    public String id() {
        return this.key.getId();
    }

    public ResourceLocation category() {
        return this.category;
    }

    public GameRules.Key<?> key() {
        return this.key;
    }

    public Class<T> valueClass() {
        return this.type;
    }

    public T defaultValue() {
        return this.defaultValue;
    }

    public boolean isBoolean() {
        return this.type == Boolean.class;
    }

    public int min() {
        return this.min;
    }

    public int max() {
        return this.max;
    }

    public String serialize(T value) {
        return String.valueOf(value);
    }

    public DataResult<T> deserialize(String raw) {
        if (this.isBoolean()) {
            if ("true".equals(raw) || "false".equals(raw)) {
                return DataResult.success(this.type.cast(Boolean.valueOf(raw)));
            }
            return DataResult.error(() -> "Kein Wahrheitswert: " + raw);
        }
        try {
            int value = Integer.parseInt(raw);
            if (value < this.min || value > this.max) {
                return DataResult.error(() -> "Außerhalb " + this.min + ".." + this.max + ": " + raw);
            }
            return DataResult.success(this.type.cast(value));
        } catch (NumberFormatException e) {
            return DataResult.error(() -> "Keine Zahl: " + raw);
        }
    }

    @SuppressWarnings("unchecked")
    public T get(GameRules rules) {
        if (this.isBoolean()) {
            return this.type.cast(rules.getBoolean((GameRules.Key<GameRules.BooleanValue>) this.key));
        }
        int value = rules.getInt((GameRules.Key<GameRules.IntegerValue>) this.key);
        return this.type.cast(Math.max(this.min, Math.min(this.max, value)));
    }

    @SuppressWarnings("unchecked")
    public void set(GameRules rules, T value, @Nullable MinecraftServer server) {
        if (this.isBoolean()) {
            rules.getRule((GameRules.Key<GameRules.BooleanValue>) this.key).set((Boolean) value, server);
        } else {
            rules.getRule((GameRules.Key<GameRules.IntegerValue>) this.key).set((Integer) value, server);
        }
    }

    @Override
    public String toString() {
        return this.id.toString();
    }
}
