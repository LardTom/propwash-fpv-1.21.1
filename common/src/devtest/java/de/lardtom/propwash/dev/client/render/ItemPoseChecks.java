package de.lardtom.propwash.dev.client.render;

import com.mojang.blaze3d.platform.NativeImage;
import de.lardtom.propwash.bp.content.ComboGoggles;
import de.lardtom.propwash.bp.render.client.RenderSetup;
import de.lardtom.propwash.bp.render.item.ItemPlacement;
import de.lardtom.propwash.build.DroneBuild;
import de.lardtom.propwash.core.CoreComponents;
import de.lardtom.propwash.dev.SelfTest;
import de.lardtom.propwash.mixin.dev.ItemEntityAccessor;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BiFunction;

public final class ItemPoseChecks {
    private static final int SETTLE = 25;
    private static final int SCENE_X = 64;
    private static final String SCENE = "de.lardtom.propwash.dev.loader.CreateItemScene";
    private static final List<String> GROUND = List.of("minecraft:stone", "minecraft:iron_sword", "propwash:freestyle_5", "propwash:m2207_1750",
            "propwash:b6s_1300", "propwash:digital_hd", "propwash:p51_3b", "propwash:stack_30", "drone", "propwash:goggles_analog");
    private static final List<String> FRAMES = List.of("propwash:freestyle_5", "propwash:m2207_1750", "propwash:b6s_1300", "propwash:digital_hd",
            "propwash:p51_3b", "propwash:stack_30", "drone", "propwash:goggles_analog");
    private static final List<String> BELT = List.of("propwash:freestyle_5", "propwash:m2207_1750", "propwash:b6s_1300", "propwash:digital_hd",
            "propwash:stack_30", "propwash:p51_3b", "propwash:incomplete_motor", "create:incomplete_precision_mechanism");
    private static final List<String> DEPLOYERS = List.of("propwash:m2207_1750", "propwash:freestyle_5", "propwash:b6s_1300", "propwash:digital_hd",
            "minecraft:iron_ingot");
    private static final List<String> CREATE_RENDERERS = List.of("com.simibubi.create.content.kinetics.belt.BeltRenderer",
            "com.simibubi.create.content.logistics.depot.DepotRenderer", "com.simibubi.create.content.kinetics.deployer.DeployerRenderer");
    private static final List<String> DEPOTS = List.of("propwash:freestyle_5", "propwash:m2207_1750", "drone", "minecraft:iron_ingot");

    private record Shot(String name, boolean create, boolean gui, CameraType camera, Vec3 offset, float yaw, float pitch, String main, String off) {
    }

    private static final List<Shot> SHOTS = List.of(
            new Shot("fp-motor", false, true, CameraType.FIRST_PERSON, new Vec3(0.5, 0, -19.5), 180.0F, 0.0F, "propwash:m2207_1750",
                    "minecraft:diamond_pickaxe"),
            new Shot("fp-drohne", false, true, CameraType.FIRST_PERSON, new Vec3(0.5, 0, -19.5), 180.0F, 0.0F, "drone", "minecraft:diamond_pickaxe"),
            new Shot("fp-rahmen", false, true, CameraType.FIRST_PERSON, new Vec3(0.5, 0, -19.5), 180.0F, 0.0F, "propwash:freestyle_5",
                    "propwash:m2207_1750"),
            new Shot("dritte-person", false, false, CameraType.THIRD_PERSON_FRONT, new Vec3(0.5, 0, -19.5), 0.0F, 10.0F, "propwash:freestyle_5",
                    "propwash:m2207_1750"),
            new Shot("boden", false, false, CameraType.FIRST_PERSON, new Vec3(5.0, 0, -2.2), 0.0F, 28.0F, "", ""),
            new Shot("item-rahmen", false, false, CameraType.FIRST_PERSON, new Vec3(4.0, 0, 7.0), 0.0F, 0.0F, "", ""),
            new Shot("band", true, false, CameraType.FIRST_PERSON, new Vec3(4.0, 1.2, 21.6), 0.0F, 42.0F, "", ""),
            new Shot("einsetzer", true, false, CameraType.FIRST_PERSON, new Vec3(4.5, 0.0, 22.5), 180.0F, -8.0F, "", ""),
            new Shot("depot", true, false, CameraType.FIRST_PERSON, new Vec3(4.0, 0.6, 25.3), 0.0F, 38.0F, "", ""));

