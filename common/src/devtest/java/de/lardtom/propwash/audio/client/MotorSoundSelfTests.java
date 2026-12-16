package de.lardtom.propwash.audio.client;

import de.lardtom.propwash.audio.AudioSounds;
import de.lardtom.propwash.build.DroneBuild;
import de.lardtom.propwash.dev.SelfTest;
import de.lardtom.propwash.dev.SelfTest.StepResult;
import de.lardtom.propwash.drone.QuadcopterEntity;
import de.lardtom.propwash.drone.client.PilotSelfTests;
import de.lardtom.propwash.drone.client.PilotSession;
import de.lardtom.propwash.input.client.InputSelfTests;
import de.lardtom.propwash.input.client.SimulatedGlfw;
import net.minecraft.client.Minecraft;
import net.minecraft.client.sounds.SoundEventListener;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Locale;
import java.util.concurrent.CopyOnWriteArrayList;

public final class MotorSoundSelfTests {
    private static final int THROTTLE_AXIS = 2;
    private static final float HIGH_THROTTLE = 0.6F;
    private static final int MEASURE_TICKS = 20;
    private static final List<ResourceLocation> PLAYED = new CopyOnWriteArrayList<>();
    private static final SoundEventListener LISTENER = (sound, events, range) -> PLAYED.add(sound.getLocation());
    private static SimulatedGlfw.@Nullable Pad radio;

    private MotorSoundSelfTests() {
    }

    public static void register() {
        SelfTest.step("audio: Motorton startet beim Scharfschalten, folgt dem Gas, stoppt beim Entschärfen (Funke)", 1200, ctx -> {
            MinecraftServer server = ctx.server();
            if (server == null) {
                return StepResult.fail("kein integrierter Server");
            }
            StepResult result = run(ctx, server);
            if (result.status() != SelfTest.Status.PENDING) {
                finish(server);
            }
            return result;
        });
    }

