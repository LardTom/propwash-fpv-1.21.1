package de.lardtom.propwash.bp.shim.input;

public final class InputQuirks {
    public static final boolean REPLACE_CTRL_KEY_WITH_CMD_KEY = Inputs.MAC_OS;
    public static final int EDIT_SHORTCUT_KEY_MODIFIER = REPLACE_CTRL_KEY_WITH_CMD_KEY ? InputWithModifiers.MOD_SUPER : InputWithModifiers.MOD_CONTROL;
    public static final boolean SHIFT_INVERTS_SCROLL_AXIS = Inputs.MAC_OS;
    public static final boolean EMULATE_RIGHT_CLICK_WITH_CTRL_KEY = Inputs.MAC_OS;

    private InputQuirks() {
    }
}
