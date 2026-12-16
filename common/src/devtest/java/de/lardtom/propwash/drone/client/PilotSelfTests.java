package de.lardtom.propwash.drone.client;

import com.mojang.blaze3d.platform.InputConstants;
import de.lardtom.propwash.build.DroneBuild;
import de.lardtom.propwash.core.CoreComponents;
import de.lardtom.propwash.dev.SelfTest;
import de.lardtom.propwash.dev.SelfTest.StepResult;
import de.lardtom.propwash.drone.DroneInteractions;
import de.lardtom.propwash.drone.DroneModule;
import de.lardtom.propwash.drone.DronePiloting;
import de.lardtom.propwash.drone.PilotMode;
import de.lardtom.propwash.drone.QuadcopterEntity;
import de.lardtom.propwash.input.InputConfig;
import de.lardtom.propwash.input.RadioSource;
import de.lardtom.propwash.input.RadioState;
import de.lardtom.propwash.input.client.InputSelfTests;
import de.lardtom.propwash.input.client.MouseCapture;
import de.lardtom.propwash.input.client.SimulatedGlfw;
import de.lardtom.propwash.input.client.TransmitterInput;
import de.lardtom.propwash.ui.client.theme.ThemedToast;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.Locale;
import java.util.concurrent.atomic.AtomicReference;

public final class PilotSelfTests {
    private static final int THROTTLE_AXIS = 2;
    private static final AtomicReference<String> STARTED = new AtomicReference<>();
    private static final AtomicReference<Double> SERVER_Y = new AtomicReference<>();
    private static volatile int droneId = -1;
    private static double startY;
    private static SimulatedGlfw.@Nullable Pad radio;
    private static SimulatedGlfw.Pad gamepad;

    private PilotSelfTests() {
    }

