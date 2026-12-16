package de.lardtom.propwash.bp.content;

import de.lardtom.camdrones.platform.Platform;
import de.lardtom.propwash.platform.Services;

import java.nio.file.Path;
import java.util.Optional;

public final class CamDronesPlatform implements Platform {
    @Override
    public String name() {
        return Services.PLATFORM.getPlatformName();
    }

    @Override
    public boolean isModLoaded(String modId) {
        return BuiltinContent.CAMERA_DRONES.equals(modId) || Services.PLATFORM.isModLoaded(modId);
    }

    @Override
    public Optional<String> modVersion(String modId) {
        return BuiltinContent.CAMERA_DRONES.equals(modId) ? Optional.of(Services.PLATFORM.getModVersion()) : Services.PLATFORM.modVersion(modId);
    }

    @Override
    public boolean isDevelopment() {
        return Services.PLATFORM.isDevelopmentEnvironment();
    }

    @Override
    public Path gameDir() {
        return Services.PLATFORM.getGameDir();
    }

    @Override
    public Path configDir() {
        return Services.PLATFORM.getConfigDir();
    }
}
