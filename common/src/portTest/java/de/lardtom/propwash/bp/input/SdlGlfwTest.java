package de.lardtom.propwash.bp.input;

import de.lardtom.propwash.input.DeviceNames;
import de.lardtom.propwash.input.ProfileDefaults;
import de.lardtom.propwash.input.client.DeviceInfo;
import org.junit.jupiter.api.Test;
import org.lwjgl.glfw.GLFW;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SdlGlfwTest {
    @Test
    void gamepadButtonsCoverEverySdlButtonOnce() {
        assertEquals(GLFW.GLFW_GAMEPAD_BUTTON_LAST + 1, SdlGlfw.GAMEPAD_BUTTONS);
        assertEquals(ProfileDefaults.PAD_BUTTONS, SdlGlfw.GAMEPAD_BUTTONS);
        Set<Integer> seen = new HashSet<>();
        for (int glfw = 0; glfw <= GLFW.GLFW_GAMEPAD_BUTTON_LAST; glfw++) {
            int sdl = SdlGlfw.sdlGamepadButton(glfw);
            assertTrue(sdl >= 0 && sdl < ProfileDefaults.PAD_BUTTONS, "GLFW-Taste " + glfw);
            assertTrue(seen.add(sdl), "SDL-Taste doppelt: " + sdl);
            assertEquals(glfw, SdlGlfw.glfwGamepadButton(sdl));
        }
        assertEquals(-1, SdlGlfw.sdlGamepadButton(-1));
        assertEquals(-1, SdlGlfw.sdlGamepadButton(GLFW.GLFW_GAMEPAD_BUTTON_LAST + 1));
    }

    @Test
    void gamepadButtonsByName() {
        assertEquals(ProfileDefaults.PAD_SOUTH, SdlGlfw.sdlGamepadButton(GLFW.GLFW_GAMEPAD_BUTTON_A));
        assertEquals(ProfileDefaults.PAD_EAST, SdlGlfw.sdlGamepadButton(GLFW.GLFW_GAMEPAD_BUTTON_B));
        assertEquals(ProfileDefaults.PAD_WEST, SdlGlfw.sdlGamepadButton(GLFW.GLFW_GAMEPAD_BUTTON_X));
        assertEquals(ProfileDefaults.PAD_NORTH, SdlGlfw.sdlGamepadButton(GLFW.GLFW_GAMEPAD_BUTTON_Y));
        assertEquals(ProfileDefaults.PAD_LEFT_SHOULDER, SdlGlfw.sdlGamepadButton(GLFW.GLFW_GAMEPAD_BUTTON_LEFT_BUMPER));
        assertEquals(ProfileDefaults.PAD_RIGHT_SHOULDER, SdlGlfw.sdlGamepadButton(GLFW.GLFW_GAMEPAD_BUTTON_RIGHT_BUMPER));
        assertEquals(ProfileDefaults.PAD_BACK, SdlGlfw.sdlGamepadButton(GLFW.GLFW_GAMEPAD_BUTTON_BACK));
        assertEquals(ProfileDefaults.PAD_START, SdlGlfw.sdlGamepadButton(GLFW.GLFW_GAMEPAD_BUTTON_START));
        assertEquals(ProfileDefaults.PAD_GUIDE, SdlGlfw.sdlGamepadButton(GLFW.GLFW_GAMEPAD_BUTTON_GUIDE));
        assertEquals(ProfileDefaults.PAD_LEFT_STICK, SdlGlfw.sdlGamepadButton(GLFW.GLFW_GAMEPAD_BUTTON_LEFT_THUMB));
        assertEquals(ProfileDefaults.PAD_RIGHT_STICK, SdlGlfw.sdlGamepadButton(GLFW.GLFW_GAMEPAD_BUTTON_RIGHT_THUMB));
        assertEquals(11, SdlGlfw.sdlGamepadButton(GLFW.GLFW_GAMEPAD_BUTTON_DPAD_UP));
        assertEquals(12, SdlGlfw.sdlGamepadButton(GLFW.GLFW_GAMEPAD_BUTTON_DPAD_DOWN));
        assertEquals(13, SdlGlfw.sdlGamepadButton(GLFW.GLFW_GAMEPAD_BUTTON_DPAD_LEFT));
        assertEquals(14, SdlGlfw.sdlGamepadButton(GLFW.GLFW_GAMEPAD_BUTTON_DPAD_RIGHT));
    }

    @Test
    void gamepadStateConvertsToSdlOrder() {
        byte[] glfw = new byte[SdlGlfw.GAMEPAD_BUTTONS];
        glfw[GLFW.GLFW_GAMEPAD_BUTTON_RIGHT_BUMPER] = GLFW.GLFW_PRESS;
        glfw[GLFW.GLFW_GAMEPAD_BUTTON_START] = GLFW.GLFW_PRESS;
        glfw[GLFW.GLFW_GAMEPAD_BUTTON_DPAD_RIGHT] = GLFW.GLFW_PRESS;
        boolean[] sdl = new boolean[ProfileDefaults.PAD_BUTTONS];
        sdl[0] = true;
        SdlGlfw.gamepadButtons(glfw, sdl);
        boolean[] expected = new boolean[ProfileDefaults.PAD_BUTTONS];
        expected[ProfileDefaults.PAD_RIGHT_SHOULDER] = true;
        expected[ProfileDefaults.PAD_START] = true;
        expected[14] = true;
        assertArrayEquals(expected, sdl);
    }

    @Test
    void gamepadAxesKeepSdlOrderAndTriggerRange() {
        assertEquals(GLFW.GLFW_GAMEPAD_AXIS_LAST + 1, SdlGlfw.GAMEPAD_AXES);
        assertEquals(ProfileDefaults.PAD_AXES, SdlGlfw.GAMEPAD_AXES);
        assertEquals(ProfileDefaults.PAD_LEFT_X, SdlGlfw.sdlGamepadAxis(GLFW.GLFW_GAMEPAD_AXIS_LEFT_X));
        assertEquals(ProfileDefaults.PAD_LEFT_Y, SdlGlfw.sdlGamepadAxis(GLFW.GLFW_GAMEPAD_AXIS_LEFT_Y));
        assertEquals(ProfileDefaults.PAD_RIGHT_X, SdlGlfw.sdlGamepadAxis(GLFW.GLFW_GAMEPAD_AXIS_RIGHT_X));
        assertEquals(ProfileDefaults.PAD_RIGHT_Y, SdlGlfw.sdlGamepadAxis(GLFW.GLFW_GAMEPAD_AXIS_RIGHT_Y));
        assertEquals(ProfileDefaults.PAD_LEFT_TRIGGER, SdlGlfw.sdlGamepadAxis(GLFW.GLFW_GAMEPAD_AXIS_LEFT_TRIGGER));
        assertEquals(ProfileDefaults.PAD_RIGHT_TRIGGER, SdlGlfw.sdlGamepadAxis(GLFW.GLFW_GAMEPAD_AXIS_RIGHT_TRIGGER));
        float[] glfw = {0.5F, -1.0F, Float.NaN, 2.0F, -1.0F, 1.0F};
        float[] sdl = new float[ProfileDefaults.PAD_AXES];
        SdlGlfw.gamepadAxes(glfw, sdl);
        assertArrayEquals(new float[]{0.5F, -1.0F, 0.0F, 1.0F, -1.0F, 1.0F}, sdl);
    }

    @Test
    void hatsBecomeFourButtonsInSdlOrder() {
        assertEquals(GLFW.GLFW_HAT_UP, SdlGlfw.HAT_UP);
        assertEquals(GLFW.GLFW_HAT_RIGHT, SdlGlfw.HAT_RIGHT);
        assertEquals(GLFW.GLFW_HAT_DOWN, SdlGlfw.HAT_DOWN);
        assertEquals(GLFW.GLFW_HAT_LEFT, SdlGlfw.HAT_LEFT);
        boolean[] buttons = new boolean[2 + 2 * SdlGlfw.HAT_DIRECTIONS];
        SdlGlfw.hatButtons(GLFW.GLFW_HAT_RIGHT_UP, buttons, 2);
        SdlGlfw.hatButtons(GLFW.GLFW_HAT_LEFT_DOWN, buttons, 6);
        assertArrayEquals(new boolean[]{false, false, true, true, false, false, false, false, true, true}, buttons);
        SdlGlfw.hatButtons(GLFW.GLFW_HAT_CENTERED, buttons, 2);
        assertArrayEquals(new boolean[]{false, false, false, false, false, false, false, false, true, true}, buttons);
    }

    @Test
    void hatButtonsAreNotCountedAsButtons() {
        assertEquals(12, SdlGlfw.realButtons(16, 1));
        assertEquals(24, SdlGlfw.realButtons(24, 0));
        assertEquals(3, SdlGlfw.realButtons(3, 1));
    }

    @Test
    void joystickAxesAreClamped() {
        assertEquals(1.0F, SdlGlfw.axis(1.0000153F));
        assertEquals(-1.0F, SdlGlfw.axis(-3.0F));
        assertEquals(0.0F, SdlGlfw.axis(Float.POSITIVE_INFINITY));
        assertEquals(0.25F, SdlGlfw.axis(0.25F));
    }

    @Test
    void usbIdsFromGlfwGuids() {
        String edgeTx = glfwGuid(0x0003, DeviceNames.OPENTX_VENDOR, DeviceNames.OPENTX_PRODUCT, 0x0200);
        assertEquals("0300000009120000544f000000020000", edgeTx);
        assertEquals(DeviceNames.OPENTX_VENDOR, SdlGlfw.vendor(edgeTx));
        assertEquals(DeviceNames.OPENTX_PRODUCT, SdlGlfw.product(edgeTx));
        String windows = "0300000009120000544f000000000000";
        assertEquals(DeviceNames.OPENTX_VENDOR, SdlGlfw.vendor(windows));
        assertEquals(DeviceNames.OPENTX_PRODUCT, SdlGlfw.product(windows));
        assertEquals(0x054C, SdlGlfw.vendor("030000004c050000e60c000000010000"));
        assertEquals(0x0CE6, SdlGlfw.product("030000004c050000e60c000000010000"));
        assertEquals(0x054C, SdlGlfw.vendor("030000004C050000E60C000000010000"));
        DeviceInfo radio = new DeviceInfo(1, "EdgeTX Radiomaster TX16S Joystick", edgeTx, false, SdlGlfw.vendor(edgeTx), SdlGlfw.product(edgeTx));
        assertTrue(radio.edgeTxOrOpenTx());
        assertTrue(radio.radio());
        assertFalse(radio.gamepadByDefault());
        assertEquals("1209:4f54", radio.usbId());
    }

    @Test
    void guidsWithoutUsbIds() {
        assertFalse(SdlGlfw.hasUsbIds("78696e70757401000000000000000000"));
        assertEquals(0, SdlGlfw.vendor("78696e70757401000000000000000000"));
        assertFalse(SdlGlfw.hasUsbIds("05000000466c79536b7920526164696f"));
        assertFalse(SdlGlfw.hasUsbIds(""));
        assertFalse(SdlGlfw.hasUsbIds(null));
        assertFalse(SdlGlfw.hasUsbIds("03000000zz120000544f000000020000"));
        assertEquals(0, SdlGlfw.product("0300000009120000544f0000000000"));
    }

    private static String glfwGuid(int bus, int vendor, int product, int version) {
        return String.format(Locale.ROOT, "%02x%02x0000%02x%02x0000%02x%02x0000%02x%02x0000", bus & 0xFF, bus >> 8 & 0xFF, vendor & 0xFF,
                vendor >> 8 & 0xFF, product & 0xFF, product >> 8 & 0xFF, version & 0xFF, version >> 8 & 0xFF);
    }
}