    public static void register() {
        SelfTest.step("drohne: binden, mit simulierter Funke scharf schalten und steigen (Server sieht die Höhe)", 400, ctx -> {
            Minecraft mc = Minecraft.getInstance();
            MinecraftServer server = ctx.server();
            if (server == null || mc.player == null) {
                return StepResult.fail("kein integrierter Server oder Spieler");
            }
            if (ctx.tick() == 0) {
                STARTED.set(null);
                SERVER_Y.set(null);
                droneId = -1;
                radio = InputSelfTests.plugRadio();
                server.execute(() -> spawnAndBind(server));
                return StepResult.pending();
            }
            String started = STARTED.get();
            if (started == null) {
                return StepResult.pending();
            }
            if (!started.equals("STARTED")) {
                return StepResult.fail("DronePiloting.tryStart: " + started);
            }
            SimulatedGlfw.Pad tx = radio;
            if (tx == null) {
                return StepResult.fail("keine simulierte Funke");
            }
            PilotSession session = PilotSession.INSTANCE;
            QuadcopterEntity drone = session.drone();
            if (!session.isActive() || drone == null || drone.getId() != droneId || RadioState.INSTANCE.source() != RadioSource.JOYSTICK) {
                return ctx.tick() < 200 ? StepResult.pending() : StepResult.fail("Sitzung startet nicht (aktiv " + session.isActive() + ", Quelle "
                        + RadioState.INSTANCE.source() + ")");
            }
            if (ctx.state().get("bound") == null) {
                ctx.state().put("bound", ctx.tick());
                startY = drone.getY();
                ctx.log("gebunden nach " + ctx.tick() + " Ticks, Drohne " + droneId + " bei y " + String.format(Locale.ROOT, "%.2f", startY));
                tx.axes[InputSelfTests.armAxis()] = 1.0F;
                return StepResult.pending();
            }
            if (!session.armed()) {
                return ctx.tick() < 260 ? StepResult.pending() : StepResult.fail("scharf schalten über die Funke klappt nicht");
            }
            if (ctx.state().get("armed") == null) {
                ctx.state().put("armed", ctx.tick());
                tx.axes[THROTTLE_AXIS] = 0.7F;
                return StepResult.pending();
            }
            double climbed = drone.getY() - startY;
            if (ctx.tick() % 5 == 0) {
                server.execute(() -> readServerY(server));
            }
            Double serverY = SERVER_Y.get();
            if (climbed < 1.5 || serverY == null || serverY - startY < 1.0) {
                return ctx.tick() < 380 ? StepResult.pending()
                        : StepResult.fail(String.format(Locale.ROOT, "steigt nicht: Client +%.2f, Server %s", climbed, serverY == null ? "?" : String.format(Locale.ROOT, "+%.2f", serverY - startY)));
            }
            tx.axes[THROTTLE_AXIS] = -1.0F;
            tx.axes[InputSelfTests.armAxis()] = -1.0F;
            ctx.log(String.format(Locale.ROOT, "scharf nach %d Ticks, gestiegen: Client +%.2f, Server +%.2f Blöcke", (int) ctx.state().get("armed")
                    - (int) ctx.state().get("bound"), climbed, serverY - startY));
            return StepResult.pass();
        });
        SelfTest.step("drohne: Gamepad Mode 2 fliegt (RB scharf, linker Stick Gas)", 400, ctx -> flightStep(ctx, "Gamepad", 0.0F,
                () -> gamepad = InputSelfTests.plugGamepad(),
                () -> {
                    SimulatedGlfw.Pad pad = gamepad;
                    pad.padAxes[GLFW.GLFW_GAMEPAD_AXIS_LEFT_Y] = 1.0F;
                    pad.padButtons[GLFW.GLFW_GAMEPAD_BUTTON_RIGHT_BUMPER] = 1;
                },
                () -> {
                    SimulatedGlfw.Pad pad = gamepad;
                    pad.padButtons[GLFW.GLFW_GAMEPAD_BUTTON_RIGHT_BUMPER] = 0;
                    pad.padAxes[GLFW.GLFW_GAMEPAD_AXIS_LEFT_Y] = -0.8F;
                },
                () -> {
                    gamepad.padAxes[GLFW.GLFW_GAMEPAD_AXIS_LEFT_Y] = 1.0F;
                    InputSelfTests.unplugGamepad();
                }));
        SelfTest.step("drohne: Tastatur und Maus fliegen (Z scharf, W Gas, Maus rollt)", 400, ctx -> flightStep(ctx, "Tastatur und Maus", 0.05F,
                () -> {
                    InputConfig config = InputConfig.get();
                    config.selectedGuid = InputConfig.MOUSE_GUID;
                    InputConfig.commit(config);
                    TransmitterInput.INSTANCE.forceMouseCapture(true);
                },
                () -> KeyMapping.click(InputConstants.Type.KEYSYM.getOrCreate(InputConstants.KEY_Z)),
                () -> Minecraft.getInstance().options.keyUp.setDown(true),
                () -> {
                    Minecraft.getInstance().options.keyUp.setDown(false);
                    MouseCapture.INSTANCE.simulateVelocity(0.0F, 0.0F);
                    TransmitterInput.INSTANCE.forceMouseCapture(false);
                    InputConfig config = InputConfig.get();
                    config.selectedGuid = "";
                    InputConfig.commit(config);
                }));
        SelfTest.step("drohne: Sitzung beenden, Funke abstecken", 100, ctx -> {
            MinecraftServer server = ctx.server();
            if (ctx.tick() == 0 && server != null) {
                server.execute(() -> release(server));
                return StepResult.pending();
            }
            if (PilotSession.INSTANCE.isActive()) {
                return ctx.tick() < 80 ? StepResult.pending() : StepResult.fail("Sitzung endet nicht nach release");
            }
            InputSelfTests.unplugRadio();
            return StepResult.pass();
        });
    }

