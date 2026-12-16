package de.lardtom.propwash.bp.gui;

import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.network.chat.Component;

import java.util.function.Function;
import java.util.function.Supplier;

public final class CycleButtons {
    private CycleButtons() {
    }

    public static <T> CycleButton.Builder<T> builder(Function<T, Component> valueStringifier, T defaultValue) {
        return CycleButton.builder(valueStringifier).withInitialValue(defaultValue);
    }

    public static <T> CycleButton.Builder<T> builder(Function<T, Component> valueStringifier, Supplier<T> defaultValue) {
        return CycleButton.builder(valueStringifier).withInitialValue(defaultValue.get());
    }

    public static CycleButton.Builder<Boolean> booleanBuilder(Component trueText, Component falseText, boolean defaultValue) {
        return CycleButton.booleanBuilder(trueText, falseText).withInitialValue(defaultValue);
    }
}
