package de.lardtom.propwash.bp.content.flash;

import de.lardtom.propwash.Constants;
import de.lardtom.propwash.api.PropwashApi;
import de.lardtom.propwash.api.build.TuneGroup;
import de.lardtom.propwash.api.build.TuneSpec;
import de.lardtom.propwash.build.DronePaint;
import de.lardtom.propwash.build.PaintSlot;
import de.lardtom.propwash.content.DroneAssembly;
import de.lardtom.propwash.content.DroneWorkbenchMenu;
import de.lardtom.propwash.content.paint.PaintItems;
import de.lardtom.propwash.content.paint.PaintService;
import de.lardtom.propwash.core.CoreComponents;
import de.lardtom.propwash.core.FlightTune;
import de.lardtom.propwash.drone.DronePiloting;
import de.lardtom.propwash.network.PropwashNet;
import de.lardtom.propwash.network.ServerPayloadContext;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;

public final class FlashSticks {
    public static final ResourceLocation ID = Constants.id("flash_stick");
    public static final String KEY = "propwash.flash_stick.";
    public static final int LED_EMPTY = 0x30353B;
    public static final int LED_FULL = 0x3CE65A;
    public static final int STRIPE_EMPTY = 0x2A2E33;
    public static final int STRIPES = 3;

    private FlashSticks() {
    }

    public static void init() {
        FlashComponents.bootstrap();
        PropwashNet.registerC2S(FlashStickC2S.TYPE, FlashStickC2S.CODEC, FlashSticks::onPayload);
    }

    public record Coated(ItemStack drone, int used) {
    }

