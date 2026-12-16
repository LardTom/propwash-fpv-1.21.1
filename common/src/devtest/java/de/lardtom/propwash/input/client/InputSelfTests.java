package de.lardtom.propwash.input.client;

import com.mojang.blaze3d.platform.InputConstants;
import de.lardtom.propwash.api.input.AxisSpec;
import de.lardtom.propwash.api.input.SwitchSpec;
import de.lardtom.propwash.apiimpl.Api17Registries;
import de.lardtom.propwash.bp.input.GlfwJoysticks;
import de.lardtom.propwash.bp.input.Joysticks;
import de.lardtom.propwash.dev.SelfTest;
import de.lardtom.propwash.dev.SelfTest.StepResult;
import de.lardtom.propwash.input.DeviceProfile;
import de.lardtom.propwash.input.InputConfig;
import de.lardtom.propwash.input.ProfileDefaults;
import de.lardtom.propwash.input.RadioSource;
import de.lardtom.propwash.input.RadioState;
import de.lardtom.propwash.input.SwitchAssignment;
import de.lardtom.propwash.input.SwitchFunction;
import de.lardtom.propwash.input.addon.AddonInputs;
import de.lardtom.propwash.input.addon.AxisAssignment;
import de.lardtom.propwash.mixin.dev.client.MouseHandlerInvoker;
import de.lardtom.propwash.registry.client.ClientRegistrar;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.resources.ResourceLocation;
import org.jspecify.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

public final class InputSelfTests {
    private static final String RADIO_GUID = "0300000009120000544f000000020000";
    private static final String RADIO_NAME = "EdgeTX RadioMaster TX16S Joystick";
    private static final String PAD_GUID = "030000005e0400000b0b000000000000";
    private static final String PAD_NAME = "Xbox Wireless Controller";
    private static final int RADIO_AXES = 8;
    private static final int RADIO_BUTTONS = 24;
    private static final int ARM_AXIS = 4;
    private static final int ADDON_BUTTON = 7;
    private static final int ADDON_AXIS_INDEX = 6;
    private static final ResourceLocation ADDON_SWITCH = ResourceLocation.fromNamespaceAndPath("selftest", "mode_cycle");
    private static final ResourceLocation ADDON_AXIS = ResourceLocation.fromNamespaceAndPath("selftest", "gimbal_tilt");

    private static final SimulatedGlfw GLFW_SIM = new SimulatedGlfw();
    private static SimulatedGlfw.@Nullable Pad radio;
    private static SimulatedGlfw.@Nullable Pad pad;
    private static long framesAtStart;
    private static int firstRadioId;

    private InputSelfTests() {
    }

