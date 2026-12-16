package de.lardtom.propwash.bp.event;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

public final class BackportEvent<T> {
    private final List<Consumer<T>> listeners = new CopyOnWriteArrayList<>();

    public void register(Consumer<T> listener) {
        this.listeners.add(listener);
    }

    public void fire(T value) {
        for (Consumer<T> listener : this.listeners) {
            listener.accept(value);
        }
    }
}
