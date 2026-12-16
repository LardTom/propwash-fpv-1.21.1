package de.lardtom.propwash.dev.client;

import com.mojang.blaze3d.platform.NativeImage;
import de.lardtom.propwash.bp.content.flash.FlashComponents;
import de.lardtom.propwash.bp.content.flash.FlashSetup;
import de.lardtom.propwash.bp.content.flash.FlashSticks;
import de.lardtom.propwash.build.DroneBuild;
import de.lardtom.propwash.build.DronePaint;
import de.lardtom.propwash.content.ContentBlocks;
import de.lardtom.propwash.content.DroneAssembly;
import de.lardtom.propwash.content.DroneWorkbenchMenu;
import de.lardtom.propwash.content.client.DroneWorkbenchScreen;
import de.lardtom.propwash.content.paint.PaintItems;
import de.lardtom.propwash.dev.FlashStickCheck;
import de.lardtom.propwash.dev.SelfTest;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.color.item.ItemColors;
import net.minecraft.client.gui.components.Button;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

public final class FlashLineSelfTests {
    private static final String LINE = "de.lardtom.propwash.dev.loader.CreateFlashLineCheck";
    private static final String CLIENT = "de.lardtom.propwash.neoforge.bp.content.FlashStickClient";
    private static final List<String> STAGES = List.of("vorher", "grundiert", "halb", "fertig");
    private static final int SETTLE = 16;
    private static final float YAW = 180.0F;
    private static final float PITCH = 38.0F;

    private FlashLineSelfTests() {
    }

    public static void register() {
        SelfTest.step("inhalte: Flash-Stick (Create) – Icon, Tooltips, Werkbank-Knöpfe, Linie mit Flash- und Farb-Einsetzern, Fotos vorher, grundiert, halb, "
                + "fertig; ohne Create übersprungen", 2400, FlashLineSelfTests::flash);
    }

