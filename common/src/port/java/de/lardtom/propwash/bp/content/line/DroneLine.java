package de.lardtom.propwash.bp.content.line;

import de.lardtom.propwash.Constants;
import de.lardtom.propwash.api.PropwashApi;
import de.lardtom.propwash.api.build.DronePreset;
import de.lardtom.propwash.build.DroneBuild;
import de.lardtom.propwash.build.PartCompatibility;
import de.lardtom.propwash.build.PartInfo;
import de.lardtom.propwash.content.BuildSlots;
import de.lardtom.propwash.content.ContentItems;
import de.lardtom.propwash.content.ContentTab;
import de.lardtom.propwash.content.DroneAssembly;
import de.lardtom.propwash.content.PartCondition;
import de.lardtom.propwash.core.CoreComponents;
import de.lardtom.propwash.core.PartCategory;
import de.lardtom.propwash.drone.DroneModule;
import de.lardtom.propwash.drone.coating.CoatingComponents;
import de.lardtom.propwash.drone.coating.CoatingRules;
import de.lardtom.propwash.registry.PropwashRegistries;
import de.lardtom.propwash.registry.RegHolder;
import net.minecraft.ChatFormatting;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

public final class DroneLine {
    public static final ResourceLocation WORKPIECE = Constants.id("incomplete_drone");
    public static final String KEY = "propwash.drone_line.";
    public static final RegHolder<DataComponentType<ItemContainerContents>> WORK = PropwashRegistries.component("drone_line",
            builder -> builder.persistent(ItemContainerContents.CODEC).networkSynchronized(ItemContainerContents.STREAM_CODEC).cacheEncoding());

    private DroneLine() {
    }

    public static void init() {
    }

    public enum Kind {
        PART,
        DRONE,
        ACCESSORY,
        SPRAY
    }

    public record Step(ItemStack result, int used, Kind kind) {
    }

    public record Example(ResourceLocation id, ItemStack frame, List<ItemStack> parts, List<ItemStack> accessories, ItemStack drone) {
    }

    public static List<Example> examples() {
        List<Example> out = new ArrayList<>();
        for (DronePreset preset : PropwashApi.builds().presets()) {
            ItemStack drone = presetDrone(preset);
            if (drone.isEmpty()) {
                continue;
            }
            DroneBuild build = DroneAssembly.buildOf(drone);
            ItemStack frame = ContentItems.stack(build.frame());
            List<ItemStack> parts = new ArrayList<>();
            for (PartCategory step : DroneLinePlan.STEPS) {
                PartInfo part = step.get(build);
                ItemStack stack = part == null ? ItemStack.EMPTY : ContentItems.stack(part);
                if (!stack.isEmpty()) {
                    stack.setCount(step.slotCount());
                }
                parts.add(stack);
            }
            List<ItemStack> accessories = new ArrayList<>();
            for (PartInfo accessory : build.accessories().list()) {
                accessories.add(ContentItems.stack(accessory));
            }
            if (frame.isEmpty() || parts.stream().anyMatch(ItemStack::isEmpty) || accessories.stream().anyMatch(ItemStack::isEmpty)) {
                continue;
            }
            out.add(new Example(preset.id(), frame, List.copyOf(parts), List.copyOf(accessories), drone));
        }
        return out;
    }

    private static ItemStack presetDrone(DronePreset preset) {
        try {
            ItemStack drone = PropwashApi.builds().createDrone(preset.data());
            if (drone.isEmpty()) {
                return drone;
            }
            DroneBuild build = DroneAssembly.buildOf(drone);
            if (DroneBuild.PRESETS.contains(build)) {
                return ContentTab.presetDrone(build);
            }
            if (preset.data().name().isEmpty()) {
                drone.set(DataComponents.ITEM_NAME, Component.translatable(preset.translationKey()));
            }
            return drone;
        } catch (RuntimeException e) {
            return ItemStack.EMPTY;
        }
    }

    public static Optional<Item> workpieceItem() {
        return BuiltInRegistries.ITEM.getOptional(WORKPIECE);
    }

