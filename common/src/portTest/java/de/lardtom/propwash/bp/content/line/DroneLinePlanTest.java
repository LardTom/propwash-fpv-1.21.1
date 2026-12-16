package de.lardtom.propwash.bp.content.line;

import de.lardtom.propwash.build.AccessoryType;
import de.lardtom.propwash.build.BatteryType;
import de.lardtom.propwash.build.DroneBuild;
import de.lardtom.propwash.build.FrameType;
import de.lardtom.propwash.build.MotorType;
import de.lardtom.propwash.build.PartCompatibility;
import de.lardtom.propwash.build.PartInfo;
import de.lardtom.propwash.build.PropType;
import de.lardtom.propwash.build.StackType;
import de.lardtom.propwash.build.VideoType;
import de.lardtom.propwash.content.BuildSlots;
import de.lardtom.propwash.core.PartCategory;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DroneLinePlanTest {
    private static List<PartInfo> steps(DroneBuild build) {
        List<PartInfo> parts = new ArrayList<>();
        for (PartCategory step : DroneLinePlan.STEPS) {
            parts.add(step.get(build));
        }
        return parts;
    }

    private static boolean build(DroneBuild build, PartCompatibility rule, Random random, List<@Nullable PartInfo> out) {
        List<@Nullable PartInfo> slots = DroneLinePlan.start(build.frame());
        List<PartInfo> order = steps(build);
        Collections.shuffle(order, random);
        for (PartInfo part : order) {
            Optional<int[]> placed = DroneLinePlan.place(slots, part, rule);
            if (placed.isEmpty()) {
                return false;
            }
            assertEquals(DroneLinePlan.demand(part), placed.get().length);
            for (int slot : placed.get()) {
                slots.set(slot, part);
            }
        }
        out.addAll(slots);
        return true;
    }

    @Test
    void presetsGoInAnyOrderAndFinishAsTheWorkbench() {
        Random random = new Random(17);
        for (DroneBuild preset : DroneBuild.PRESETS) {
            for (int round = 0; round < 20; round++) {
                List<@Nullable PartInfo> slots = new ArrayList<>();
                assertTrue(build(preset.withoutAccessories(), PartCompatibility.ENFORCED, random, slots), preset.frame().id().toString());
                assertTrue(DroneLinePlan.complete(slots, PartCompatibility.ENFORCED));
                assertEquals(DroneLinePlan.STEPS.size(), DroneLinePlan.done(slots));
                assertTrue(DroneLinePlan.missing(slots).isEmpty());
                assertEquals(preset.withoutAccessories(), BuildSlots.check(slots).build().orElseThrow());
            }
        }
    }

    @Test
    void demandIsTheWorkbenchSlotCount() {
        assertEquals(DroneBuild.MOTOR_COUNT, DroneLinePlan.demand(MotorType.M0802_22000));
        assertEquals(DroneBuild.MOTOR_COUNT, DroneLinePlan.demand(DroneBuild.WHOOP.prop()));
        assertEquals(1, DroneLinePlan.demand(StackType.AIO_WHOOP));
        assertEquals(1, DroneLinePlan.demand(DroneBuild.WHOOP.battery()));
        assertEquals(1, DroneLinePlan.demand(AccessoryType.LED_STRIP));
        assertArrayEquals(BuildSlots.slotsFor(MotorType.M0802_22000),
                DroneLinePlan.place(DroneLinePlan.start(FrameType.WHOOP_65), MotorType.M0802_22000, PartCompatibility.ENFORCED).orElseThrow());
    }

    @Test
    void progressCountsStepsAfterTheFrame() {
        List<@Nullable PartInfo> slots = DroneLinePlan.start(FrameType.WHOOP_65);
        assertEquals(0, DroneLinePlan.done(slots));
        assertEquals(DroneLinePlan.STEPS, DroneLinePlan.missing(slots));
        assertFalse(DroneLinePlan.complete(slots, PartCompatibility.ENFORCED));
        for (int slot : DroneLinePlan.place(slots, MotorType.M0802_22000, PartCompatibility.ENFORCED).orElseThrow()) {
            slots.set(slot, MotorType.M0802_22000);
        }
        assertEquals(1, DroneLinePlan.done(slots));
        assertFalse(DroneLinePlan.missing(slots).contains(PartCategory.MOTOR));
    }

    @Test
    void occupiedSlotIsNeverSwapped() {
        List<@Nullable PartInfo> slots = DroneLinePlan.start(FrameType.WHOOP_65);
        slots.set(BuildSlots.STACK, StackType.AIO_WHOOP);
        for (StackType stack : StackType.values()) {
            assertTrue(DroneLinePlan.place(slots, stack, PartCompatibility.LIFTED).isEmpty(), stack.id().toString());
        }
        for (FrameType frame : FrameType.values()) {
            assertTrue(DroneLinePlan.place(slots, frame, PartCompatibility.LIFTED).isEmpty());
        }
    }

    @Test
    void accessoriesOnlyOnFinishedDrones() {
        List<@Nullable PartInfo> slots = DroneLinePlan.start(FrameType.FREESTYLE_5);
        assertTrue(DroneLinePlan.place(slots, AccessoryType.LED_STRIP, PartCompatibility.LIFTED).isEmpty());
        DroneBuild bare = DroneBuild.FREESTYLE.withoutAccessories();
        for (AccessoryType accessory : AccessoryType.values()) {
            Optional<DroneBuild> mounted = DroneLinePlan.withAccessory(bare, accessory, PartCompatibility.ENFORCED);
            DroneBuild expected = bare.withAccessory(accessory);
            boolean workbench = expected.buildable(PartCompatibility.ENFORCED)
                    && BuildSlots.fitsFrame(accessory, bare.frame(), PartCompatibility.ENFORCED);
            assertEquals(workbench, mounted.isPresent(), accessory.id().toString());
            mounted.ifPresent(build -> {
                assertEquals(expected, build);
                assertTrue(DroneLinePlan.withAccessory(build, accessory, PartCompatibility.ENFORCED).isEmpty());
            });
        }
    }

    @Test
    void lineFinishesExactlyWhatTheWorkbenchBuilds() {
        Random random = new Random(4711);
        FrameType[] frames = FrameType.values();
        StackType[] stacks = StackType.values();
        MotorType[] motors = MotorType.values();
        PropType[] props = PropType.values();
        VideoType[] videos = VideoType.values();
        BatteryType[] batteries = BatteryType.values();
        int buildable = 0;
        int blocked = 0;
        int warned = 0;
        for (int round = 0; round < 4000; round++) {
            DroneBuild build = new DroneBuild(frames[random.nextInt(frames.length)], stacks[random.nextInt(stacks.length)],
                    motors[random.nextInt(motors.length)], props[random.nextInt(props.length)], videos[random.nextInt(videos.length)],
                    batteries[random.nextInt(batteries.length)]);
            if (build.stack().creative()) {
                continue;
            }
            for (PartCompatibility rule : PartCompatibility.values()) {
                List<@Nullable PartInfo> slots = new ArrayList<>();
                boolean line = build(build, rule, random, slots);
                assertEquals(build.buildable(rule), line, rule + " " + build);
                if (line) {
                    assertTrue(DroneLinePlan.complete(slots, rule));
                    assertEquals(build, BuildSlots.check(slots).build().orElseThrow());
                    buildable++;
                    if (!build.warnings().isEmpty()) {
                        warned++;
                    }
                } else {
                    blocked++;
                }
            }
        }
        assertTrue(buildable > 100, "baubar " + buildable);
        assertTrue(blocked > 100, "verboten " + blocked);
        assertTrue(warned > 10, "nur gewarnt " + warned);
    }
}
