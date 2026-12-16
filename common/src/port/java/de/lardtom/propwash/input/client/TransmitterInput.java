package de.lardtom.propwash.input.client;

import de.lardtom.propwash.Constants;
import de.lardtom.propwash.bp.input.JoystickBackend;
import de.lardtom.propwash.bp.input.Joysticks;
import de.lardtom.propwash.bp.input.client.InputHost;
import de.lardtom.propwash.freecam.client.FreecamSession;
import de.lardtom.propwash.input.DeviceChooser;
import de.lardtom.propwash.input.DeviceProfile;
import de.lardtom.propwash.input.InputConfig;
import de.lardtom.propwash.input.KeyRepeatFilter;
import de.lardtom.propwash.input.MouseAxis;
import de.lardtom.propwash.input.MouseSettings;
import de.lardtom.propwash.input.MouseSticks;
import de.lardtom.propwash.input.ProfileDefaults;
import de.lardtom.propwash.input.RadioFrame;
import de.lardtom.propwash.input.RadioSource;
import de.lardtom.propwash.input.RadioState;
import de.lardtom.propwash.input.SetupStatus;
import de.lardtom.propwash.input.StickMapper;
import de.lardtom.propwash.input.StickPositions;
import de.lardtom.propwash.input.SwitchAssignment;
import de.lardtom.propwash.input.SwitchCommand;
import de.lardtom.propwash.input.SwitchEvaluator;
import de.lardtom.propwash.input.SwitchFunction;
import de.lardtom.propwash.input.ThrottleCentering;
import de.lardtom.propwash.sim.StabMode;
import net.minecraft.Util;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

public final class TransmitterInput {
    private static final Object BEEPER_TOAST_TOKEN = new Object();
    private static final Object LEDS_TOAST_TOKEN = new Object();
    public static final TransmitterInput INSTANCE = new TransmitterInput();

    private static final int MAX_AXES = 32;
    private static final int MAX_BUTTONS = 64;
    private static final int MAX_HATS = 4;
    private static final long SCAN_INTERVAL_NANOS = 250_000_000L;
    private static final long PREVIEW_TIMEOUT_NANOS = 1_000_000_000L;
    private static final long CAPTURE_TIMEOUT_NANOS = 300_000_000L;
    private static final long OPEN_RETRY_NANOS = 5_000_000_000L;
    private static final long EDGE_FUNCTIONS = SwitchEvaluator.bit(SwitchFunction.ARM) | SwitchEvaluator.bit(SwitchFunction.RESCUE)
            | SwitchEvaluator.bit(SwitchFunction.FLIP_OVER) | SwitchEvaluator.bit(SwitchFunction.SET_HOME)
            | SwitchEvaluator.bit(SwitchFunction.RESET) | SwitchEvaluator.bit(SwitchFunction.RECORD)
            | SwitchEvaluator.bit(SwitchFunction.VTX_POWER) | commandBits();
    private static final long ONE_SHOT_FUNCTIONS = EDGE_FUNCTIONS & ~SwitchEvaluator.bit(SwitchFunction.ARM);
    private static final float[] NO_AXES = new float[0];
    private static final boolean[] NO_BUTTONS = new boolean[0];
    public static final String TOAST_TOKEN = "propwash:input_device";
    private static final long TOAST_MILLIS = 4000L;

    private boolean initTried;
    private boolean available;
    private int backendStarts;
    private boolean emptyLogged;
    private boolean deviceBroken;
    private long nextScanNanos;
    private long physicsFrameNanos;
    private List<DeviceInfo> devices = List.of();
    private Set<Integer> knownIds = new HashSet<>();
    private final Set<Integer> sessionArrivals = new HashSet<>();
    private final Map<Integer, Long> openFailures = new HashMap<>();

    private @Nullable JoystickBackend backend;
    private boolean gamepad;
    private @Nullable DeviceInfo open;
    private int axisCount;
    private int buttonCount;
    private int hatCount;
    private float[] joystickAxes = NO_AXES;
    private boolean[] joystickButtons = NO_BUTTONS;
    private final float[] gamepadAxes = new float[ProfileDefaults.PAD_AXES];
    private final boolean[] gamepadButtons = new boolean[ProfileDefaults.PAD_BUTTONS];

