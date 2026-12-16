package de.lardtom.propwash.bp.render.item;

import com.google.gson.JsonObject;
import org.jspecify.annotations.Nullable;

public interface ItemContext {
    String displayContext();

    default @Nullable String customString(int index) {
        return null;
    }

    default @Nullable Integer customColor(int index) {
        return null;
    }

    default float customFloat(int index) {
        return 0.0F;
    }

    default boolean customFlag(int index) {
        return false;
    }

    default @Nullable Object component(String id) {
        return null;
    }

    default float range(String property, JsonObject params) {
        return 0.0F;
    }

    default boolean condition(String property, JsonObject params) {
        return false;
    }

    default @Nullable String select(String property, JsonObject params) {
        return null;
    }
}
