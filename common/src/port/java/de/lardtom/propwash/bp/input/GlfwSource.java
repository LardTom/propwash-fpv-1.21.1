package de.lardtom.propwash.bp.input;

import org.jspecify.annotations.Nullable;

public interface GlfwSource {
    int SLOTS = 16;
    int MAX_AXES = 64;
    int MAX_BUTTONS = 160;
    int MAX_HATS = 16;

    String version();

    boolean present(int jid);

    @Nullable String guid(int jid);

    @Nullable String name(int jid);

    boolean gamepad(int jid);

    int axes(int jid, float[] out);

    int buttons(int jid, byte[] out);

    int hats(int jid, byte[] out);

    boolean gamepadState(int jid, byte[] buttons, float[] axes);
}
