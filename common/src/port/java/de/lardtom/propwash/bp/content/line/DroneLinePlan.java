package de.lardtom.propwash.bp.content.line;

import de.lardtom.propwash.build.AccessoryType;
import de.lardtom.propwash.build.DroneBuild;
import de.lardtom.propwash.build.FrameType;
import de.lardtom.propwash.build.PartCompatibility;
import de.lardtom.propwash.build.PartInfo;
import de.lardtom.propwash.content.BuildSlots;
import de.lardtom.propwash.core.PartCategory;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;

public final class DroneLinePlan {
    public static final List<PartCategory> STEPS = List.of(PartCategory.STACK, PartCategory.MOTOR, PartCategory.PROP, PartCategory.VIDEO,
            PartCategory.BATTERY);
    private static final DroneBuild FILLER = DroneBuild.FREESTYLE;

    private DroneLinePlan() {
    }

    public static List<@Nullable PartInfo> start(PartInfo frame) {
        List<@Nullable PartInfo> slots = new ArrayList<>(Collections.nCopies(BuildSlots.COUNT, (PartInfo) null));
        slots.set(BuildSlots.FRAME, frame);
        return slots;
    }

    public static int demand(PartInfo part) {
        return part instanceof AccessoryType ? 1 : PartCategory.of(part).slotCount();
    }

    public static Optional<int[]> place(List<? extends @Nullable PartInfo> slots, PartInfo part, PartCompatibility rule) {
        PartInfo frame = slots.get(BuildSlots.FRAME);
        if (part.missing() || !(frame instanceof FrameType) || part instanceof FrameType || part instanceof AccessoryType) {
            return Optional.empty();
        }
        int[] targets = BuildSlots.slotsFor(part);
        for (int slot : targets) {
            if (slots.get(slot) != null || !BuildSlots.accepts(slot, part)) {
                return Optional.empty();
            }
        }
        if (!BuildSlots.fitsFrame(part, frame, rule)) {
            return Optional.empty();
        }
        List<@Nullable PartInfo> next = new ArrayList<>(slots);
        for (int slot : targets) {
            next.set(slot, part);
        }
        return allowed(next, rule) ? Optional.of(targets) : Optional.empty();
    }

    public static boolean allowed(List<? extends @Nullable PartInfo> slots, PartCompatibility rule) {
        EnumSet<PartCategory> present = present(slots);
        List<@Nullable PartInfo> filled = new ArrayList<>(slots);
        List<@Nullable PartInfo> filler = BuildSlots.layout(FILLER);
        for (int slot = 0; slot < BuildSlots.REQUIRED_COUNT; slot++) {
            if (filled.get(slot) == null) {
                filled.set(slot, filler.get(slot));
            }
        }
        Optional<DroneBuild> build = BuildSlots.check(filled).build();
        if (build.isEmpty()) {
            return false;
        }
        List<DroneBuild.Issue> relevant = new ArrayList<>();
        for (DroneBuild.Issue issue : build.get().problems()) {
            if (present.containsAll(BuildSlots.affectedBy(issue))) {
                relevant.add(issue);
            }
        }
        return rule.blocking(relevant).isEmpty();
    }

    public static EnumSet<PartCategory> present(List<? extends @Nullable PartInfo> slots) {
        EnumSet<PartCategory> present = EnumSet.noneOf(PartCategory.class);
        for (PartCategory category : PartCategory.values()) {
            int first = BuildSlots.firstSlot(category);
            boolean any = false;
            boolean all = true;
            for (int i = 0; i < category.slotCount(); i++) {
                if (slots.get(first + i) == null) {
                    all = false;
                } else {
                    any = true;
                }
            }
            if (category == PartCategory.ACCESSORY ? any : all) {
                present.add(category);
            }
        }
        return present;
    }

    public static boolean complete(List<? extends @Nullable PartInfo> slots, PartCompatibility rule) {
        return BuildSlots.check(slots).buildable(rule);
    }

    public static List<PartCategory> missing(List<? extends @Nullable PartInfo> slots) {
        EnumSet<PartCategory> present = present(slots);
        List<PartCategory> missing = new ArrayList<>();
        for (PartCategory step : STEPS) {
            if (!present.contains(step)) {
                missing.add(step);
            }
        }
        return missing;
    }

    public static int done(List<? extends @Nullable PartInfo> slots) {
        return STEPS.size() - missing(slots).size();
    }

    public static Optional<DroneBuild> withAccessory(DroneBuild build, PartInfo part, PartCompatibility rule) {
        if (!(part instanceof AccessoryType accessory) || accessory.missing() || build.accessories().at(accessory.mount).isPresent()
                || !BuildSlots.fitsFrame(accessory, build.frame(), rule)) {
            return Optional.empty();
        }
        DroneBuild next = build.withAccessory(accessory);
        return next.buildable(rule) ? Optional.of(next) : Optional.empty();
    }
}
