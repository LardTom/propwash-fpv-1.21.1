package de.lardtom.propwash.dev.client;

import com.mojang.blaze3d.platform.NativeImage;
import de.lardtom.propwash.bp.content.ComboGoggles;
import de.lardtom.propwash.bp.content.line.DroneLine;
import de.lardtom.propwash.content.DroneAssembly;
import de.lardtom.propwash.dev.SelfTest;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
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

public final class DroneLineSelfTests {
    private static final String LINE = "de.lardtom.propwash.dev.loader.CreateDroneLineCheck";
    private static final List<String> STAGES = List.of("Bau 3/5", "fertig");
    private static final int SETTLE = 16;
    private static final int LIMIT = 2300;
    private static final float YAW = 180.0F;
    private static final float PITCH = 34.0F;

    private DroneLineSelfTests() {
    }

    public static void register() {
        SelfTest.step("inhalte: Drohnen-Linie (Create) – Rahmen, Teile-, Zubehör-, Flash- und Farb-Einsetzer, Tooltip am Werkstück, Fotos halb gebaut "
                + "und fertig; ohne Create übersprungen", 2400, DroneLineSelfTests::line);
    }

    @SuppressWarnings("unchecked")
    private static SelfTest.StepResult line(SelfTest.StepContext ctx) {
        Minecraft mc = Minecraft.getInstance();
        MinecraftServer server = ctx.server();
        if (mc.player == null || mc.level == null || server == null) {
            return SelfTest.StepResult.fail("keine Welt oder kein integrierter Server");
        }
        if (!ComboGoggles.createLoaded()) {
            ctx.log("ohne Create: keine Drohnen-Linie");
            return SelfTest.StepResult.pass();
        }
        Map<String, Object> state = ctx.state();
        if (!state.containsKey("base")) {
            call("reset");
            BlockPos base = mc.player.blockPosition().offset(6, 1, -22);
            state.put("base", base);
            state.put("home", mc.player.position());
            state.put("outcome", new AtomicReference<String>());
            state.put("frozen", new AtomicReference<>(""));
            state.put("photos", new ArrayList<String>());
            server.execute(() -> {
                ServerPlayer player = server.getPlayerList().getPlayers().get(0);
                player.getAbilities().flying = true;
                player.onUpdateAbilities();
                Vec3 eye = Vec3.atLowerCornerOf(base).add(4.5, 2.6, 5.5);
                player.teleportTo(player.serverLevel(), eye.x, eye.y, eye.z, YAW, PITCH);
            });
            return SelfTest.StepResult.pending();
        }
        AtomicReference<String> outcome = (AtomicReference<String>) state.get("outcome");
        AtomicReference<String> frozen = (AtomicReference<String>) state.get("frozen");
        List<String> photos = (List<String>) state.get("photos");
        BlockPos base = (BlockPos) state.get("base");
        mc.options.hideGui = true;
        mc.options.setCameraType(CameraType.FIRST_PERSON);
        mc.player.setYRot(YAW);
        mc.player.yRotO = YAW;
        float look = state.get("pitch") instanceof Float stored ? stored : PITCH;
        mc.player.setXRot(look);
        mc.player.xRotO = look;
        String wanted = photos.size() < STAGES.size() ? STAGES.get(photos.size()) : "";
        if (!wanted.isEmpty() && wanted.equals(frozen.get())) {
            if (!state.containsKey("frozen-at")) {
                int at = Math.max((int) call("workpieceAt"), 0);
                boolean half = wanted.startsWith("Bau");
                Vec3 eye = Vec3.atLowerCornerOf(base).add(at + 0.5, half ? 2.2 : 2.3, half ? 2.0 : 2.6);
                float pitch = half ? 44.0F : 38.0F;
                state.put("pitch", pitch);
                server.execute(() -> server.getPlayerList().getPlayers().get(0).teleportTo(server.overworld(), eye.x, eye.y, eye.z, YAW, pitch));
                state.put("frozen-at", ctx.tick());
                if (wanted.startsWith("Bau")) {
                    String problem = tooltip(mc, (ItemStack) call("seen"));
                    if (problem != null) {
                        cleanup(mc, server, state);
                        return SelfTest.StepResult.fail(problem);
                    }
                }
            }
            if (ctx.tick() - (int) state.get("frozen-at") < SETTLE) {
                return SelfTest.StepResult.pending();
            }
            photos.add(photo(mc, "s10-linie-" + (photos.size() + 1)));
            state.remove("frozen-at");
            server.execute(() -> server.tickRateManager().setFrozen(false));
            return SelfTest.StepResult.pending();
        }
        String done = outcome.get();
        if (done != null) {
            cleanup(mc, server, state);
            if (!done.isEmpty()) {
                return SelfTest.StepResult.fail("Drohnen-Linie: " + done);
            }
            ItemStack made = (ItemStack) call("drone");
            ctx.log("Linie: " + call("summary") + "; Fotos " + photos);
            return SelfTest.StepResult.check(photos.size() == STAGES.size() && made != null && DroneAssembly.isDrone(made),
                    "Fotos " + photos + ", Drohne " + made);
        }
        if (ctx.tick() > LIMIT) {
            cleanup(mc, server, state);
            return SelfTest.StepResult.fail("Drohnen-Linie ohne Ende, Stufe " + call("stage") + ", Fotos " + photos);
        }
        server.execute(() -> {
            if (outcome.get() != null) {
                return;
            }
            String stage;
            try {
                String out = (String) call("tick", server, base, false);
                if (out != null) {
                    outcome.set(out);
                    return;
                }
                stage = (String) call("stage");
            } catch (IllegalStateException e) {
                outcome.set(e.getMessage());
                return;
            }
            boolean inGap = !wanted.startsWith("Bau") || (int) call("workpieceAt") == (int) call("gap");
            if (!wanted.isEmpty() && wanted.equals(stage) && !wanted.equals(frozen.get()) && inGap) {
                server.tickRateManager().setFrozen(true);
                frozen.set(wanted);
            }
        });
        return SelfTest.StepResult.pending();
    }