    public static void register() {
        SelfTest.step("eingabe: Tastenbelegungen der Mod in den Optionen, Kategorien propwash und camdrones", 5, ctx -> {
            Minecraft mc = Minecraft.getInstance();
            List<KeyMapping> ours = ClientRegistrar.keyMappings();
            List<KeyMapping> options = Arrays.asList(mc.options.keyMappings);
            int expected = InputKeys.all().size() + InputKeys.COMMANDS.size();
            if (ours.size() < expected) {
                return StepResult.fail(ours.size() + " Tastenbelegungen statt mindestens " + expected);
            }
            for (KeyMapping mapping : ours) {
                if (!options.contains(mapping)) {
                    return StepResult.fail(mapping.getName() + " fehlt in den Optionen");
                }
                String category = mapping.getName().startsWith("key.camdrones.") ? "key.category.camdrones.camdrones" : "key.category.propwash.main";
                if (!category.equals(mapping.getCategory())) {
                    return StepResult.fail(mapping.getName() + " in Kategorie " + mapping.getCategory());
                }
                if (!I18n.exists(mapping.getCategory())) {
                    return StepResult.fail("Kategorie " + mapping.getCategory() + " ohne Übersetzung");
                }
            }
            if (InputKeys.ARM.isUnbound() || InputKeys.MOUSE_CENTER.isUnbound()) {
                return StepResult.fail("ARM oder Mausmitte ohne Standardtaste");
            }
            if (InputKeys.effective(InputKeys.THROTTLE_UP) != mc.options.keyUp || InputKeys.effective(InputKeys.YAW_LEFT) != mc.options.keyLeft) {
                return StepResult.fail("freie Gas- und Yaw-Tasten fallen nicht auf die Laufen-Tasten zurück");
            }
            for (KeyMapping mapping : List.of(InputKeys.THROTTLE_UP, InputKeys.RECEIVER_WIZARD, InputKeys.COMMANDS.get(0))) {
                if (!mapping.getDefaultKey().equals(InputConstants.UNKNOWN) || !mapping.isUnbound()) {
                    return StepResult.fail(mapping.getName() + " sollte frei sein, liegt auf " + mapping.saveString());
                }
            }
            if (FunctionKeys.mapping(SwitchFunction.ARM) != InputKeys.ARM) {
                return StepResult.fail("FunctionKeys findet die ARM-Taste nicht");
            }
            ctx.log(ours.size() + " Tastenbelegungen, ARM auf " + InputKeys.ARM.saveString() + ", Mausmitte auf " + InputKeys.MOUSE_CENTER.saveString());
            return StepResult.pass();
        });
        SelfTest.step("eingabe: Funken-Takt über Window.updateDisplay, Maus über MouseHandler", 40, ctx -> {
            Minecraft mc = Minecraft.getInstance();
            if (ctx.tick() == 0) {
                framesAtStart = TransmitterInput.INSTANCE.pollNanos();
                return StepResult.pending();
            }
            if (TransmitterInput.INSTANCE.pollNanos() == framesAtStart) {
                return StepResult.pending();
            }
            MouseHandlerInvoker mouse = (MouseHandlerInvoker) mc.mouseHandler;
            long window = mc.getWindow().getWindow();
            double x = mc.mouseHandler.xpos();
            double y = mc.mouseHandler.ypos();
            MouseCapture.INSTANCE.take();
            mouse.propwash$onMove(window, x, y);
            mouse.propwash$onMove(window, x + 7.0, y - 5.0);
            mouse.propwash$onMove(window + 1L, x + 100.0, y + 100.0);
            MouseCapture.Frame frame = MouseCapture.INSTANCE.take();
            if (frame.previewX() != 7.0F || frame.previewY() != -5.0F) {
                return StepResult.fail("MouseHandler.onMove kommt nicht richtig an: " + frame.previewX() + "/" + frame.previewY());
            }
            ctx.log(String.format(Locale.ROOT, "TransmitterInput im Bildtakt (%s), Mausbewegung 7/-5 aus MouseHandler.onMove, fremdes Fenster ignoriert",
                    TransmitterInput.backendVersion()));
            return StepResult.pass();
        });
        SelfTest.step("eingabe: simulierte Funke über GLFW erkannt (GUID, USB-Kennung, Achsen, Tasten, Hat)", 100, ctx -> {
            if (ctx.tick() == 0) {
                InputConfig config = InputConfig.get();
                config.selectedGuid = "";
                config.profiles.remove(RADIO_GUID);
                config.profiles.remove(PAD_GUID);
                InputConfig.commit(config);
                radio = GLFW_SIM.plug(0, RADIO_NAME, RADIO_GUID, false, RADIO_AXES, RADIO_BUTTONS, 1);
                Joysticks.replace(new GlfwJoysticks(GLFW_SIM));
                return StepResult.pending();
            }
            DeviceInfo open = TransmitterInput.INSTANCE.openDevice();
            if (open == null || !RADIO_GUID.equals(open.guid())) {
                return StepResult.pending();
            }
            if (!open.radio() || !open.edgeTxOrOpenTx() || !"1209:4f54".equals(open.usbId())) {
                return StepResult.fail("Funke falsch erkannt: " + open);
            }
            RawInput raw = TransmitterInput.INSTANCE.raw();
            if (raw == null || raw.axisCount() != RADIO_AXES || raw.buttonCount() != RADIO_BUTTONS || raw.hatCount() != 1) {
                return StepResult.fail("Aufbau falsch: " + describe(raw));
            }
            if (RadioState.INSTANCE.source() != RadioSource.JOYSTICK) {
                return StepResult.pending();
            }
            firstRadioId = open.id();
            ctx.log("Funke " + open.displayName() + " | GUID " + open.guid() + " | USB " + open.usbId() + " | " + describe(raw));
            return StepResult.pass();
        });
        SelfTest.step("eingabe: Sticks, Schalter und Hat der simulierten Funke kommen im Funkzustand an", 60, ctx -> {
            SimulatedGlfw.Pad tx = radio;
            if (tx == null) {
                return StepResult.fail("keine simulierte Funke");
            }
            if (ctx.tick() == 0) {
                tx.axes[0] = 0.6F;
                tx.axes[1] = -0.4F;
                tx.axes[2] = 1.0F;
                tx.axes[3] = -0.5F;
                tx.axes[ARM_AXIS] = 1.0F;
                tx.buttons[5] = 1;
                tx.hats[0] = (byte) GLFW.GLFW_HAT_UP;
                return StepResult.pending();
            }
            RadioState state = RadioState.INSTANCE;
            float[] axes = state.rawAxes();
            boolean[] buttons = state.rawButtons();
            if (axes.length != RADIO_AXES || axes[0] != 0.6F || buttons.length != RADIO_BUTTONS + 4 || !buttons[5] || !buttons[RADIO_BUTTONS]) {
                return StepResult.pending();
            }
            if (buttons[RADIO_BUTTONS + 1] || buttons[RADIO_BUTTONS + 2] || buttons[RADIO_BUTTONS + 3]) {
                return StepResult.fail("Hat oben setzt andere Richtungen: " + Arrays.toString(buttons));
            }
            var sticks = state.sticks();
            if (sticks.roll() < 0.3F || sticks.pitch() > -0.1F || sticks.throttle() < 0.9F || sticks.yaw() > -0.2F) {
                return ctx.tick() < 40 ? StepResult.pending() : StepResult.fail("Sticks falsch: " + sticks);
            }
            if (!state.isActive(SwitchFunction.ARM)) {
                return ctx.tick() < 40 ? StepResult.pending() : StepResult.fail("ARM-Schalter (Achse 5) nicht aktiv");
            }
            ctx.log(String.format(Locale.ROOT, "Sticks R %.2f P %.2f Y %.2f T %.2f, ARM an, Taste 6 und Hat oben gedrückt", sticks.roll(), sticks.pitch(),
                    sticks.yaw(), sticks.throttle()));
            return StepResult.pass();
        });
        SelfTest.step("eingabe: Zubehör-Schalter und -Achse (wie Kamera-Schalter und Gimbal-Neigung) über dieselbe Funke", 60, ctx -> {
            SimulatedGlfw.Pad tx = radio;
            if (tx == null) {
                return StepResult.fail("keine simulierte Funke");
            }
            if (ctx.tick() == 0) {
                if (Api17Registries.SWITCHES.find(ADDON_SWITCH).isEmpty()) {
                    Api17Registries.SWITCHES.register(SwitchSpec.builder(ADDON_SWITCH).toggle(false).build());
                    Api17Registries.SWITCHES.registerAxis(AxisSpec.builder(ADDON_AXIS).center(0.0).build());
                }
                InputConfig config = InputConfig.get();
                DeviceProfile profile = config.profile(RADIO_GUID);
                if (profile == null) {
                    return StepResult.fail("kein Profil für die simulierte Funke");
                }
                profile.setAddonBinding(ADDON_SWITCH, SwitchAssignment.button(ADDON_BUTTON, false));
                profile.setAddonAxis(ADDON_AXIS, AxisAssignment.axis(ADDON_AXIS_INDEX));
                InputConfig.commit(config);
                tx.buttons[ADDON_BUTTON] = 1;
                tx.axes[ADDON_AXIS_INDEX] = 0.5F;
                return StepResult.pending();
            }
            int switchIndex = AddonInputs.switchIndex(ADDON_SWITCH);
            int axisIndex = AddonInputs.axisIndex(ADDON_AXIS);
            if (switchIndex < 0 || axisIndex < 0) {
                return StepResult.fail("Zubehör-Schalter oder -Achse nicht angemeldet");
            }
            RadioState state = RadioState.INSTANCE;
            float[] values = state.addonAxes();
            boolean on = (state.addonSwitches() & 1L << switchIndex) != 0L;
            if (!on || values.length <= axisIndex || values[axisIndex] < 0.3F) {
                return ctx.tick() < 40 ? StepResult.pending()
                        : StepResult.fail("Schalter " + on + ", Achse " + (values.length > axisIndex ? values[axisIndex] : Float.NaN));
            }
            ctx.log(String.format(Locale.ROOT, "Zubehör-Schalter an, Achse %.2f", values[axisIndex]));
            tx.buttons[ADDON_BUTTON] = 0;
            tx.axes[ADDON_AXIS_INDEX] = -1.0F;
            return StepResult.pass();
        });
        SelfTest.step("eingabe: Zubehör-Schalter fällt ab, Achse folgt der Funke", 40, ctx -> {
            RadioState state = RadioState.INSTANCE;
            int switchIndex = AddonInputs.switchIndex(ADDON_SWITCH);
            int axisIndex = AddonInputs.axisIndex(ADDON_AXIS);
            float[] values = state.addonAxes();
            boolean on = (state.addonSwitches() & 1L << switchIndex) != 0L;
            if (on || values.length <= axisIndex || values[axisIndex] > -0.9F) {
                return ctx.tick() < 30 ? StepResult.pending() : StepResult.fail("Schalter " + on + ", Achse " + values[axisIndex]);
            }
            ctx.log(String.format(Locale.ROOT, "Zubehör-Schalter %s auf Taste %d, Achse %s auf Achse %d: an/aus und %.2f", ADDON_SWITCH, ADDON_BUTTON + 1,
                    ADDON_AXIS, ADDON_AXIS_INDEX + 1, values[axisIndex]));
            return StepResult.pass();
        });
        SelfTest.step("eingabe: Funke abstecken und wieder anstecken", 100, ctx -> {
            if (ctx.tick() == 0) {
                GLFW_SIM.unplug(0);
                return StepResult.pending();
            }
            DeviceInfo open = TransmitterInput.INSTANCE.openDevice();
            if (ctx.state().get("unplugged") == null) {
                if (open != null) {
                    return StepResult.pending();
                }
                if (RadioState.INSTANCE.source() == RadioSource.JOYSTICK) {
                    return StepResult.pending();
                }
                ctx.state().put("unplugged", ctx.tick());
                ctx.log("abgesteckt nach " + ctx.tick() + " Ticks, Quelle " + RadioState.INSTANCE.source());
                radio = GLFW_SIM.plug(0, RADIO_NAME, RADIO_GUID, false, RADIO_AXES, RADIO_BUTTONS, 1);
                return StepResult.pending();
            }
            if (open == null || !RADIO_GUID.equals(open.guid())) {
                return StepResult.pending();
            }
            if (open.id() == firstRadioId) {
                return StepResult.fail("wieder angesteckte Funke hat dieselbe Id " + open.id());
            }
            ctx.log("wieder angesteckt nach " + (ctx.tick() - (int) ctx.state().get("unplugged")) + " Ticks, neue Id " + open.id());
            return StepResult.pass();
        });
        SelfTest.step("eingabe: simuliertes Gamepad, GLFW-Tasten in SDL-Reihenfolge, Mode 2", 100, ctx -> {
            if (ctx.tick() == 0) {
                GLFW_SIM.unplug(0);
                pad = GLFW_SIM.plug(1, PAD_NAME, PAD_GUID, true, 6, 11, 1);
                InputConfig config = InputConfig.get();
                config.selectedGuid = PAD_GUID;
                InputConfig.commit(config);
                return StepResult.pending();
            }
            SimulatedGlfw.Pad gamepad = pad;
            DeviceInfo open = TransmitterInput.INSTANCE.openDevice();
            if (gamepad == null || open == null || !PAD_GUID.equals(open.guid())) {
                return StepResult.pending();
            }
            if (!open.gamepad() || open.radio()) {
                return StepResult.fail("Gamepad falsch erkannt: " + open);
            }
            if (ctx.state().get("pressed") == null) {
                gamepad.padAxes[GLFW.GLFW_GAMEPAD_AXIS_LEFT_X] = 0.7F;
                gamepad.padAxes[GLFW.GLFW_GAMEPAD_AXIS_LEFT_Y] = -1.0F;
                gamepad.padButtons[GLFW.GLFW_GAMEPAD_BUTTON_RIGHT_BUMPER] = 1;
                ctx.state().put("pressed", ctx.tick());
                return StepResult.pending();
            }
            RadioState state = RadioState.INSTANCE;
            if (state.source() != RadioSource.GAMEPAD) {
                return StepResult.pending();
            }
            float[] axes = state.rawAxes();
            boolean[] buttons = state.rawButtons();
            if (axes.length != ProfileDefaults.PAD_AXES || buttons.length != ProfileDefaults.PAD_BUTTONS || axes[ProfileDefaults.PAD_LEFT_X] != 0.7F
                    || !buttons[ProfileDefaults.PAD_RIGHT_SHOULDER]) {
                return StepResult.pending();
            }
            for (int i = 0; i < buttons.length; i++) {
                if (buttons[i] && i != ProfileDefaults.PAD_RIGHT_SHOULDER) {
                    return StepResult.fail("SDL-Taste " + i + " gedrückt, erwartet nur " + ProfileDefaults.PAD_RIGHT_SHOULDER);
                }
            }
            var sticks = state.sticks();
            if (sticks.yaw() < 0.3F || sticks.throttle() < 0.9F) {
                return ctx.tick() < 60 ? StepResult.pending() : StepResult.fail("Mode 2 falsch: " + sticks);
            }
            if (!state.isActive(SwitchFunction.ARM)) {
                return ctx.tick() < 60 ? StepResult.pending() : StepResult.fail("ARM über rechte Schultertaste nicht aktiv");
            }
            ctx.log(String.format(Locale.ROOT, "Gamepad %s | Yaw %.2f Gas %.2f | ARM über RB (SDL %d)", open.displayName(), sticks.yaw(), sticks.throttle(),
                    ProfileDefaults.PAD_RIGHT_SHOULDER));
            return StepResult.pass();
        });
        SelfTest.step("eingabe: zurück auf echtes GLFW, ohne Gerät", 60, ctx -> {
            if (ctx.tick() == 0) {
                GLFW_SIM.unplug(1);
                InputConfig config = InputConfig.get();
                config.selectedGuid = "";
                config.profiles.remove(RADIO_GUID);
                config.profiles.remove(PAD_GUID);
                InputConfig.commit(config);
                Joysticks.replace(null);
                return StepResult.pending();
            }
            DeviceInfo open = TransmitterInput.INSTANCE.openDevice();
            if (open != null && (RADIO_GUID.equals(open.guid()) || PAD_GUID.equals(open.guid()))) {
                return StepResult.pending();
            }
            if (!TransmitterInput.INSTANCE.available()) {
                return ctx.tick() < 20 ? StepResult.pending() : StepResult.fail("GLFW-Eingabe nach dem Zurückschalten nicht verfügbar");
            }
            ctx.log("echtes GLFW: " + TransmitterInput.backendVersion() + ", " + TransmitterInput.INSTANCE.devices().size() + " Geräte");
            return StepResult.pass();
        });
    }