    private @Nullable String previewGuid;
    private long previewUntil;
    private boolean suppressDevice;
    private long captureUntil;
    private boolean capturing;
    private long maskedSwitches;
    private long lastSwitchBits;
    private @Nullable String switchesGuid;
    private Map<String, SwitchAssignment> appliedSwitches = Map.of();
    private @Nullable String sessionGuid;
    private @Nullable String stateGuid;
    private boolean publishFailed;

    private final StickMapper mapper = new StickMapper();
    private volatile boolean throttle3d;
    private final SwitchEvaluator evaluator = new SwitchEvaluator();
    private @Nullable String evaluatedGuid;
    private @Nullable DeviceProfile evaluatedProfile;
    private final KeyboardFlight keyboard = new KeyboardFlight();
    private final MouseFlight mouse = new MouseFlight();
    private MouseCapture.Frame mouseFrame = MouseCapture.Frame.EMPTY;
    private boolean mouseFlying;
    private boolean mouseWheel;
    private boolean forceMouseCapture;
    private boolean beeperLatch;
    private @Nullable Entity beeperDrone;
    private boolean ledsOffLatch;
    private final KeyRepeatFilter beeperKey = new KeyRepeatFilter();
    private final KeyRepeatFilter ledsKey = new KeyRepeatFilter();
    private long deviceSwitchBits;
    private @Nullable SimulatedRadio simulated;
    private Map<String, SwitchCommand> commands = Map.of();

    private TransmitterInput() {
    }

    public long pollNanos() {
        return this.physicsFrameNanos;
    }

