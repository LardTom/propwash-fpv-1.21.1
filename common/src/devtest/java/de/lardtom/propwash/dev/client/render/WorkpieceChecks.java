package de.lardtom.propwash.dev.client.render;

import com.mojang.blaze3d.platform.NativeImage;
import de.lardtom.propwash.bp.content.ComboGoggles;
import de.lardtom.propwash.bp.content.line.DroneLine;
import de.lardtom.propwash.bp.render.item.ItemPlacement;
import de.lardtom.propwash.build.DroneBuild;
import de.lardtom.propwash.build.PartCompatibility;
import de.lardtom.propwash.content.DroneAssembly;
import de.lardtom.propwash.core.PartCategory;
import de.lardtom.propwash.dev.SelfTest;
import de.lardtom.propwash.drone.client.render.WorkpieceItemRenderer;
import de.lardtom.propwash.guide.scenes.SceneKit;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class WorkpieceChecks {
    private static final int SETTLE = 25;
    private static final int SCENE_X = 96;
    private static final String SCENE = "de.lardtom.propwash.dev.loader.CreateItemScene";
    private static final String JEI = "de.lardtom.propwash.dev.loader.JeiChecks";
    private static final DroneBuild BUILD = DroneBuild.FREESTYLE;

    private enum View { WORLD, HAND, INVENTORY, JEI }

    private record Shot(String name, View view, Vec3 offset, float yaw, float pitch) {
    }

    private static final List<Shot> SHOTS = List.of(
            new Shot("band", View.WORLD, new Vec3(2.5, 0.6, -1.4), 0.0F, 38.0F),
            new Shot("depot", View.WORLD, new Vec3(1.5, 0.4, 2.2), 0.0F, 48.0F),
            new Shot("einsetzer", View.WORLD, new Vec3(1.5, 0.0, -2.9), 180.0F, -24.0F),
            new Shot("hand", View.HAND, new Vec3(0.5, 0.0, -12.0), 180.0F, 0.0F),
            new Shot("inventar", View.INVENTORY, new Vec3(0.5, 0.0, -12.0), 180.0F, 0.0F),
            new Shot("jei", View.JEI, new Vec3(0.5, 0.0, -12.0), 180.0F, 0.0F));

    private WorkpieceChecks() {
    }

    public static void register() {
        SelfTest.step("render: Werkstück 3D (Create) – Drohnen-Linie Teil für Teil auf dem Band in 3 Stufen, Depot, Einsetzer, Hand, "
                + "Inventar, JEI; Bildschirmfotos", 1200, WorkpieceChecks::run);
    }

    static ItemStack item(String id) {
        return new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(id)));
    }

    public static ItemStack stage(int parts) {
        ItemStack target = item(SceneKit.part(BUILD.frame()));
        List<String> order = List.of(SceneKit.part(BUILD.stack()), SceneKit.part(BUILD.motor()), SceneKit.part(BUILD.prop()),
                SceneKit.part(BUILD.video()), SceneKit.part(BUILD.battery()));
        for (int i = 0; i < parts; i++) {
            ItemStack held = item(order.get(i)).copyWithCount(4);
            target = DroneLine.deploy(target, held, PartCompatibility.ENFORCED).orElseThrow().result();
        }
        return target;
    }

    @SuppressWarnings("unchecked")
    private static SelfTest.StepResult run(SelfTest.StepContext ctx) {
        Minecraft mc = Minecraft.getInstance();
        MinecraftServer server = ctx.server();
        Map<String, Object> state = ctx.state();
        if (mc.player == null || server == null) {
            return SelfTest.StepResult.fail("keine Welt oder kein integrierter Server");
        }
        if (!ComboGoggles.createLoaded() || DroneLine.workpieceItem().isEmpty()) {
            ctx.log("ohne Create: kein Werkstück");
            return SelfTest.StepResult.pass();
        }
        if (ctx.tick() == 0) {
            String problem = items(mc);
            if (problem != null) {
                return SelfTest.StepResult.fail(problem);
            }
            state.put("home", mc.player.position());
            state.put("shot", 0);
            state.put("photos", new ArrayList<String>());
            server.execute(() -> {
                try {
                    state.put("base", build(server, state));
                } catch (RuntimeException e) {
                    state.put("problem", "Szene: " + e);
                }
            });
            return SelfTest.StepResult.pending();
        }
        if (state.get("problem") instanceof String problem) {
            finish(mc, server, state);
            return SelfTest.StepResult.fail(problem);
        }
        if (!(state.get("base") instanceof BlockPos base)) {
            return SelfTest.StepResult.pending();
        }
        if (!state.containsKey("filled")) {
            int built = (int) state.computeIfAbsent("built", k -> ctx.tick());
            if (ctx.tick() - built < 10) {
                return SelfTest.StepResult.pending();
            }
            state.put("filled", true);
            server.execute(() -> fill(server, base, state));
            return SelfTest.StepResult.pending();
        }
        int index = (int) state.get("shot");
        if (index >= SHOTS.size()) {
            finish(mc, server, state);
            ctx.log(String.join("; ", (List<String>) state.get("photos")));
            return SelfTest.StepResult.pass();
        }
        Shot shot = SHOTS.get(index);
        if (shot.view() == View.JEI && !jeiReady()) {
            state.put("shot", index + 1);
            ((List<String>) state.get("photos")).add("jei übersprungen (ohne JEI)");
            return SelfTest.StepResult.pending();
        }
        int since = ctx.tick() - (int) state.computeIfAbsent("since", k -> ctx.tick());
        Vec3 eye = Vec3.atLowerCornerOf(base).add(shot.offset());
        if (since == 0) {
            server.execute(() -> place(server, shot, eye));
            mc.options.hideGui = shot.view() == View.WORLD;
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            return SelfTest.StepResult.pending();
        }
        mc.player.setYRot(shot.yaw());
        mc.player.yRotO = shot.yaw();
        mc.player.setYHeadRot(shot.yaw());
        mc.player.yHeadRotO = shot.yaw();
        mc.player.setXRot(shot.pitch());
        mc.player.xRotO = shot.pitch();
        if (since == 6 && (shot.view() == View.INVENTORY || shot.view() == View.JEI)) {
            mc.setScreen(new InventoryScreen(mc.player));
            if (shot.view() == View.JEI) {
                jeiFilter(DroneLine.workpieceItem().map(ItemStack::new).orElseThrow().getHoverName().getString());
            }
        }
        if (since == SETTLE - 6) {
            state.put("before", WorkpieceItemRenderer.submitted());
        }
        if (since < SETTLE || mc.player.position().distanceTo(eye) > 1.5) {
            return since > 200 ? fail(mc, server, state, shot.name() + ": Spieler kommt nicht an " + eye) : SelfTest.StepResult.pending();
        }
        int drawn = WorkpieceItemRenderer.submitted() - (int) state.get("before");
        String photo = photo(mc, shot.name());
        if (shot.view() == View.JEI) {
            jeiFilter("");
        }
        if (mc.screen instanceof InventoryScreen) {
            mc.player.closeContainer();
        }
        if (photo.startsWith("!")) {
            return fail(mc, server, state, shot.name() + ": " + photo.substring(1));
        }
        if (drawn <= 0) {
            return fail(mc, server, state, shot.name() + ": Werkstück nicht in 3D gezeichnet");
        }
        ((List<String>) state.get("photos")).add(photo + " (" + drawn + "× 3D)");
        state.put("shot", index + 1);
        state.remove("since");
        return SelfTest.StepResult.pending();
    }

    private static @Nullable String items(Minecraft mc) {
        List<Set<PartCategory>> expected = List.of(EnumSet.of(PartCategory.FRAME), EnumSet.of(PartCategory.FRAME, PartCategory.STACK),
                EnumSet.of(PartCategory.FRAME, PartCategory.STACK, PartCategory.MOTOR, PartCategory.PROP),
                EnumSet.of(PartCategory.FRAME, PartCategory.STACK, PartCategory.MOTOR, PartCategory.PROP, PartCategory.VIDEO));
        int[] stages = {0, 1, 3, 4};
        for (int i = 0; i < stages.length; i++) {
            ItemStack stack = stages[i] == 0 ? DroneLine.workpieceItem().map(ItemStack::new).orElseThrow() : stage(stages[i]);
            if (!DroneLine.isWorkpiece(stack) && stages[i] > 0) {
                return "Stufe " + stages[i] + " ist kein Werkstück: " + stack;
            }
            Set<PartCategory> present = WorkpieceItemRenderer.Look.of(stack).present();
            if (!present.equals(expected.get(i))) {
                return "Stufe " + stages[i] + ": sichtbar " + present + " statt " + expected.get(i);
            }
            BakedModel model = mc.getItemRenderer().getModel(stack, mc.level, mc.player, 0);
            if (!ItemPlacement.meshItem(stack, model)) {
                return "Werkstück ist kein 3D-Item (Modell " + model + ")";
            }
        }
        if (!DroneAssembly.isDrone(stage(5))) {
            return "fünf Teile ergeben keine Drohne";
        }
        return null;
    }

    private static BlockPos build(MinecraftServer server, Map<String, Object> state) {
        ServerPlayer player = server.getPlayerList().getPlayers().get(0);
        ServerLevel level = player.serverLevel();
        Inventory inventory = player.getInventory();
        List<ItemStack> saved = new ArrayList<>();
        for (int i = 0; i < 9; i++) {
            saved.add(inventory.getItem(i).copy());
        }
        state.put("saved", saved);
        BlockPos c = player.blockPosition().offset(SCENE_X, 0, 0);
        for (int cx = (c.getX() - 4) >> 4; cx <= (c.getX() + 12) >> 4; cx++) {
            for (int cz = (c.getZ() - 16) >> 4; cz <= (c.getZ() + 8) >> 4; cz++) {
                level.setChunkForced(cx, cz, true);
            }
        }
        state.put("chunks", c);
        List<String> problems = new ArrayList<>();
        call(problems, "belt", level, c, 5);
        call(problems, "place", level, c.offset(1, 0, 3), "create:depot", new String[0]);
        BlockPos line = c.offset(0, 0, -5);
        call(problems, "belt", level, line, 3);
        call(problems, "place", level, line.offset(1, 3, 0), "create:deployer", new String[]{"facing", "down", "axis_along_first", "true"});
        inventory.setItem(0, stage(3));
        inventory.setItem(1, DroneLine.workpieceItem().map(ItemStack::new).orElseThrow());
        inventory.setItem(2, stage(1));
        inventory.setItem(3, stage(4));
        inventory.setItem(4, stage(5));
        inventory.selected = 0;
        player.inventoryMenu.broadcastChanges();
        if (!problems.isEmpty()) {
            throw new IllegalStateException(String.join("; ", problems));
        }
        return c;
    }

    private static void fill(MinecraftServer server, BlockPos c, Map<String, Object> state) {
        ServerLevel level = server.getPlayerList().getPlayers().get(0).serverLevel();
        List<String> problems = new ArrayList<>();
        call(problems, "insert", level, c, stage(1));
        call(problems, "insert", level, c.east(2), stage(3));
        call(problems, "insert", level, c.east(4), stage(4));
        call(problems, "insert", level, c.offset(1, 0, 3), stage(3));
        call(problems, "insert", level, c.offset(0, 0, -5).offset(1, 3, 0), stage(3));
        if (!problems.isEmpty()) {
            state.put("problem", "Füllen: " + String.join("; ", problems));
        }
    }

    private static void call(List<String> problems, String name, Object... args) {
        try {
            for (Method method : Class.forName(SCENE).getMethods()) {
                if (method.getName().equals(name) && method.getParameterCount() == args.length) {
                    if (method.invoke(null, args) instanceof String problem) {
                        problems.add(problem);
                    }
                    return;
                }
            }
            problems.add("Methode " + name + " fehlt");
        } catch (ReflectiveOperationException e) {
            problems.add(name + ": " + e);
        }
    }

    private static boolean jeiReady() {
        try {
            return (boolean) Class.forName(JEI).getMethod("ready").invoke(null);
        } catch (ReflectiveOperationException | LinkageError e) {
            return false;
        }
    }

    private static void jeiFilter(String text) {
        try {
            Class.forName(JEI).getMethod("filter", String.class).invoke(null, text);
        } catch (ReflectiveOperationException | LinkageError e) {
            throw new IllegalStateException("JEI-Filter: " + e);
        }
    }

    private static void place(MinecraftServer server, Shot shot, Vec3 at) {
        ServerPlayer player = server.getPlayerList().getPlayers().get(0);
        player.getAbilities().flying = true;
        player.onUpdateAbilities();
        player.teleportTo(player.serverLevel(), at.x, at.y, at.z, shot.yaw(), shot.pitch());
        player.getInventory().selected = shot.view() == View.HAND ? 0 : 8;
    }

    private static SelfTest.StepResult fail(Minecraft mc, MinecraftServer server, Map<String, Object> state, String message) {
        finish(mc, server, state);
        return SelfTest.StepResult.fail(message);
    }

    @SuppressWarnings("unchecked")
    private static void finish(Minecraft mc, MinecraftServer server, Map<String, Object> state) {
        mc.options.hideGui = false;
        mc.options.setCameraType(CameraType.FIRST_PERSON);
        if (mc.player != null && mc.screen != null) {
            mc.player.closeContainer();
        }
        Vec3 home = (Vec3) state.get("home");
        List<ItemStack> saved = (List<ItemStack>) state.remove("saved");
        server.execute(() -> {
            ServerPlayer player = server.getPlayerList().getPlayers().get(0);
            if (saved != null) {
                for (int i = 0; i < saved.size(); i++) {
                    player.getInventory().setItem(i, saved.get(i));
                }
                player.getInventory().selected = 0;
                player.inventoryMenu.broadcastChanges();
            }
            player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
            player.getAbilities().flying = false;
            player.onUpdateAbilities();
            if (home != null) {
                player.teleportTo(player.serverLevel(), home.x, home.y, home.z, 0.0F, 0.0F);
            }
            if (state.get("chunks") instanceof BlockPos c) {
                ServerLevel level = player.serverLevel();
                for (int cx = (c.getX() - 4) >> 4; cx <= (c.getX() + 12) >> 4; cx++) {
                    for (int cz = (c.getZ() - 16) >> 4; cz <= (c.getZ() + 8) >> 4; cz++) {
                        level.setChunkForced(cx, cz, false);
                    }
                }
            }
        });
    }

    private static String photo(Minecraft mc, String name) {
        Path out = mc.gameDirectory.toPath().resolve("screenshots/s11-werkstueck-" + name + ".png");
        try (NativeImage image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            Files.createDirectories(out.getParent());
            image.writeToFile(out);
            int magenta = 0;
            for (int y = 0; y < image.getHeight(); y++) {
                for (int x = 0; x < image.getWidth(); x++) {
                    int abgr = image.getPixelRGBA(x, y);
                    if ((abgr & 0xFF) > 200 && (abgr >> 8 & 0xFF) < 40 && (abgr >> 16 & 0xFF) > 200) {
                        magenta++;
                    }
                }
            }
            if (magenta > 20) {
                return "!" + magenta + " Pixel Fehlertextur in " + out;
            }
            return name + " " + out.getFileName();
        } catch (IOException e) {
            return "!Bildschirmfoto " + out + ": " + e;
        }
    }
}
