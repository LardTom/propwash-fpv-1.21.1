package de.lardtom.propwash.dev.loader;

import de.lardtom.propwash.Constants;
import de.lardtom.propwash.bp.content.flash.FlashComponents;
import de.lardtom.propwash.bp.content.flash.FlashSticks;
import de.lardtom.propwash.bp.content.flash.PaintOrders;
import de.lardtom.propwash.bp.content.line.DroneLine;
import de.lardtom.propwash.bp.content.line.DroneLinePlan;
import de.lardtom.propwash.build.AccessoryType;
import de.lardtom.propwash.build.DroneBuild;
import de.lardtom.propwash.build.DronePaint;
import de.lardtom.propwash.build.FrameType;
import de.lardtom.propwash.build.PaintCost;
import de.lardtom.propwash.build.PartCompatibility;
import de.lardtom.propwash.build.PartIndex;
import de.lardtom.propwash.build.PartInfo;
import de.lardtom.propwash.build.PropType;
import de.lardtom.propwash.build.StackType;
import de.lardtom.propwash.content.BuildSlots;
import de.lardtom.propwash.content.ContentItems;
import de.lardtom.propwash.content.DroneAssembly;
import de.lardtom.propwash.content.PartCondition;
import de.lardtom.propwash.content.paint.PaintItems;
import de.lardtom.propwash.core.CoreComponents;
import de.lardtom.propwash.core.FlightTune;
import de.lardtom.propwash.core.PartCategory;
import de.lardtom.propwash.dev.FlashStickCheck;
import de.lardtom.propwash.drone.DroneModule;
import de.lardtom.propwash.drone.TuneMapping;
import de.lardtom.propwash.server.WorldRules;
import de.lardtom.propwash.sim.AirframeSpec;
import de.lardtom.propwash.video.VtxSettings;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import org.jspecify.annotations.Nullable;

public final class CreateDroneLineCheck {
    public static final List<PartCategory> ORDER = List.of(PartCategory.BATTERY, PartCategory.PROP, PartCategory.VIDEO, PartCategory.MOTOR,
            PartCategory.STACK);
    public static final int PROBES = 8;
    public static final int ACCESSORY = ORDER.size();
    public static final int FLASH = ACCESSORY + 1;
    public static final int DYES = FLASH + 1;
    public static final int GAP = 3;
    private static final int SPEED = 128;
    private static final int SPIN_TICKS = 20;
    private static final int STEP_LIMIT = 600;
    private static final int RUN_LIMIT = 2400;
    private static final int PROBE_TICKS = 160;
    private static final int SPARE = 1;
    private static final int DYE_SPARE = 2;
    private static final float CHARGE = 0.77F;
    private static final float CONDITION = 0.9F;
    private static final String DEPLOYER = "com.simibubi.create.content.kinetics.deployer.DeployerBlockEntity";
    private static Phase phase = Phase.BUILD;
    private static @Nullable BlockPos origin;
    private static int now;
    private static int phaseStart;
    private static int beltSign = 1;
    private static int length;
    private static @Nullable ItemStack template;
    private static @Nullable ItemStack reference;
    private static @Nullable ItemStack stick;
    private static @Nullable ItemStack drone;
    private static @Nullable ItemStack frame;
    private static @Nullable DroneBuild target;
    private static final List<ItemStack> parts = new ArrayList<>();
    private static final List<String> dyes = new ArrayList<>();
    private static final Map<String, Integer> needed = new LinkedHashMap<>();
    private static final List<ItemStack> given = new ArrayList<>();
    private static final List<ItemStack> afterFirst = new ArrayList<>();
    private static final List<ItemStack> probeItems = new ArrayList<>();
    private static final List<ItemStack> probeHeld = new ArrayList<>();
    private static final List<String> probeNames = new ArrayList<>();
    private static final List<ItemStack> probeAfter = new ArrayList<>();
    private static final List<ItemStack> probeHeldAfter = new ArrayList<>();
    private static final List<Integer> probePresses = new ArrayList<>();
    private static int[] presses = new int[0];
    private static int[] firstPresses = new int[0];
    private static boolean[] busy = new boolean[0];
    private static boolean counting;
    private static boolean checkedSecond;
    private static final List<String> notes = new ArrayList<>();
    private static String stage = "";
    private static int workpieceAt = -1;
    private static @Nullable ItemStack seen;

