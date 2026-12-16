package de.lardtom.propwash.bp.input;

import java.util.Arrays;
import java.util.Locale;

public final class SdlGlfw {
    public static final int GAMEPAD_AXES = 6;
    public static final int GAMEPAD_BUTTONS = 15;
    public static final int HAT_UP = 0x01;
    public static final int HAT_RIGHT = 0x02;
    public static final int HAT_DOWN = 0x04;
    public static final int HAT_LEFT = 0x08;
    public static final int HAT_DIRECTIONS = 4;

    private static final int[] SDL_BUTTON_OF_GLFW = {
            0,
            1,
            2,
            3,
            9,
            10,
            4,
            6,
            5,
            7,
            8,
            11,
            14,
            12,
            13
    };
    private static final int[] HAT_ORDER = {HAT_UP, HAT_RIGHT, HAT_DOWN, HAT_LEFT};
    private static final String XINPUT_PREFIX = "78696e707574";

    private SdlGlfw() {
    }

    public static int sdlGamepadButton(int glfwButton) {
        return glfwButton >= 0 && glfwButton < SDL_BUTTON_OF_GLFW.length ? SDL_BUTTON_OF_GLFW[glfwButton] : -1;
    }

    public static int glfwGamepadButton(int sdlButton) {
        for (int i = 0; i < SDL_BUTTON_OF_GLFW.length; i++) {
            if (SDL_BUTTON_OF_GLFW[i] == sdlButton) {
                return i;
            }
        }
        return -1;
    }

    public static int sdlGamepadAxis(int glfwAxis) {
        return glfwAxis >= 0 && glfwAxis < GAMEPAD_AXES ? glfwAxis : -1;
    }

    public static void gamepadButtons(byte[] glfw, boolean[] sdl) {
        Arrays.fill(sdl, false);
        int count = Math.min(glfw.length, SDL_BUTTON_OF_GLFW.length);
        for (int i = 0; i < count; i++) {
            int target = SDL_BUTTON_OF_GLFW[i];
            if (target < sdl.length) {
                sdl[target] = glfw[i] != 0;
            }
        }
    }

    public static void gamepadAxes(float[] glfw, float[] sdl) {
        Arrays.fill(sdl, 0.0F);
        int count = Math.min(Math.min(glfw.length, sdl.length), GAMEPAD_AXES);
        for (int i = 0; i < count; i++) {
            sdl[i] = axis(glfw[i]);
        }
    }

    public static float axis(float value) {
        if (!Float.isFinite(value)) {
            return 0.0F;
        }
        return Math.max(-1.0F, Math.min(1.0F, value));
    }

    public static void hatButtons(int hat, boolean[] buttons, int base) {
        for (int d = 0; d < HAT_DIRECTIONS; d++) {
            if (base + d < buttons.length) {
                buttons[base + d] = (hat & HAT_ORDER[d]) != 0;
            }
        }
    }

    public static int realButtons(int glfwButtons, int hats) {
        int withHats = glfwButtons - hats * HAT_DIRECTIONS;
        return withHats >= 0 ? withHats : glfwButtons;
    }

    public static int vendor(String guid) {
        return usbField(guid, 8);
    }

    public static int product(String guid) {
        return usbField(guid, 16);
    }

    public static boolean hasUsbIds(String guid) {
        if (guid == null || guid.length() != 32 || guid.toLowerCase(Locale.ROOT).startsWith(XINPUT_PREFIX)) {
            return false;
        }
        for (int i = 0; i < 32; i++) {
            if (Character.digit(guid.charAt(i), 16) < 0) {
                return false;
            }
        }
        return guid.startsWith("0000", 12) && guid.startsWith("0000", 20);
    }

    private static int usbField(String guid, int offset) {
        if (!hasUsbIds(guid)) {
            return 0;
        }
        int low = Integer.parseInt(guid.substring(offset, offset + 2), 16);
        int high = Integer.parseInt(guid.substring(offset + 2, offset + 4), 16);
        return high << 8 | low;
    }
}