    public static boolean isWorkpiece(ItemStack stack) {
        return !stack.isEmpty() && stack.has(WORK.get()) && WORKPIECE.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()));
    }

    public static boolean isFrame(ItemStack stack) {
        return !stack.isEmpty() && !stack.has(WORK.get()) && DroneAssembly.category(stack).orElse(null) == PartCategory.FRAME;
    }

    public static boolean candidate(ItemStack stack) {
        return isWorkpiece(stack) || isFrame(stack) || DroneAssembly.isDrone(stack);
    }

    public static List<ItemStack> stacks(ItemStack workpiece) {
        NonNullList<ItemStack> stacks = NonNullList.withSize(BuildSlots.COUNT, ItemStack.EMPTY);
        ItemContainerContents work = workpiece.get(WORK.get());
        if (work != null) {
            work.copyInto(stacks);
        }
        return new ArrayList<>(stacks);
    }

    public static List<@Nullable PartInfo> parts(List<ItemStack> stacks) {
        List<@Nullable PartInfo> parts = new ArrayList<>(stacks.size());
        for (ItemStack stack : stacks) {
            parts.add(DroneAssembly.part(stack).orElse(null));
        }
        return parts;
    }

    public static ItemStack workpiece(List<ItemStack> stacks) {
        Optional<Item> item = workpieceItem();
        if (item.isEmpty()) {
            return ItemStack.EMPTY;
        }
        ItemStack out = new ItemStack(item.get());
        out.set(WORK.get(), ItemContainerContents.fromItems(stacks));
        return out;
    }

    public static Optional<Step> deploy(ItemStack target, ItemStack held, PartCompatibility rule) {
        if (target.isEmpty() || held.isEmpty()) {
            return Optional.empty();
        }
        if (held.is(DroneModule.WATERPROOF_SPRAY.get())) {
            return spray(target, held);
        }
        if (PartCondition.broken(held)) {
            return Optional.empty();
        }
        Optional<PartInfo> part = DroneAssembly.part(held);
        if (part.isEmpty()) {
            return Optional.empty();
        }
        if (DroneAssembly.isDrone(target)) {
            return accessory(target, held, part.get(), rule);
        }
        List<ItemStack> stacks;
        if (isWorkpiece(target)) {
            stacks = stacks(target);
        } else if (isFrame(target) && !PartCondition.broken(target) && workpieceItem().isPresent()) {
            stacks = new ArrayList<>(NonNullList.withSize(BuildSlots.COUNT, ItemStack.EMPTY));
            stacks.set(BuildSlots.FRAME, target.copyWithCount(1));
        } else {
            return Optional.empty();
        }
        List<@Nullable PartInfo> parts = parts(stacks);
        Optional<int[]> slots = DroneLinePlan.place(parts, part.get(), rule);
        if (slots.isEmpty() || held.getCount() < slots.get().length) {
            return Optional.empty();
        }
        for (int slot : slots.get()) {
            stacks.set(slot, held.copyWithCount(1));
            parts.set(slot, part.get());
        }
        int used = slots.get().length;
        if (DroneLinePlan.complete(parts, rule)) {
            SimpleContainer container = new SimpleContainer(BuildSlots.COUNT);
            for (int slot = 0; slot < BuildSlots.COUNT; slot++) {
                container.setItem(slot, stacks.get(slot));
            }
            ItemStack drone = DroneAssembly.assemble(container, rule);
            if (!drone.isEmpty()) {
                return Optional.of(new Step(drone, used, Kind.DRONE));
            }
        }
        ItemStack out = workpiece(stacks);
        return out.isEmpty() ? Optional.empty() : Optional.of(new Step(out, used, Kind.PART));
    }

    public static Optional<Step> spray(ItemStack drone, ItemStack spray) {
        DroneBuild build = drone.get(CoreComponents.DRONE_BUILD.get());
        if (!DroneAssembly.isDrone(drone) || build == null || CoatingComponents.coated(drone) || CoatingRules.usedUp(spray.getDamageValue())) {
            return Optional.empty();
        }
        ItemStack out = drone.copyWithCount(1);
        CoatingComponents.coat(out, build, true);
        return Optional.of(new Step(out, 0, Kind.SPRAY));
    }

    public static void useSpray(ItemStack spray) {
        int damage = CoatingRules.damageAfterUse(spray.getDamageValue());
        if (CoatingRules.usedUp(damage)) {
            spray.shrink(1);
        } else {
            spray.setDamageValue(damage);
        }
    }

    private static Optional<Step> accessory(ItemStack drone, ItemStack held, PartInfo part, PartCompatibility rule) {
        DroneBuild build = DroneAssembly.buildOf(drone);
        return DroneLinePlan.withAccessory(build, part, rule).map(next -> {
            ItemStack out = drone.copyWithCount(1);
            out.set(CoreComponents.DRONE_BUILD.get(), next);
            if (DroneAssembly.hasOwnCameraBattery(next) && !DroneAssembly.hasOwnCameraBattery(build)) {
                DroneAssembly.storeCameraCharge(out, DroneAssembly.cameraCharge(held));
            }
            return new Step(out, 1, Kind.ACCESSORY);
        });
    }

    public static int done(ItemStack workpiece) {
        return DroneLinePlan.done(parts(stacks(workpiece)));
    }

    public static float progress(ItemStack workpiece) {
        return DroneLinePlan.done(parts(stacks(workpiece))) / (float) DroneLinePlan.STEPS.size();
    }

    public static void workpieceLines(ItemStack workpiece, Consumer<Component> out) {
        if (!workpiece.has(WORK.get())) {
            return;
        }
        List<ItemStack> stacks = stacks(workpiece);
        List<@Nullable PartInfo> parts = parts(stacks);
        out.accept(Component.translatable(KEY + "progress", DroneLinePlan.done(parts), DroneLinePlan.STEPS.size()).withStyle(ChatFormatting.AQUA));
        ItemStack frame = stacks.get(BuildSlots.FRAME);
        if (!frame.isEmpty()) {
            out.accept(Component.translatable(KEY + "frame", frame.getHoverName()).withStyle(ChatFormatting.GRAY));
        }
        List<Component> missing = new ArrayList<>();
        for (PartCategory category : DroneLinePlan.missing(parts)) {
            missing.add(PartCondition.categoryName(category));
        }
        if (!missing.isEmpty()) {
            out.accept(Component.translatable(KEY + "missing", join(missing)).withStyle(ChatFormatting.GRAY));
        }
        out.accept(Component.translatable(KEY + "usage").withStyle(ChatFormatting.DARK_GRAY));
    }

    private static Component join(List<Component> parts) {
        MutableComponent out = Component.empty();
        for (int i = 0; i < parts.size(); i++) {
            if (i > 0) {
                out.append(", ");
            }
            out.append(parts.get(i));
        }
        return out;
    }
}