    private CreateDroneLineCheck() {
    }

    private enum Phase {
        BUILD, ARM, SPIN, FEED, RUN, SECOND, RUN_SECOND, DONE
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

    public static int workpieceAt() {
        return workpieceAt;
    }

    public static @Nullable ItemStack seen() {
        return seen;
    }

    public static void reset() {
        phase = Phase.BUILD;
        origin = null;
        now = 0;
        phaseStart = 0;
        beltSign = 1;
        drone = null;
        notes.clear();
        stage = "";
        workpieceAt = -1;
        seen = null;
    }

    public static @Nullable String tick(MinecraftServer server, BlockPos at, boolean probes) {
        now++;
        ServerLevel level = server.overworld();
        try {
            if (phase != Phase.BUILD && phase != Phase.ARM && phase != Phase.DONE) {
                watch(level, probes);
            }
            return switch (phase) {
                case BUILD -> build(level, at, probes);
                case ARM -> armPhase(level, probes);
                case SPIN -> spin(level);
                case FEED -> feed(level, probes);
                case RUN -> run(level, probes);
                case SECOND -> second(level);
                case RUN_SECOND -> runSecond(level, probes);
                case DONE -> "";
            };
        } catch (ReflectiveOperationException | RuntimeException e) {
            Constants.LOG.error("[Server-Rauchtest] Drohnen-Linie", e);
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
        return at(1 + i + (i >= GAP ? 1 : 0), 2, 0);
    }

    public static int gap() {
        return 1 + GAP;
    }

    private static BlockPos depot(int i) {
        return at(1 + i, 0, 4);
    }

    private static BlockPos probeDeployer(int i) {
        return at(1 + i, 2, 4);
    }

    private static int deployers() {
        return DYES + dyes.size();
    }

    private static void next(Phase to) {
        phase = to;
        phaseStart = now;
    }

    private static Set<PartInfo> presetParts() {
        Set<PartInfo> used = new HashSet<>();
        for (DroneLine.Example example : DroneLine.examples()) {
            used.addAll(DroneAssembly.buildOf(example.drone()).parts());
        }
        return used;
    }

    private static final Map<PartInfo, DroneBuild> candidates = new LinkedHashMap<>();

    private static @Nullable PartInfo fresh(Set<PartInfo> presets, PartCompatibility rule, boolean strict) {
        for (DroneBuild base : List.of(DroneBuild.FREESTYLE, DroneBuild.RACER, DroneBuild.CINEWHOOP, DroneBuild.LONG_RANGE)) {
            for (PartCategory category : List.of(PartCategory.VIDEO, PartCategory.STACK, PartCategory.BATTERY, PartCategory.MOTOR)) {
                for (PartInfo part : PartIndex.all(category.kind())) {
                    if (presets.contains(part) || part.missing() || ContentItems.stack(part).isEmpty() || part instanceof StackType stack && stack.creative()) {
                        continue;
                    }
                    List<@Nullable PartInfo> slots = new ArrayList<>(BuildSlots.layout(base.withoutAccessories()));
                    for (int slot : BuildSlots.slotsFor(part)) {
                        slots.set(slot, part);
                    }
                    Optional<DroneBuild> candidate = BuildSlots.check(slots).build();
                    if (candidate.isPresent() && candidate.get().buildable(rule) && (!strict || candidate.get().warnings().isEmpty())) {
                        candidates.put(part, candidate.get());
                        return part;
                    }
                }
            }
        }
        return null;
    }

    private static @Nullable String prepare(ServerLevel level) {
        PartCompatibility rule = WorldRules.partCompatibility(level);
        if (rule != PartCompatibility.ENFORCED) {
            return "Teile-Verträglichkeit ist aus (" + rule + ")";
        }
        Set<PartInfo> presets = presetParts();
        PartInfo fresh = fresh(presets, rule, true);
        if (fresh == null) {
            fresh = fresh(presets, rule, false);
        }
        DroneBuild chosen = fresh == null ? null : candidates.get(fresh);
        if (chosen == null) {
            return "kein Teil außerhalb der Presets (ohne Props und Creative-FC) passt auf einen Preset-Rahmen";
        }
        AccessoryType accessory = null;
        for (AccessoryType candidate : AccessoryType.values()) {
            if (!ContentItems.stack(candidate).isEmpty() && DroneLinePlan.withAccessory(chosen, candidate, rule).isPresent()) {
                accessory = candidate;
                break;
            }
        }
        if (accessory == null) {
            return "kein Zubehör passt auf " + chosen.frame().id();
        }
        target = chosen.withAccessory(accessory);
        frame = ContentItems.stack(chosen.frame());
        parts.clear();
        for (PartCategory category : ORDER) {
            ItemStack stack = ContentItems.stack(Objects.requireNonNull(category.get(chosen)));
            if (category == PartCategory.MOTOR) {
                PartCondition.store(stack, CONDITION);
            }
            if (category == PartCategory.BATTERY) {
                stack.set(CoreComponents.BATTERY_CHARGE.get(), CHARGE);
            }
            parts.add(stack);
        }
        parts.add(ContentItems.stack(accessory));
        SimpleContainer bench = new SimpleContainer(BuildSlots.COUNT);
        SimpleContainer bare = new SimpleContainer(BuildSlots.COUNT);
        bench.setItem(BuildSlots.FRAME, frame.copy());
        bare.setItem(BuildSlots.FRAME, frame.copy());
        for (int i = 0; i < ORDER.size(); i++) {
            for (int slot : BuildSlots.slotsFor(Objects.requireNonNull(ORDER.get(i).get(chosen)))) {
                bench.setItem(slot, parts.get(i).copyWithCount(1));
                bare.setItem(slot, parts.get(i).copyWithCount(1));
            }
        }
        bench.setItem(BuildSlots.accessorySlot(accessory.mount), parts.get(ACCESSORY).copyWithCount(1));
        ItemStack vorlage = DroneAssembly.assemble(bench, rule);
        ItemStack plain = DroneAssembly.assemble(bare, rule);
        if (vorlage.isEmpty() || plain.isEmpty() || !Objects.equals(target, vorlage.get(CoreComponents.DRONE_BUILD.get()))) {
            return "Werkbank baut die Vorlage nicht: " + target;
        }
        Map<String, Float> tune = new TreeMap<>();
        int rates = 0;
        for (Map.Entry<String, Float> entry : TuneMapping.defaults(AirframeSpec.of(target)).entrySet()) {
            if (entry.getKey().startsWith("rates.") && !entry.getKey().equals("rates.type") && rates < 3 && entry.getValue() > 0.0F) {
                tune.put(entry.getKey(), entry.getValue() * 1.15F);
                rates++;
            }
        }
        tune.putAll(VtxSettings.with(Map.of(), 4, true));
        FlashSticks.applyTune(vorlage, new FlightTune(tune));
        PaintItems.store(vorlage, FlashStickCheck.PLAN);
        template = vorlage;
        reference = plain;
        ItemStack flash = new ItemStack(BuiltInRegistries.ITEM.get(FlashSticks.ID));
        flash.set(FlashComponents.SETUP.get(), FlashSticks.capture(vorlage));
        stick = flash;
        DronePaint plan = FlashSticks.setup(flash).orElseThrow().paint();
        needed.clear();
        needed.putAll(PaintOrders.lineDyes(plan));
        dyes.clear();
        dyes.addAll(needed.keySet());
        notes.add("Vorlage an der Werkbank: " + target.frame().id().getPath() + " mit " + fresh.id().getPath() + " (in keinem Preset, Warnungen " + chosen.warnings() + "), Zubehör "
                + accessory.id().getPath() + ", " + tune.size() + " Einstellungen, Lack " + plan.count() + " Plätze, Motoren " + CONDITION
                + ", Akku " + CHARGE);
        return null;
    }

    private static @Nullable String build(ServerLevel level, BlockPos at, boolean probes) {
        origin = at;
        String failed = prepare(level);
        if (failed != null) {
            return failed;
        }
        length = deployers() + 3;
        for (int cx = (at.getX() - 3) >> 4; cx <= (at.getX() + length + 3) >> 4; cx++) {
            for (int cz = (at.getZ() - 3) >> 4; cz <= (at.getZ() + 6) >> 4; cz++) {
                level.setChunkForced(cx, cz, true);
            }
        }
        for (BlockPos pos : BlockPos.betweenClosed(at(-2, -1, -2), at(length + 2, 4, 6))) {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        String belt = CreateItemScene.belt(level, belt(0), length);
        if (belt != null) {
            return belt;
        }
        level.setBlockAndUpdate(belt(length), Blocks.STONE.defaultBlockState());
        place(level, at(0, 0, -1), "create:creative_motor", "facing", "south");
        for (int i = 0; i < deployers(); i++) {
            place(level, deployer(i), "create:deployer", "facing", "down", "axis_along_first", "true");
        }
        place(level, at(gap(), 2, 0), "create:shaft", "axis", "x");
        place(level, at(0, 2, 0), "create:creative_motor", "facing", "east");
        if (probes) {
            for (int i = 0; i < PROBES; i++) {
                place(level, depot(i), "create:depot");
                place(level, probeDeployer(i), "create:deployer", "facing", "down", "axis_along_first", "true");
            }
            place(level, at(0, 2, 4), "create:creative_motor", "facing", "east");
        }
        presses = new int[deployers() + PROBES];
        busy = new boolean[presses.length];
        counting = false;
        notes.add("Drohnen-Linie bei " + at.toShortString() + ": Band " + length + " lang, Teile-Einsetzer " + ORDER + ", Zubehör-, Flash- und "
                + dyes.size() + " Farb-Einsetzer " + dyes + (probes ? ", " + PROBES + " Depots mit Einsetzer für Gegenproben" : ""));
        next(Phase.ARM);
        return null;
    }

    private static @Nullable String armPhase(ServerLevel level, boolean probes) throws ReflectiveOperationException {
        if (now - phaseStart < 2) {
            return null;
        }
        given.clear();
        for (int i = 0; i < ORDER.size(); i++) {
            int demand = ORDER.get(i).slotCount();
            given.add(parts.get(i).copyWithCount(2 * demand + SPARE));
        }
        given.add(parts.get(ACCESSORY).copyWithCount(2));
        given.add(Objects.requireNonNull(stick).copy());
        for (String dye : dyes) {
            given.add(dye(dye, needed.get(dye) + DYE_SPARE));
        }
        for (int i = 0; i < deployers(); i++) {
            insert(level, deployer(i), given.get(i).copy());
        }
        if (probes) {
            arm(level);
        }
        for (BlockPos motor : probes ? List.of(at(0, 0, -1), at(0, 2, 0), at(0, 2, 4)) : List.of(at(0, 0, -1), at(0, 2, 0))) {
            speed(level, motor, SPEED);
        }
        next(Phase.SPIN);
        return null;
    }

    private static void arm(ServerLevel level) {
        PartCompatibility rule = WorldRules.partCompatibility(level);
        DroneBuild build = Objects.requireNonNull(target);
        ItemStack whoop = ContentItems.stack(FrameType.WHOOP_65);
        ItemStack bigProps = ItemStack.EMPTY;
        for (PropType prop : PropType.values()) {
            if (DroneLinePlan.place(DroneLinePlan.start(FrameType.WHOOP_65), prop, rule).isEmpty() && !ContentItems.stack(prop).isEmpty()) {
                bigProps = ContentItems.stack(prop).copyWithCount(5);
                break;
            }
        }
        ItemStack started = DroneLine.deploy(Objects.requireNonNull(frame).copy(), parts.get(ORDER.indexOf(PartCategory.STACK)).copyWithCount(1), rule)
                .orElseThrow().result();
        ItemStack otherStack = ItemStack.EMPTY;
        for (StackType stack : StackType.values()) {
            if (stack != build.stack() && !stack.creative() && !ContentItems.stack(stack).isEmpty()) {
                otherStack = ContentItems.stack(stack).copyWithCount(2);
                break;
            }
        }
        ItemStack broken = parts.get(ORDER.indexOf(PartCategory.STACK)).copyWithCount(2);
        PartCondition.store(broken, 0.0F);
        ItemStack fewMotors = parts.get(ORDER.indexOf(PartCategory.MOTOR)).copyWithCount(PartCategory.MOTOR.slotCount() - 1);
        ItemStack mounted = DroneAssembly.preset(build);
        ItemStack spray = new ItemStack(DroneModule.WATERPROOF_SPRAY.get());
        ItemStack bare = DroneAssembly.preset(DroneBuild.WHOOP);
        ItemStack coated = DroneLine.spray(bare, spray).orElseThrow().result();
        ItemStack sprayAfter = spray.copy();
        DroneLine.useSpray(sprayAfter);
        probeNames.clear();
        probeNames.addAll(List.of("Props, die die Werkbank auf dem Whoop-Rahmen verbietet", "Platz schon belegt (anderer Flugcontroller)",
                "kaputter Flugcontroller", "zu wenig Motoren in der Hand", "anderes Item unter dem Motor-Einsetzer", "Zubehör-Platz schon belegt",
                "Spray-Einsetzer macht eine Drohne wasserfest", "Spray-Einsetzer an einer schon wasserfesten Drohne"));
        probeItems.clear();
        probeItems.addAll(List.of(whoop, started, frame.copy(), frame.copy(), new ItemStack(Items.IRON_INGOT, 3), mounted, bare, coated.copy()));
        probeHeld.clear();
        probeHeld.addAll(List.of(bigProps, otherStack, broken, fewMotors, parts.get(ORDER.indexOf(PartCategory.MOTOR)).copyWithCount(4),
                parts.get(ACCESSORY).copyWithCount(1), spray.copy(), spray.copy()));
        probeAfter.clear();
        probeHeldAfter.clear();
        probePresses.clear();
        for (int i = 0; i < PROBES; i++) {
            boolean sprayed = i == PROBES - 2;
            probeAfter.add(sprayed ? coated : probeItems.get(i));
            probeHeldAfter.add(sprayed ? sprayAfter : probeHeld.get(i));
            probePresses.add(sprayed ? 1 : 0);
        }
        for (int i = 0; i < PROBES; i++) {
            if (!probeHeld.get(i).isEmpty()) {
                insert(level, probeDeployer(i), probeHeld.get(i).copy());
            }
        }
    }

    private static @Nullable String spin(ServerLevel level) throws ReflectiveOperationException {
        if (now - phaseStart < SPIN_TICKS) {
            return null;
        }
        float speed = (float) call(be(level, deployer(deployers() - 1)), "getSpeed");
        if (speed == 0.0F || (float) call(be(level, belt(0)), "getSpeed") == 0.0F) {
            return now - phaseStart > STEP_LIMIT ? "Drohnen-Linie dreht sich nicht" : null;
        }
        Object controller = call(be(level, belt(0)), "getControllerBE");
        Direction moving = (Direction) call(controller, "getMovementFacing");
        if (moving != Direction.EAST) {
            if (beltSign < 0) {
                return "Band der Drohnen-Linie läuft nach " + moving;
            }
            beltSign = -1;
            speed(level, at(0, 0, -1), -SPEED);
            phaseStart = now;
            return null;
        }
        next(Phase.FEED);
        return null;
    }

    private static @Nullable String feed(ServerLevel level, boolean probes) {
        if (probes) {
            for (int i = 0; i < PROBES; i++) {
                insert(level, depot(i), probeItems.get(i).copy());
            }
        }
        java.util.Arrays.fill(presses, 0);
        counting = true;
        insert(level, belt(0), Objects.requireNonNull(frame).copy());
        stage = "Rahmen";
        next(Phase.RUN);
        return null;
    }

    private static void watch(ServerLevel level, boolean probes) throws ReflectiveOperationException {
        Field state = Class.forName(DEPLOYER).getDeclaredField("state");
        state.setAccessible(true);
        for (int i = 0; i < presses.length; i++) {
            if (!probes && i >= deployers()) {
                break;
            }
            BlockPos pos = i < deployers() ? deployer(i) : probeDeployer(i - deployers());
            BlockEntity entity = level.getBlockEntity(pos);
            if (entity == null || !state.getDeclaringClass().isInstance(entity)) {
                busy[i] = false;
                continue;
            }
            boolean moving = !"WAITING".equals(((Enum<?>) state.get(entity)).name());
            if (moving && !busy[i] && counting) {
                presses[i]++;
            }
            busy[i] = moving;
        }
        for (int i = 0; i < length; i++) {
            ItemStack on = handler(level, belt(i)).getStackInSlot(0);
            if (DroneLine.isWorkpiece(on)) {
                workpieceAt = i;
                seen = on.copy();
                stage = "Bau " + DroneLine.done(on) + "/" + DroneLinePlan.STEPS.size();
            } else if (DroneAssembly.isDrone(on)) {
                workpieceAt = i;
                seen = on.copy();
                stage = on.has(FlashComponents.ORDER.get()) ? "Lack" : on.has(CoreComponents.FLIGHT_TUNE.get()) ? "fertig" : "Drohne";
            }
        }
    }

    private static @Nullable String run(ServerLevel level, boolean probes) {
        ItemStack end = handler(level, belt(length - 1)).getStackInSlot(0);
        boolean waited = !probes || now - phaseStart >= PROBE_TICKS;
        if (DroneAssembly.isDrone(end) && waited) {
            return finish(level, handler(level, belt(length - 1)).extractItem(0, 1, false), probes);
        }
        if (now - phaseStart > RUN_LIMIT) {
            return "Drohne nicht am Bandende nach " + RUN_LIMIT + " Ticks; Band " + beltContents(level) + ", Einsetzer " + held(level);
        }
        return null;
    }

    private static String finish(ServerLevel level, ItemStack made, boolean probes) {
        ItemStack vorlage = Objects.requireNonNull(template);
        List<String> wrong = new ArrayList<>();
        same(wrong, "Teile", vorlage, made, CoreComponents.DRONE_BUILD.get());
        same(wrong, "Einstellungen", vorlage, made, CoreComponents.FLIGHT_TUNE.get());
        same(wrong, "Akku", vorlage, made, CoreComponents.BATTERY_CHARGE.get());
        same(wrong, "Verschleiß", vorlage, made, CoreComponents.PART_WEAR.get());
        same(wrong, "drone_id", vorlage, made, CoreComponents.DRONE_ID.get());
        same(wrong, "Kamera-Akku", vorlage, made, CoreComponents.CAMERA_CHARGE.get());
        if (!PaintItems.paint(vorlage).equals(PaintItems.paint(made))) {
            wrong.add("Lackierung " + PaintItems.paint(made) + " statt " + PaintItems.paint(vorlage));
        }
        if (made.has(FlashComponents.ORDER.get()) || made.has(DroneLine.WORK.get())) {
            wrong.add("offener Auftrag an der Drohne: " + made.getComponentsPatch());
        }
        afterFirst.clear();
        for (int i = 0; i < deployers(); i++) {
            afterFirst.add(handler(level, deployer(i)).getStackInSlot(0).copy());
        }
        for (int i = 0; i < ORDER.size(); i++) {
            int demand = ORDER.get(i).slotCount();
            ItemStack left = afterFirst.get(i);
            if (left.getCount() != given.get(i).getCount() - demand || !ItemStack.isSameItemSameComponents(left, given.get(i))) {
                wrong.add("Teile-Einsetzer " + ORDER.get(i) + " hält " + left + " statt " + (given.get(i).getCount() - demand));
            }
        }
        if (afterFirst.get(ACCESSORY).getCount() != 1) {
            wrong.add("Zubehör-Einsetzer hält " + afterFirst.get(ACCESSORY) + " statt 1");
        }
        ItemStack heldStick = afterFirst.get(FLASH);
        if (!ItemStack.isSameItemSameComponents(heldStick, Objects.requireNonNull(stick)) || heldStick.getCount() != 1) {
            wrong.add("Flash-Einsetzer hält " + heldStick + " statt des Sticks");
        }
        PaintCost cost = PaintCost.of(PaintItems.paint(Objects.requireNonNull(reference)), PaintItems.paint(vorlage));
        int used = 0;
        for (int i = 0; i < dyes.size(); i++) {
            ItemStack left = afterFirst.get(DYES + i);
            int usedHere = given.get(DYES + i).getCount() - (left.isEmpty() ? 0 : left.getCount());
            used += usedHere;
            if (usedHere != needed.get(dyes.get(i))) {
                wrong.add("Farb-Einsetzer " + dyes.get(i) + " verbraucht " + usedHere + " statt " + needed.get(dyes.get(i)));
            }
        }
        if (used != cost.total()) {
            wrong.add("Farbstoff verbraucht " + used + " statt " + cost.total() + " (PaintCost)");
        }
        for (int i = 0; i < deployers(); i++) {
            if (presses[i] != 1) {
                wrong.add("Einsetzer " + (i + 1) + " drückt " + presses[i] + "× statt 1×");
            }
        }
        notes.add(String.format(Locale.ROOT, "Drohne am Bandende nach %d Ticks: Teile, Zubehör, Einstellungen, Lack, Akku %.2f und Verschleiß wie die Vorlage; "
                + "Teile wie an der Werkbank verbraucht (je Einsetzer %s), Farbstoff %d wie PaintCost, Stick noch in der Hand, je Einsetzer 1× gedrückt",
                now - phaseStart, CHARGE, demands(), used));
        if (probes) {
            probes(level, wrong);
        }
        if (!wrong.isEmpty()) {
            return String.join("; ", wrong);
        }
        drone = made;
        stage = "fertig";
        firstPresses = presses.clone();
        if (!probes) {
            next(Phase.DONE);
            return "";
        }
        next(Phase.SECOND);
        return null;
    }

    private static String demands() {
        List<String> out = new ArrayList<>();
        for (PartCategory category : ORDER) {
            out.add(category.slotCount() + "× " + category.name().toLowerCase(Locale.ROOT));
        }
        return String.join(", ", out);
    }

    private static void probes(ServerLevel level, List<String> wrong) {
        int base = deployers();
        for (int i = 0; i < PROBES; i++) {
            ItemStack on = handler(level, depot(i)).getStackInSlot(0);
            ItemStack heldNow = handler(level, probeDeployer(i)).getStackInSlot(0);
            boolean same = ItemStack.isSameItemSameComponents(on, probeAfter.get(i)) && on.getCount() == probeAfter.get(i).getCount();
            boolean heldSame = ItemStack.isSameItemSameComponents(heldNow, probeHeldAfter.get(i)) && heldNow.getCount() == probeHeldAfter.get(i).getCount();
            if (probeHeld.get(i).isEmpty() || !same || !heldSame || presses[base + i] != probePresses.get(i)) {
                wrong.add(probeNames.get(i) + ": Depot " + on + " " + on.getComponentsPatch() + ", Einsetzer " + heldNow + ", "
                        + presses[base + i] + "× gedrückt");
            }
        }
        if (wrong.isEmpty()) {
            notes.add("Gegenproben auf Depots unverändert und ohne Drücken: " + String.join(", ", probeNames.subList(0, PROBES - 2)) + ", "
                    + probeNames.get(PROBES - 1) + "; " + probeNames.get(PROBES - 2) + " mit 1× Drücken, Spray verliert eine Ladung wie von Hand (Schaden "
                    + probeHeldAfter.get(PROBES - 2).getDamageValue() + ")");
        }
    }

    private static @Nullable String second(ServerLevel level) {
        if (now - phaseStart < 10) {
            return null;
        }
        int video = ORDER.indexOf(PartCategory.VIDEO);
        handler(level, deployer(video)).extractItem(0, 64, false);
        level.setBlockAndUpdate(deployer(video), Blocks.AIR.defaultBlockState());
        place(level, deployer(video), "create:shaft", "axis", "x");
        checkedSecond = false;
        insert(level, belt(0), Objects.requireNonNull(frame).copy());
        stage = "ohne Video";
        next(Phase.RUN_SECOND);
        return null;
    }

    private static @Nullable String runSecond(ServerLevel level, boolean probes) {
        if (now - phaseStart == 40) {
            insert(level, belt(0), new ItemStack(Items.IRON_INGOT, 2));
        }
        ItemStack end = handler(level, belt(length - 1)).getStackInSlot(0);
        if (DroneLine.isWorkpiece(end) && now - phaseStart > 60) {
            try {
                if ((float) call(be(level, deployer(deployers() - 1)), "getSpeed") == 0.0F) {
                    return "zweiter Lauf: letzter Einsetzer steht still";
                }
            } catch (ReflectiveOperationException e) {
                return "zweiter Lauf: " + e;
            }
            ItemStack workpiece = handler(level, belt(length - 1)).extractItem(0, 1, false);
            List<String> wrong = new ArrayList<>();
            List<PartCategory> missing = DroneLinePlan.missing(DroneLine.parts(DroneLine.stacks(workpiece)));
            if (!missing.equals(List.of(PartCategory.VIDEO))) {
                wrong.add("Werkstück ohne Video-Einsetzer: fehlt " + missing);
            }
            int video = ORDER.indexOf(PartCategory.VIDEO);
            for (int i = 0; i < deployers(); i++) {
                int pressed = presses[i] - firstPresses[i];
                int expected = i < ORDER.size() && i != video ? 1 : 0;
                if (pressed != expected) {
                    wrong.add("Einsetzer " + (i + 1) + " drückt im zweiten Lauf " + pressed + "× statt " + expected + "×");
                }
                if (i == video) {
                    continue;
                }
                ItemStack holding = handler(level, deployer(i)).getStackInSlot(0);
                if (i >= ORDER.size() && (!ItemStack.isSameItemSameComponents(holding, afterFirst.get(i))
                        || holding.getCount() != afterFirst.get(i).getCount())) {
                    wrong.add("Einsetzer " + (i + 1) + " hält " + holding + " statt " + afterFirst.get(i));
                }
            }
            if (!wrong.isEmpty()) {
                return String.join("; ", wrong);
            }
            checkedSecond = true;
            notes.add("zweiter Rahmen, Video-Einsetzer durch eine Welle ersetzt: Werkstück " + DroneLine.done(workpiece) + "/" + DroneLinePlan.STEPS.size()
                    + " läuft unfertig durch, Zubehör-, Flash- und Farb-Einsetzer drücken nicht");
            return null;
        }
        if (end.is(Items.IRON_INGOT) && checkedSecond) {
            ItemStack ingot = handler(level, belt(length - 1)).extractItem(0, 64, false);
            if (ingot.getCount() != 2 || !ingot.getComponentsPatch().isEmpty()) {
                return "Eisenbarren kommt verändert an: " + ingot;
            }
            notes.add("2 Eisenbarren laufen unverändert durch");
            next(Phase.DONE);
            return "";
        }
        if (now - phaseStart > RUN_LIMIT) {
            return "zweiter Lauf hängt nach " + RUN_LIMIT + " Ticks; Band " + beltContents(level) + ", Einsetzer " + held(level);
        }
        return null;
    }

    private static List<String> beltContents(ServerLevel level) {
        List<String> belt = new ArrayList<>();
        for (int i = 0; i < length; i++) {
            ItemStack on = handler(level, belt(i)).getStackInSlot(0);
            if (!on.isEmpty()) {
                belt.add(i + ":" + BuiltInRegistries.ITEM.getKey(on.getItem()).getPath() + " " + on.getComponentsPatch());
            }
        }
        return belt;
    }

    private static List<String> held(ServerLevel level) {
        List<String> held = new ArrayList<>();
        for (int i = 0; i < deployers(); i++) {
            IItemHandler items = level.getCapability(Capabilities.ItemHandler.BLOCK, deployer(i), Direction.UP);
            held.add(items == null ? "abgebaut" : items.getStackInSlot(0).toString());
        }
        return held;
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
