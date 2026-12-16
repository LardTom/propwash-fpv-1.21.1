package de.lardtom.propwash.dev;

import de.lardtom.propwash.bp.content.flash.FlashSetup;
import de.lardtom.propwash.bp.content.flash.FlashStickC2S;
import de.lardtom.propwash.bp.content.flash.FlashSticks;
import de.lardtom.propwash.bp.content.flash.PaintOrders;
import de.lardtom.propwash.build.DroneBuild;
import de.lardtom.propwash.build.DronePaint;
import de.lardtom.propwash.build.PaintCost;
import de.lardtom.propwash.build.PaintSlot;
import de.lardtom.propwash.build.PaintSwatch;
import de.lardtom.propwash.content.DroneAssembly;
import de.lardtom.propwash.content.DroneWorkbenchMenu;
import de.lardtom.propwash.content.paint.PaintItems;
import de.lardtom.propwash.core.CoreComponents;
import de.lardtom.propwash.core.FlightTune;
import de.lardtom.propwash.drone.TuneMapping;
import de.lardtom.propwash.sim.AirframeSpec;
import de.lardtom.propwash.video.VtxSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

public final class FlashStickCheck {
    public static final int CUSTOM_RED = 0xC23A2E;
    public static final DronePaint PLAN = DronePaint.DEFAULT
            .with(PaintSlot.FRAME, PaintSwatch.RED.rgb())
            .with(PaintSlot.TPU, PaintSwatch.RED.rgb())
            .with(PaintSlot.MOTORS, PaintSwatch.BLACK.rgb())
            .withAllProps(PaintSwatch.WHITE.rgb())
            .with(PaintSlot.CAMERA, CUSTOM_RED);
    private static @Nullable ItemStack template;
    private static @Nullable ItemStack stick;
    private static final List<String> notes = new ArrayList<>();

    private FlashStickCheck() {
    }

    public static boolean available() {
        return BuiltInRegistries.ITEM.containsKey(FlashSticks.ID);
    }

    public static ItemStack template() {
        return template == null ? ItemStack.EMPTY : template.copy();
    }

    public static ItemStack stick() {
        return stick == null ? ItemStack.EMPTY : stick.copy();
    }

    public static String summary() {
        return String.join("; ", notes);
    }

    public static ItemStack tunedWhoop() {
        ItemStack drone = DroneAssembly.preset(DroneBuild.WHOOP);
        Map<String, Float> defaults = TuneMapping.defaults(AirframeSpec.of(DroneBuild.WHOOP));
        Map<String, Float> tune = new TreeMap<>();
        int rates = 0;
        for (Map.Entry<String, Float> entry : defaults.entrySet()) {
            if (entry.getKey().startsWith("rates.") && !entry.getKey().equals("rates.type") && rates < 3 && entry.getValue() > 0.0F) {
                tune.put(entry.getKey(), entry.getValue() * 1.2F);
                rates++;
            }
        }
        tune.putAll(VtxSettings.with(Map.of(), 5, true));
        FlashSticks.applyTune(drone, new FlightTune(tune));
        PaintItems.store(drone, PLAN);
        return drone;
    }

    public static @Nullable String run(MinecraftServer server, BlockPos at) {
        notes.clear();
        if (!available()) {
            notes.add("ohne Create kein Flash-Stick");
            return null;
        }
        ServerLevel level = server.overworld();
        ItemStack vorlage = tunedWhoop();
        FlightTune tune = vorlage.get(CoreComponents.FLIGHT_TUNE.get());
        if (tune == null || tune.values().size() < 3 || PaintItems.paint(vorlage).count() != PLAN.count()) {
            return "Vorlage ohne Einstellungen oder Lackierung: " + vorlage.getComponentsPatch();
        }
        ServerPlayer player = TestPilots.join(server, level, "PropwashFlash", Vec3.atCenterOf(at));
        try {
            DroneWorkbenchMenu menu = new DroneWorkbenchMenu(1, player.getInventory(), ContainerLevelAccess.create(level, at));
            ItemStack empty = new ItemStack(BuiltInRegistries.ITEM.get(FlashSticks.ID));
            player.setItemSlot(EquipmentSlot.OFFHAND, empty);
            String noDrone = FlashSticks.workbench(player, menu, FlashStickC2S.Action.SAVE, DronePaint.DEFAULT).getString();
            if (FlashSticks.setup(player.getOffhandItem()).isPresent()) {
                return "leere Werkbank beschreibt den Stick (" + noDrone + ")";
            }
            menu.getSlot(DroneWorkbenchMenu.SALVAGE_SLOT).set(vorlage.copy());
            ItemStack preview = menu.resultPreview();
            if (!tune.equals(preview.get(CoreComponents.FLIGHT_TUNE.get())) || !PLAN.equals(PaintItems.paint(preview))) {
                return "Werkbank zeigt die Vorlage nicht: " + preview.getComponentsPatch();
            }
            FlashSticks.workbench(player, menu, FlashStickC2S.Action.SAVE, DronePaint.DEFAULT);
            Optional<FlashSetup> setup = FlashSticks.setup(player.getOffhandItem());
            if (setup.isEmpty() || !setup.get().tune().equals(tune) || !setup.get().paint().equals(PLAN)
                    || !setup.get().frame().equals(FlashSticks.frame(vorlage))) {
                return "Stick nach „Auf Stick speichern“: " + setup;
            }
            stick = player.getOffhandItem().copy();
            template = vorlage.copy();
            notes.add("Werkbank: „Auf Stick speichern“ mit " + tune.values().size() + " Einstellungen und " + PLAN.count() + " Lack-Plätzen, Rahmen "
                    + setup.get().frame());
            String loaded = load(server, level, player, at, setup.get());
            if (loaded != null) {
                return loaded;
            }
            String wrong = wrongFrame(level, player, at);
            if (wrong != null) {
                return wrong;
            }
            DronePaint pasted = DronePaint.DEFAULT.with(PaintSlot.FRAME, PaintSwatch.BLUE.rgb());
            ItemStack copy = player.getOffhandItem().copy();
            FlashSticks.workbench(player, menu, FlashStickC2S.Action.PASTE, pasted);
            if (!FlashSticks.setup(player.getOffhandItem()).map(FlashSetup::paint).equals(Optional.of(pasted))) {
                return "Lack-Code nicht auf den Stick gelegt";
            }
            player.setItemSlot(EquipmentSlot.OFFHAND, copy);
            notes.add("Lack-Code auf den Stick: Plan ersetzt, Einstellungen bleiben");
            return null;
        } finally {
            TestPilots.leave(player);
        }
    }

