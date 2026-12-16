package de.lardtom.propwash.bp.content.flash;

import de.lardtom.propwash.build.DronePaint;
import de.lardtom.propwash.build.PaintCost;
import de.lardtom.propwash.build.PaintSlot;
import de.lardtom.propwash.build.PaintSwatch;
import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PaintOrdersTest {
    private static final DronePaint PLAN = DronePaint.DEFAULT
            .with(PaintSlot.FRAME, PaintSwatch.RED.rgb())
            .with(PaintSlot.TPU, PaintSwatch.RED.rgb())
            .with(PaintSlot.MOTORS, PaintSwatch.BLACK.rgb())
            .withAllProps(PaintSwatch.WHITE.rgb())
            .with(PaintSlot.CAMERA, PaintSwatch.GOLD.rgb());

    @Test
    void dyeOfSwatchFinishAndCustomColor() {
        assertEquals("red", PaintOrders.dye(PaintSwatch.RED.rgb()));
        assertEquals("yellow", PaintOrders.dye(PaintSwatch.GOLD.rgb()));
        assertEquals("light_gray", PaintOrders.dye(PaintSwatch.ALUMINIUM.rgb()));
        assertEquals(PaintSwatch.nearestDye(0x123456).dye(), PaintOrders.dye(0x123456));
    }

    @Test
    void flashPrimesEveryPlannedSlotAndOrdersTheRest() {
        PaintOrders.Flash flash = PaintOrders.flash(DronePaint.DEFAULT, null, PLAN);
        PaintOrder order = flash.order();
        assertNotNull(order);
        assertEquals(PLAN, order.open());
        assertEquals(PLAN.count(), order.total());
        assertEquals(0, order.done());
        for (PaintSlot slot : PLAN.colors().keySet()) {
            assertEquals(OptionalInt.of(PaintOrders.PRIMER.rgb()), flash.paint().color(slot));
        }
        assertEquals(PLAN.count(), flash.paint().count());
    }

    @Test
    void needsMatchTheWorkbenchCost() {
        PaintCost cost = PaintCost.of(DronePaint.DEFAULT, PLAN);
        Map<String, Integer> needs = PaintOrders.lineDyes(PLAN);
        assertEquals(Map.of("red", 2, "black", 1, "white", 4, "yellow", 1), needs);
        assertEquals(cost.dyes(), needs);
        assertEquals(cost.total(), needs.values().stream().mapToInt(Integer::intValue).sum());
    }

    @Test
    void slotsWithThePlannedColorAreDoneAndUnplannedSlotsAreCleared() {
        DronePaint current = DronePaint.DEFAULT.with(PaintSlot.FRAME, PaintSwatch.RED.rgb()).with(PaintSlot.ANTENNA, PaintSwatch.BLUE.rgb());
        PaintOrders.Flash flash = PaintOrders.flash(current, null, PLAN);
        assertNotNull(flash.order());
        assertFalse(flash.order().open().has(PaintSlot.FRAME));
        assertEquals(OptionalInt.of(PaintSwatch.RED.rgb()), flash.paint().color(PaintSlot.FRAME));
        assertFalse(flash.paint().has(PaintSlot.ANTENNA));
        assertEquals(PaintCost.of(current, PLAN).total(), flash.order().open().count());
    }

    @Test
    void flashingTwiceKeepsTheOrder() {
        PaintOrders.Flash first = PaintOrders.flash(DronePaint.DEFAULT, null, PLAN);
        PaintOrders.Flash second = PaintOrders.flash(first.paint(), first.order(), PLAN);
        assertEquals(first, second);
    }

    @Test
    void flashingAHalfPaintedDroneKeepsItsProgress() {
        PaintOrders.Flash flash = PaintOrders.flash(DronePaint.DEFAULT, null, PLAN);
        PaintOrders.Coat white = PaintOrders.coat(flash.paint(), flash.order(), "white", 4).orElseThrow();
        PaintOrders.Flash again = PaintOrders.flash(white.paint(), white.order(), PLAN);
        assertEquals(white.paint(), again.paint());
        assertEquals(white.order(), again.order());
    }

    @Test
    void plannedPrimerColorStaysOpen() {
        DronePaint plan = DronePaint.DEFAULT.with(PaintSlot.FRAME, PaintOrders.PRIMER.rgb());
        PaintOrders.Flash first = PaintOrders.flash(DronePaint.DEFAULT, null, plan);
        assertNotNull(first.order());
        assertEquals(first, PaintOrders.flash(first.paint(), first.order(), plan));
        assertEquals(Map.of(PaintOrders.PRIMER.dye(), 1), PaintOrders.needs(first.order()));
    }

    @Test
    void finishedPlanNeedsNoOrder() {
        PaintOrders.Flash flash = PaintOrders.flash(PLAN, null, PLAN);
        assertNull(flash.order());
        assertEquals(PLAN, flash.paint());
    }

    @Test
    void coatPaintsAllSlotsOfItsDyeOnlyWithEnoughDye() {
        PaintOrders.Flash flash = PaintOrders.flash(DronePaint.DEFAULT, null, PLAN);
        assertTrue(PaintOrders.coat(flash.paint(), flash.order(), "blue", 64).isEmpty());
        assertTrue(PaintOrders.coat(flash.paint(), flash.order(), "white", 3).isEmpty());
        assertTrue(PaintOrders.coat(flash.paint(), null, "white", 64).isEmpty());
        Optional<PaintOrders.Coat> white = PaintOrders.coat(flash.paint(), flash.order(), "white", 4);
        assertTrue(white.isPresent());
        assertEquals(4, white.get().used());
        assertNotNull(white.get().order());
        assertEquals(4, white.get().order().done());
        assertEquals(PLAN.count(), white.get().order().total());
        for (int i = 0; i < PaintSlot.PROPS; i++) {
            assertEquals(OptionalInt.of(PaintSwatch.WHITE.rgb()), white.get().paint().color(PaintSlot.prop(i)));
        }
        assertTrue(PaintOrders.coat(white.get().paint(), white.get().order(), "white", 64).isEmpty());
    }

    @Test
    void allCoatsTogetherGiveThePlanForTheWorkbenchCost() {
        Random random = new Random(16112026L);
        List<PaintSwatch> swatches = List.of(PaintSwatch.values());
        for (int round = 0; round < 200; round++) {
            EnumMap<PaintSlot, Integer> plan = new EnumMap<>(PaintSlot.class);
            EnumMap<PaintSlot, Integer> current = new EnumMap<>(PaintSlot.class);
            for (PaintSlot slot : PaintSlot.values()) {
                if (random.nextInt(4) > 0) {
                    plan.put(slot, random.nextInt(5) == 0 ? random.nextInt(0x1000000) : swatches.get(random.nextInt(swatches.size())).rgb());
                }
                if (random.nextInt(3) == 0) {
                    current.put(slot, random.nextBoolean() && plan.containsKey(slot) ? plan.get(slot) : swatches.get(random.nextInt(swatches.size())).rgb());
                }
            }
            DronePaint target = DronePaint.of(plan);
            DronePaint start = DronePaint.of(current);
            PaintOrders.Flash flash = PaintOrders.flash(start, null, target);
            DronePaint paint = flash.paint();
            PaintOrder order = flash.order();
            int used = 0;
            for (PaintSwatch swatch : PaintSwatch.dyes()) {
                Optional<PaintOrders.Coat> coat = PaintOrders.coat(paint, order, swatch.dye(), 64);
                if (coat.isPresent()) {
                    paint = coat.get().paint();
                    order = coat.get().order();
                    used += coat.get().used();
                }
            }
            assertNull(order);
            assertEquals(target, paint);
            assertEquals(PaintCost.of(start, target).total(), used);
        }
    }
}
