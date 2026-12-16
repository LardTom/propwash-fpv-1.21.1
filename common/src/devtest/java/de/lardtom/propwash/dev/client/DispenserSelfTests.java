package de.lardtom.propwash.dev.client;

import de.lardtom.mobdefense.MobDefense;
import de.lardtom.mobdefense.client.CadenceSync;
import de.lardtom.mobdefense.client.ClientSettings;
import de.lardtom.mobdefense.client.MobDefenseGuide;
import de.lardtom.mobdefense.client.MobDefenseOsd;
import de.lardtom.mobdefense.client.OsdNotices;
import de.lardtom.mobdefense.client.OsdReader;
import de.lardtom.mobdefense.client.OsdState;
import de.lardtom.mobdefense.client.core.AmmoCodes;
import de.lardtom.mobdefense.dispenser.DispenserCadences;
import de.lardtom.mobdefense.dispenser.core.FireCadence;
import de.lardtom.mobdefense.net.Notice;
import de.lardtom.mobdefense.net.Notices;
import de.lardtom.propwash.Constants;
import de.lardtom.propwash.api.PropwashApi;
import de.lardtom.propwash.api.accessory.AccessoryInventory;
import de.lardtom.propwash.api.build.BuildSpec;
import de.lardtom.propwash.api.build.DroneData;
import de.lardtom.propwash.api.client.osd.OsdText;
import de.lardtom.propwash.api.drone.DroneView;
import de.lardtom.propwash.api.part.AccessorySlot;
import de.lardtom.propwash.dev.SelfTest;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public final class DispenserSelfTests {
    private static final int ARROWS = 8;
    private static final int NOTICE_TICKS = 200;
    private static final FireCadence.Setting CADENCE = new FireCadence.Setting(17, 9);
    private static final String SAVED = "dispenser.cadence";
    private static final String RECEIVED = "dispenser.received";
    private static volatile int droneId = -1;
    private static volatile @Nullable String setupError;
    private static @Nullable UUID droneUuid;

    private DispenserSelfTests() {
    }

    public static void register() {
        SelfTest.step("dispenser: Flugschul-Szene, OSD-Elemente, Kadenz an den Server, Hinweis und Magazin am Client", 300, ctx -> {
            Minecraft minecraft = Minecraft.getInstance();
            MinecraftServer server = ctx.server();
            LocalPlayer player = minecraft.player;
            if (server == null || player == null || minecraft.level == null) {
                return SelfTest.StepResult.fail("keine Welt");
            }
            if (ctx.tick() == 1) {
                List<?> osd = MobDefenseOsd.registered();
                if (!osd.contains(MobDefenseOsd.DISPENSER) || !osd.contains(MobDefenseOsd.DISPENSER_SLOTS)) {
                    return SelfTest.StepResult.fail("OSD-Elemente des Dispensers fehlen: " + osd);
                }
                if (!MobDefenseGuide.registered().equals(List.of(MobDefenseGuide.DISPENSER))) {
                    return SelfTest.StepResult.fail("Flugschul-Szenen von Mob Defense " + MobDefenseGuide.registered());
                }
                ctx.state().put(SAVED, ClientSettings.get().cadence());
                ctx.state().put(RECEIVED, OsdNotices.received());
                ClientSettings.get().cadence(CADENCE);
                CadenceSync.changed();
                droneId = -1;
                setupError = null;
                UUID pilot = player.getUUID();
                server.execute(() -> setUp(server, pilot));
                return SelfTest.StepResult.pending();
            }
            String error = setupError;
            if (error != null) {
                return finish(ctx, server, SelfTest.StepResult.fail(error));
            }
            FireCadence.Setting atServer = DispenserCadences.of(player.getUUID());
            if (!CADENCE.equals(atServer)) {
                return ctx.tick() < 200 ? SelfTest.StepResult.pending()
                        : finish(ctx, server, SelfTest.StepResult.fail("Kadenz am Server " + atServer + " statt " + CADENCE + ", gesendet " + CadenceSync.sentCount()));
            }
            int id = droneId;
            Entity drone = id < 0 ? null : minecraft.level.getEntity(id);
            if (drone == null) {
                return ctx.tick() < 200 ? SelfTest.StepResult.pending() : finish(ctx, server, SelfTest.StepResult.fail("Dispenser-Drohne nicht am Client"));
            }
            long gameTime = minecraft.level.getGameTime();
            OsdState state = OsdReader.read(drone, gameTime);
            String arrow = AmmoCodes.code("minecraft:arrow");
            if (!state.dispenser() || state.counts().isEmpty() || state.counts().get(0) != ARROWS || !arrow.equals(state.codes().get(0))) {
                return ctx.tick() < 250 ? SelfTest.StepResult.pending()
                        : finish(ctx, server, SelfTest.StepResult.fail("Magazin am Client " + state.codes() + " " + state.counts() + " statt " + arrow + " " + ARROWS));
            }
            int received = OsdNotices.received() - (int) ctx.state().get(RECEIVED);
            if (received < 1 || !OsdNotices.active(Notice.NO_AMMO, id, gameTime)) {
                return ctx.tick() < 250 ? SelfTest.StepResult.pending()
                        : finish(ctx, server, SelfTest.StepResult.fail("Hinweis NO_AMMO nicht angekommen (" + received + " empfangen)"));
            }
            OsdText dispenser = MobDefenseOsd.dispenser(state);
            OsdText slots = MobDefenseOsd.slots(state);
            if (dispenser == null || slots == null) {
                return finish(ctx, server, SelfTest.StepResult.fail("OSD-Text fehlt: Dispenser " + dispenser + ", Slots " + slots));
            }
            ctx.log("Flugschule " + MobDefenseGuide.registered() + "; OSD " + MobDefenseOsd.registered().size() + " Elemente; Kadenz " + CADENCE + " am Server; Magazin " + state.codes().get(0) + " x" + state.counts().get(0)
                    + "; Hinweis NO_AMMO aktiv (" + received + " empfangen); Dispenser „" + dispenser + "“, Slots „" + slots + "“");
            return finish(ctx, server, SelfTest.StepResult.pass());
        });
    }

    private static SelfTest.StepResult finish(SelfTest.StepContext ctx, MinecraftServer server, SelfTest.StepResult result) {
        Object saved = ctx.state().get(SAVED);
        if (saved instanceof FireCadence.Setting setting) {
            ClientSettings.get().cadence(setting);
            CadenceSync.changed();
        }
        server.execute(() -> tearDown(server));
        return result;
    }

    private static void setUp(MinecraftServer server, UUID pilotId) {
        try {
            ServerPlayer pilot = server.getPlayerList().getPlayer(pilotId);
            if (pilot == null) {
                setupError = "kein Spieler am Server";
                return;
            }
            ServerLevel level = pilot.serverLevel();
            BuildSpec spec = BuildSpec.of(Constants.id("freestyle_5"), Constants.id("stack_30"), Constants.id("m2207_1750"), Constants.id("p51_3b"),
                    Constants.id("digital_hd"), Constants.id("b6s_1300")).withAccessory(AccessorySlot.FRONT, MobDefense.DISPENSER_MOUNT);
            ItemStack stack = PropwashApi.builds().createDrone(DroneData.of(spec));
            BlockPos ground = pilot.blockPosition().relative(pilot.getDirection(), 3).below();
            Vec3 click = new Vec3(ground.getX() + 0.5, ground.getY() + 1.0, ground.getZ() + 0.5);
            Set<UUID> before = new HashSet<>();
            for (DroneView view : PropwashApi.drones().dronesNear(level, click, 3.0, false)) {
                before.add(view.entity().getUUID());
            }
            ItemStack held = pilot.getMainHandItem();
            pilot.setItemInHand(InteractionHand.MAIN_HAND, stack);
            stack.useOn(new UseOnContext(pilot, InteractionHand.MAIN_HAND, new BlockHitResult(click, Direction.UP, ground, false)));
            pilot.setItemInHand(InteractionHand.MAIN_HAND, held);
            Entity placed = null;
            for (DroneView view : PropwashApi.drones().dronesNear(level, click, 3.0, false)) {
                if (!before.contains(view.entity().getUUID())) {
                    placed = view.entity();
                }
            }
            if (placed == null) {
                setupError = "Drohne mit Dispenser nicht abgestellt";
                return;
            }
            droneUuid = placed.getUUID();
            AccessoryInventory inventory = PropwashApi.accessories().inventory(placed, AccessorySlot.FRONT).orElse(null);
            if (inventory == null) {
                setupError = "Dispenser ohne Inventar";
                return;
            }
            inventory.set(0, new ItemStack(Items.ARROW, ARROWS));
            if (!Notices.send(pilot, placed, Notice.NO_AMMO, NOTICE_TICKS)) {
                setupError = "Hinweis NO_AMMO nicht gesendet (installiert " + Notices.installed() + ")";
                return;
            }
            droneId = placed.getId();
        } catch (RuntimeException e) {
            setupError = e.toString();
        }
    }

    private static void tearDown(MinecraftServer server) {
        UUID uuid = droneUuid;
        droneUuid = null;
        if (uuid == null) {
            return;
        }
        for (ServerLevel level : server.getAllLevels()) {
            Entity entity = level.getEntity(uuid);
            if (entity != null) {
                entity.discard();
            }
        }
    }
}
