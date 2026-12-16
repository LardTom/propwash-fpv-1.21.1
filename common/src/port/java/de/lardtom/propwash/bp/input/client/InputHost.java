package de.lardtom.propwash.bp.input.client;

import de.lardtom.propwash.drone.QuadcopterEntity;
import de.lardtom.propwash.drone.led.LedSettings;
import de.lardtom.propwash.input.DeviceNames;
import de.lardtom.propwash.input.SwitchCommand;
import de.lardtom.propwash.input.client.DeviceInfo;
import de.lardtom.propwash.sim.StabMode;
import de.lardtom.propwash.ui.client.theme.Palette;
import de.lardtom.propwash.ui.client.theme.ThemedToast;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

public class InputHost {
    private static volatile InputHost current = new InputHost();

    public static InputHost get() {
        return current;
    }

    public static void install(InputHost host) {
        current = Objects.requireNonNull(host);
    }

    public boolean pilotActive() {
        return false;
    }

    public boolean armed() {
        return false;
    }

    public StabMode flightMode() {
        return StabMode.ACRO;
    }

    public @Nullable Entity drone() {
        return null;
    }

    public boolean beeperBy(Entity drone, UUID player) {
        return drone instanceof QuadcopterEntity quad && quad.beeperBy().filter(player::equals).isPresent();
    }

    public boolean ledStripMissing(Entity drone) {
        return drone instanceof QuadcopterEntity quad && LedSettings.strip(quad.build()).isEmpty();
    }

    public boolean ownBeeping(Minecraft minecraft) {
        return false;
    }

    public void switchOffOwnBeeper(Minecraft minecraft) {
    }

    public void toast(Minecraft minecraft, Object token, Component title, @Nullable Component message, Tone tone, long millis) {
        ThemedToast.show(minecraft.getToasts(), token, title, message, tone.color(), millis);
    }

    public boolean captureScreenOpen(Minecraft minecraft) {
        return false;
    }

    public String kindId(DeviceInfo device) {
        if (device.radio()) {
            return "radio";
        }
        return device.gamepad() ? "gamepad" : "joystick";
    }

    public Component deviceTitle(DeviceInfo device) {
        if (device.edgeTxOrOpenTx()) {
            return Component.translatable("propwash.input.device.badged", device.displayName(), DeviceNames.FIRMWARE_BADGE);
        }
        return Component.literal(device.displayName());
    }

    public void onScan(List<DeviceInfo> devices, @Nullable DeviceInfo open, long now) {
    }

    public void openReceiverWizard(Minecraft minecraft) {
    }

    public boolean openOnboardingFromKey(Minecraft minecraft) {
        return false;
    }

    public void tick(Minecraft minecraft) {
    }

    public void runCommands(Minecraft minecraft, Map<String, SwitchCommand> commands) {
    }

    public void resetCommands() {
    }

    public enum Tone {
        INFO(Palette.INFO),
        SUCCESS(Palette.SUCCESS),
        WARNING(Palette.WARNING);

        private final int color;

        Tone(int color) {
            this.color = color;
        }

        public int color() {
            return this.color;
        }
    }
}
