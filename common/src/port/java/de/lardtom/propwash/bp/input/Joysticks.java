package de.lardtom.propwash.bp.input;

import org.jspecify.annotations.Nullable;

public final class Joysticks {
    private static volatile @Nullable JoystickBackend replacement;

    private Joysticks() {
    }

    public static JoystickBackend backend() {
        JoystickBackend backend = replacement;
        return backend != null ? backend : GlfwJoysticks.NATIVE;
    }

    public static boolean replaced() {
        return replacement != null;
    }

    public static void replace(@Nullable JoystickBackend backend) {
        replacement = backend;
    }
}