    private static String tooltip(Minecraft mc, ItemStack workpiece) {
        if (workpiece == null || !DroneLine.isWorkpiece(workpiece)) {
            return "kein Werkstück auf dem Band: " + workpiece;
        }
        List<Component> lines = workpiece.getTooltipLines(Item.TooltipContext.of(mc.level), mc.player, TooltipFlag.NORMAL);
        String progress = Component.translatable(DroneLine.KEY + "progress", 3, 5).getString();
        boolean hasProgress = lines.stream().anyMatch(line -> line.getString().equals(progress));
        String missing = Component.translatable(DroneLine.KEY + "missing", "").getString();
        boolean hasMissing = lines.stream().anyMatch(line -> line.getString().startsWith(missing) && line.getString().length() > missing.length());
        return hasProgress && hasMissing && workpiece.isBarVisible() ? null
                : "Tooltip am Werkstück: " + lines.stream().map(Component::getString).toList() + ", Balken " + workpiece.isBarVisible();
    }

    private static void cleanup(Minecraft mc, MinecraftServer server, Map<String, Object> state) {
        mc.options.hideGui = false;
        Vec3 home = (Vec3) state.get("home");
        server.execute(() -> {
            server.tickRateManager().setFrozen(false);
            ServerPlayer player = server.getPlayerList().getPlayers().get(0);
            player.getAbilities().flying = false;
            player.onUpdateAbilities();
            if (home != null) {
                player.teleportTo(player.serverLevel(), home.x, home.y, home.z, 0.0F, 0.0F);
            }
            if (state.get("base") instanceof BlockPos base) {
                ServerLevel level = player.serverLevel();
                for (int cx = (base.getX() - 3) >> 4; cx <= (base.getX() + 17) >> 4; cx++) {
                    for (int cz = (base.getZ() - 3) >> 4; cz <= (base.getZ() + 6) >> 4; cz++) {
                        level.setChunkForced(cx, cz, false);
                    }
                }
            }
        });
    }

    private static Object call(String name, Object... args) {
        try {
            for (Method method : Class.forName(LINE).getMethods()) {
                if (method.getName().equals(name) && method.getParameterCount() == args.length) {
                    return method.invoke(null, args);
                }
            }
            throw new IllegalStateException(LINE + "." + name + " fehlt");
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
