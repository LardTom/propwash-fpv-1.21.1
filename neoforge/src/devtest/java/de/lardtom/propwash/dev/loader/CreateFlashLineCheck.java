package de.lardtom.propwash.dev.loader;

import de.lardtom.propwash.Constants;
import de.lardtom.propwash.bp.content.flash.FlashComponents;
import de.lardtom.propwash.bp.content.flash.FlashSticks;
import de.lardtom.propwash.bp.content.flash.PaintOrder;
import de.lardtom.propwash.bp.content.flash.PaintOrders;
import de.lardtom.propwash.build.DroneBuild;
import de.lardtom.propwash.build.DronePaint;
import de.lardtom.propwash.build.PaintCost;
import de.lardtom.propwash.content.DroneAssembly;
import de.lardtom.propwash.content.paint.PaintItems;
import de.lardtom.propwash.core.CoreComponents;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import org.jspecify.annotations.Nullable;

public final class CreateFlashLineCheck {
    public static final int LENGTH = 10;
    public static final int PROBES = 5;
    private static final int SPEED = 128;
    private static final int SPIN_TICKS = 20;
    private static final int STEP_LIMIT = 600;
    private static final int RUN_LIMIT = 1600;
    private static final int PROBE_TICKS = 120;
    private static final int SPARE = 2;
    private static final String DEPLOYER = "com.simibubi.create.content.kinetics.deployer.DeployerBlockEntity";
    private static Phase phase = Phase.BUILD;
    private static @Nullable BlockPos origin;
    private static int now;
    private static int phaseStart;
    private static int beltSign = 1;
    private static @Nullable ItemStack input;
    private static @Nullable ItemStack template;
    private static @Nullable ItemStack stick;
    private static @Nullable ItemStack drone;
    private static final List<String> dyes = new ArrayList<>();
    private static final Map<String, Integer> given = new LinkedHashMap<>();
    private static final List<ItemStack> probeItems = new ArrayList<>();
    private static final List<ItemStack> probeHeld = new ArrayList<>();
    private static int[] presses = new int[0];
    private static boolean[] busy = new boolean[0];
    private static boolean counting;
    private static final List<String> notes = new ArrayList<>();
    private static String stage = "";
    private static int droneAt = -1;

    private CreateFlashLineCheck() {
    }

    private enum Phase {
        BUILD, ARM, SPIN, FEED, RUN, DONE
    }

    public static @Nullable ItemStack drone() {
        return drone;
    }

    public static String summary() {
        return String.join("; ", notes);
    }

    public static String stage() {
        return stage;
    }

    public static int droneAt() {
        return droneAt;
    }

    public static void reset() {
        phase = Phase.BUILD;
        origin = null;
        now = 0;
        phaseStart = 0;
        beltSign = 1;
        drone = null;
        dyes.clear();
        given.clear();
        probeItems.clear();
        probeHeld.clear();
        notes.clear();
        stage = "";
        droneAt = -1;
    }

    public static @Nullable String tick(MinecraftServer server, BlockPos at, ItemStack line, ItemStack vorlage, ItemStack flash, boolean probes) {
        now++;
        ServerLevel level = server.overworld();
        try {
            if (phase != Phase.BUILD && phase != Phase.ARM && phase != Phase.DONE) {
                watch(level, probes);
            }
            return switch (phase) {
                case BUILD -> build(level, at, line, vorlage, flash, probes);
                case ARM -> armPhase(level, probes);
                case SPIN -> spin(level);
                case FEED -> feed(level, probes);
                case RUN -> run(level, probes);
                case DONE -> "";
            };
        } catch (ReflectiveOperationException | RuntimeException e) {
            Constants.LOG.error("[Server-Rauchtest] Flash-Linie", e);
            return "Ausnahme in Phase " + phase + ": " + e;
        }
    }

    private static BlockPos at(int x, int y, int z) {
        return Objects.requireNonNull(origin, "Linie nicht aufgebaut").offset(x, y, z);
    }

    public static BlockPos belt(int i) {
        return at(i, 0, 0);
    }

