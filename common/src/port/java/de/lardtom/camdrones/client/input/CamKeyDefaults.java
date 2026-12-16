package de.lardtom.camdrones.client.input;

import de.lardtom.camdrones.CamDrones;
import de.lardtom.camdrones.integration.CamControl;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

public final class CamKeyDefaults {
    public static final int UNBOUND = GLFW.GLFW_KEY_UNKNOWN;
    public static final int KEYPAD_DIVIDE = GLFW.GLFW_KEY_KP_DIVIDE;
    public static final int KEYPAD_MULTIPLY = GLFW.GLFW_KEY_KP_MULTIPLY;
    public static final int KEYPAD_MINUS = GLFW.GLFW_KEY_KP_SUBTRACT;
    public static final int KEYPAD_COMMA = GLFW.GLFW_KEY_KP_DECIMAL;
    public static final int INSERT = GLFW.GLFW_KEY_INSERT;
    public static final int PAGE_UP = GLFW.GLFW_KEY_PAGE_UP;
    public static final int PAGE_DOWN = GLFW.GLFW_KEY_PAGE_DOWN;
    public static final int DELETE = GLFW.GLFW_KEY_DELETE;
    public static final Set<Integer> ALLOWED = Set.of(KEYPAD_DIVIDE, KEYPAD_MULTIPLY, KEYPAD_MINUS, KEYPAD_COMMA, INSERT, PAGE_UP, PAGE_DOWN, DELETE);

    public enum Role {
        PRESS,
        INCREASE,
        DECREASE
    }

    public record Entry(CamControl control, Role role, String name, int defaultKey) {
        public Entry {
            Objects.requireNonNull(control, "control");
            Objects.requireNonNull(role, "role");
            Objects.requireNonNull(name, "name");
            if (control.axis() == (role == Role.PRESS)) {
                throw new IllegalArgumentException(control + " passt nicht zu " + role);
            }
        }

        public String translationKey() {
            return "key." + CamDrones.MOD_ID + "." + this.name;
        }

        public boolean bound() {
            return this.defaultKey != UNBOUND;
        }
    }

    private static final Map<CamControl, Integer> SWITCH_KEYS = Map.of(
            CamControl.MODE_CYCLE, KEYPAD_DIVIDE,
            CamControl.PAUSE, KEYPAD_MINUS,
            CamControl.MISSION_START, KEYPAD_MULTIPLY,
            CamControl.WAYPOINT_ADD, INSERT,
            CamControl.GIMBAL_RECENTER, KEYPAD_COMMA,
            CamControl.PILOT_VIEW, DELETE);

    private static final Map<CamControl, String[]> AXIS_NAMES = Map.of(
            CamControl.GIMBAL_TILT, new String[]{"gimbal_tilt_up", "gimbal_tilt_down"},
            CamControl.GIMBAL_PAN, new String[]{"gimbal_pan_right", "gimbal_pan_left"},
            CamControl.ZOOM, new String[]{"zoom_in", "zoom_out"});

    private static final Map<CamControl, int[]> AXIS_KEYS = Map.of(
            CamControl.GIMBAL_TILT, new int[]{PAGE_UP, PAGE_DOWN});

    public static final List<Entry> ALL = build();

    private CamKeyDefaults() {
    }

    private static List<Entry> build() {
        List<Entry> entries = new ArrayList<>();
        for (CamControl control : CamControl.values()) {
            if (control.axis()) {
                String[] names = Objects.requireNonNull(AXIS_NAMES.get(control), control.path());
                int[] keys = AXIS_KEYS.getOrDefault(control, new int[]{UNBOUND, UNBOUND});
                entries.add(new Entry(control, Role.INCREASE, names[0], keys[0]));
                entries.add(new Entry(control, Role.DECREASE, names[1], keys[1]));
            } else {
                entries.add(new Entry(control, Role.PRESS, control.path(), SWITCH_KEYS.getOrDefault(control, UNBOUND)));
            }
        }
        return List.copyOf(entries);
    }

    public static Optional<Entry> find(CamControl control, Role role) {
        for (Entry entry : ALL) {
            if (entry.control() == control && entry.role() == role) {
                return Optional.of(entry);
            }
        }
        return Optional.empty();
    }

    public static int defaultKey(CamControl control, Role role) {
        return find(control, role).map(Entry::defaultKey).orElse(UNBOUND);
    }
}
