package de.lardtom.propwash.bp.input;

import de.lardtom.propwash.input.ProfileDefaults;
import de.lardtom.propwash.input.client.DeviceInfo;
import org.junit.jupiter.api.Test;
import org.lwjgl.glfw.GLFW;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GlfwJoysticksTest {
    private static final String RADIO_GUID = "0300000009120000544f000000020000";
    private static final String PAD_GUID = "030000005e0400000b0b000000000000";

    @Test
    void slotsMatchGlfw() {
        assertEquals(GLFW.GLFW_JOYSTICK_LAST + 1, GlfwSource.SLOTS);
    }

    @Test
    void scanFindsRadioAndGamepad() {
        FakeGlfw glfw = new FakeGlfw();
        glfw.plug(0, " EdgeTX RadioMaster TX16S Joystick ", RADIO_GUID, false, 8, 24, 0);
        glfw.plug(3, "Xbox Wireless Controller", PAD_GUID, true, 6, 16, 1);
        GlfwJoysticks joysticks = new GlfwJoysticks(glfw);
        assertTrue(joysticks.start());
        List<DeviceInfo> devices = joysticks.scan();
        assertEquals(2, devices.size());
        DeviceInfo radio = devices.get(0);
        assertEquals("EdgeTX RadioMaster TX16S Joystick", radio.name());
        assertTrue(radio.edgeTxOrOpenTx());
        assertFalse(radio.gamepad());
        DeviceInfo pad = devices.get(1);
        assertTrue(pad.gamepad());
        assertTrue(pad.gamepadByDefault());
        assertEquals("045e:0b0b", pad.usbId());
        assertNotEquals(radio.id(), pad.id());
        assertEquals(new JoystickBackend.Layout(8, 24, 0), joysticks.layout(radio.id()));
        assertEquals(new JoystickBackend.Layout(6, 16, 1), joysticks.layout(pad.id()));
    }

    @Test
    void unnamedDeviceGetsSlotName() {
        FakeGlfw glfw = new FakeGlfw();
        glfw.plug(2, " ", "", false, 2, 2, 0);
        GlfwJoysticks joysticks = new GlfwJoysticks(glfw);
        DeviceInfo device = joysticks.scan().get(0);
        assertEquals("GLFW #3", device.name());
        assertEquals(0, device.vendor());
    }

    @Test
    void readJoystickWithHatAfterButtons() {
        FakeGlfw glfw = new FakeGlfw();
        FakeGlfw.Pad radio = glfw.plug(0, "TX16S", RADIO_GUID, false, 4, 3, 1);
        GlfwJoysticks joysticks = new GlfwJoysticks(glfw);
        int id = joysticks.scan().get(0).id();
        JoystickBackend.Layout layout = joysticks.layout(id);
        assertNotNull(layout);
        radio.axes[0] = 0.5F;
        radio.axes[2] = 1.5F;
        radio.axes[3] = Float.NaN;
        radio.buttons[1] = 1;
        radio.hats[0] = (byte) GLFW.GLFW_HAT_LEFT_DOWN;
        float[] axes = new float[layout.axes()];
        boolean[] buttons = new boolean[layout.buttons() + layout.hats() * 4];
        assertTrue(joysticks.readJoystick(id, axes, buttons, layout.buttons(), layout.hats()));
        assertArrayEquals(new float[]{0.5F, 0.0F, 1.0F, 0.0F}, axes);
        assertArrayEquals(new boolean[]{false, true, false, false, false, true, true}, buttons);
    }

    @Test
    void readGamepadInSdlOrder() {
        FakeGlfw glfw = new FakeGlfw();
        FakeGlfw.Pad pad = glfw.plug(0, "Xbox Wireless Controller", PAD_GUID, true, 6, 15, 0);
        GlfwJoysticks joysticks = new GlfwJoysticks(glfw);
        int id = joysticks.scan().get(0).id();
        pad.padButtons[GLFW.GLFW_GAMEPAD_BUTTON_RIGHT_BUMPER] = 1;
        pad.padButtons[GLFW.GLFW_GAMEPAD_BUTTON_BACK] = 1;
        pad.padAxes[GLFW.GLFW_GAMEPAD_AXIS_LEFT_X] = 0.7F;
        pad.padAxes[GLFW.GLFW_GAMEPAD_AXIS_RIGHT_TRIGGER] = 1.0F;
        float[] axes = new float[ProfileDefaults.PAD_AXES];
        boolean[] buttons = new boolean[ProfileDefaults.PAD_BUTTONS];
        assertTrue(joysticks.readGamepad(id, axes, buttons));
        assertTrue(buttons[ProfileDefaults.PAD_RIGHT_SHOULDER]);
        assertTrue(buttons[ProfileDefaults.PAD_BACK]);
        assertFalse(buttons[ProfileDefaults.PAD_RIGHT_STICK]);
        assertEquals(0.7F, axes[ProfileDefaults.PAD_LEFT_X]);
        assertEquals(-1.0F, axes[ProfileDefaults.PAD_LEFT_TRIGGER]);
        assertEquals(1.0F, axes[ProfileDefaults.PAD_RIGHT_TRIGGER]);
    }

    @Test
    void unplugAndReplug() {
        FakeGlfw glfw = new FakeGlfw();
        glfw.plug(0, "TX16S", RADIO_GUID, false, 8, 24, 0);
        GlfwJoysticks joysticks = new GlfwJoysticks(glfw);
        int first = joysticks.scan().get(0).id();
        assertTrue(joysticks.connected(first));
        glfw.unplug(0);
        assertFalse(joysticks.connected(first));
        assertNull(joysticks.layout(first));
        assertFalse(joysticks.readJoystick(first, new float[8], new boolean[24], 24, 0));
        assertTrue(joysticks.scan().isEmpty());
        glfw.plug(0, "TX16S", RADIO_GUID, false, 8, 24, 0);
        int second = joysticks.scan().get(0).id();
        assertNotEquals(first, second);
        assertTrue(joysticks.connected(second));
        assertFalse(joysticks.connected(first));
    }
}