    private static @Nullable String load(MinecraftServer server, ServerLevel level, ServerPlayer player, BlockPos at, FlashSetup setup) {
        DroneWorkbenchMenu menu = new DroneWorkbenchMenu(2, player.getInventory(), ContainerLevelAccess.create(level, at));
        menu.getSlot(DroneWorkbenchMenu.SALVAGE_SLOT).set(DroneAssembly.preset(DroneBuild.WHOOP));
        PaintCost cost = PaintCost.of(PaintItems.paint(menu.resultPreview()), PLAN);
        String missing = FlashSticks.workbench(player, menu, FlashStickC2S.Action.LOAD, DronePaint.DEFAULT).getString();
        if (!PaintItems.paint(menu.frame()).isDefault()) {
            return "„Vom Stick laden“ ohne Farbstoff lackiert trotzdem";
        }
        Map<String, Integer> dyes = PaintOrders.lineDyes(PLAN);
        for (Map.Entry<String, Integer> entry : dyes.entrySet()) {
            ResourceLocation id = ResourceLocation.withDefaultNamespace(entry.getKey() + "_dye");
            player.getInventory().add(new ItemStack(BuiltInRegistries.ITEM.get(id), entry.getValue()));
        }
        FlashSticks.workbench(player, menu, FlashStickC2S.Action.LOAD, DronePaint.DEFAULT);
        ItemStack preview = menu.resultPreview();
        int left = 0;
        for (ItemStack stack : player.getInventory().items) {
            if (FlashSticks.dye(stack).isPresent()) {
                left += stack.getCount();
            }
        }
        if (!PLAN.equals(PaintItems.paint(preview)) || !setup.tune().equals(preview.get(CoreComponents.FLIGHT_TUNE.get())) || left != 0) {
            return "„Vom Stick laden“: Lack " + PaintItems.paint(preview) + ", Einstellungen " + preview.get(CoreComponents.FLIGHT_TUNE.get())
                    + ", übrige Farbstoffe " + left;
        }
        Map<String, Integer> expected = new LinkedHashMap<>(cost.dyes());
        notes.add("„Vom Stick laden“: ohne Farbstoff „" + missing + "“, mit Farbstoff Lack und Einstellungen wie die Vorlage, verbraucht "
                + cost.total() + " Farbstoffe (Werkbank " + expected + ", eigener Farbton " + cost.custom().size() + "×)");
        return null;
    }

    private static @Nullable String wrongFrame(ServerLevel level, ServerPlayer player, BlockPos at) {
        DroneWorkbenchMenu menu = new DroneWorkbenchMenu(3, player.getInventory(), ContainerLevelAccess.create(level, at));
        menu.getSlot(DroneWorkbenchMenu.SALVAGE_SLOT).set(DroneAssembly.preset(DroneBuild.RACER));
        String message = FlashSticks.workbench(player, menu, FlashStickC2S.Action.LOAD, DronePaint.DEFAULT).getString();
        if (menu.pendingTune().isPresent() || !PaintItems.paint(menu.frame()).isDefault()) {
            return "„Vom Stick laden“ auf einen Racer ändert ihn: " + message;
        }
        notes.add("„Vom Stick laden“ auf einen Racer: abgelehnt („" + message + "“)");
        return null;
    }
}
