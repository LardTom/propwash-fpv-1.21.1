package de.lardtom.propwash.bp.input.client;

import de.lardtom.propwash.audio.client.LocatorBeeper;
import de.lardtom.propwash.drone.client.PilotSession;
import de.lardtom.propwash.input.SwitchCommand;
import de.lardtom.propwash.input.client.DeviceInfo;
import de.lardtom.propwash.input.client.DeviceOnboarding;
import de.lardtom.propwash.input.client.SwitchCommandRunner;
import de.lardtom.propwash.input.client.screen.InputLabels;
import de.lardtom.propwash.input.client.screen.ReceiverWizardScreen;
import de.lardtom.propwash.sim.StabMode;
import de.lardtom.propwash.ui.client.PilotGuard;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Map;

public final class PilotInputHost extends InputHost {
    public static final PilotInputHost INSTANCE = new PilotInputHost();

    private PilotInputHost() {
    }

    @Override
    public boolean pilotActive() {
        return PilotSession.INSTANCE.isActive();
    }

    @Override
    public boolean armed() {
        return PilotSession.INSTANCE.armed();
    }

    @Override
    public StabMode flightMode() {
        return PilotSession.INSTANCE.flightMode();
    }

    @Override
    public @Nullable Entity drone() {
        return PilotSession.INSTANCE.drone();
    }

    @Override
    public void runCommands(Minecraft minecraft, Map<String, SwitchCommand> commands) {
        SwitchCommandRunner.INSTANCE.onFrame(minecraft, commands);
    }

    @Override
    public void resetCommands() {
        SwitchCommandRunner.INSTANCE.reset();
    }

    @Override
    public void onScan(List<DeviceInfo> devices, @Nullable DeviceInfo open, long now) {
        DeviceOnboarding.INSTANCE.onScan(devices, open, now);
    }

    @Override
    public void openReceiverWizard(Minecraft minecraft) {
        if (!PilotGuard.prepareOpen(minecraft)) {
            return;
        }
        minecraft.setScreen(ReceiverWizardScreen.standalone(minecraft.screen));
    }

    @Override
    public boolean openOnboardingFromKey(Minecraft minecraft) {
        return DeviceOnboarding.INSTANCE.openFromKey(minecraft);
    }

    @Override
    public void tick(Minecraft minecraft) {
        DeviceOnboarding.INSTANCE.tick(minecraft);
    }

    @Override
    public boolean ownBeeping(Minecraft minecraft) {
        return LocatorBeeper.ownBeeping(minecraft) != null;
    }

    @Override
    public void switchOffOwnBeeper(Minecraft minecraft) {
        LocatorBeeper.switchOffOwn(minecraft);
    }

    @Override
    public String kindId(DeviceInfo device) {
        return InputLabels.kindId(device);
    }

    @Override
    public Component deviceTitle(DeviceInfo device) {
        return InputLabels.deviceTitle(device);
    }

    @Override
    public boolean captureScreenOpen(Minecraft minecraft) {
        return minecraft.screen instanceof ReceiverWizardScreen;
    }
}