    private ItemPoseChecks() {
    }

    public static void register() {
        SelfTest.step("render: Item-Lagen – erste Person, dritte Person, Boden, Item-Rahmen; mit Create Band, Einsetzer, Depot; Bildschirmfotos", 1500,
                ItemPoseChecks::run);
    }

    private static SelfTest.StepResult run(SelfTest.StepContext ctx) {
        Minecraft mc = Minecraft.getInstance();
        MinecraftServer server = ctx.server();
        Map<String, Object> state = ctx.state();
        if (server == null || mc.player == null || mc.level == null) {
            return SelfTest.StepResult.fail("keine Welt oder kein integrierter Server");
        }
        if (!state.containsKey("base")) {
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
            if (!state.containsKey("built")) {
                state.put("built", ctx.tick());
            }
            if (ctx.tick() - (int) state.get("built") < 10) {
                return SelfTest.StepResult.pending();
            }
            state.put("filled", true);
            server.execute(() -> {
                if (ComboGoggles.createLoaded()) {
                    String problem = create(server.getPlayerList().getPlayers().get(0).serverLevel(), base.offset(0, 0, 24), true);
                    if (problem != null) {
                        state.put("problem", problem);
                    }
                }
            });
            return SelfTest.StepResult.pending();
        }
        int index = (int) state.get("shot");
        boolean create = ComboGoggles.createLoaded();
        while (index < SHOTS.size() && SHOTS.get(index).create() && !create) {
            index++;
        }
        if (index >= SHOTS.size()) {
            finish(mc, server, state);
            @SuppressWarnings("unchecked")
            List<String> photos = (List<String>) state.get("photos");
            String boxes = groundBoxes(mc);
            if (boxes.startsWith("!")) {
                return SelfTest.StepResult.fail(boxes.substring(1));
            }
            String machines = createHooks(create);
            if (machines.startsWith("!")) {
                return SelfTest.StepResult.fail(machines.substring(1));
            }
            ctx.log(String.join("; ", photos) + "; " + boxes + "; " + machines);
            return SelfTest.StepResult.pass();
        }
        Shot shot = SHOTS.get(index);
        Vec3 eye = Vec3.atLowerCornerOf(base).add(shot.offset());
        if (!state.containsKey("since")) {
            state.put("since", ctx.tick());
            server.execute(() -> place(server, shot, eye));
        }
        mc.options.hideGui = !shot.gui();
        mc.options.setCameraType(shot.camera());
        mc.player.setYRot(shot.yaw());
        mc.player.yRotO = shot.yaw();
        mc.player.setYHeadRot(shot.yaw());
        mc.player.yHeadRotO = shot.yaw();
        mc.player.yBodyRot = shot.yaw();
        mc.player.yBodyRotO = shot.yaw();
        mc.player.setXRot(shot.pitch());
        mc.player.xRotO = shot.pitch();
        mc.getToasts().clear();
        int since = ctx.tick() - (int) state.get("since");
        if ("boden".equals(shot.name()) && since == SETTLE - 5) {
            calmGround(mc);
        }
        if (since < SETTLE || mc.player.position().distanceTo(eye) > 0.6) {
            return since > 200 ? SelfTest.StepResult.fail(shot.name() + ": Spieler kommt nicht an " + eye) : SelfTest.StepResult.pending();
        }
        String photo = photo(mc, shot.name());
        if (photo.startsWith("!")) {
            finish(mc, server, state);
            return SelfTest.StepResult.fail(shot.name() + ": " + photo.substring(1));
        }
        @SuppressWarnings("unchecked")
        List<String> photos = (List<String>) state.get("photos");
        photos.add(photo);
        state.remove("since");
        state.put("shot", index + 1);
        return SelfTest.StepResult.pending();
    }

    private static void place(MinecraftServer server, Shot shot, Vec3 at) {
        ServerPlayer player = server.getPlayerList().getPlayers().get(0);
        player.getAbilities().flying = true;
        player.onUpdateAbilities();
        player.teleportTo(player.serverLevel(), at.x, at.y, at.z, shot.yaw(), shot.pitch());
        player.setItemInHand(InteractionHand.MAIN_HAND, stack(shot.main()));
        player.setItemInHand(InteractionHand.OFF_HAND, stack(shot.off()));
        server.tickRateManager().setFrozen("boden".equals(shot.name()));
    }

