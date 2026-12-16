package de.lardtom.propwash.dev.client;

import de.lardtom.propwash.build.DroneBuild;
import de.lardtom.propwash.content.ContentIds;
import de.lardtom.propwash.core.CoreComponents;
import de.lardtom.propwash.drone.client.PilotSession;
import de.lardtom.propwash.drone.DroneInteractions;
import de.lardtom.propwash.drone.DroneModule;
import de.lardtom.propwash.drone.DronePiloting;
import de.lardtom.propwash.drone.PilotMode;
import de.lardtom.propwash.drone.QuadcopterEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.GameType;
import de.lardtom.propwash.dev.SelfTest;
import de.lardtom.propwash.osd.client.OsdHud;
import de.lardtom.propwash.platform.Services;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;

import java.util.Map;

public final class OsdSelfTests {
    private static final String DRONE = "drone";

    private OsdSelfTests() {
    }

    public static void register() {
        SelfTest.step("gui: OSD im FPV-Flug (OsdClient, OsdHud, LiveOsdSource), Bildschirmfoto", 400, ctx -> flight(ctx, "propwash-osd-fpv.png"));
    }

    public static SelfTest.StepResult flight(SelfTest.StepContext ctx, String file) {
        {
            Minecraft mc = Minecraft.getInstance();
            MinecraftServer server = ctx.server();
            Map<String, Object> state = ctx.state();
            if (server == null || mc.player == null) {
                return SelfTest.StepResult.fail("kein Server oder Spieler");
            }
            if (ctx.tick() == 0) {
                mc.setScreen(null);
                server.execute(() -> start(server, state));
                return SelfTest.StepResult.pending();
            }
            Object id = state.get(DRONE);
            if (id instanceof String problem) {
                return finish(server, state, SelfTest.StepResult.fail(problem));
            }
            PilotSession session = PilotSession.INSTANCE;
            if (!(id instanceof Integer) || !session.isActive() || !session.isFpv()) {
                return ctx.tick() > 300 ? finish(server, state, SelfTest.StepResult.fail("FPV startet nicht")) : SelfTest.StepResult.pending();
            }
            Integer ready = (Integer) state.computeIfAbsent("ready", k -> ctx.tick());
            if (ready == ctx.tick()) {
                mc.getToasts().clear();
            }
            if (ctx.tick() < ready + 40) {
                return SelfTest.StepResult.pending();
            }
            if (!OsdHud.hideVanilla()) {
                return finish(server, state, SelfTest.StepResult.fail("OSD meldet keinen FPV-Flug (hideVanilla falsch)"));
            }
            Screenshot.grab(Services.PLATFORM.getGameDir().toFile(), file, mc.getMainRenderTarget(), message -> {
            });
            return finish(server, state, SelfTest.StepResult.pass());
        }
    }

    static void start(MinecraftServer server, Map<String, Object> state) {
        ServerPlayer player = server.getPlayerList().getPlayers().get(0);
        ServerLevel level = player.serverLevel();
        player.setGameMode(GameType.CREATIVE);
        DronePiloting.pilotedBy(player.getUUID()).ifPresent(DronePiloting::release);
        player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(BuiltInRegistries.ITEM.get(ContentIds.GOGGLES_ANALOG)));
        BlockPos ground = BlockPos.containing(player.getX(), player.getY() - 0.5, player.getZ() + 6.0);
        for (int i = 1; i <= 3; i++) {
            level.setBlockAndUpdate(ground.above(i), Blocks.STONE.defaultBlockState());
        }
        QuadcopterEntity drone = DroneModule.DRONE.get().create(level);
        if (drone == null) {
            state.put(DRONE, "Drohne nicht erzeugt");
            return;
        }
        drone.moveTo(ground.getX() + 0.5, ground.getY() + 4.0, ground.getZ() + 0.5, 180.0F, 0.0F);
        drone.setBuild(DroneBuild.RACER);
        drone.setBatteryCharge(1.0F);
        if (!level.addFreshEntity(drone)) {
            state.put(DRONE, "addFreshEntity fehlgeschlagen");
            return;
        }
        ItemStack remote = new ItemStack(DroneModule.REMOTE.get());
        remote.set(CoreComponents.BOUND_DRONE.get(), DroneInteractions.binding(drone));
        player.setItemInHand(InteractionHand.MAIN_HAND, remote);
        DronePiloting.StartResult result = DronePiloting.tryStart(player, drone, PilotMode.FPV);
        state.put(DRONE, result == DronePiloting.StartResult.STARTED ? (Object) drone.getId() : "DronePiloting.tryStart: " + result);
    }

    static SelfTest.StepResult finish(MinecraftServer server, Map<String, Object> state, SelfTest.StepResult result) {
        Object id = state.get(DRONE);
        server.execute(() -> {
            ServerPlayer player = server.getPlayerList().getPlayers().get(0);
            if (id instanceof Integer entityId && player.serverLevel().getEntity(entityId) instanceof QuadcopterEntity drone) {
                DronePiloting.release(drone);
                drone.discard();
            }
        });
        return result;
    }
}
