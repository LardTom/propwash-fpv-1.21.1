package de.lardtom.propwash.dev.loader;

import de.lardtom.propwash.Constants;
import de.lardtom.propwash.build.DroneBuild;
import de.lardtom.propwash.content.DroneAssembly;
import de.lardtom.propwash.core.CoreComponents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import org.jspecify.annotations.Nullable;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

public final class CreateLineCheck {
    private static final int SPEED = 128;
    private static final int BELT = 15;
    private static final int SPIN_TICKS = 20;
    private static final int STEP_LIMIT = 600;
    private static final int RUN_LIMIT = 2400;
    private static final String BELT_CONNECTOR = "com.simibubi.create.content.kinetics.belt.item.BeltConnectorItem";
    private static final List<String> STATIONS = List.of("propwash:aio_whoop", "propwash:analog_nano", "propwash:b1s_300_hv",
            "propwash:m0802_22000", "propwash:p31_4b");
    private static final List<Integer> COUNTS = List.of(1, 1, 1, DroneBuild.MOTOR_COUNT, DroneBuild.MOTOR_COUNT);
    private static Phase phase = Phase.BUILD;
    private static @Nullable BlockPos origin;
    private static int phaseStart;
    private static int now;
    private static @Nullable ItemStack drone;
    private static final List<String> notes = new ArrayList<>();
    private static final Map<String, Integer> timings = new LinkedHashMap<>();
    private static int beltSign = 1;

    private CreateLineCheck() {
    }

    private enum Phase {
        BUILD, SPIN, BASINS, BATTERY, FEED, RUN, DONE
    }

    public static @Nullable ItemStack drone() {
        return drone;
    }

    public static String summary() {
        return String.join("; ", notes);
    }

    public static @Nullable String tick(MinecraftServer server, BlockPos platform) {
        now++;
        ServerLevel level = server.overworld();
        try {
            return switch (phase) {
                case BUILD -> build(level, platform);
                case SPIN -> spin(level);
                case BASINS -> basins(level);
                case BATTERY -> battery(level);
                case FEED -> feed(level);
                case RUN -> run(level);
                case DONE -> "";
            };
        } catch (ReflectiveOperationException | RuntimeException e) {
            Constants.LOG.error("[Server-Rauchtest] Create-Linie", e);
            return "Ausnahme in Phase " + phase + ": " + e;
        }
    }

    private static BlockPos at(int x, int y, int z) {
        BlockPos o = origin;
        if (o == null) {
            throw new IllegalStateException("Linie nicht aufgebaut");
        }
        return o.offset(x, y, z);
    }

    private static BlockPos belt(int i) {
        return at(i, 0, 0);
    }

    private static BlockPos deployer(int i) {
        return at(1 + i, 2, 0);
    }

    private static BlockPos compactBasin() {
        return at(2, 0, -5);
    }

    private static BlockPos batteryBasin() {
        return at(6, 0, -5);
    }

    private static BlockPos mixBasin() {
        return at(10, 0, -5);
    }

    private static void next(Phase to) {
        timings.put(phase.name().toLowerCase(Locale.ROOT), now - phaseStart);
        phase = to;
        phaseStart = now;
    }

