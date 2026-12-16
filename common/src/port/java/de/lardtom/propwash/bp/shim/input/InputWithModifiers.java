package de.lardtom.propwash.bp.shim.input;

import com.mojang.blaze3d.platform.InputConstants;

public interface InputWithModifiers {
    int MOD_SHIFT = 1;
    int MOD_CONTROL = 2;
    int MOD_ALT = 4;
    int MOD_SUPER = 8;

    int input();

    default int shortcutKey() {
        return this.input();
    }

    int modifiers();

    default boolean isSelection() {
        int key = this.input();
        return key == InputConstants.KEY_RETURN || key == InputConstants.KEY_SPACE || key == InputConstants.KEY_NUMPADENTER;
    }

    default boolean isConfirmation() {
        int key = this.input();
        return key == InputConstants.KEY_RETURN || key == InputConstants.KEY_NUMPADENTER;
    }

    default boolean isEscape() {
        return this.input() == InputConstants.KEY_ESCAPE;
    }

    default boolean isLeft() {
        return this.input() == InputConstants.KEY_LEFT;
    }

    default boolean isRight() {
        return this.input() == InputConstants.KEY_RIGHT;
    }

    default boolean isUp() {
        return this.input() == InputConstants.KEY_UP;
    }

    default boolean isDown() {
        return this.input() == InputConstants.KEY_DOWN;
    }

    default boolean isCycleFocus() {
        return this.input() == InputConstants.KEY_TAB;
    }

    default boolean hasAltDown() {
        return (this.modifiers() & MOD_ALT) != 0;
    }

    default boolean hasShiftDown() {
        return (this.modifiers() & MOD_SHIFT) != 0;
    }

    default boolean hasControlDown() {
        return (this.modifiers() & MOD_CONTROL) != 0;
    }

    default boolean hasControlDownWithQuirk() {
        return (this.modifiers() & (Inputs.MAC_OS ? MOD_SUPER : MOD_CONTROL)) != 0;
    }

    default boolean isSelectAll() {
        return this.shortcut(InputConstants.KEY_A);
    }

    default boolean isCopy() {
        return this.shortcut(InputConstants.KEY_C);
    }

    default boolean isPaste() {
        return this.shortcut(InputConstants.KEY_V);
    }

    default boolean isCut() {
        return this.shortcut(InputConstants.KEY_X);
    }

    private boolean shortcut(int key) {
        return this.shortcutKey() == key && this.hasControlDownWithQuirk() && !this.hasShiftDown() && !this.hasAltDown();
    }
}