    public static SimulatedGlfw.Pad plugRadio() {
        InputConfig config = InputConfig.get();
        config.selectedGuid = RADIO_GUID;
        InputConfig.commit(config);
        SimulatedGlfw.Pad tx = GLFW_SIM.plug(0, RADIO_NAME, RADIO_GUID, false, RADIO_AXES, RADIO_BUTTONS, 1);
        tx.axes[2] = -1.0F;
        tx.axes[ARM_AXIS] = -1.0F;
        radio = tx;
        Joysticks.replace(new GlfwJoysticks(GLFW_SIM));
        return tx;
    }

    public static void unplugRadio() {
        GLFW_SIM.unplug(0);
        radio = null;
        InputConfig config = InputConfig.get();
        config.selectedGuid = "";
        InputConfig.commit(config);
        Joysticks.replace(null);
    }

    public static SimulatedGlfw.Pad plugGamepad() {
        InputConfig config = InputConfig.get();
        config.selectedGuid = PAD_GUID;
        config.profiles.remove(PAD_GUID);
        InputConfig.commit(config);
        SimulatedGlfw.Pad gamepad = GLFW_SIM.plug(1, PAD_NAME, PAD_GUID, true, 6, 11, 1);
        pad = gamepad;
        Joysticks.replace(new GlfwJoysticks(GLFW_SIM));
        return gamepad;
    }

    public static void unplugGamepad() {
        GLFW_SIM.unplug(1);
        pad = null;
        InputConfig config = InputConfig.get();
        config.selectedGuid = "";
        InputConfig.commit(config);
        Joysticks.replace(null);
    }

    public static int armAxis() {
        return ARM_AXIS;
    }

    private static String describe(@Nullable RawInput raw) {
        return raw == null ? "kein Gerät" : raw.axisCount() + " Achsen, " + raw.buttonCount() + " Tasten, " + raw.hatCount() + " Hats";
    }
}