    private static @Nullable String build(ServerLevel level, BlockPos platform) throws ReflectiveOperationException {
        BlockPos o = platform.offset(24, 6, 8);
        origin = o;
        for (int cx = (o.getX() - 3) >> 4; cx <= (o.getX() + BELT + 3) >> 4; cx++) {
            for (int cz = (o.getZ() - 8) >> 4; cz <= (o.getZ() + 2) >> 4; cz++) {
                level.setChunkForced(cx, cz, true);
            }
        }
        for (BlockPos pos : BlockPos.betweenClosed(at(-2, -1, -7), at(BELT + 2, 4, 2))) {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        Class.forName(BELT_CONNECTOR).getMethod("createBelts", net.minecraft.world.level.Level.class, BlockPos.class, BlockPos.class)
                .invoke(null, level, belt(0), belt(BELT - 1));
        level.setBlockAndUpdate(belt(BELT), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(at(0, 0, -1), block("create:creative_motor", "facing", "south"));
        for (int i = 0; i < STATIONS.size(); i++) {
            level.setBlockAndUpdate(deployer(i), block("create:deployer", "facing", "down", "axis_along_first", "true"));
        }
        level.setBlockAndUpdate(at(0, 2, 0), block("create:creative_motor", "facing", "east"));
        for (BlockPos basin : List.of(compactBasin(), batteryBasin())) {
            level.setBlockAndUpdate(basin, block("create:basin"));
            level.setBlockAndUpdate(basin.above(2), block("create:mechanical_press", "facing", "east"));
            level.setBlockAndUpdate(basin.offset(-1, 2, 0), block("create:creative_motor", "facing", "east"));
        }
        level.setBlockAndUpdate(mixBasin(), block("create:basin"));
        level.setBlockAndUpdate(mixBasin().above(2), block("create:mechanical_mixer"));
        level.setBlockAndUpdate(mixBasin().offset(1, 2, 0), block("create:cogwheel", "axis", "y"));
        level.setBlockAndUpdate(mixBasin().offset(1, 1, 0), block("create:creative_motor", "facing", "up"));
        for (BlockPos motor : motors()) {
            speed(level, motor, SPEED);
        }
        notes.add("Aufbau bei " + o.toShortString() + ": Band " + BELT + " lang, " + STATIONS.size() + " Teile-Einsetzer, 2 Becken mit Presse, "
                + "Becken mit Mischer, 5 kreative Motoren " + SPEED + " U/min");
        next(Phase.SPIN);
        return null;
    }

    private static List<BlockPos> motors() {
        return List.of(at(0, 0, -1), at(0, 2, 0), compactBasin().offset(-1, 2, 0), batteryBasin().offset(-1, 2, 0), mixBasin().offset(1, 1, 0));
    }

    private static @Nullable String spin(ServerLevel level) throws ReflectiveOperationException {
        if (now - phaseStart < SPIN_TICKS) {
            return null;
        }
        Map<String, BlockPos> kinetic = new LinkedHashMap<>();
        kinetic.put("Band", belt(0));
        kinetic.put("erster Einsetzer", deployer(0));
        kinetic.put("letzter Einsetzer", deployer(STATIONS.size() - 1));
        kinetic.put("Presse Becken 1", compactBasin().above(2));
        kinetic.put("Presse Becken 2", batteryBasin().above(2));
        kinetic.put("Mischer", mixBasin().above(2));
        List<String> still = new ArrayList<>();
        for (Map.Entry<String, BlockPos> e : kinetic.entrySet()) {
            float speed = (float) call(be(level, e.getValue()), "getSpeed");
            if (speed == 0.0F) {
                still.add(e.getKey());
            }
        }
        if (!still.isEmpty()) {
            return now - phaseStart > STEP_LIMIT ? "dreht sich nicht: " + still : null;
        }
        Object controller = call(be(level, belt(0)), "getControllerBE");
        Direction moving = (Direction) call(controller, "getMovementFacing");
        if (moving != Direction.EAST) {
            if (beltSign < 0) {
                return "Band läuft nach " + moving + " statt Osten";
            }
            beltSign = -1;
            speed(level, at(0, 0, -1), -SPEED);
            phaseStart = now;
            return null;
        }
        notes.add("alle Maschinen drehen, Band läuft nach Osten");
        insert(level, compactBasin(), stack("minecraft:dried_kelp", 4), stack("minecraft:iron_nugget", 1));
        insert(level, mixBasin(), stack("minecraft:dried_kelp", 2), stack("minecraft:redstone", 2), stack("minecraft:lapis_lazuli", 1),
                stack("create:copper_nugget", 1));
        next(Phase.BASINS);
        return null;
    }

    private static @Nullable String basins(ServerLevel level) {
        int frames = count(level, compactBasin(), "propwash:whoop_65");
        int cells = count(level, mixBasin(), "propwash:lipo_cell");
        if (frames < 1 || cells < 2) {
            return now - phaseStart > STEP_LIMIT ? "Becken: Kompaktieren whoop_65 " + frames + "/1, Mischen lipo_cell " + cells + "/2, Inhalt "
                    + contents(level, compactBasin()) + " / " + contents(level, mixBasin()) : null;
        }
        notes.add("Kompaktieren (Presse + Becken): 4 getr. Seetang + Eisennugget → whoop_65 nach " + (now - phaseStart) + " Ticks");
        notes.add("Mischen (Mischer + Becken): Seetang, Redstone, Lapis, Kupfernugget → 2 lipo_cell");
        ItemStack cell = extract(level, mixBasin(), "propwash:lipo_cell", 1);
        insert(level, batteryBasin(), cell, stack("minecraft:redstone", 1), stack("create:copper_nugget", 1));
        next(Phase.BATTERY);
        return null;
    }

    private static @Nullable String battery(ServerLevel level) {
        int batteries = count(level, batteryBasin(), "propwash:b1s_300_hv");
        if (batteries < 1) {
            return now - phaseStart > STEP_LIMIT ? "Becken 2: b1s_300_hv fehlt, Inhalt " + contents(level, batteryBasin()) : null;
        }
        notes.add("Kompaktieren: gemischte lipo_cell + Redstone + Kupfernugget → b1s_300_hv nach " + (now - phaseStart) + " Ticks");
        ItemStack made = extract(level, batteryBasin(), "propwash:b1s_300_hv", 1);
        for (int i = 0; i < STATIONS.size(); i++) {
            ItemStack part = STATIONS.get(i).equals("propwash:b1s_300_hv") ? made : stack(STATIONS.get(i), COUNTS.get(i));
            IItemHandler handler = handler(level, deployer(i));
            ItemStack rest = handler.insertItem(0, part, false);
            if (!rest.isEmpty()) {
                return "Einsetzer " + (i + 1) + " nimmt " + STATIONS.get(i) + " nicht";
            }
        }
        next(Phase.FEED);
        return null;
    }

    private static @Nullable String feed(ServerLevel level) {
        if (now - phaseStart < 5) {
            return null;
        }
        ItemStack frame = extract(level, compactBasin(), "propwash:whoop_65", 1);
        ItemStack rest = handler(level, belt(0)).insertItem(0, frame, false);
        if (!rest.isEmpty()) {
            return "Band nimmt den Rahmen nicht";
        }
        notes.add("Einsetzer bestückt (" + STATIONS.size() + " Teile-Einsetzer, Motoren und Props je " + DroneBuild.MOTOR_COUNT
                + ", b1s_300_hv aus dem Becken), Rahmen aus dem Becken aufs Band");
        next(Phase.RUN);
        return null;
    }

    private static @Nullable String run(ServerLevel level) {
        for (int i = 0; i < BELT; i++) {
            IItemHandler handler = handler(level, belt(i));
            ItemStack on = handler.getStackInSlot(0);
            if (on.is(item("propwash:drone"))) {
                return finished(level, handler.extractItem(0, 1, false), "auf dem Band bei " + i);
            }
        }
        List<ItemEntity> dropped = level.getEntitiesOfClass(ItemEntity.class, new AABB(at(-2, -2, -2).getCenter(), at(BELT + 2, 3, 2).getCenter()),
                entity -> entity.getItem().is(item("propwash:drone")));
        if (!dropped.isEmpty()) {
            ItemStack stack = dropped.get(0).getItem().copy();
            dropped.get(0).discard();
            return finished(level, stack, "vom Band gefallen");
        }
        if (now - phaseStart > RUN_LIMIT) {
            List<String> held = new ArrayList<>();
            for (int i = 0; i < STATIONS.size(); i++) {
                ItemStack in = handler(level, deployer(i)).getStackInSlot(0);
                held.add(in.isEmpty() ? "-" : BuiltInRegistries.ITEM.getKey(in.getItem()).getPath());
            }
            List<String> belt = new ArrayList<>();
            for (int i = 0; i < BELT; i++) {
                ItemStack on = handler(level, belt(i)).getStackInSlot(0);
                if (!on.isEmpty()) {
                    belt.add(i + ":" + BuiltInRegistries.ITEM.getKey(on.getItem()).getPath() + " " + on.getComponentsPatch());
                }
            }
            return "keine Drohne nach " + RUN_LIMIT + " Ticks; Einsetzer halten " + held + ", Band " + belt;
        }
        return null;
    }

    private static String finished(ServerLevel level, ItemStack stack, String where) {
        if (!DroneAssembly.isDrone(stack)) {
            return "Ergebnis ist keine Drohne: " + stack;
        }
        for (int i = 0; i < STATIONS.size(); i++) {
            ItemStack left = handler(level, deployer(i)).getStackInSlot(0);
            if (!left.isEmpty()) {
                return "Einsetzer " + (i + 1) + " hat " + left + " nicht verbaut";
            }
        }
        DroneBuild build = stack.get(CoreComponents.DRONE_BUILD.get());
        if (build == null || !DroneBuild.WHOOP.equals(build)) {
            return "Drohne vom Band mit falschem Aufbau: " + build;
        }
        notes.add("alle " + STATIONS.size() + " Einsetzer leer, Drohne mit propwash:drone_build (Whoop) ohne Sequenz " + where + " nach "
                + (now - phaseStart) + " Ticks Linie");
        drone = stack;
        next(Phase.DONE);
        notes.add("Ticks je Phase " + timings);
        return "";
    }

    private static BlockState block(String id, String... properties) {
        Block block = BuiltInRegistries.BLOCK.get(ResourceLocation.parse(id));
        if (block == Blocks.AIR) {
            throw new IllegalStateException("Block " + id + " fehlt");
        }
        BlockState state = block.defaultBlockState();
        for (int i = 0; i < properties.length; i += 2) {
            state = with(state, state.getBlock().getStateDefinition().getProperty(properties[i]), properties[i + 1]);
        }
        return state;
    }

    private static <T extends Comparable<T>> BlockState with(BlockState state, @Nullable Property<T> property, String value) {
        if (property == null) {
            throw new IllegalStateException(state + ": Eigenschaft für " + value + " fehlt");
        }
        Optional<T> parsed = property.getValue(value);
        return state.setValue(property, parsed.orElseThrow(() -> new IllegalStateException(property.getName() + "=" + value)));
    }

    private static Item item(String id) {
        Item item = BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));
        if (item == Items.AIR) {
            throw new IllegalStateException("Item " + id + " fehlt");
        }
        return item;
    }

