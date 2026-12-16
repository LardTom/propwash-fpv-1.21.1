package de.lardtom.propwash.bp.rules;

import de.lardtom.propwash.platform.Services;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.GameRules;
import org.jspecify.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

public final class GameRuleRegistry {
    private static final Map<ResourceLocation, GameRule<?>> RULES = new LinkedHashMap<>();
    private static final Map<GameRule<?>, ResourceLocation> KEYS = new LinkedHashMap<>();

    private GameRuleRegistry() {
    }

    public static synchronized GameRule<Boolean> registerBoolean(ResourceLocation id, ResourceLocation category, boolean defaultValue) {
        check(id);
        GameRules.Key<GameRules.BooleanValue> key = Services.PLATFORM.booleanRule(id.toString(), GameRules.Category.MISC, defaultValue);
        return put(new GameRule<>(id, category, Boolean.class, defaultValue, 0, 1, key));
    }

    public static synchronized GameRule<Integer> registerInteger(ResourceLocation id, ResourceLocation category, int defaultValue, int min, int max) {
        check(id);
        GameRules.Key<GameRules.IntegerValue> key = Services.PLATFORM.integerRule(id.toString(), GameRules.Category.MISC, defaultValue, min, max);
        return put(new GameRule<>(id, category, Integer.class, defaultValue, min, max, key));
    }

    private static void check(ResourceLocation id) {
        if (RULES.containsKey(id)) {
            throw new IllegalArgumentException("Doppelte Spielregel " + id);
        }
    }

    private static <T> GameRule<T> put(GameRule<T> rule) {
        RULES.put(rule.getIdentifier(), rule);
        KEYS.put(rule, rule.getIdentifier());
        return rule;
    }

    public static synchronized @Nullable ResourceLocation getKey(GameRule<?> rule) {
        return KEYS.get(rule);
    }

    public static synchronized @Nullable GameRule<?> get(ResourceLocation id) {
        return RULES.get(id);
    }

    public static synchronized Optional<GameRule<?>> getOptional(ResourceLocation id) {
        return Optional.ofNullable(RULES.get(id));
    }

    public static synchronized boolean containsKey(ResourceLocation id) {
        return RULES.containsKey(id);
    }

    public static synchronized Set<ResourceLocation> keySet() {
        return Set.copyOf(RULES.keySet());
    }

    public static synchronized int size() {
        return RULES.size();
    }

    public static synchronized Stream<GameRule<?>> stream() {
        return RULES.values().stream().toList().stream();
    }
}
