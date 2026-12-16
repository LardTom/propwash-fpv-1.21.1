package de.lardtom.propwash.core.client;

import de.lardtom.propwash.dev.SelfTest;
import de.lardtom.propwash.dev.SelfTest.StepResult;

import java.util.concurrent.atomic.AtomicInteger;

public final class ClientBusSelfTests {
    private static final AtomicInteger TICKS = new AtomicInteger();
    private static final AtomicInteger FRAMES = new AtomicInteger();
    private static final AtomicInteger GEOMETRY = new AtomicInteger();
    private static boolean installed;

    private ClientBusSelfTests() {
    }

    public static void register() {
        SelfTest.step("kern: ClientBus feuert Login, Tick, Bildbeginn und Welt-Geometrie", 60, ctx -> {
            if (!installed) {
                installed = true;
                ClientBus.TICK_END.register(minecraft -> TICKS.incrementAndGet());
                ClientBus.FRAME_START.register((minecraft, deltaTracker) -> FRAMES.incrementAndGet());
                ClientBus.SUBMIT_WORLD_GEOMETRY.register((poseStack, buffers, camera, deltaTracker) -> GEOMETRY.incrementAndGet());
                return StepResult.pending();
            }
            if (TICKS.get() < 3 || FRAMES.get() < 3 || GEOMETRY.get() < 3) {
                return ctx.tick() < 50 ? StepResult.pending()
                        : StepResult.fail("Tick " + TICKS.get() + ", Bildbeginn " + FRAMES.get() + ", Welt-Geometrie " + GEOMETRY.get());
            }
            if (!ClientBus.inSession()) {
                return StepResult.fail("Login nicht gefeuert (inSession falsch)");
            }
            ctx.log("Login ja, Tick " + TICKS.get() + ", Bildbeginn " + FRAMES.get() + ", Welt-Geometrie " + GEOMETRY.get());
            return StepResult.pass();
        });
    }
}
