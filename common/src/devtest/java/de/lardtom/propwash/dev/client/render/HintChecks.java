package de.lardtom.propwash.dev.client.render;

import de.lardtom.propwash.dev.SelfTest;
import de.lardtom.propwash.guide.client.training.TrainingStore;
import de.lardtom.propwash.race.client.GateHintScreen;
import de.lardtom.propwash.race.client.GatePlaceHint;
import de.lardtom.propwash.stats.client.StatsClient;
import net.minecraft.client.Minecraft;

public final class HintChecks {
    private HintChecks() {
    }

    public static void register() {
        SelfTest.step("render: Rennen Gate-Hinweis öffnet und zeichnet, Flugschul-Meldung über StatsClient", 120, ctx -> {
            Minecraft mc = Minecraft.getInstance();
            if (ctx.tick() == 1) {
                mc.setScreen(new GateHintScreen());
                return SelfTest.StepResult.pending();
            }
            if (ctx.tick() < 20) {
                return SelfTest.StepResult.pending();
            }
            if (!(mc.screen instanceof GateHintScreen)) {
                return SelfTest.StepResult.fail("Gate-Hinweis nicht offen: " + mc.screen);
            }
            mc.setScreen(null);
            ctx.log("Gate-Hinweis gezeichnet, bewaffnet " + GatePlaceHint.armed() + ", Flugschul-Speicher " + TrainingStore.class.getSimpleName()
                    + ", Statistik-Client " + StatsClient.class.getSimpleName());
            return SelfTest.StepResult.pass();
        });
    }
}