    private static ItemStack stack(String id, int count) {
        return new ItemStack(item(id), count);
    }

    private static BlockEntity be(ServerLevel level, BlockPos pos) {
        BlockEntity be = level.getBlockEntity(pos);
        if (be == null) {
            throw new IllegalStateException("kein Block-Entity bei " + pos.toShortString() + " (" + level.getBlockState(pos) + ")");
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
            throw new IllegalStateException("kein Item-Handler bei " + pos.toShortString() + " (" + level.getBlockState(pos) + ")");
        }
        return handler;
    }

    private static void insert(ServerLevel level, BlockPos pos, ItemStack... stacks) {
        IItemHandler handler = handler(level, pos);
        for (ItemStack stack : stacks) {
            ItemStack rest = stack;
            for (int slot = 0; slot < handler.getSlots() && !rest.isEmpty(); slot++) {
                rest = handler.insertItem(slot, rest, false);
            }
            if (!rest.isEmpty()) {
                throw new IllegalStateException(pos.toShortString() + " nimmt " + rest + " nicht");
            }
        }
    }

    private static int count(ServerLevel level, BlockPos pos, String id) {
        IItemHandler handler = handler(level, pos);
        int count = 0;
        for (int slot = 0; slot < handler.getSlots(); slot++) {
            ItemStack in = handler.getStackInSlot(slot);
            if (in.is(item(id))) {
                count += in.getCount();
            }
        }
        return count;
    }

    private static ItemStack extract(ServerLevel level, BlockPos pos, String id, int amount) {
        IItemHandler handler = handler(level, pos);
        for (int slot = 0; slot < handler.getSlots(); slot++) {
            if (handler.getStackInSlot(slot).is(item(id))) {
                ItemStack out = handler.extractItem(slot, amount, false);
                if (!out.isEmpty()) {
                    return out;
                }
            }
        }
        throw new IllegalStateException(pos.toShortString() + ": " + id + " nicht entnehmbar, Inhalt " + contents(level, pos));
    }

    private static List<String> contents(ServerLevel level, BlockPos pos) {
        IItemHandler handler = handler(level, pos);
        List<String> out = new ArrayList<>();
        for (int slot = 0; slot < handler.getSlots(); slot++) {
            ItemStack in = handler.getStackInSlot(slot);
            if (!in.isEmpty()) {
                out.add(in.getCount() + " " + BuiltInRegistries.ITEM.getKey(in.getItem()).getPath());
            }
        }
        return out;
    }
}
