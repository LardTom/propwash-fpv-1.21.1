package de.lardtom.propwash.apiimpl.client;

import de.lardtom.propwash.api.client.RecordingControl;
import net.minecraft.world.entity.Entity;

public final class RecordingControlImpl implements RecordingControl {
    public static final RecordingControlImpl INSTANCE = new RecordingControlImpl();

    private RecordingControlImpl() {
    }

    @Override
    public boolean start(Entity drone) {
        return false;
    }

    @Override
    public void stop() {
    }

    @Override
    public boolean photo(Entity drone) {
        return false;
    }

    @Override
    public boolean recording() {
        return false;
    }
}
