package de.lardtom.propwash.input.client;

import de.lardtom.propwash.bp.input.GlfwSource;
import de.lardtom.propwash.bp.input.SdlGlfw;
import org.jspecify.annotations.Nullable;

public final class SimulatedGlfw implements GlfwSource {
    private final Pad[] pads = new Pad[SLOTS];

    public Pad plug(int jid, String name, String guid, boolean gamepad, int axes, int buttons, int hats) {
        Pad pad = new Pad(name, guid, gamepad, axes, buttons, hats);
        this.pads[jid] = pad;
        return pad;
    }

    public void unplug(int jid) {
        this.pads[jid] = null;
    }

    @Override
    public String version() {
        return "GLFW simuliert";
    }

    @Override
    public boolean present(int jid) {
        return this.pads[jid] != null;
    }

    @Override
    public @Nullable String guid(int jid) {
        return this.pads[jid] == null ? null : this.pads[jid].guid;
    }

    @Override
    public @Nullable String name(int jid) {
        return this.pads[jid] == null ? null : this.pads[jid].name;
    }

    @Override
    public boolean gamepad(int jid) {
        return this.pads[jid] != null && this.pads[jid].gamepad;
    }

    @Override
    public int axes(int jid, float[] out) {
        Pad pad = this.pads[jid];
        if (pad == null) {
            return -1;
        }
        System.arraycopy(pad.axes, 0, out, 0, pad.axes.length);
        return pad.axes.length;
    }

    @Override
    public int buttons(int jid, byte[] out) {
        Pad pad = this.pads[jid];
        if (pad == null) {
            return -1;
        }
        int real = pad.buttons.length;
        System.arraycopy(pad.buttons, 0, out, 0, real);
        for (int h = 0; h < pad.hats.length; h++) {
            for (int d = 0; d < SdlGlfw.HAT_DIRECTIONS; d++) {
                out[real + h * 4 + d] = (byte) ((pad.hats[h] & 1 << d) != 0 ? 1 : 0);
            }
        }
        return real + pad.hats.length * SdlGlfw.HAT_DIRECTIONS;
    }

    @Override
    public int hats(int jid, byte[] out) {
        Pad pad = this.pads[jid];
        if (pad == null) {
            return -1;
        }
        System.arraycopy(pad.hats, 0, out, 0, pad.hats.length);
        return pad.hats.length;
    }

    @Override
    public boolean gamepadState(int jid, byte[] buttons, float[] axes) {
        Pad pad = this.pads[jid];
        if (pad == null || !pad.gamepad) {
            return false;
        }
        System.arraycopy(pad.padButtons, 0, buttons, 0, buttons.length);
        System.arraycopy(pad.padAxes, 0, axes, 0, axes.length);
        return true;
    }

    public static final class Pad {
        public final String name;
        public final String guid;
        public final boolean gamepad;
        public final float[] axes;
        public final byte[] buttons;
        public final byte[] hats;
        public final byte[] padButtons = new byte[SdlGlfw.GAMEPAD_BUTTONS];
        public final float[] padAxes = {0.0F, 0.0F, 0.0F, 0.0F, -1.0F, -1.0F};

        Pad(String name, String guid, boolean gamepad, int axes, int buttons, int hats) {
            this.name = name;
            this.guid = guid;
            this.gamepad = gamepad;
            this.axes = new float[axes];
            this.buttons = new byte[buttons];
            this.hats = new byte[hats];
        }
    }
}
