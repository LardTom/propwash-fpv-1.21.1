package de.lardtom.propwash.bp.content.flash;

import de.lardtom.propwash.build.DronePaint;
import de.lardtom.propwash.build.PaintSlot;
import de.lardtom.propwash.build.PaintSwatch;
import org.jspecify.annotations.Nullable;

import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;

public final class PaintOrders {
    public static final PaintSwatch PRIMER = PaintSwatch.GRAY;

    private PaintOrders() {
    }

    public record Flash(DronePaint paint, @Nullable PaintOrder order) {
    }

    public record Coat(DronePaint paint, @Nullable PaintOrder order, int used) {
    }

    public static String dye(int rgb) {
        return PaintSwatch.byColor(rgb).map(PaintSwatch::dye).orElseGet(() -> PaintSwatch.nearestDye(rgb).dye());
    }

    public static Flash flash(DronePaint current, @Nullable PaintOrder existing, DronePaint plan) {
        DronePaint before = current == null ? DronePaint.DEFAULT : current;
        DronePaint target = plan == null ? DronePaint.DEFAULT : plan;
        EnumMap<PaintSlot, Integer> paint = new EnumMap<>(PaintSlot.class);
        EnumMap<PaintSlot, Integer> open = new EnumMap<>(PaintSlot.class);
        for (PaintSlot slot : PaintSlot.values()) {
            OptionalInt want = target.color(slot);
            OptionalInt have = existing != null && existing.open().has(slot) ? OptionalInt.empty() : before.color(slot);
            if (want.isEmpty()) {
                continue;
            }
            if (want.equals(have)) {
                paint.put(slot, have.getAsInt());
            } else {
                paint.put(slot, PRIMER.rgb());
                open.put(slot, want.getAsInt());
            }
        }
        if (open.isEmpty()) {
            return new Flash(DronePaint.of(paint), null);
        }
        boolean same = existing != null && existing.open().colors().entrySet().containsAll(open.entrySet());
        return new Flash(DronePaint.of(paint), new PaintOrder(DronePaint.of(open), same ? existing.total() : open.size()));
    }

    public static Map<String, Integer> needs(@Nullable PaintOrder order) {
        Map<String, Integer> out = new LinkedHashMap<>();
        if (order == null) {
            return out;
        }
        for (PaintSwatch swatch : PaintSwatch.dyes()) {
            int count = 0;
            for (Map.Entry<PaintSlot, Integer> entry : order.open().colors().entrySet()) {
                if (dye(entry.getValue()).equals(swatch.dye())) {
                    count++;
                }
            }
            if (count > 0) {
                out.put(swatch.dye(), count);
            }
        }
        return out;
    }

    public static Map<String, Integer> lineDyes(DronePaint plan) {
        return needs(flash(DronePaint.DEFAULT, null, plan).order());
    }

    public static int needed(@Nullable PaintOrder order, String dye) {
        return needs(order).getOrDefault(dye, 0);
    }

    public static Optional<Coat> coat(DronePaint current, @Nullable PaintOrder order, String dye, int available) {
        int needed = needed(order, dye);
        if (order == null || needed == 0 || available < needed) {
            return Optional.empty();
        }
        DronePaint paint = current == null ? DronePaint.DEFAULT : current;
        DronePaint open = order.open();
        for (Map.Entry<PaintSlot, Integer> entry : order.open().colors().entrySet()) {
            if (dye(entry.getValue()).equals(dye)) {
                paint = paint.with(entry.getKey(), entry.getValue());
                open = open.without(entry.getKey());
            }
        }
        PaintOrder next = open.isDefault() ? null : new PaintOrder(open, order.total());
        return Optional.of(new Coat(paint, next, needed));
    }
}