    private static BlockPos build(MinecraftServer server, Map<String, Object> state) {
        ServerPlayer player = server.getPlayerList().getPlayers().get(0);
        ServerLevel level = player.serverLevel();
        BlockPos start = player.blockPosition().offset(SCENE_X, 0, 0);
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, start.getX(), start.getZ());
        BlockPos base = new BlockPos(start.getX(), y, start.getZ());
        for (int cx = (base.getX() - 4) >> 4; cx <= (base.getX() + 16) >> 4; cx++) {
            for (int cz = (base.getZ() - 24) >> 4; cz <= (base.getZ() + 32) >> 4; cz++) {
                level.setChunkForced(cx, cz, true);
            }
        }
        state.put("chunks", base);
        List<Entity> spawned = new ArrayList<>();
        for (int i = 0; i < GROUND.size(); i++) {
            ItemEntity item = new ItemEntity(level, base.getX() + 0.5 + i, y, base.getZ() + 0.5, stack(GROUND.get(i)), 0.0, 0.0, 0.0);
            item.setNeverPickUp();
            item.setUnlimitedLifetime();
            level.addFreshEntity(item);
            spawned.add(item);
        }
        BlockPos wall = base.offset(0, 0, 12);
        for (int x = -1; x <= FRAMES.size(); x++) {
            for (int dy = 0; dy < 3; dy++) {
                level.setBlockAndUpdate(wall.offset(x, dy, 0), Blocks.SMOOTH_STONE.defaultBlockState());
            }
        }
        for (int i = 0; i < FRAMES.size(); i++) {
            ItemFrame frame = new ItemFrame(level, wall.offset(i, 1, -1), Direction.NORTH);
            frame.setItem(stack(FRAMES.get(i)), false);
            level.addFreshEntity(frame);
            spawned.add(frame);
        }
        state.put("entities", spawned);
        if (ComboGoggles.createLoaded()) {
            BlockPos c = base.offset(0, 0, 24);
            String problem = create(level, c, false);
            if (problem != null) {
                state.put("problem", problem);
            }
        }
        return base;
    }

    private static @Nullable String create(ServerLevel level, BlockPos c, boolean fill) {
        try {
            Class<?> scene = Class.forName(SCENE);
            List<String> problems = new ArrayList<>();
            BiFunction<String, Object[], Object> call = (name, args) -> {
                try {
                    for (java.lang.reflect.Method method : scene.getMethods()) {
                        if (method.getName().equals(name) && method.getParameterCount() == args.length) {
                            Object out = method.invoke(null, args);
                            if (out instanceof String problem) {
                                problems.add(problem);
                            }
                            return out;
                        }
                    }
                    problems.add("Methode " + name + " fehlt");
                } catch (ReflectiveOperationException e) {
                    problems.add(name + ": " + e.getCause());
                }
                return null;
            };
            BlockPos line = c.offset(0, 0, -5);
            if (!fill) {
                call.apply("belt", new Object[]{level, c, BELT.size()});
                call.apply("belt", new Object[]{level, line, 2 * DEPLOYERS.size() - 1});
                for (int i = 0; i < DEPLOYERS.size(); i++) {
                    call.apply("place", new Object[]{level, line.offset(2 * i, 2, 0), "create:deployer",
                            new String[]{"facing", "down", "axis_along_first", "true"}});
                }
                for (int i = 0; i < DEPOTS.size(); i++) {
                    call.apply("place", new Object[]{level, c.offset(1 + 2 * i, 0, 3), "create:depot", new String[0]});
                }
            } else {
                for (int i = 0; i < BELT.size(); i++) {
                    call.apply("insert", new Object[]{level, c.east(i), stack(BELT.get(i))});
                }
                for (int i = 0; i < DEPLOYERS.size(); i++) {
                    call.apply("insert", new Object[]{level, line.offset(2 * i, 2, 0), stack(DEPLOYERS.get(i))});
                }
                for (int i = 0; i < DEPOTS.size(); i++) {
                    call.apply("insert", new Object[]{level, c.offset(1 + 2 * i, 0, 3), stack(DEPOTS.get(i))});
                }
            }
            return problems.isEmpty() ? null : String.join("; ", problems);
        } catch (ClassNotFoundException e) {
            return "Create-Szene fehlt: " + e;
        }
    }

    private static String groundBoxes(Minecraft mc) {
        int checked = 0;
        float lowest = Float.MAX_VALUE;
        float highest = -Float.MAX_VALUE;
        List<String> flat = new ArrayList<>();
        for (Item item : RenderSetup.items()) {
            ItemStack stack = new ItemStack(item);
            BakedModel model = mc.getItemRenderer().getModel(stack, null, null, 0);
            if (!ItemPlacement.meshItem(stack, model)) {
                continue;
            }
            AABB box = ItemPlacement.groundBox(stack);
            checked++;
            if (box.getYsize() <= 0.0 || box.getXsize() <= 0.0) {
                flat.add(BuiltInRegistries.ITEM.getKey(item).toString());
                continue;
            }
            float change = ItemPlacement.groundLift(stack, model, 0.0F);
            lowest = Math.min(lowest, change);
            highest = Math.max(highest, change);
        }
        if (!flat.isEmpty()) {
            return "!Boden-Box leer: " + flat;
        }
        return String.format(Locale.ROOT, "%d 3D-Items liegen am Boden wie in 26.3, Korrektur gegenüber 1.21.1 %.3f bis %.3f Block", checked, lowest, highest);
    }

    private static String createHooks(boolean create) {
        if (!create) {
            return "ohne Create nur Vanilla-Lagen";
        }
        List<String> missing = new ArrayList<>();
        for (String renderer : CREATE_RENDERERS) {
            try {
                boolean hooked = false;
                for (java.lang.reflect.Method method : Class.forName(renderer).getDeclaredMethods()) {
                    hooked |= method.getName().contains("propwash$");
                }
                if (!hooked) {
                    missing.add(renderer);
                }
            } catch (ClassNotFoundException e) {
                missing.add(renderer + " fehlt");
            }
        }
        return missing.isEmpty() ? "Create-Lagen in Band, Depot und Einsetzer aktiv" : "!Create-Lagen fehlen in " + missing;
    }

    private static void calmGround(Minecraft mc) {
        for (Entity entity : mc.level.entitiesForRendering()) {
            if (entity instanceof ItemEntity item) {
                ((ItemEntityAccessor) item).propwash$setBobOffs((float) (-Math.PI / 2.0) - (item.getAge() + 1) / 10.0F);
            }
        }
    }

    private static void finish(Minecraft mc, MinecraftServer server, Map<String, Object> state) {
        mc.options.hideGui = false;
        mc.options.setCameraType(CameraType.FIRST_PERSON);
        Vec3 home = (Vec3) state.get("home");
        server.execute(() -> {
            ServerPlayer player = server.getPlayerList().getPlayers().get(0);
            if (state.get("entities") instanceof List<?> entities) {
                for (Object entity : entities) {
                    ((Entity) entity).discard();
                }
            }
            server.tickRateManager().setFrozen(false);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
            player.getAbilities().flying = false;
            player.onUpdateAbilities();
            player.teleportTo(player.serverLevel(), home.x, home.y, home.z, 0.0F, 0.0F);
            if (state.get("chunks") instanceof BlockPos base) {
                ServerLevel level = player.serverLevel();
                for (int cx = (base.getX() - 4) >> 4; cx <= (base.getX() + 16) >> 4; cx++) {
                    for (int cz = (base.getZ() - 24) >> 4; cz <= (base.getZ() + 32) >> 4; cz++) {
                        level.setChunkForced(cx, cz, false);
                    }
                }
            }
        });
    }

    private static ItemStack stack(String id) {
        if (id.isEmpty()) {
            return ItemStack.EMPTY;
        }
        if ("drone".equals(id)) {
            ItemStack drone = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("propwash:drone")));
            drone.set(CoreComponents.DRONE_BUILD.get(), DroneBuild.FREESTYLE);
            return drone;
        }
        Item item = BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));
        if (item == Items.AIR) {
            throw new IllegalStateException("Item " + id + " fehlt");
        }
        return new ItemStack(item);
    }

    private static String photo(Minecraft mc, String name) {
        Path out = mc.gameDirectory.toPath().resolve("screenshots/s8-" + name + ".png");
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
