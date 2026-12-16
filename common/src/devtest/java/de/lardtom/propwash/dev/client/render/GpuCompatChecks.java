package de.lardtom.propwash.dev.client.render;

import de.lardtom.propwash.dev.SelfTest;
import de.lardtom.propwash.gpucompat.GpuCompatDecision;
import de.lardtom.propwash.gpucompat.GpuCompatMode;
import de.lardtom.propwash.gpucompat.client.GpuCompatClient;
import de.lardtom.propwash.gpucompat.client.GpuCompatHooks;
import de.lardtom.propwash.gpucompat.client.GpuCompatSettings;

public final class GpuCompatChecks {
    private GpuCompatChecks() {
    }

    public static void register() {
        SelfTest.step("render: Grafik-Kompatibilität entschieden, Zustandstext für den Einstellungen-Tab", 40, ctx -> {
            GpuCompatDecision decision = GpuCompatHooks.status().decision();
            if (decision.equals(GpuCompatDecision.undecided())) {
                return ctx.tick() < 30 ? SelfTest.StepResult.pending() : SelfTest.StepResult.fail("keine Entscheidung nach 30 Ticks");
            }
            GpuCompatMode stored = GpuCompatSettings.stored();
            String text = GpuCompatClient.state(stored).getString();
            if (text.isBlank()) {
                return SelfTest.StepResult.fail("leerer Zustandstext");
            }
            for (GpuCompatMode mode : GpuCompatClient.CHOICES) {
                GpuCompatClient.state(mode);
            }
            ctx.log("Modus " + stored + ", aktiv " + decision.active() + ", Grund " + decision.reason() + ", Neustart nötig "
                    + GpuCompatClient.restartNeeded(stored) + ": " + text);
            return SelfTest.StepResult.pass();
        });
    }
}
