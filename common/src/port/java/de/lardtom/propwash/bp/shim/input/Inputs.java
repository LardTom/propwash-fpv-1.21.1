package de.lardtom.propwash.bp.shim.input;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.Window;
import net.minecraft.client.Minecraft;

import java.util.Locale;

public final class Inputs {
    public static final boolean MAC_OS = System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("mac");
    private static final long DOUBLE_CLICK_NANOS = 250_000_000L;
    private static long pressNanos = Long.MIN_VALUE;
    private static int pressButton = -1;
    private static int pressModifiers;
    private static boolean doubleClick;

    private Inputs() {
    }

    public static void physicalPress(int button, int modifiers) {
        long now = System.nanoTime();
        doubleClick = button == pressButton && now - pressNanos < DOUBLE_CLICK_NANOS;
        pressNanos = now;
        pressButton = button;
        pressModifiers = modifiers;
    }

    public static boolean doubleClick() {
        return doubleClick;
    }

    public static int modifiers() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft == null || minecraft.getWindow() == null) {
            return pressModifiers;
        }
        long window = minecraft.getWindow().getWindow();
        int mods = 0;
        if (InputConstants.isKeyDown(window, InputConstants.KEY_LSHIFT) || InputConstants.isKeyDown(window, InputConstants.KEY_RSHIFT)) {
            mods |= InputWithModifiers.MOD_SHIFT;
        }
        if (InputConstants.isKeyDown(window, InputConstants.KEY_LCONTROL) || InputConstants.isKeyDown(window, InputConstants.KEY_RCONTROL)) {
            mods |= InputWithModifiers.MOD_CONTROL;
        }
        if (InputConstants.isKeyDown(window, InputConstants.KEY_LALT) || InputConstants.isKeyDown(window, InputConstants.KEY_RALT)) {
            mods |= InputWithModifiers.MOD_ALT;
        }
        if (InputConstants.isKeyDown(window, InputConstants.KEY_LWIN) || InputConstants.isKeyDown(window, InputConstants.KEY_RWIN)) {
            mods |= InputWithModifiers.MOD_SUPER;
        }
        return mods;
    }

    public static MouseButtonEvent mouse(double x, double y, int button) {
        return new MouseButtonEvent(x, y, new MouseButtonInfo(button, modifiers()));
    }

    public static KeyEvent key(int key, int scancode, int modifiers) {
        return new KeyEvent(key, scancode, modifiers);
    }

    public static CharacterEvent character(char c, int modifiers) {
        return new CharacterEvent(c, modifiers);
    }

    public static void textInputFocus(Object widget, boolean focused) {
    }

    public static double scaledX(Window window) {
        return Minecraft.getInstance().mouseHandler.xpos() * window.getGuiScaledWidth() / window.getScreenWidth();
    }

    public static double scaledY(Window window) {
        return Minecraft.getInstance().mouseHandler.ypos() * window.getGuiScaledHeight() / window.getScreenHeight();
    }
}
