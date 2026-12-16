package de.lardtom.propwash.dev;

import de.lardtom.propwash.build.DroneBuild;
import de.lardtom.propwash.sim.DroneSim;
import de.lardtom.propwash.sim.FlightControllerConfig;
import de.lardtom.propwash.sim.PilotInput;
import de.lardtom.propwash.sim.SimEnvironment;
import de.lardtom.propwash.sim.SimTuning;
import de.lardtom.propwash.sim.StepResult;
import de.lardtom.propwash.sim.Telemetry;
import org.jspecify.annotations.Nullable;

import java.util.Locale;

public final class CoreFlightCheck {
    private static final int STEPS = 100;
    private static final double STEP_SECONDS = 0.02;
    private static String summary = "";

    private CoreFlightCheck() {
    }

    public static @Nullable String run() {
        try {
            DroneSim sim = new DroneSim(DroneBuild.RACER, new FlightControllerConfig(), new SimTuning(), 7L);
            PilotInput input = new PilotInput();
            SimEnvironment env = new SimEnvironment();
            StepResult result = new StepResult();
            sim.reset(0.0, 50.0, 0.0, 0.0);
            sim.step(0.0, input, env, result);
            input.armSwitch = true;
            sim.step(0.0, input, env, result);
            input.throttle = 0.5;
            for (int i = 0; i < STEPS; i++) {
                sim.step(STEP_SECONDS, input, env, result);
            }
            Telemetry telemetry = sim.telemetry();
            if (!telemetry.armed) {
                return "Racer nicht scharf (Sperren " + telemetry.armBlockers + ")";
            }
            if (telemetry.time < STEPS * STEP_SECONDS * 0.95) {
                return String.format(Locale.ROOT, "Simulationszeit %.3f s statt %.1f s", telemetry.time, STEPS * STEP_SECONDS);
            }
            double rpm = 0.0;
            for (double motor : telemetry.motorRpm) {
                if (!Double.isFinite(motor)) {
                    return "Motordrehzahl nicht endlich";
                }
                rpm += motor;
            }
            if (rpm <= 0.0) {
                return "Motoren drehen nicht";
            }
            summary = String.format(Locale.ROOT, "Racer %.2f s geflogen, %d Teilschritte, mittlere Drehzahl %.0f U/min",
                    telemetry.time, telemetry.substeps, rpm / telemetry.motorRpm.length);
            return null;
        } catch (RuntimeException | LinkageError e) {
            return "Ausnahme: " + e;
        }
    }

    public static String summary() {
        return summary;
    }
}