    public void onFrame() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft == null) {
            return;
        }
        long now = Util.getNanos();
        float dt = this.physicsFrameNanos == 0L ? 0.0F : Math.min(0.1F, Math.max(0.0F, (now - this.physicsFrameNanos) / 1.0E9F));
        this.physicsFrameNanos = now;
        InputConfig config = InputConfig.get();
        InputHost host = InputHost.get();
        boolean session = host.pilotActive() || FreecamSession.active();
        if (!session) {
            this.sessionGuid = null;
            this.sessionArrivals.clear();
        }
        this.updateKeySwitches(minecraft, host);
        this.restartIfBackendChanged();
        if (!this.deviceBroken && this.ensureInit(minecraft)) {
            try {
                this.pollDevices(config, now, session);
            } catch (RuntimeException | LinkageError e) {
                this.deviceBroken = true;
                Constants.LOG.error("Propwash: Controller-Eingabe nach einem Fehler abgeschaltet", e);
                this.closeQuietly();
            }
        }
        this.mouseFrame = MouseCapture.INSTANCE.take();
        this.mouseFlying = false;
        this.mouseWheel = false;
        try {
            this.publish(minecraft, config, dt, now, session);
        } catch (RuntimeException e) {
            if (!this.publishFailed) {
                this.publishFailed = true;
                Constants.LOG.error("Propwash: Eingabe konnte nicht ausgewertet werden", e);
            }
            RadioState.INSTANCE.publish(RadioFrame.NONE);
            this.commands = Map.of();
        }
        MouseCapture.INSTANCE.accept(this.mouseFlying, this.mouseWheel);
        host.runCommands(minecraft, this.commands);
    }

    public void forceMouseCapture(boolean force) {
        this.forceMouseCapture = force;
    }

    private static long commandBits() {
        long bits = 0L;
        for (SwitchFunction function : SwitchFunction.commands()) {
            bits |= SwitchEvaluator.bit(function);
        }
        return bits;
    }

    public Map<String, SwitchCommand> activeCommands() {
        return this.commands;
    }

    private void publish(Minecraft minecraft, InputConfig config, float dt, long now, boolean session) {
        SimulatedRadio fake = this.simulated;
        this.commands = Map.of();
        if (fake != null) {
            this.publishSimulated(fake, dt);
            return;
        }
        if (this.open != null && !this.suppressDevice) {
            this.publishDevice(minecraft, config, dt, now, session);
            return;
        }
        this.capturing = false;
        if (session && this.sessionGuid != null && !this.suppressDevice) {
            boolean keyboardOn = config.keyboardFallback || config.keyboardSelected();
            boolean takeOver = keyboardOn && minecraft.screen == null && !InputHost.get().armed() && InputKeys.anyFlightKeyDown();
            if (!takeOver) {
                this.keyboard.reset();
                this.mouse.reset();
                RadioState.INSTANCE.publish(RadioFrame.NONE);
                this.commands = config.keyboard.commands;
                return;
            }
            Constants.LOG.info("Propwash: Tastatur übernimmt nach Verlust von {}", this.sessionGuid);
            this.sessionGuid = null;
            this.keyboard.reset();
            this.mouse.reset();
        }
        this.publishFallback(minecraft, config, dt);
    }

    public List<DeviceInfo> devices() {
        return this.devices;
    }

    public boolean available() {
        return this.available && !this.deviceBroken;
    }

    public @Nullable DeviceInfo openDevice() {
        return this.open;
    }

    public @Nullable RawInput raw() {
        SimulatedRadio fake = this.simulated;
        if (fake != null) {
            return fake.raw();
        }
        DeviceInfo device = this.open;
        if (device == null) {
            return null;
        }
        boolean pad = this.gamepad;
        return new RawInput(device, this.axisCount, this.buttonCount, this.hatCount, this.joystickAxes.clone(), this.joystickButtons.clone(),
                pad ? this.gamepadAxes.clone() : null, pad ? this.gamepadButtons.clone() : null);
    }

    public void requestPreview(@Nullable String guid) {
        String wanted = guid == null ? "" : guid;
        long now = Util.getNanos();
        if (!wanted.equals(this.previewGuid) || now >= this.previewUntil) {
            this.nextScanNanos = 0L;
        }
        this.previewGuid = wanted;
        this.previewUntil = now + PREVIEW_TIMEOUT_NANOS;
    }

    public void rescanSoon() {
        this.nextScanNanos = 0L;
    }

    public void requestCapture() {
        this.captureUntil = Util.getNanos() + CAPTURE_TIMEOUT_NANOS;
    }

    public boolean linkLost() {
        return this.sessionGuid != null && this.open == null && InputHost.get().pilotActive() && !this.suppressDevice;
    }

    public void presetThrottle(float throttle) {
        float value = Float.isFinite(throttle) ? Math.max(0.0F, Math.min(1.0F, throttle)) : 0.0F;
        this.keyboard.preset(value);
        this.mapper.presetThrottle(value);
    }

    public void setThrottle3d(boolean centered) {
        this.throttle3d = centered;
    }

    public boolean throttle3d() {
        return this.throttle3d;
    }

    public void followSwitches(SwitchEvaluator target, String guid, DeviceProfile profile) {
        DeviceProfile live = this.evaluatedProfile;
        if (live != null && guid.equals(this.evaluatedGuid)) {
            target.follow(this.evaluator, live, profile);
        }
    }

    public void adoptSwitches(String guid, SwitchEvaluator edited) {
        if (guid.equals(this.evaluatedGuid)) {
            this.evaluator.copyFrom(edited);
        }
    }

    private void evaluated(@Nullable String guid, @Nullable DeviceProfile profile) {
        this.evaluatedGuid = guid;
        this.evaluatedProfile = profile;
    }

    public void setSuppressDevice(boolean suppress) {
        this.suppressDevice = suppress;
    }

    public boolean suppressDevice() {
        return this.suppressDevice;
    }

    public void onDisconnect() {
        this.evaluator.reset();
        this.evaluated(null, null);
        this.mapper.reset();
        this.keyboard.reset();
        this.mouse.reset();
        this.stateGuid = null;
        this.sessionGuid = null;
        this.sessionArrivals.clear();
        this.capturing = false;
        this.maskedSwitches = 0;
        this.lastSwitchBits = 0;
        this.switchesGuid = null;
        this.beeperLatch = false;
        this.beeperDrone = null;
        this.ledsOffLatch = false;
        this.deviceSwitchBits = 0;
        InputHost.get().resetCommands();
    }

    public void simulate(@Nullable SimulatedRadio radio) {
        this.simulated = radio;
        this.evaluator.reset();
        this.evaluated(null, null);
        this.mapper.reset();
        this.keyboard.reset();
        this.mouse.reset();
        this.maskedSwitches = 0;
        this.lastSwitchBits = 0;
        this.switchesGuid = null;
        this.deviceSwitchBits = 0;
    }

    public boolean simulating() {
        return this.simulated != null;
    }

    public long keySwitchBits() {
        long bits = 0L;
        if (this.beeperLatch) {
            bits |= SwitchEvaluator.bit(SwitchFunction.BEEPER);
        }
        if (this.ledsOffLatch) {
            bits |= SwitchEvaluator.bit(SwitchFunction.LEDS_OFF);
        }
        return bits;
    }

    private void updateKeySwitches(Minecraft minecraft, InputHost host) {
        boolean beeperPressed = this.beeperKey.pressed(clicks(InputKeys.BEEPER), InputKeys.BEEPER.isDown());
        boolean ledsPressed = this.ledsKey.pressed(clicks(InputKeys.LEDS), InputKeys.LEDS.isDown());
        if (!host.pilotActive()) {
            this.ledsOffLatch = false;
            this.beeperDrone = null;
            if (beeperPressed && (this.beeperLatch || host.ownBeeping(minecraft))) {
                this.beeperLatch = false;
                host.switchOffOwnBeeper(minecraft);
                this.beeperToast(minecraft, host);
            }
            return;
        }
        Entity drone = host.drone();
        if (drone != this.beeperDrone) {
            this.beeperDrone = drone;
            this.beeperLatch = drone != null && minecraft.player != null && host.beeperBy(drone, minecraft.player.getUUID());
        }
        if (ledsPressed) {
            this.ledsOffLatch = !this.ledsOffLatch;
            if (minecraft.player != null) {
                this.ledsToast(minecraft, host);
            }
        }
        if (beeperPressed) {
            this.beeperLatch = !this.beeperLatch;
            this.beeperToast(minecraft, host);
        }
    }

    private void beeperToast(Minecraft minecraft, InputHost host) {
        if (minecraft.player != null) {
            host.toast(minecraft, BEEPER_TOAST_TOKEN,
                    Component.translatable(this.beeperLatch ? "propwash.input.beeper.on" : "propwash.input.beeper.off"), null,
                    this.beeperLatch ? InputHost.Tone.WARNING : InputHost.Tone.INFO, 2500L);
        }
    }

    private static int clicks(KeyMapping key) {
        int clicks = 0;
        while (key.consumeClick()) {
            clicks++;
        }
        return clicks;
    }

    private void ledsToast(Minecraft minecraft, InputHost host) {
        Entity drone = host.drone();
        String key;
        InputHost.Tone tone;
        if (drone != null && host.ledStripMissing(drone)) {
            key = "propwash.input.leds.no_strip";
            tone = InputHost.Tone.WARNING;
        } else if (!this.ledsOffLatch && SwitchEvaluator.isSet(this.deviceSwitchBits, SwitchFunction.LEDS_OFF)) {
            key = "propwash.input.leds.held_off";
            tone = InputHost.Tone.WARNING;
        } else {
            key = this.ledsOffLatch ? "propwash.input.leds.off" : "propwash.input.leds.on";
            tone = InputHost.Tone.INFO;
        }
        Component text = Component.translatable(key, Component.translatable(SwitchFunction.LEDS_OFF.translationKey()));
        host.toast(minecraft, LEDS_TOAST_TOKEN, text, null, tone, 2500L);
    }

    private boolean ensureInit(Minecraft minecraft) {
        if (this.initTried) {
            return this.available;
        }
        if (minecraft.getWindow() == null) {
            return false;
        }
        this.initTried = true;
        JoystickBackend joysticks = Joysticks.backend();
        this.backend = joysticks;
        try {
            this.available = joysticks.start();
            this.backendStarts++;
            if (this.available) {
                Constants.LOG.info("Propwash: Joystick/Gamepad-Eingabe gestartet ({})", backendVersion());
            } else {
                Constants.LOG.warn("Propwash: Joystick/Gamepad-Eingabe konnte nicht gestartet werden ({})", backendVersion());
            }
        } catch (RuntimeException | LinkageError e) {
            this.available = false;
            Constants.LOG.error("Propwash: Joystick/Gamepad-Eingabe nicht verfügbar", e);
        }
        return this.available;
    }

    private void restartIfBackendChanged() {
        if (!this.initTried || this.backend == Joysticks.backend()) {
            return;
        }
        Constants.LOG.info("Propwash: Joystick-Quelle gewechselt auf {}", backendVersion());
        this.closeQuietly();
        this.initTried = false;
        this.available = false;
        this.deviceBroken = false;
        this.devices = List.of();
        this.knownIds = new HashSet<>();
        this.sessionArrivals.clear();
        this.openFailures.clear();
        this.nextScanNanos = 0L;
        this.emptyLogged = false;
    }

    public int backendStarts() {
        return this.backendStarts;
    }

    public static String backendVersion() {
        try {
            return Joysticks.backend().version();
        } catch (RuntimeException | LinkageError e) {
            return "?";
        }
    }

    private JoystickBackend joysticks() {
        return Objects.requireNonNull(this.backend);
    }

    private void logEmptyScan() {
        if (this.emptyLogged) {
            return;
        }
        this.emptyLogged = true;
        Constants.LOG.info("Propwash: keine Controller gefunden | System {} {} {} | {}", System.getProperty("os.name"),
                System.getProperty("os.version"), System.getProperty("os.arch"), backendVersion());
    }

    private void pollDevices(InputConfig config, long now, boolean session) {
        DeviceInfo current = this.open;
        if (current != null && !this.joysticks().connected(current.id())) {
            Constants.LOG.info("Propwash: Eingabegerät getrennt: \"{}\" ({})", current.name(), current.guid());
            this.closeDevice();
            showDeviceToast(current, false);
            this.nextScanNanos = 0L;
        }
        if (now >= this.nextScanNanos) {
            this.nextScanNanos = now + SCAN_INTERVAL_NANOS;
            this.scan(config, now, session);
        }
        if (this.open != null) {
            this.readDevice();
        }
    }

    private void scan(InputConfig config, long now, boolean session) {
        List<DeviceInfo> list = this.joysticks().scan();
        if (list.isEmpty()) {
            this.logEmptyScan();
        }
        Set<Integer> ids = new HashSet<>();
        List<DeviceInfo> added = new ArrayList<>();
        for (DeviceInfo device : list) {
            ids.add(device.id());
            if (!this.knownIds.contains(device.id())) {
                added.add(device);
                if (session) {
                    this.sessionArrivals.add(device.id());
                }
            }
        }
        this.sessionArrivals.retainAll(ids);
        for (DeviceInfo previous : this.devices) {
            if (!ids.contains(previous.id())) {
                this.openFailures.remove(previous.id());
                Constants.LOG.info("Propwash: Controller entfernt: \"{}\" | GUID {}", previous.name(), previous.guid());
            }
        }
        this.knownIds = ids;
        this.devices = List.copyOf(list);

        boolean previewing = this.previewGuid != null && now < this.previewUntil;
        String wanted = previewing ? this.previewGuid : config.selectedGuid;
        if (InputConfig.withoutDevice(wanted)) {
            this.sessionGuid = null;
        }
        List<DeviceChooser.Candidate> candidates = new ArrayList<>(list.size());
        for (DeviceInfo device : list) {
            candidates.add(device.candidate());
        }
        String lock = !previewing && session ? this.sessionGuid : null;
        int index = DeviceChooser.pick(candidates, wanted, lock, i -> this.openBlocked(list.get(i).id(), now), config::usageRank,
                i -> this.sessionArrivals.contains(list.get(i).id()));
        DeviceInfo target = index < 0 ? null : list.get(index);
        DeviceInfo current = this.open;
        if (target == null) {
            if (current != null) {
                this.closeDevice();
            }
        } else if (current == null || current.id() != target.id()) {
            this.openDevice(target, now, session);
        }
        DeviceInfo active = this.open;
        this.sessionArrivals.removeIf(id -> (active == null || active.id() != id) && !this.openBlocked(id, now));
        for (DeviceInfo device : added) {
            this.logDevice(device);
        }
        InputHost.get().onScan(list, this.open, now);
    }

    private boolean openBlocked(int id, long now) {
        Long retryAt = this.openFailures.get(id);
        return retryAt != null && now < retryAt;
    }

    private void openDevice(DeviceInfo device, long now, boolean session) {
        JoystickBackend.Layout layout = this.joysticks().layout(device.id());
        if (layout == null) {
            if (this.openFailures.put(device.id(), now + OPEN_RETRY_NANOS) == null) {
                Constants.LOG.warn("Propwash: Controller \"{}\" lässt sich nicht öffnen", device.name());
            }
            return;
        }
        this.openFailures.remove(device.id());
        this.closeDevice();
        this.gamepad = device.gamepad();
        this.open = device;
        this.axisCount = clampCount(layout.axes(), MAX_AXES);
        this.buttonCount = clampCount(layout.buttons(), MAX_BUTTONS);
        this.hatCount = clampCount(layout.hats(), MAX_HATS);
        this.joystickAxes = new float[this.axisCount];
        this.joystickButtons = new boolean[this.buttonCount + this.hatCount * 4];
        boolean resume = session && device.guid().equals(this.sessionGuid) && device.guid().equals(this.stateGuid);
        if (!resume) {
            this.mapper.reset();
            this.evaluator.reset();
        }
        this.stateGuid = device.guid();
        this.touchProfile(device.guid());
        Constants.LOG.info("Propwash: Eingabegerät aktiv: \"{}\" | GUID {} | {} Achsen, {} Tasten, {} Hats | gelesen als {}",
                device.name(), device.guid(), this.axisCount, this.buttonCount, this.hatCount, this.gamepad ? "Gamepad" : "Joystick");
        showDeviceToast(device, true);
    }

    private void touchProfile(String guid) {
        InputConfig config = InputConfig.get();
        if (config.profile(guid) != null && !config.isNewest(guid)) {
            config.touch(guid);
            InputConfig.commit(config);
        }
    }

    private void logDevice(DeviceInfo device) {
        int axes;
        int buttons;
        int hats;
        DeviceInfo current = this.open;
        if (current != null && current.id() == device.id()) {
            axes = this.axisCount;
            buttons = this.buttonCount;
            hats = this.hatCount;
        } else {
            JoystickBackend.Layout layout = this.joysticks().layout(device.id());
            axes = layout == null ? -1 : layout.axes();
            buttons = layout == null ? -1 : layout.buttons();
            hats = layout == null ? -1 : layout.hats();
        }
        Constants.LOG.info("Propwash: Controller verbunden: \"{}\" | GUID {} | {} Achsen, {} Tasten, {} Hats | Gamepad: {} | USB {} | Funke erkannt: {} | EdgeTX/OpenTX: {}",
                device.name(), device.guid(), axes, buttons, hats, device.gamepad() ? "ja" : "nein", device.usbId(),
                device.radio() ? "ja" : "nein", device.edgeTxOrOpenTx() ? "ja" : "nein");
    }

    private void readDevice() {
        DeviceInfo device = Objects.requireNonNull(this.open);
        JoystickBackend joysticks = this.joysticks();
        joysticks.readJoystick(device.id(), this.joystickAxes, this.joystickButtons, this.buttonCount, this.hatCount);
        if (this.gamepad && !joysticks.readGamepad(device.id(), this.gamepadAxes, this.gamepadButtons)) {
            this.gamepad = false;
        }
    }

    private void publishDevice(Minecraft minecraft, InputConfig config, float dt, long now, boolean session) {
        DeviceInfo device = Objects.requireNonNull(this.open);
        DeviceProfile profile = config.profile(device.guid());
        if (profile == null) {
            profile = ProfileDefaults.create(device.name(), device.gamepadByDefault(), this.axisCount, config.stickMode());
            config.profiles.put(device.guid(), profile);
            InputConfig.commit(config);
            Constants.LOG.info("Propwash: Standardbelegung für \"{}\" angelegt ({})", device.name(),
                    profile.gamepadLayout ? "Gamepad Mode " + config.stickMode().number() : "Funke AETR");
        }
        boolean usePad = profile.gamepadLayout && this.gamepad;
        float[] axes = usePad ? this.gamepadAxes : this.joystickAxes;
        boolean[] buttons = usePad ? this.gamepadButtons : this.joystickButtons;
        this.commands = profile.commands;
        boolean armed = InputHost.get().armed();
        StickPositions sticks = this.mapper.map(profile, axes, dt, this.throttle3d, armed);
        float throttle3d = this.mapper.throttle3d();
        long bits = this.evaluator.evaluate(profile, axes, buttons);
        this.evaluated(device.guid(), profile);
        boolean reconfigured = this.noteSwitches(device.guid(), profile);
        long evaluated = bits;
        if (this.captureActive(minecraft, now)) {
            this.capturing = true;
            sticks = StickPositions.IDLE;
            throttle3d = ThrottleCentering.CENTER;
            bits = 0;
        } else {
            if (this.capturing) {
                this.capturing = false;
                this.mapper.reset();
                this.evaluator.reset();
                sticks = this.mapper.map(profile, axes, 0.0F, this.throttle3d, armed);
                throttle3d = this.mapper.throttle3d();
                bits = this.evaluator.evaluate(profile, axes, buttons);
                evaluated = bits;
                this.maskedSwitches = bits & EDGE_FUNCTIONS;
            } else if (reconfigured) {
                this.maskedSwitches |= bits & ~this.lastSwitchBits & ONE_SHOT_FUNCTIONS;
            }
            this.maskedSwitches &= bits;
            bits &= ~this.maskedSwitches;
        }
        this.lastSwitchBits = evaluated;
        this.deviceSwitchBits = bits;
        bits |= this.keySwitchBits();
        if (session) {
            this.sessionGuid = device.guid();
        }
        this.keyboard.reset();
        this.mouse.reset();
        RadioState.INSTANCE.publish(new RadioFrame(usePad ? RadioSource.GAMEPAD : RadioSource.JOYSTICK, device.displayName(), device.guid(),
                sticks, bits, SwitchEvaluator.readable(profile, axes, buttons), axes.clone(), buttons.clone(), throttle3d),
                profile.binding(SwitchFunction.ARM));
    }

    private boolean noteSwitches(String guid, DeviceProfile profile) {
        boolean sameDevice = guid.equals(this.switchesGuid);
        if (sameDevice && profile.switches.equals(this.appliedSwitches)) {
            return false;
        }
        DeviceProfile applied = new DeviceProfile();
        applied.copySwitchesFrom(profile);
        this.switchesGuid = guid;
        this.appliedSwitches = applied.switches;
        return sameDevice;
    }

    private boolean captureActive(Minecraft minecraft, long now) {
        return now < this.captureUntil || InputHost.get().captureScreenOpen(minecraft);
    }

    private void publishSimulated(SimulatedRadio fake, float dt) {
        this.capturing = false;
        DeviceProfile profile = fake.profile(InputConfig.get());
        this.commands = profile.commands;
        float[] axes = fake.axes();
        boolean[] buttons = fake.buttons();
        StickPositions sticks = this.mapper.map(profile, axes, dt, this.throttle3d, InputHost.get().armed());
        long bits = this.evaluator.evaluate(profile, axes, buttons);
        this.evaluated(fake.guid(), profile);
        this.deviceSwitchBits = bits;
        this.keyboard.reset();
        this.mouse.reset();
        RadioState.INSTANCE.publish(new RadioFrame(RadioSource.JOYSTICK, fake.device().displayName(), fake.guid(), sticks, bits | this.keySwitchBits(),
                SwitchEvaluator.readable(profile, axes, buttons), axes, buttons, this.mapper.throttle3d()), profile.binding(SwitchFunction.ARM));
    }

    private void publishFallback(Minecraft minecraft, InputConfig config, float dt) {
        this.evaluated(null, null);
        this.deviceSwitchBits = 0;
        boolean inWorld = minecraft.level != null && minecraft.player != null;
        this.commands = config.keyboard.commands;
        if (!(config.keyboardFallback || config.keyboardSelected()) || !inWorld) {
            this.keyboard.reset();
            this.mouse.reset();
            RadioState.INSTANCE.publish(RadioFrame.NONE);
            return;
        }
        InputHost host = InputHost.get();
        boolean session = host.pilotActive() || FreecamSession.active();
        if (config.mouseSelected()) {
            this.publishMouse(minecraft, config, dt, session, host);
            return;
        }
        this.mouse.reset();
        InputKeys.drain(InputKeys.MOUSE_CENTER);
        this.keyboard.yawKeysSteerRoll(false);
        KeyboardFlight.Output output = this.keyboard.update(dt, session, minecraft.screen == null, config.keyboard, config.invertPitch,
                this.throttle3d, host.armed());
        RadioState.INSTANCE.publish(new RadioFrame(RadioSource.KEYBOARD, I18n.get("propwash.input.keyboard"), "", output.sticks(),
                this.keySwitchBits(), 0, NO_AXES, NO_BUTTONS));
    }

    private void publishMouse(Minecraft minecraft, InputConfig config, float dt, boolean session, InputHost host) {
        boolean keysAvailable = minecraft.screen == null;
        boolean captured = this.forceMouseCapture || minecraft.mouseHandler.isMouseGrabbed() && minecraft.isWindowActive();
        boolean flying = session && keysAvailable && captured;
        MouseSettings settings = config.mouse;
        MouseCapture.Frame frame = this.mouseFrame;
        this.mouseFlying = flying;
        this.mouseWheel = settings.wheelThrottle();
        this.keyboard.yawKeysSteerRoll(settings.xAxis == MouseAxis.YAW);
        if (flying && frame.wheel() != 0.0F) {
            this.keyboard.nudgeThrottle(frame.wheel() * settings.wheelStep);
        }
        KeyboardFlight.Output keys = this.keyboard.update(dt, session, keysAvailable, config.keyboard, config.invertPitch, this.throttle3d,
                host.armed());
        boolean selfLevel = host.flightMode() != StabMode.ACRO;
        MouseSticks.Output aim = this.mouse.update(flying, frame, dt, settings, selfLevel, config.invertPitch);
        StickPositions held = keys.sticks();
        StickPositions sticks = new StickPositions(held.roll() + aim.roll(), held.pitch() + aim.pitch(), held.yaw() + aim.yaw(), held.throttle()).clamped();
        RadioState.INSTANCE.publish(new RadioFrame(RadioSource.KEYBOARD, I18n.get("propwash.input.mouse_keyboard"), InputConfig.MOUSE_GUID, sticks,
                this.keySwitchBits(), 0, NO_AXES, NO_BUTTONS));
    }

    private void closeDevice() {
        this.gamepad = false;
        this.open = null;
        this.axisCount = 0;
        this.buttonCount = 0;
        this.hatCount = 0;
        this.joystickAxes = NO_AXES;
        this.joystickButtons = NO_BUTTONS;
        this.capturing = false;
        this.maskedSwitches = 0;
        this.lastSwitchBits = 0;
        this.switchesGuid = null;
    }

    private void closeQuietly() {
        try {
            this.closeDevice();
        } catch (RuntimeException | LinkageError e) {
            this.gamepad = false;
            this.open = null;
        }
    }

    public static void showDeviceToast(DeviceInfo device, boolean connected) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft == null || minecraft.gui == null) {
            return;
        }
        InputHost.get().toast(minecraft, TOAST_TOKEN, deviceToastTitle(device, connected), deviceToastMessage(device, connected),
                connected ? InputHost.Tone.SUCCESS : InputHost.Tone.WARNING, TOAST_MILLIS);
    }

    public static Component deviceToastTitle(DeviceInfo device, boolean connected) {
        return Component.translatable((connected ? "propwash.input.toast.connected." : "propwash.input.toast.disconnected.") + InputHost.get().kindId(device));
    }

    public static Component deviceToastMessage(DeviceInfo device, boolean connected) {
        Component name = InputHost.get().deviceTitle(device);
        if (!connected) {
            return name;
        }
        boolean loaded = InputConfig.get().setupStatus(device.guid()) == SetupStatus.COMPLETED;
        return Component.translatable(loaded ? "propwash.input.toast.profile_loaded" : "propwash.input.toast.not_set_up", name);
    }

    private static int clampCount(int count, int max) {
        return Math.max(0, Math.min(count, max));
    }
}
