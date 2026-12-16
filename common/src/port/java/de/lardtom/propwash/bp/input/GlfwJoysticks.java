package de.lardtom.propwash.bp.input;

import de.lardtom.propwash.input.client.DeviceInfo;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public final class GlfwJoysticks implements JoystickBackend {
    public static final GlfwJoysticks NATIVE = new GlfwJoysticks(LwjglGlfw.INSTANCE);
    private static final byte PRESS = 1;

    private final GlfwSource glfw;
    private final DeviceSlots slots = new DeviceSlots(GlfwSource.SLOTS);
    private final float[] axisValues = new float[GlfwSource.MAX_AXES];
    private final byte[] buttonValues = new byte[GlfwSource.MAX_BUTTONS];
    private final byte[] hatValues = new byte[GlfwSource.MAX_HATS];
    private final byte[] padButtons = new byte[SdlGlfw.GAMEPAD_BUTTONS];
    private final float[] padAxes = new float[SdlGlfw.GAMEPAD_AXES];

    public GlfwJoysticks(GlfwSource glfw) {
        this.glfw = glfw;
    }

    @Override
    public String version() {
        return this.glfw.version();
    }

    @Override
    public boolean start() {
        this.slots.clear();
        this.glfw.present(0);
        return true;
    }

    @Override
    public List<DeviceInfo> scan() {
        List<DeviceInfo> out = new ArrayList<>();
        for (int jid = 0; jid < this.slots.size(); jid++) {
            if (!this.glfw.present(jid)) {
                this.slots.absent(jid);
                continue;
            }
            String guid = Objects.requireNonNullElse(this.glfw.guid(jid), "");
            String name = Objects.requireNonNullElse(this.glfw.name(jid), "");
            int id = this.slots.id(jid, guid, name);
            out.add(new DeviceInfo(id, name.isBlank() ? "GLFW #" + (jid + 1) : name.strip(), guid, this.glfw.gamepad(jid),
                    SdlGlfw.vendor(guid), SdlGlfw.product(guid)));
        }
        return out;
    }

    @Override
    public boolean connected(int id) {
        int jid = this.slots.slot(id);
        if (jid < 0) {
            return false;
        }
        if (!this.glfw.present(jid)) {
            this.slots.absent(jid);
            return false;
        }
        return true;
    }

    @Override
    public @Nullable Layout layout(int id) {
        int jid = this.slots.slot(id);
        if (jid < 0) {
            return null;
        }
        int axes = this.glfw.axes(jid, this.axisValues);
        int buttons = this.glfw.buttons(jid, this.buttonValues);
        if (axes < 0 || buttons < 0) {
            return null;
        }
        int hats = Math.max(0, this.glfw.hats(jid, this.hatValues));
        return new Layout(axes, SdlGlfw.realButtons(buttons, hats), hats);
    }

    @Override
    public boolean readJoystick(int id, float[] axes, boolean[] buttons, int buttonCount, int hatCount) {
        int jid = this.slots.slot(id);
        if (jid < 0) {
            return false;
        }
        int axisCount = this.glfw.axes(jid, this.axisValues);
        int pressedCount = this.glfw.buttons(jid, this.buttonValues);
        if (axisCount < 0 || pressedCount < 0) {
            return false;
        }
        for (int i = 0; i < Math.min(axes.length, axisCount); i++) {
            axes[i] = SdlGlfw.axis(this.axisValues[i]);
        }
        int real = Math.min(Math.min(buttonCount, buttons.length), pressedCount);
        for (int i = 0; i < real; i++) {
            buttons[i] = this.buttonValues[i] == PRESS;
        }
        int hats = Math.min(hatCount, Math.max(0, this.glfw.hats(jid, this.hatValues)));
        for (int h = 0; h < hats; h++) {
            SdlGlfw.hatButtons(this.hatValues[h] & 0xFF, buttons, buttonCount + h * SdlGlfw.HAT_DIRECTIONS);
        }
        return true;
    }

    @Override
    public boolean readGamepad(int id, float[] axes, boolean[] buttons) {
        int jid = this.slots.slot(id);
        if (jid < 0 || !this.glfw.gamepadState(jid, this.padButtons, this.padAxes)) {
            return false;
        }
        SdlGlfw.gamepadButtons(this.padButtons, buttons);
        SdlGlfw.gamepadAxes(this.padAxes, axes);
        return true;
    }
}
