package de.lardtom.propwash.bp.input;

import org.jspecify.annotations.Nullable;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWGamepadState;
import org.lwjgl.system.MemoryStack;

import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.util.Objects;

public final class LwjglGlfw implements GlfwSource {
    public static final LwjglGlfw INSTANCE = new LwjglGlfw();

    private LwjglGlfw() {
    }

    @Override
    public String version() {
        return "GLFW " + Objects.requireNonNullElse(GLFW.glfwGetVersionString(), "?");
    }

    @Override
    public boolean present(int jid) {
        return GLFW.glfwJoystickPresent(jid);
    }

    @Override
    public @Nullable String guid(int jid) {
        return GLFW.glfwGetJoystickGUID(jid);
    }

    @Override
    public @Nullable String name(int jid) {
        return GLFW.glfwGetJoystickName(jid);
    }

    @Override
    public boolean gamepad(int jid) {
        return GLFW.glfwJoystickIsGamepad(jid);
    }

    @Override
    public int axes(int jid, float[] out) {
        FloatBuffer values = GLFW.glfwGetJoystickAxes(jid);
        if (values == null) {
            return -1;
        }
        int count = Math.min(out.length, values.limit());
        for (int i = 0; i < count; i++) {
            out[i] = values.get(i);
        }
        return count;
    }

    @Override
    public int buttons(int jid, byte[] out) {
        return copy(GLFW.glfwGetJoystickButtons(jid), out);
    }

    @Override
    public int hats(int jid, byte[] out) {
        return copy(GLFW.glfwGetJoystickHats(jid), out);
    }

    @Override
    public boolean gamepadState(int jid, byte[] buttons, float[] axes) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            GLFWGamepadState state = GLFWGamepadState.malloc(stack);
            if (!GLFW.glfwGetGamepadState(jid, state)) {
                return false;
            }
            for (int i = 0; i < buttons.length; i++) {
                buttons[i] = state.buttons(i);
            }
            for (int i = 0; i < axes.length; i++) {
                axes[i] = state.axes(i);
            }
            return true;
        }
    }

    private static int copy(@Nullable ByteBuffer values, byte[] out) {
        if (values == null) {
            return -1;
        }
        int count = Math.min(out.length, values.limit());
        for (int i = 0; i < count; i++) {
            out[i] = values.get(i);
        }
        return count;
    }
}
