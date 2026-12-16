package de.lardtom.propwash.dev.client;

import de.lardtom.propwash.audio.client.AudioSelfTests;
import de.lardtom.propwash.audio.client.MotorSoundSelfTests;
import de.lardtom.propwash.Constants;
import de.lardtom.propwash.dev.CoreFlightCheck;
import de.lardtom.propwash.dev.NamespaceProbe;
import de.lardtom.propwash.apiimpl.client.ClientApiSelfTests;
import de.lardtom.propwash.core.client.ClientBusSelfTests;
import de.lardtom.propwash.dev.SelfTest;
import de.lardtom.propwash.drone.client.CineSelfTests;
import de.lardtom.propwash.drone.client.MissionDispenserSelfTests;
import de.lardtom.propwash.drone.client.PilotSelfTests;
import de.lardtom.propwash.input.client.InputSelfTests;
import de.lardtom.propwash.input.client.OnboardingSelfTests;
import de.lardtom.propwash.interact.client.InteractFlightSelfTests;
import de.lardtom.propwash.network.ProtocolVersionPayload;
import de.lardtom.propwash.platform.Services;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

public final class DevClientBootstrap {
    private DevClientBootstrap() {
    }

    public static void init() {
        if (SelfTest.enabled()) {
            registerSteps();
        }
        SelfTestRunner.install();
        SelfTestRunner.installSmoke();
    }

    private static void registerSteps() {
        SelfTest.step("dev: Testfenster im Hintergrund, ohne Mausgriff und Fokus", 5, ctx -> {
            String failure = TestWindow.failure();
            if (failure != null) {
                return SelfTest.StepResult.fail(failure);
            }
            if (TestWindow.requested() && TestWindow.grabs() == 0) {
                return SelfTest.StepResult.fail("kein Mausgriff abgefangen, der Systemzeiger wäre gesprungen");
            }
            return SelfTest.StepResult.pass();
        });
        SelfTest.step("mod: geladen, Version und Netzprotokoll des Backports", 5, ctx -> {
            if (!Services.PLATFORM.isModLoaded(Constants.MOD_ID)) {
                return SelfTest.StepResult.fail("Mod " + Constants.MOD_ID + " nicht geladen");
            }
            int expected = ProtocolVersionPayload.BACKPORT_OFFSET + Constants.PROTOCOL_VERSION;
            if (ProtocolVersionPayload.localProtocol() != expected) {
                return SelfTest.StepResult.fail("Netzprotokoll " + ProtocolVersionPayload.localProtocol() + " statt " + expected);
            }
            if (ctx.server() == null) {
                return SelfTest.StepResult.fail("kein integrierter Server");
            }
            ctx.log(Constants.MOD_NAME + " " + Services.PLATFORM.getModVersion() + ", Netzprotokoll " + expected);
            return SelfTest.StepResult.pass();
        });
        SelfTest.step("mod: Items der Namensräume justmoreparts, camdrones und mobdefense aus einer Mod", 5, ctx -> {
            String failure = NamespaceProbe.check();
            if (failure != null) {
                return SelfTest.StepResult.fail(failure);
            }
            for (ResourceLocation id : NamespaceProbe.ids()) {
                ItemStack stack = new ItemStack(BuiltInRegistries.ITEM.get(id), 2);
                if (stack.getCount() != 2 || !id.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()))) {
                    return SelfTest.StepResult.fail("Stapel aus " + id + " ist " + stack);
                }
            }
            ctx.log(NamespaceProbe.summary());
            return SelfTest.StepResult.pass();
        });
        SelfTest.step("kern: Flugmodell aus main fliegt den Racer", 5, ctx -> {
            String failure = CoreFlightCheck.run();
            if (failure != null) {
                return SelfTest.StepResult.fail(failure);
            }
            ctx.log(CoreFlightCheck.summary());
            return SelfTest.StepResult.pass();
        });
        GuiSelfTests.register();
        de.lardtom.propwash.dev.client.render.RenderChecks.register();
        ClientBusSelfTests.register();
        ClientApiSelfTests.register();
        InputSelfTests.register();
        OnboardingSelfTests.register();
        BandoSelfTests.register();
        PilotSelfTests.register();
        AudioSelfTests.register();
        MotorSoundSelfTests.register();
        InteractFlightSelfTests.register();
        CineSelfTests.register();
        MissionDispenserSelfTests.register();
        ContentSelfTests.register();
        CreateGuideSelfTests.register();
        CreateGuideWalkSelfTests.register();
        FlashLineSelfTests.register();
        DroneLineSelfTests.register();
        DispenserSelfTests.register();
        de.lardtom.propwash.dev.client.camdrones.PlannerWindowSelfTests.register();
        de.lardtom.propwash.drone.client.GimbalCameraSelfTests.register();
        de.lardtom.propwash.drone.client.GimbalCameraSelfTests.registerSpectator();
        de.lardtom.propwash.dev.client.camdrones.ContentSceneSelfTests.register();
        CompatSelfTests.register();
        PreviewSelfTests.register();
        NameSelfTests.register();
        ChunkViewSelfTests.register();
        DronePunchSelfTests.register();
        ListingShots.register();
    }
}
