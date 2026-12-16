package de.lardtom.propwash.bp.input;

import de.lardtom.propwash.input.client.DeviceInfo;
import org.jspecify.annotations.Nullable;

import java.util.List;

public interface JoystickBackend {
    String version();

    boolean start();

    List<DeviceInfo> scan();

    boolean connected(int id);

    @Nullable Layout layout(int id);

    boolean readJoystick(int id, float[] axes, boolean[] buttons, int buttonCount, int hatCount);

    boolean readGamepad(int id, float[] axes, boolean[] buttons);

    record Layout(int axes, int buttons, int hats) {
    }
}