    public static boolean isStick(ItemStack stack) {
        return !stack.isEmpty() && ID.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()));
    }

    public static Optional<FlashSetup> setup(ItemStack stick) {
        return isStick(stick) ? Optional.ofNullable(stick.get(FlashComponents.SETUP.get())) : Optional.empty();
    }

    public static Optional<PaintOrder> order(ItemStack drone) {
        return Optional.ofNullable(drone.get(FlashComponents.ORDER.get()));
    }

    public static ResourceLocation frame(ItemStack drone) {
        return DroneAssembly.buildOf(drone).frame().id();
    }

    public static DronePaint plan(ItemStack drone) {
        DronePaint paint = PaintItems.paint(drone);
        PaintOrder order = drone.get(FlashComponents.ORDER.get());
        if (order != null) {
            for (Map.Entry<PaintSlot, Integer> entry : order.open().colors().entrySet()) {
                paint = paint.with(entry.getKey(), entry.getValue());
            }
        }
        return paint;
    }

    public static FlashSetup capture(ItemStack drone) {
        return new FlashSetup(drone.getHoverName().copy(), frame(drone), drone.getOrDefault(CoreComponents.FLIGHT_TUNE.get(), FlightTune.EMPTY), plan(drone));
    }

    public static boolean matches(FlashSetup setup, ItemStack drone) {
        return DroneAssembly.isDrone(drone) && setup.frame().equals(frame(drone));
    }

    public static Optional<ItemStack> flash(ItemStack drone, FlashSetup setup) {
        if (!matches(setup, drone)) {
            return Optional.empty();
        }
        ItemStack out = drone.copyWithCount(1);
        applyTune(out, setup.tune());
        PaintOrders.Flash flash = PaintOrders.flash(PaintItems.paint(drone), drone.get(FlashComponents.ORDER.get()), setup.paint());
        PaintItems.store(out, flash.paint());
        storeOrder(out, flash.order());
        return ItemStack.isSameItemSameComponents(out, drone) ? Optional.empty() : Optional.of(out);
    }

    public static Optional<String> dye(ItemStack held) {
        return held.getItem() instanceof DyeItem dye ? Optional.of(dye.getDyeColor().getSerializedName()) : Optional.empty();
    }

    public static Optional<Coated> coat(ItemStack drone, ItemStack held) {
        Optional<String> dye = dye(held);
        if (dye.isEmpty() || !DroneAssembly.isDrone(drone)) {
            return Optional.empty();
        }
        return PaintOrders.coat(PaintItems.paint(drone), drone.get(FlashComponents.ORDER.get()), dye.get(), held.getCount()).map(coat -> {
            ItemStack out = drone.copyWithCount(1);
            PaintItems.store(out, coat.paint());
            storeOrder(out, coat.order());
            return new Coated(out, coat.used());
        });
    }

    public static void applyTune(ItemStack drone, FlightTune tune) {
        FlightTune stored = drone.getOrDefault(CoreComponents.FLIGHT_TUNE.get(), FlightTune.EMPTY);
        TuneSpec combined = new TuneSpec(stored.values()).overlay(new TuneSpec(tune.values()), EnumSet.allOf(TuneGroup.class));
        FlightTune sanitized = DronePiloting.sanitize(stored, new FlightTune(combined.values()), DroneAssembly.buildOf(drone));
        if (sanitized.equals(FlightTune.EMPTY)) {
            drone.remove(CoreComponents.FLIGHT_TUNE.get());
        } else {
            drone.set(CoreComponents.FLIGHT_TUNE.get(), sanitized);
        }
    }

    private static void storeOrder(ItemStack drone, @Nullable PaintOrder order) {
        if (order == null) {
            drone.remove(FlashComponents.ORDER.get());
        } else {
            drone.set(FlashComponents.ORDER.get(), order);
        }
    }

    public static int tint(ItemStack stick, int layer) {
        Optional<FlashSetup> setup = setup(stick);
        if (layer == 1) {
            return setup.isPresent() ? LED_FULL : LED_EMPTY;
        }
        if (layer >= 2 && layer < 2 + STRIPES) {
            List<Integer> colors = setup.map(s -> stripeColors(s.paint())).orElse(List.of());
            return layer - 2 < colors.size() ? colors.get(layer - 2) : STRIPE_EMPTY;
        }
        return -1;
    }

    public static List<Integer> stripeColors(DronePaint paint) {
        Map<Integer, Integer> counts = new LinkedHashMap<>();
        for (PaintSlot slot : PaintSlot.values()) {
            paint.color(slot).ifPresent(color -> counts.merge(color, 1, Integer::sum));
        }
        return counts.entrySet().stream().sorted(Map.Entry.<Integer, Integer>comparingByValue(Comparator.reverseOrder()))
                .limit(STRIPES).map(Map.Entry::getKey).toList();
    }

    public static void stickLines(ItemStack stick, Consumer<Component> out) {
        Optional<FlashSetup> found = setup(stick);
        if (found.isEmpty()) {
            out.accept(Component.translatable(KEY + "empty").withStyle(ChatFormatting.GRAY));
            out.accept(Component.translatable(KEY + "usage").withStyle(ChatFormatting.DARK_GRAY));
            return;
        }
        FlashSetup setup = found.get();
        out.accept(Component.translatable(KEY + "setup", setup.name()).withStyle(ChatFormatting.GREEN));
        out.accept(Component.translatable(KEY + "frame", frameName(setup.frame())).withStyle(ChatFormatting.GRAY));
        out.accept(Component.translatable(KEY + "tune", setup.tune().values().size()).withStyle(ChatFormatting.GRAY));
        Map<String, Integer> dyes = PaintOrders.lineDyes(setup.paint());
        if (setup.paint().isDefault()) {
            out.accept(Component.translatable(KEY + "no_paint").withStyle(ChatFormatting.GRAY));
        } else if (!dyes.isEmpty()) {
            List<Component> names = new ArrayList<>();
            for (String dye : dyes.keySet()) {
                names.add(dyeName(dye));
            }
            out.accept(Component.translatable(KEY + "deployers", join(names)).withStyle(ChatFormatting.AQUA));
            out.accept(Component.translatable(KEY + "per_drone", counts(dyes)).withStyle(ChatFormatting.GRAY));
        }
        out.accept(Component.translatable(KEY + "usage").withStyle(ChatFormatting.DARK_GRAY));
    }

    public static void droneLines(ItemStack drone, Consumer<Component> out) {
        PaintOrder order = drone.get(FlashComponents.ORDER.get());
        if (order == null) {
            return;
        }
        out.accept(Component.translatable(KEY + "order", order.done(), order.total()).withStyle(ChatFormatting.AQUA));
        out.accept(Component.translatable(KEY + "missing", counts(PaintOrders.needs(order))).withStyle(ChatFormatting.GRAY));
    }

    public static Component dyeName(String dye) {
        return Component.translatable("color.minecraft." + dye);
    }

    public static Component frameName(ResourceLocation frame) {
        ItemStack part = PropwashApi.partItems().stack(frame);
        return part.isEmpty() ? Component.literal(frame.toString()) : part.getHoverName();
    }

    public static Component counts(Map<String, Integer> dyes) {
        List<Component> parts = new ArrayList<>();
        for (Map.Entry<String, Integer> entry : dyes.entrySet()) {
            parts.add(Component.translatable(KEY + "count", entry.getValue(), dyeName(entry.getKey())));
        }
        return join(parts);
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

    static void onPayload(FlashStickC2S payload, ServerPayloadContext context) {
        ServerPlayer player = context.player();
        if (!(player.containerMenu instanceof DroneWorkbenchMenu menu) || menu.containerId != payload.containerId() || !menu.stillValid(player)) {
            return;
        }
        player.displayClientMessage(workbench(player, menu, payload.action(), payload.paint()), true);
        player.connection.send(new ClientboundContainerSetSlotPacket(ClientboundContainerSetSlotPacket.PLAYER_INVENTORY, 0, Inventory.SLOT_OFFHAND,
                player.getOffhandItem().copy()));
    }

    public static Component workbench(Player player, DroneWorkbenchMenu menu, FlashStickC2S.Action action, DronePaint pasted) {
        ItemStack stick = player.getOffhandItem();
        if (!isStick(stick)) {
            return Component.translatable(KEY + "no_stick");
        }
        if (action == FlashStickC2S.Action.PASTE) {
            Optional<FlashSetup> setup = setup(stick);
            if (setup.isEmpty()) {
                return Component.translatable(KEY + "no_setup");
            }
            stick.set(FlashComponents.SETUP.get(), setup.get().withPaint(pasted));
            return Component.translatable(KEY + "pasted");
        }
        ItemStack drone = menu.resultPreview();
        if (drone.isEmpty() || !DroneAssembly.isDrone(drone)) {
            return Component.translatable(KEY + "no_drone");
        }
        if (action == FlashStickC2S.Action.SAVE) {
            FlashSetup setup = capture(drone);
            stick.set(FlashComponents.SETUP.get(), setup);
            return Component.translatable(KEY + "saved", setup.name());
        }
        Optional<FlashSetup> setup = setup(stick);
        if (setup.isEmpty()) {
            return Component.translatable(KEY + "no_setup");
        }
        if (!matches(setup.get(), drone)) {
            return Component.translatable(KEY + "wrong_frame", frameName(setup.get().frame()));
        }
        PaintService.Result painted = menu.applyPaint(player, setup.get().paint());
        if (painted == PaintService.Result.MISSING_DYES) {
            return Component.translatable(KEY + "missing_dyes");
        }
        menu.setPendingTune(new DroneWorkbenchMenu.PendingTune(new TuneSpec(setup.get().tune().values()), EnumSet.allOf(TuneGroup.class)));
        return Component.translatable(KEY + "loaded");
    }
}
