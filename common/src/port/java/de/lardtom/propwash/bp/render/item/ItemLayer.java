package de.lardtom.propwash.bp.render.item;

import com.google.gson.JsonObject;
import org.jspecify.annotations.Nullable;
import org.joml.Matrix4fc;

public record ItemLayer(String model, int[] tints, @Nullable Matrix4fc transform, @Nullable String special, @Nullable JsonObject params) {
    public static final int WHITE = 0xFFFFFFFF;

    public int tint(int index) {
        return index >= 0 && index < this.tints.length ? this.tints[index] : WHITE;
    }

    public boolean isSpecial() {
        return this.special != null;
    }
}