    private static SelfTest.StepResult flash(SelfTest.StepContext ctx) {
        Minecraft mc = Minecraft.getInstance();
        MinecraftServer server = ctx.server();
        if (mc.player == null || mc.level == null || server == null) {
            return SelfTest.StepResult.fail("keine Welt oder kein integrierter Server");
        }
        Map<String, Object> state = ctx.state();
        if (!FlashStickCheck.available()) {
            ctx.log("ohne Create: kein Flash-Stick registriert");
            return SelfTest.StepResult.pass();
        }
        try {
            if (!state.containsKey("items")) {
                String problem = items(mc);
                if (problem != null) {
                    return SelfTest.StepResult.fail(problem);
                }
                state.put("items", true);
                ctx.log("Icon, Tints und Tooltips von Stick und Drohne mit Auftrag");
                state.put("home", mc.player.position());
                state.put("bench", mc.player.blockPosition().offset(0, 0, 2));
                server.execute(() -> server.getPlayerList().getPlayers().get(0)
                        .setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(BuiltInRegistries.ITEM.get(FlashSticks.ID))));
                state.put("stick-at", ctx.tick());
                return SelfTest.StepResult.pending();
            }
            if (!state.containsKey("bench-at")) {
                if (!FlashSticks.isStick(mc.player.getOffhandItem())) {
                    return ctx.tick() - (int) state.get("stick-at") < 100 ? SelfTest.StepResult.pending() : fail(mc, server, state, "Stick kommt nicht in die Nebenhand");
                }
                BlockPos bench = (BlockPos) state.get("bench");
                server.execute(() -> openBench(server, bench));
                state.put("bench-at", ctx.tick());
                return SelfTest.StepResult.pending();
            }
            if (!state.containsKey("saved")) {
                return bench(ctx, mc, server, state);
            }
            return line(ctx, mc, server, state);
        } catch (IllegalStateException e) {
            cleanup(mc, server, state);
            return SelfTest.StepResult.fail(e.getMessage());
        }
    }

    private static String items(Minecraft mc) {
        ItemStack empty = new ItemStack(BuiltInRegistries.ITEM.get(FlashSticks.ID));
        ItemStack written = empty.copy();
        written.set(FlashComponents.SETUP.get(), FlashSticks.capture(FlashStickCheck.tunedWhoop()));
        if (mc.getItemRenderer().getModel(empty, mc.level, mc.player, 0) == mc.getModelManager().getMissingModel()) {
            return "Flash-Stick ohne Modell";
        }
        ItemColors colors;
        try {
            colors = (ItemColors) Minecraft.class.getMethod("getItemColors").invoke(mc);
        } catch (ReflectiveOperationException e) {
            return "Item-Farben nicht lesbar: " + e;
        }
        int ledEmpty = colors.getColor(empty, 1);
        int ledFull = colors.getColor(written, 1);
        int stripe = colors.getColor(written, 2);
        if ((ledEmpty & 0xFFFFFF) != FlashSticks.LED_EMPTY || (ledFull & 0xFFFFFF) != FlashSticks.LED_FULL || (stripe >>> 24) != 0xFF
                || (stripe & 0xFFFFFF) != FlashSticks.stripeColors(FlashStickCheck.PLAN).get(0)) {
            return String.format("Tints: LED leer %08x, LED beschrieben %08x, Streifen %08x", ledEmpty, ledFull, stripe);
        }
        List<String> lines = lines(mc, written);
        String deployers = Component.translatable(FlashSticks.KEY + "deployers", "").getString().strip();
        if (lines.stream().noneMatch(line -> line.startsWith(deployers)) || lines.stream().noneMatch(line -> line.contains("×"))) {
            return "Tooltip am Stick ohne Farb-Einsetzer: " + lines;
        }
        ItemStack ordered = FlashSticks.flash(DroneAssembly.preset(DroneBuild.WHOOP), FlashSticks.setup(written).orElseThrow()).orElseThrow();
        String order = Component.translatable(FlashSticks.KEY + "order", 0, FlashStickCheck.PLAN.count()).getString();
        List<String> droneLines = lines(mc, ordered);
        if (!droneLines.contains(order)) {
            return "Tooltip an der Drohne ohne „" + order + "“: " + droneLines;
        }
        return null;
    }

    private static List<String> lines(Minecraft mc, ItemStack stack) {
        List<String> out = new ArrayList<>();
        for (Component line : stack.getTooltipLines(Item.TooltipContext.of(mc.level), mc.player, TooltipFlag.NORMAL)) {
            out.add(line.getString());
        }
        return out;
    }

    private static void openBench(MinecraftServer server, BlockPos pos) {
        ServerPlayer player = server.getPlayerList().getPlayers().get(0);
        ServerLevel level = player.serverLevel();
        level.setBlockAndUpdate(pos, ContentBlocks.DRONE_WORKBENCH.block().get().defaultBlockState());
        player.openMenu(level.getBlockState(pos).getMenuProvider(level, pos));
        if (player.containerMenu instanceof DroneWorkbenchMenu menu) {
            menu.getSlot(DroneWorkbenchMenu.SALVAGE_SLOT).set(FlashStickCheck.tunedWhoop());
            menu.broadcastChanges();
        }
    }

    @SuppressWarnings("unchecked")
    private static SelfTest.StepResult bench(SelfTest.StepContext ctx, Minecraft mc, MinecraftServer server, Map<String, Object> state) {
        if (!(mc.screen instanceof DroneWorkbenchScreen screen) || screen.getMenu().resultPreview().isEmpty()) {
            return ctx.tick() - (int) state.get("bench-at") < 200 ? SelfTest.StepResult.pending() : fail(mc, server, state, "Werkbank öffnet nicht mit Drohne");
        }
        List<Button> buttons = (List<Button>) call(CLIENT, "buttons");
        if (!state.containsKey("pressed")) {
            if (buttons.size() != 3 || !buttons.get(0).visible || !buttons.get(0).active || buttons.get(1).active) {
                return ctx.tick() - (int) state.get("bench-at") < 200 ? SelfTest.StepResult.pending()
                        : fail(mc, server, state, "Werkbank-Knöpfe: " + buttons.size() + ", sichtbar/aktiv falsch");
            }
            buttons.get(0).onPress();
            state.put("pressed", ctx.tick());
            return SelfTest.StepResult.pending();
        }
        FlashSetup setup = FlashSticks.setup(mc.player.getOffhandItem()).orElse(null);
        if (setup == null || !buttons.get(1).active) {
            return ctx.tick() - (int) state.get("pressed") < 100 ? SelfTest.StepResult.pending()
                    : fail(mc, server, state, "„Auf Stick speichern“ kommt nicht am Stick an");
        }
        if (!setup.paint().equals(FlashStickCheck.PLAN)) {
            return fail(mc, server, state, "Stick nach dem Knopf mit Plan " + setup.paint());
        }
        ctx.log("Werkbank: Knöpfe sichtbar, „Auf Stick speichern“ beschreibt den Stick in der Nebenhand (" + setup.tune().values().size()
                + " Einstellungen, " + setup.paint().count() + " Lack-Plätze), „Vom Stick laden“ danach aktiv");
        state.put("saved", mc.player.getOffhandItem().copy());
        mc.player.closeContainer();
        AtomicReference<String> outcome = new AtomicReference<>();
        AtomicReference<String> frozen = new AtomicReference<>("");
        state.put("outcome", outcome);
        state.put("frozen", frozen);
        state.put("photos", new ArrayList<String>());
        call(LINE, "reset");
        BlockPos base = mc.player.blockPosition().offset(6, 1, -10);
        BlockPos bench = (BlockPos) state.get("bench");
        state.put("base", base);
        server.execute(() -> {
            ServerPlayer player = server.getPlayerList().getPlayers().get(0);
            player.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
            player.serverLevel().setBlockAndUpdate(bench, Blocks.AIR.defaultBlockState());
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
            Vec3 eye = Vec3.atLowerCornerOf(base).add(2.5, 2.4, 5.2);
            player.teleportTo(player.serverLevel(), eye.x, eye.y, eye.z, YAW, PITCH);
        });
        return SelfTest.StepResult.pending();
    }

    @SuppressWarnings("unchecked")
    private static SelfTest.StepResult line(SelfTest.StepContext ctx, Minecraft mc, MinecraftServer server, Map<String, Object> state) {
        AtomicReference<String> outcome = (AtomicReference<String>) state.get("outcome");
        AtomicReference<String> frozen = (AtomicReference<String>) state.get("frozen");
        List<String> photos = (List<String>) state.get("photos");
        BlockPos base = (BlockPos) state.get("base");
        ItemStack stick = (ItemStack) state.get("saved");
        mc.options.hideGui = true;
        mc.options.setCameraType(CameraType.FIRST_PERSON);
        mc.player.setYRot(YAW);
        mc.player.yRotO = YAW;
        mc.player.setXRot(PITCH);
        mc.player.xRotO = PITCH;
        String wanted = photos.size() < STAGES.size() ? STAGES.get(photos.size()) : "";
        if (!wanted.isEmpty() && wanted.equals(frozen.get())) {
            if (!state.containsKey("frozen-at")) {
                int at = Math.max((int) call(LINE, "droneAt"), 0);
                Vec3 eye = Vec3.atLowerCornerOf(base).add("vorher".equals(wanted) ? 1.0 : at + 0.5, 1.45, 2.0);
                server.execute(() -> server.getPlayerList().getPlayers().get(0).teleportTo(server.overworld(), eye.x, eye.y, eye.z, YAW, PITCH));
                state.put("frozen-at", ctx.tick());
            }
            int since = ctx.tick() - (int) state.get("frozen-at");
            if (since < SETTLE) {
                return SelfTest.StepResult.pending();
            }
            photos.add(photo(mc, "s9-flash-" + wanted));
            state.remove("frozen-at");
            server.execute(() -> server.tickRateManager().setFrozen(false));
            return SelfTest.StepResult.pending();
        }
        String done = outcome.get();
        if (done != null) {
            cleanup(mc, server, state);
            if (!done.isEmpty()) {
                return SelfTest.StepResult.fail("Flash-Linie: " + done);
            }
            if (photos.size() != STAGES.size()) {
                return SelfTest.StepResult.fail("nur " + photos.size() + " Fotos: " + photos);
            }
            ItemStack made = ((ItemStack) call(LINE, "drone")).copy();
            ctx.log("Linie: " + call(LINE, "summary") + "; Fotos " + photos);
            DronePaint paint = PaintItems.paint(made);
            return SelfTest.StepResult.check(paint.equals(FlashStickCheck.PLAN) && !made.has(FlashComponents.ORDER.get()),
                    "Drohne am Ende mit Lack " + paint);
        }
        if (ctx.tick() > 2300) {
            cleanup(mc, server, state);
            return SelfTest.StepResult.fail("Flash-Linie ohne Ende, Stufe " + call(LINE, "stage") + ", Fotos " + photos);
        }
        server.execute(() -> {
            if (outcome.get() != null) {
                return;
            }
            String stage;
            try {
                ItemStack whoop = DroneAssembly.preset(DroneBuild.WHOOP);
                String out = (String) call(LINE, "tick", server, base, whoop, FlashStickCheck.tunedWhoop(), stick, false);
                if (out != null) {
                    outcome.set(out);
                    return;
                }
                stage = (String) call(LINE, "stage");
            } catch (IllegalStateException e) {
                outcome.set(e.getMessage());
                return;
            }
            if (!wanted.isEmpty() && wanted.equals(stage) && !wanted.equals(frozen.get())) {
                server.tickRateManager().setFrozen(true);
                frozen.set(stage);
            }
        });
        return SelfTest.StepResult.pending();
    }

    private static SelfTest.StepResult fail(Minecraft mc, MinecraftServer server, Map<String, Object> state, String message) {
        cleanup(mc, server, state);
        return SelfTest.StepResult.fail(message);
    }

    private static void cleanup(Minecraft mc, MinecraftServer server, Map<String, Object> state) {
        mc.options.hideGui = false;
        if (mc.screen instanceof DroneWorkbenchScreen && mc.player != null) {
            mc.player.closeContainer();
        }
        Vec3 home = (Vec3) state.get("home");
        server.execute(() -> {
            server.tickRateManager().setFrozen(false);
            ServerPlayer player = server.getPlayerList().getPlayers().get(0);
            player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
            player.getAbilities().flying = false;
            player.onUpdateAbilities();
            if (home != null) {
                player.teleportTo(player.serverLevel(), home.x, home.y, home.z, 0.0F, 0.0F);
            }
            if (state.get("base") instanceof BlockPos base) {
                ServerLevel level = player.serverLevel();
                for (int cx = (base.getX() - 3) >> 4; cx <= (base.getX() + 13) >> 4; cx++) {
                    for (int cz = (base.getZ() - 3) >> 4; cz <= (base.getZ() + 6) >> 4; cz++) {
                        level.setChunkForced(cx, cz, false);
                    }
                }
            }
        });
    }

    private static Object call(String type, String name, Object... args) {
        try {
            for (Method method : Class.forName(type).getMethods()) {
                if (method.getName().equals(name) && method.getParameterCount() == args.length) {
                    return method.invoke(null, args);
                }
            }
            throw new IllegalStateException(type + "." + name + " fehlt");
        } catch (InvocationTargetException e) {
            throw new IllegalStateException(name + ": " + e.getCause(), e.getCause());
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(name + ": " + e, e);
        }
    }

    private static String photo(Minecraft mc, String name) {
        Path out = mc.gameDirectory.toPath().resolve("screenshots/" + name + ".png");
        try (NativeImage image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            Files.createDirectories(out.getParent());
            image.writeToFile(out);
            return out.getFileName().toString();
        } catch (IOException e) {
            throw new IllegalStateException("Bildschirmfoto " + out + " nicht geschrieben", e);
        }
    }
}
