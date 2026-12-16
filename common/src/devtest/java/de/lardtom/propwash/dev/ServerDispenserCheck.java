package de.lardtom.propwash.dev;

import de.lardtom.mobdefense.MobDefense;
import de.lardtom.mobdefense.dispenser.DispenserBehavior;
import de.lardtom.propwash.Constants;
import de.lardtom.propwash.api.PropwashApi;
import de.lardtom.propwash.api.accessory.AccessoryBehavior;
import de.lardtom.propwash.api.accessory.AccessoryInventory;
import de.lardtom.propwash.api.build.BuildSpec;
import de.lardtom.propwash.api.build.DroneData;
import de.lardtom.propwash.api.drone.DroneView;
import de.lardtom.propwash.api.part.AccessorySlot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

final class ServerDispenserCheck {
    static final int FIRE_TICK = 50;
    static final int CHECK_TICK = 70;
    private static final int ARROWS = 8;
    private static @Nullable Entity drone;
    private static int arrowsBefore;
    private static @Nullable String result;

    private ServerDispenserCheck() {
    }

    static void tick(int ticks, @Nullable ServerPlayer pilot, @Nullable BlockPos platform) {
        if (result != null || pilot == null || platform == null) {
            return;
        }
        try {
            if (ticks == FIRE_TICK) {
                result = fire((ServerLevel) pilot.level(), pilot, platform);
            } else if (ticks == CHECK_TICK) {
                result = check();
            }
        } catch (RuntimeException e) {
            Constants.LOG.error("[Server-Rauchtest] Dispenser", e);
            result = e.toString();
        }
    }

    static @Nullable String result() {
        return result;
    }

    private static @Nullable String fire(ServerLevel level, ServerPlayer pilot, BlockPos platform) {
        AccessoryBehavior behavior = PropwashApi.accessories().behavior(MobDefense.DISPENSER_MOUNT).orElse(null);
        if (behavior != DispenserBehavior.INSTANCE) {
            return "kein Dispenser-Verhalten für " + MobDefense.DISPENSER_MOUNT;
        }
        BuildSpec spec = BuildSpec.of(id("freestyle_5"), id("stack_30"), id("m2207_1750"), id("p51_3b"), id("digital_hd"), id("b6s_1300"))
                .withAccessory(AccessorySlot.FRONT, MobDefense.DISPENSER_MOUNT);
        ItemStack stack = PropwashApi.builds().createDrone(DroneData.of(spec));
        BlockPos ground = platform.offset(2, -1, 2);
        Vec3 click = new Vec3(ground.getX() + 0.5, ground.getY() + 1.0, ground.getZ() + 0.5);
        Set<UUID> before = new HashSet<>();
        for (DroneView view : PropwashApi.drones().dronesNear(level, click, 3.0, false)) {
            before.add(view.entity().getUUID());
        }
        pilot.setItemInHand(InteractionHand.MAIN_HAND, stack);
        stack.useOn(new UseOnContext(pilot, InteractionHand.MAIN_HAND, new BlockHitResult(click, Direction.UP, ground, false)));
        pilot.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        for (DroneView view : PropwashApi.drones().dronesNear(level, click, 3.0, false)) {
            if (!before.contains(view.entity().getUUID())) {
                drone = view.entity();
            }
        }
        Entity placed = drone;
        if (placed == null) {
            return "Drohne mit Dispenser nicht abgestellt";
        }
        AccessoryInventory inventory = PropwashApi.accessories().inventory(placed, AccessorySlot.FRONT).orElse(null);
        if (inventory == null) {
            return "Dispenser ohne Inventar";
        }
        inventory.set(0, new ItemStack(Items.ARROW, ARROWS));
        arrowsBefore = arrows(level, placed);
        boolean pressed = PropwashApi.accessories().triggerAction(placed, 1, true, pilot);
        PropwashApi.accessories().triggerAction(placed, 1, false, pilot);
        return pressed ? null : "Aktion 1 nicht angenommen";
    }

    private static String check() {
        Entity placed = drone;
        if (placed == null) {
            return "keine Drohne";
        }
        ServerLevel level = (ServerLevel) placed.level();
        int fired = arrows(level, placed) - arrowsBefore;
        int left = PropwashApi.accessories().inventory(placed, AccessorySlot.FRONT).map(inv -> inv.get(0).getCount()).orElse(-1);
        Constants.LOG.info("[Server-Rauchtest] Dispenser: {} Pfeil(e) abgefeuert, {} von {} im Magazin", fired, left, ARROWS);
        placed.discard();
        return fired >= 1 && left == ARROWS - fired ? "" : "Dispenser feuerte " + fired + " Pfeile, Magazin " + left;
    }

    private static int arrows(ServerLevel level, Entity center) {
        return level.getEntitiesOfClass(AbstractArrow.class, new AABB(center.blockPosition()).inflate(32.0)).size();
    }

    private static ResourceLocation id(String path) {
        return Constants.id(path);
    }
}