    private static StepResult flightStep(SelfTest.StepContext ctx, String label, float minRoll, Runnable plug, Runnable arm, Runnable climb, Runnable stop) {
        Minecraft mc = Minecraft.getInstance();
        MinecraftServer server = ctx.server();
        if (server == null || mc.player == null) {
            return StepResult.fail("kein integrierter Server oder Spieler");
        }
        if (ctx.tick() == 0) {
            STARTED.set(null);
            SERVER_Y.set(null);
            droneId = -1;
            plug.run();
            server.execute(() -> spawnAndBind(server));
            return StepResult.pending();
        }
        String started = STARTED.get();
        if (started == null) {
            return StepResult.pending();
        }
        if (!started.equals("STARTED")) {
            return StepResult.fail("DronePiloting.tryStart: " + started);
        }
        PilotSession session = PilotSession.INSTANCE;
        QuadcopterEntity drone = session.drone();
        if (!session.isActive() || drone == null || drone.getId() != droneId) {
            return ctx.tick() < 200 ? StepResult.pending() : StepResult.fail(label + ": Sitzung startet nicht");
        }
        if (ctx.state().get("bound") == null) {
            ctx.state().put("bound", ctx.tick());
            startY = drone.getY();
            return StepResult.pending();
        }
        if (ctx.state().get("armRequested") == null) {
            if (ctx.tick() < (int) ctx.state().get("bound") + 10) {
                return StepResult.pending();
            }
            ctx.state().put("armRequested", ctx.tick());
            arm.run();
            return StepResult.pending();
        }
        if (!session.armed()) {
            ThemedToast toast = ThemedToast.find(mc.getToasts(), PilotSession.TOAST_TOKEN);
            if (toast != null) {
                ctx.state().put("hint", toast.title().getString());
            }
            return ctx.tick() < 260 ? StepResult.pending() : StepResult.fail(label + ": scharf schalten klappt nicht (Quelle "
                    + RadioState.INSTANCE.source() + ", Gas " + RadioState.INSTANCE.sticks().throttle() + ", Hinweis "
                    + ctx.state().getOrDefault("hint", "-") + ")");
        }
        if (ctx.state().get("armed") == null) {
            ctx.state().put("armed", ctx.tick());
            climb.run();
            return StepResult.pending();
        }
        double climbed = drone.getY() - startY;
        float roll = Math.abs(RadioState.INSTANCE.sticks().roll());
        if (roll > (float) ctx.state().getOrDefault("roll", 0.0F)) {
            ctx.state().put("roll", roll);
        }
        if (ctx.tick() % 5 == 0) {
            server.execute(() -> readServerY(server));
        }
        Double serverY = SERVER_Y.get();
        if (climbed < 1.5 || serverY == null || serverY - startY < 1.0) {
            return ctx.tick() < 380 ? StepResult.pending()
                    : StepResult.fail(String.format(Locale.ROOT, "%s: steigt nicht, Client +%.2f", label, climbed));
        }
        if (minRoll > 0.0F && ctx.state().get("climbed") == null) {
            ctx.state().put("climbed", ctx.tick());
            ctx.state().put("roll", 0.0F);
            MouseCapture.INSTANCE.simulateVelocity(300.0F, 0.0F);
            return StepResult.pending();
        }
        float maxRoll = (float) ctx.state().getOrDefault("roll", 0.0F);
        if (maxRoll < minRoll) {
            return ctx.tick() < 380 ? StepResult.pending() : StepResult.fail(label + ": Maus rollt nicht, Roll höchstens " + maxRoll);
        }
        stop.run();
        server.execute(() -> release(server));
        ctx.log(String.format(Locale.ROOT, "%s: scharf, gestiegen Client +%.2f, Server +%.2f, Roll bis %.2f, Gas %.2f", label, climbed, serverY - startY,
                maxRoll, RadioState.INSTANCE.sticks().throttle()));
        return StepResult.pass();
    }

    private static void spawnAndBind(MinecraftServer server) {
        spawnAndBind(server, DroneBuild.RACER);
    }

    public static void spawnAndBind(MinecraftServer server, DroneBuild build) {
        ServerPlayer player = server.getPlayerList().getPlayers().get(0);
        ServerLevel level = player.serverLevel();
        player.setGameMode(GameType.CREATIVE);
        DronePiloting.pilotedBy(player.getUUID()).ifPresent(DronePiloting::release);
        QuadcopterEntity drone = DroneModule.DRONE.get().create(level);
        if (drone == null) {
            STARTED.set("Drohne nicht erzeugt");
            return;
        }
        Vec3 look = player.getLookAngle().multiply(1.0, 0.0, 1.0).normalize().scale(4.0);
        drone.moveTo(player.getX() + look.x, player.getY() + 0.5, player.getZ() + look.z, player.getYRot(), 0.0F);
        drone.setBuild(build);
        drone.setBatteryCharge(1.0F);
        if (!level.addFreshEntity(drone)) {
            STARTED.set("addFreshEntity fehlgeschlagen");
            return;
        }
        droneId = drone.getId();
        ItemStack remote = new ItemStack(DroneModule.REMOTE.get());
        remote.set(CoreComponents.BOUND_DRONE.get(), DroneInteractions.binding(drone));
        player.setItemInHand(InteractionHand.MAIN_HAND, remote);
        STARTED.set(DronePiloting.tryStart(player, drone, PilotMode.LINE_OF_SIGHT).name());
    }

    public static String started() {
        return STARTED.get();
    }

    public static int droneId() {
        return droneId;
    }

    public static void reset() {
        STARTED.set(null);
        SERVER_Y.set(null);
        droneId = -1;
    }

    private static void readServerY(MinecraftServer server) {
        ServerPlayer player = server.getPlayerList().getPlayers().get(0);
        Entity entity = player.serverLevel().getEntity(droneId);
        if (entity != null) {
            SERVER_Y.set(entity.getY());
        }
    }

    public static void release(MinecraftServer server) {
        ServerPlayer player = server.getPlayerList().getPlayers().get(0);
        Entity entity = player.serverLevel().getEntity(droneId);
        if (entity instanceof QuadcopterEntity drone) {
            DronePiloting.release(drone);
            drone.discard();
        }
    }
}