    public static BlockPos deployer(int i) {
        return at(1 + i, 2, 0);
    }

    private static BlockPos depot(int i) {
        return at(1 + i, 0, 4);
    }

    private static BlockPos probeDeployer(int i) {
        return at(1 + i, 2, 4);
    }

    private static void next(Phase to) {
        phase = to;
        phaseStart = now;
    }

    private static @Nullable String build(ServerLevel level, BlockPos at, ItemStack line, ItemStack vorlage, ItemStack flash, boolean probes)
            throws ReflectiveOperationException {
        if (line.isEmpty() || vorlage.isEmpty() || flash.isEmpty() || FlashSticks.setup(flash).isEmpty()) {
            return "Eingang fehlt: Drohne " + line + ", Vorlage " + vorlage + ", Stick " + flash;
        }
        origin = at;
        input = line.copy();
        template = vorlage.copy();
        stick = flash.copy();
        dyes.clear();
        dyes.addAll(PaintOrders.lineDyes(FlashSticks.setup(flash).orElseThrow().paint()).keySet());
        for (int cx = (at.getX() - 3) >> 4; cx <= (at.getX() + LENGTH + 3) >> 4; cx++) {
            for (int cz = (at.getZ() - 3) >> 4; cz <= (at.getZ() + 6) >> 4; cz++) {
                level.setChunkForced(cx, cz, true);
            }
        }
        for (BlockPos pos : BlockPos.betweenClosed(at(-2, -1, -2), at(LENGTH + 2, 4, 6))) {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        CreateItemScene.belt(level, belt(0), LENGTH);
        level.setBlockAndUpdate(belt(LENGTH), Blocks.STONE.defaultBlockState());
        place(level, at(0, 0, -1), "create:creative_motor", "facing", "south");
        for (int i = 0; i <= dyes.size(); i++) {
            place(level, deployer(i), "create:deployer", "facing", "down", "axis_along_first", "true");
        }
        place(level, at(0, 2, 0), "create:creative_motor", "facing", "east");
        if (probes) {
            for (int i = 0; i < PROBES; i++) {
                place(level, depot(i), "create:depot");
                place(level, probeDeployer(i), "create:deployer", "facing", "down", "axis_along_first", "true");
            }
            place(level, at(0, 2, 4), "create:creative_motor", "facing", "east");
        }
        presses = new int[1 + dyes.size() + PROBES];
        busy = new boolean[presses.length];
        counting = false;
        notes.add("Flash-Linie bei " + at.toShortString() + ": Band " + LENGTH + " lang, Flash-Einsetzer und " + dyes.size() + " Farb-Einsetzer " + dyes
                + (probes ? ", " + PROBES + " Depots mit Einsetzer für Gegenproben" : ""));
        next(Phase.ARM);
        return null;
    }

    private static @Nullable String armPhase(ServerLevel level, boolean probes) throws ReflectiveOperationException {
        if (now - phaseStart < 2) {
            return null;
        }
        arm(level, probes);
        for (BlockPos motor : motors(probes)) {
            speed(level, motor, SPEED);
        }
        next(Phase.SPIN);
        return null;
    }

    private static List<BlockPos> motors(boolean probes) {
        return probes ? List.of(at(0, 0, -1), at(0, 2, 0), at(0, 2, 4)) : List.of(at(0, 0, -1), at(0, 2, 0));
    }

    private static @Nullable String spin(ServerLevel level) throws ReflectiveOperationException {
        if (now - phaseStart < SPIN_TICKS) {
            return null;
        }
        float speed = (float) call(be(level, deployer(dyes.size())), "getSpeed");
        if (speed == 0.0F || (float) call(be(level, belt(0)), "getSpeed") == 0.0F) {
            return now - phaseStart > STEP_LIMIT ? "Flash-Linie dreht sich nicht" : null;
        }
        Object controller = call(be(level, belt(0)), "getControllerBE");
        Direction moving = (Direction) call(controller, "getMovementFacing");
        if (moving != Direction.EAST) {
            if (beltSign < 0) {
                return "Flash-Band läuft nach " + moving;
            }
            beltSign = -1;
            speed(level, at(0, 0, -1), -SPEED);
            phaseStart = now;
            return null;
        }
        next(Phase.FEED);
        return null;
    }

    private static void arm(ServerLevel level, boolean probes) {
        ItemStack flash = Objects.requireNonNull(stick);
        insert(level, deployer(0), flash.copy());
        DronePaint plan = FlashSticks.setup(flash).orElseThrow().paint();
        given.clear();
        given.putAll(PaintOrders.lineDyes(plan));
        for (int i = 0; i < dyes.size(); i++) {
            insert(level, deployer(1 + i), dye(dyes.get(i), given.get(dyes.get(i)) + SPARE));
        }
        if (probes) {
            ItemStack fresh = DroneAssembly.preset(DroneBuild.WHOOP);
            ItemStack ordered = FlashSticks.flash(fresh, FlashSticks.setup(flash).orElseThrow()).orElseThrow();
            String red = "red";
            int redNeeded = PaintOrders.needed(ordered.get(FlashComponents.ORDER.get()), red);
            probeHeld.clear();
            probeItems.clear();
            probeHeld.addAll(List.of(dye(red, 5), dye(red, 5), dye(red, redNeeded - 1), flash.copy(), flash.copy()));
            probeItems.addAll(List.of(fresh.copy(), new ItemStack(Items.IRON_INGOT, 3), ordered.copy(), DroneAssembly.preset(DroneBuild.RACER), fresh.copy()));
            for (int i = 0; i < PROBES; i++) {
                insert(level, probeDeployer(i), probeHeld.get(i).copy());
            }
        }
    }

    private static @Nullable String feed(ServerLevel level, boolean probes) throws ReflectiveOperationException {
        if (probes) {
            for (int i = 0; i < PROBES; i++) {
                insert(level, depot(i), probeItems.get(i).copy());
            }
        }
        java.util.Arrays.fill(presses, 0);
        counting = true;
        ItemStack start = Objects.requireNonNull(input).copy();
        start.set(CoreComponents.DRONE_ID.get(), UUID.nameUUIDFromBytes("propwash-flash-line".getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        start.set(CoreComponents.BATTERY_CHARGE.get(), 0.83F);
        input = start.copy();
        insert(level, belt(0), start);
        stage = "vorher";
        notes.add("Einsetzer beim Aufbau bestückt: Stick im Flash-Einsetzer, Farbstoffe für eine Drohne " + given + " und je " + SPARE + " mehr, Whoop aufs Band");
        next(Phase.RUN);
        return null;
    }

    private static void watch(ServerLevel level, boolean probes) throws ReflectiveOperationException {
        List<BlockPos> watched = new ArrayList<>();
        for (int i = 0; i <= dyes.size(); i++) {
            watched.add(deployer(i));
        }
        if (probes) {
            for (int i = 0; i < PROBES; i++) {
                watched.add(probeDeployer(i));
            }
        }
        Field state = Class.forName(DEPLOYER).getDeclaredField("state");
        state.setAccessible(true);
        for (int i = 0; i < watched.size(); i++) {
            boolean moving = !"WAITING".equals(((Enum<?>) state.get(be(level, watched.get(i)))).name());
            if (moving && !busy[i] && counting) {
                presses[i]++;
            }
            busy[i] = moving;
        }
        for (int i = 0; i < LENGTH; i++) {
            ItemStack on = handler(level, belt(i)).getStackInSlot(0);
            if (DroneAssembly.isDrone(on)) {
                droneAt = i;
                PaintOrder order = on.get(FlashComponents.ORDER.get());
                stage = order == null ? (on.has(CoreComponents.FLIGHT_TUNE.get()) && i > 1 ? "fertig" : "vorher")
                        : order.done() == 0 ? "grundiert" : "halb";
            }
        }
    }

    private static @Nullable String run(ServerLevel level, boolean probes) {
        ItemStack end = handler(level, belt(LENGTH - 1)).getStackInSlot(0);
        boolean waited = !probes || now - phaseStart >= PROBE_TICKS;
        if (DroneAssembly.isDrone(end) && waited) {
            return finish(level, handler(level, belt(LENGTH - 1)).extractItem(0, 1, false), probes);
        }
        if (now - phaseStart > RUN_LIMIT) {
            List<String> belt = new ArrayList<>();
            for (int i = 0; i < LENGTH; i++) {
                ItemStack on = handler(level, belt(i)).getStackInSlot(0);
                if (!on.isEmpty()) {
                    belt.add(i + ":" + BuiltInRegistries.ITEM.getKey(on.getItem()).getPath() + " " + on.get(FlashComponents.ORDER.get()));
                }
            }
            List<String> held = new ArrayList<>();
            for (int i = 0; i <= dyes.size(); i++) {
                held.add(handler(level, deployer(i)).getStackInSlot(0).toString());
            }
            return "Drohne nicht am Bandende nach " + RUN_LIMIT + " Ticks; Band " + belt + ", Einsetzer " + held;
        }
        return null;
    }

    private static String finish(ServerLevel level, ItemStack made, boolean probes) {
        ItemStack vorlage = Objects.requireNonNull(template);
        ItemStack start = Objects.requireNonNull(input);
        List<String> wrong = new ArrayList<>();
        same(wrong, "Einstellungen", vorlage, made, CoreComponents.FLIGHT_TUNE.get());
        if (!PaintItems.paint(vorlage).equals(PaintItems.paint(made))) {
            wrong.add("Lackierung " + PaintItems.paint(made) + " statt " + PaintItems.paint(vorlage));
        }
        if (made.has(FlashComponents.ORDER.get())) {
            wrong.add("Lackierauftrag offen: " + made.get(FlashComponents.ORDER.get()));
        }
        same(wrong, "Teile", start, made, CoreComponents.DRONE_BUILD.get());
        same(wrong, "drone_id", start, made, CoreComponents.DRONE_ID.get());
        same(wrong, "Akku", start, made, CoreComponents.BATTERY_CHARGE.get());
        same(wrong, "Akku eingebaut", start, made, CoreComponents.BATTERY_INSTALLED.get());
        same(wrong, "Verschleiß", start, made, CoreComponents.PART_WEAR.get());
        same(wrong, "Bindung", start, made, CoreComponents.BOUND_DRONE.get());
        ItemStack held = handler(level, deployer(0)).getStackInSlot(0);
        if (!ItemStack.isSameItemSameComponents(held, Objects.requireNonNull(stick)) || held.getCount() != 1) {
            wrong.add("Flash-Einsetzer hält " + held + " statt des Sticks");
        }
        PaintCost cost = PaintCost.of(PaintItems.paint(start), PaintItems.paint(vorlage));
        int used = 0;
        for (int i = 0; i < dyes.size(); i++) {
            ItemStack left = handler(level, deployer(1 + i)).getStackInSlot(0);
            int usedHere = given.get(dyes.get(i)) + SPARE - (left.isEmpty() ? 0 : left.getCount());
            used += usedHere;
            if (usedHere != given.get(dyes.get(i))) {
                wrong.add("Farb-Einsetzer " + dyes.get(i) + " verbraucht " + usedHere + " statt " + given.get(dyes.get(i)));
            }
        }
        if (used != cost.total()) {
            wrong.add("Farbstoff verbraucht " + used + " statt " + cost.total() + " (PaintCost)");
        }
        for (int i = 0; i <= dyes.size(); i++) {
            if (presses[i] != 1) {
                wrong.add("Einsetzer " + (i + 1) + " drückt " + presses[i] + "× statt 1×");
            }
        }
        notes.add(String.format(Locale.ROOT, "Drohne am Bandende nach %d Ticks: Einstellungen und Lackierung wie die Vorlage, Teile, drone_id, Akku 0,83 unverändert, "
                + "Stick noch in der Hand, Farbstoff %d wie PaintCost %s + %d eigener Farbton, je Einsetzer 1× gedrückt", now - phaseStart, used, cost.dyes(),
                cost.custom().size()));
        if (probes) {
            probes(level, wrong);
        }
        if (!wrong.isEmpty()) {
            return String.join("; ", wrong);
        }
        drone = made;
        stage = "fertig";
        next(Phase.DONE);
        return "";
    }

    private static void probes(ServerLevel level, List<String> wrong) {
        String[] names = {"Drohne ohne Auftrag am Farb-Einsetzer", "anderes Item am Farb-Einsetzer", "zu wenig Farbstoff", "Racer am Flash-Einsetzer",
                "Whoop am Flash-Einsetzer auf dem Depot"};
        for (int i = 0; i < PROBES; i++) {
            ItemStack on = handler(level, depot(i)).getStackInSlot(0);
            ItemStack held = handler(level, probeDeployer(i)).getStackInSlot(0);
            int pressed = presses[1 + dyes.size() + i];
            boolean heldSame = ItemStack.isSameItemSameComponents(held, probeHeld.get(i)) && held.getCount() == probeHeld.get(i).getCount();
            if (i < PROBES - 1) {
                boolean same = ItemStack.isSameItemSameComponents(on, probeItems.get(i)) && on.getCount() == probeItems.get(i).getCount();
                if (!same || !heldSame || pressed != 0) {
                    wrong.add(names[i] + ": Depot " + on + ", Einsetzer " + held + ", " + pressed + "× gedrückt");
                }
            } else {
                Optional<ItemStack> expected = FlashSticks.flash(probeItems.get(i), FlashSticks.setup(probeHeld.get(i)).orElseThrow());
                if (expected.isEmpty() || !ItemStack.isSameItemSameComponents(on, expected.get()) || !heldSame || pressed != 1) {
                    wrong.add(names[i] + ": Depot " + on.getComponentsPatch() + ", Einsetzer " + held + ", " + pressed + "× gedrückt");
                }
            }
        }
        if (wrong.isEmpty()) {
            notes.add("Gegenproben auf Depots: Drohne ohne Auftrag, Eisenbarren, zu wenig Farbstoff und Racer am Flash-Stick unverändert und ohne Drücken; "
                    + "Whoop auf dem Depot geflasht mit 1× Drücken");
        }
    }

    private static <T> void same(List<String> wrong, String what, ItemStack a, ItemStack b, DataComponentType<T> type) {
        if (!Objects.equals(a.get(type), b.get(type))) {
            wrong.add(what + " " + b.get(type) + " statt " + a.get(type));
        }
    }

    private static ItemStack dye(String dye, int count) {
        return new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.withDefaultNamespace(dye + "_dye")), count);
    }

    private static void place(ServerLevel level, BlockPos pos, String block, String... properties) {
        String failed = CreateItemScene.place(level, pos, block, properties);
        if (failed != null) {
            throw new IllegalStateException(failed);
        }
    }

    private static void insert(ServerLevel level, BlockPos pos, ItemStack stack) {
        String failed = CreateItemScene.insert(level, pos, stack);
        if (failed != null) {
            throw new IllegalStateException(failed);
        }
    }

    private static BlockEntity be(ServerLevel level, BlockPos pos) {
        BlockEntity be = level.getBlockEntity(pos);
        if (be == null) {
            throw new IllegalStateException("kein Block-Entity bei " + pos.toShortString());
        }
        return be;
    }

    private static Object call(Object target, String name) throws ReflectiveOperationException {
        Method method = target.getClass().getMethod(name);
        return method.invoke(target);
    }

    private static void speed(ServerLevel level, BlockPos motor, int rpm) throws ReflectiveOperationException {
        Object behaviour = be(level, motor).getClass().getField("generatedSpeed").get(be(level, motor));
        behaviour.getClass().getMethod("setValue", int.class).invoke(behaviour, rpm);
    }

    private static IItemHandler handler(ServerLevel level, BlockPos pos) {
        IItemHandler handler = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, Direction.UP);
        if (handler == null) {
            throw new IllegalStateException("kein Item-Handler bei " + pos.toShortString());
        }
        return handler;
    }
}