    private static StepResult run(SelfTest.StepContext ctx, MinecraftServer server) {
        Minecraft minecraft = Minecraft.getInstance();
        if (ctx.tick() == 0) {
            if (!SoundEngineAccess.engineLoaded(minecraft.getSoundManager())) {
                return StepResult.fail("Sound-Engine nicht geladen");
            }
            AudioTestVolume.audible();
            PLAYED.clear();
            minecraft.getSoundManager().addListener(LISTENER);
            PilotSelfTests.reset();
            radio = InputSelfTests.plugRadio();
            radio.axes[THROTTLE_AXIS] = -1.0F;
            radio.axes[InputSelfTests.armAxis()] = -1.0F;
            server.execute(() -> PilotSelfTests.spawnAndBind(server, DroneBuild.RACER));
            return StepResult.pending();
        }
        String started = PilotSelfTests.started();
        if (started == null) {
            return StepResult.pending();
        }
        if (!started.equals("STARTED")) {
            return StepResult.fail("DronePiloting.tryStart: " + started);
        }
        SimulatedGlfw.Pad tx = radio;
        QuadcopterEntity drone = PilotSession.INSTANCE.drone();
        int id = PilotSelfTests.droneId();
        if (tx == null || !PilotSession.INSTANCE.isActive() || drone == null || drone.getId() != id) {
            return ctx.tick() < 200 ? StepResult.pending() : StepResult.fail("Sitzung startet nicht");
        }
        String phase = (String) ctx.state().getOrDefault("phase", "quiet");
        int since = (int) ctx.state().getOrDefault("since", 0);
        switch (phase) {
            case "quiet" -> {
                if (ctx.tick() - since < 20) {
                    return StepResult.pending();
                }
                if (MotorVoices.kindOf(id) != DroneVoice.Kind.NONE || MotorVoices.audible(id)) {
                    return StepResult.fail("Motorton läuft schon vor dem Scharfschalten: Stimme=" + MotorVoices.kindOf(id));
                }
                ctx.state().put("armBeeps", BeepPlayer.playedCount(Beep.ARM));
                tx.axes[InputSelfTests.armAxis()] = 1.0F;
                next(ctx, "arm");
            }
            case "arm" -> {
                MotorStream stream = MotorVoices.streamOf(id);
                if (!PilotSession.INSTANCE.armed() || MotorVoices.kindOf(id) != DroneVoice.Kind.SYNTH || stream == null || stream.chunksRead() < 8
                        || !MotorVoices.audible(id)) {
                    return ctx.tick() - since < 200 ? StepResult.pending() : StepResult.fail("Motorton startet nicht beim Scharfschalten: scharf="
                            + PilotSession.INSTANCE.armed() + " Stimme=" + MotorVoices.kindOf(id) + " Chunks=" + (stream == null ? -1 : stream.chunksRead())
                            + " Kanäle=" + minecraft.getSoundManager().getDebugString());
                }
                if (BeepPlayer.playedCount(Beep.ARM) <= (int) ctx.state().get("armBeeps")) {
                    return StepResult.fail("kein ARM-Piepton beim Scharfschalten");
                }
                if (!PLAYED.contains(AudioSounds.BEEP_ARM.id())) {
                    return StepResult.fail("ARM-Piepton erreicht die Sound-Engine nicht: " + PLAYED);
                }
                ctx.log("startet nach " + (ctx.tick() - since) + " Ticks (" + stream.chunksRead() + " Chunks), ARM-Piepton an der Sound-Engine");
                next(ctx, "idle");
            }
            case "idle" -> {
                if (ctx.tick() - since < MEASURE_TICKS) {
                    return StepResult.pending();
                }
                ctx.state().put("idleRpm", rpm(id));
                tx.axes[THROTTLE_AXIS] = HIGH_THROTTLE;
                next(ctx, "throttle");
            }
            case "throttle" -> {
                if (ctx.tick() - since < MEASURE_TICKS) {
                    return StepResult.pending();
                }
                double idle = (double) ctx.state().get("idleRpm");
                double high = rpm(id);
                tx.axes[THROTTLE_AXIS] = -1.0F;
                if (!(high > idle * 1.3 && high > 0.0)) {
                    return StepResult.fail(String.format(Locale.ROOT, "Motorton folgt dem Gas nicht: Leerlauf %.0f, Gas %.0f U/min", idle, high));
                }
                ctx.log(String.format(Locale.ROOT, "folgt dem Gas: Leerlauf %.0f, Gas %.0f U/min", idle, high));
                tx.axes[InputSelfTests.armAxis()] = -1.0F;
                next(ctx, "disarm");
            }
            case "disarm" -> {
                if (PilotSession.INSTANCE.armed() || MotorVoices.kindOf(id) != DroneVoice.Kind.NONE || MotorVoices.audible(id)) {
                    return ctx.tick() - since < 200 ? StepResult.pending() : StepResult.fail("Motorton stoppt nicht beim Entschärfen: scharf="
                            + PilotSession.INSTANCE.armed() + " Stimme=" + MotorVoices.kindOf(id));
                }
                ctx.log("stoppt " + (ctx.tick() - since) + " Ticks nach dem Entschärfen");
                return StepResult.pass();
            }
            default -> {
                return StepResult.fail("unbekannte Phase " + phase);
            }
        }
        return StepResult.pending();
    }

    private static double rpm(int id) {
        DroneVoice voice = MotorVoices.voiceOf(id);
        if (voice == null) {
            return 0.0;
        }
        double sum = 0.0;
        for (int motor = 0; motor < 4; motor++) {
            sum += voice.control.rpm(motor);
        }
        return sum / 4.0;
    }

    private static void next(SelfTest.StepContext ctx, String phase) {
        ctx.state().put("phase", phase);
        ctx.state().put("since", ctx.tick());
    }

    private static void finish(MinecraftServer server) {
        Minecraft.getInstance().getSoundManager().removeListener(LISTENER);
        SimulatedGlfw.Pad tx = radio;
        if (tx != null) {
            tx.axes[InputSelfTests.armAxis()] = -1.0F;
            tx.axes[THROTTLE_AXIS] = -1.0F;
        }
        server.execute(() -> PilotSelfTests.release(server));
        InputSelfTests.unplugRadio();
        radio = null;
    }
}
