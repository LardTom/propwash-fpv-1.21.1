package de.lardtom.propwash.bp.gui;

import net.minecraft.world.entity.LivingEntity;
import org.jspecify.annotations.Nullable;

import java.util.Map;
import java.util.WeakHashMap;

public final class Swings {
    private static final Map<LivingEntity, State> STATES = new WeakHashMap<>();

    private Swings() {
    }

    public static @Nullable Object current(LivingEntity entity) {
        State state = STATES.computeIfAbsent(entity, e -> new State());
        if (!entity.swinging) {
            state.lastTime = -1;
            return null;
        }
        if (state.token == null || state.lastTime < 0 || entity.swingTime < state.lastTime) {
            state.token = new Object();
        }
        state.lastTime = entity.swingTime;
        return state.token;
    }

    private static final class State {
        private @Nullable Object token;
        private int lastTime = -1;
    }
}
