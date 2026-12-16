package de.lardtom.propwash.dev.client.render;

import com.mojang.blaze3d.platform.NativeImage;
import de.lardtom.propwash.Constants;
import de.lardtom.propwash.bp.content.ComboGoggles;
import de.lardtom.propwash.bp.render.client.MeshResources;
import de.lardtom.propwash.bp.render.item.ItemDefinitions;
import de.lardtom.propwash.bp.render.item.ItemLayer;
import de.lardtom.propwash.bp.render.item.ItemNode;
import de.lardtom.propwash.bp.render.item.ItemResolver;
import de.lardtom.propwash.bp.render.item.StackContext;
import de.lardtom.propwash.bp.render.client.FpvClient;
import de.lardtom.propwash.bp.render.pass.FpvPasses;
import de.lardtom.propwash.bp.render.pass.LevelView;
import de.lardtom.propwash.build.DroneBuild;
import de.lardtom.propwash.content.ContentIds;
import de.lardtom.propwash.core.CoreComponents;
import de.lardtom.propwash.dev.ComboGogglesCheck;
import de.lardtom.propwash.dev.SelfTest;
import de.lardtom.propwash.drone.DroneInteractions;
import de.lardtom.propwash.drone.DroneModule;
import de.lardtom.propwash.drone.DronePiloting;
import de.lardtom.propwash.drone.PilotMode;
import de.lardtom.propwash.drone.QuadcopterEntity;
import de.lardtom.propwash.drone.client.FpvView;
import de.lardtom.propwash.drone.client.PilotBody;
import de.lardtom.propwash.drone.client.PilotSession;
import de.lardtom.propwash.drone.client.RemoteFirstPerson;
import de.lardtom.propwash.platform.Services;
import de.lardtom.propwash.input.client.InputSelfTests;
import de.lardtom.propwash.race.FreeformRegion;
import de.lardtom.propwash.race.GateEntity;
import de.lardtom.propwash.race.RaceModule;
import de.lardtom.propwash.video.client.FpvLens;
import de.lardtom.propwash.video.client.VideoPass;
import de.lardtom.propwash.video.client.VideoState;
import net.minecraft.client.Camera;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Stream;

public final class FpvChecks {
    private static final int SETTLE = 20;
    private static final int PILLAR = 3;
    private static final double AHEAD = 6.0;
    private static final int MIN_FRAMES = 10;
    private static final int CHANGED = 40;
    private static final String DRONE = "drone";
    private static final String HEAD = "head";
    private static final String BASE = "base";
    private static final String GATE = "gate";
    private static final int FREEFORM_WIDTH = 4;
    private static final int FREEFORM_HEIGHT = 3;

    private FpvChecks() {
    }

    public static void register() {
        SelfTest.step("render: FPV-Ansicht – Kamera auf der Drohne, Video-Effekt und Fisheye, Bildschirmfoto mit Pixelprüfung", 700, ctx -> {
            return fpv(ctx, "");
        });
        SelfTest.step("render: Kombibrille (Create) – Rezepte mit allen Komponenten, Name, Tooltip, Modell im Inventar und auf dem Kopf, "
                + "isWearingGoggles am Client; ohne Create keine Rezepte", 400, FpvChecks::combo);
        SelfTest.step("render: FPV-Ansicht mit Kombibrille (Create) wie mit der FPV-Brille; ohne Create übersprungen", 700, ctx -> {
            if (!ComboGoggles.createLoaded()) {
                ctx.log("ohne Create übersprungen");
                return SelfTest.StepResult.pass();
            }
            ctx.state().putIfAbsent(HEAD, ComboGogglesCheck.combo(ContentIds.GOGGLES_ANALOG));
            return fpv(ctx, "kombi-");
        });
        SelfTest.step("render: Freiform-Gate (FreeformGateRenderer über GateRenderer) in der Welt, Bildschirmfoto mit Pixelprüfung", 300, ctx -> {
            Minecraft mc = Minecraft.getInstance();
            MinecraftServer server = ctx.server();
            Map<String, Object> state = ctx.state();
            if (server == null || mc.player == null || mc.level == null) {
                return SelfTest.StepResult.fail("keine Welt oder kein integrierter Server");
            }
            mc.options.hideGui = true;
            mc.player.setYRot(0.0F);
            mc.player.yRotO = 0.0F;
            mc.player.setXRot(10.0F);
            mc.player.xRotO = 10.0F;
            if (ctx.tick() < SETTLE) {
                return SelfTest.StepResult.pending();
            }
            if (!state.containsKey(BASE)) {
                state.put(BASE, photo(mc, "freiform-aus"));
                server.execute(() -> spawnFreeform(server, state));
                return SelfTest.StepResult.pending();
            }
            Object id = state.get(GATE);
            if (id instanceof String problem) {
                mc.options.hideGui = false;
                return SelfTest.StepResult.fail(problem);
            }
            if (!(id instanceof Integer entityId) || !(mc.level.getEntity(entityId) instanceof GateEntity gate) || !gate.freeform()) {
                return ctx.tick() < 200 ? SelfTest.StepResult.pending() : SelfTest.StepResult.fail("Freiform-Gate kommt im Client nicht an");
            }
            if (!state.containsKey("seen")) {
                state.put("seen", ctx.tick());
                return SelfTest.StepResult.pending();
            }
            if (ctx.tick() < (int) state.get("seen") + SETTLE) {
                return SelfTest.StepResult.pending();
            }
            Photo on = photo(mc, "freiform-an");
            Photo off = (Photo) state.get(BASE);
            double changed = on.changedShare(off);
            mc.options.hideGui = false;
            server.execute(() -> {
                Entity entity = server.getPlayerList().getPlayers().get(0).serverLevel().getEntity(entityId);
                if (entity != null) {
                    entity.discard();
                }
            });
            String report = String.format(Locale.ROOT, "%.2f %% des Bildes vom Gate verändert, Fotos %s und %s", changed * 100.0, off.file, on.file);
            if (changed < 0.005) {
                return SelfTest.StepResult.fail("Freiform-Gate nicht zu sehen: " + report);
            }
            ctx.log(report);
            return SelfTest.StepResult.pass();
        });
        SelfTest.step("render: Funke in der ersten Person mit beiden Händen (RemoteFirstPerson), Bildschirmfoto mit Pixelprüfung", 300, ctx -> {
            Minecraft mc = Minecraft.getInstance();
            MinecraftServer server = ctx.server();
            Map<String, Object> state = ctx.state();
            if (server == null || mc.player == null || mc.level == null) {
                return SelfTest.StepResult.fail("keine Welt oder kein integrierter Server");
            }
            mc.options.hideGui = false;
            mc.player.setYRot(0.0F);
            mc.player.yRotO = 0.0F;
            mc.player.setXRot(10.0F);
            mc.player.xRotO = 10.0F;
            if (ctx.tick() == 0) {
                server.execute(() -> server.getPlayerList().getPlayers().get(0).setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY));
                return SelfTest.StepResult.pending();
            }
            if (ctx.tick() < SETTLE) {
                return SelfTest.StepResult.pending();
            }
            mc.getToasts().clear();
            if (!state.containsKey(BASE)) {
                state.put(BASE, photo(mc, "funke-hand-aus"));
                state.put("frames", RemoteFirstPerson.frames());
                server.execute(() -> server.getPlayerList().getPlayers().get(0).setItemInHand(InteractionHand.MAIN_HAND,
                        new ItemStack(DroneModule.REMOTE.get())));
                return SelfTest.StepResult.pending();
            }
            if (!ContentIds.isRemote(mc.player.getMainHandItem())) {
                return ctx.tick() < 200 ? SelfTest.StepResult.pending() : SelfTest.StepResult.fail("Funke kommt nicht in die Hand");
            }
            if (!state.containsKey("held")) {
                state.put("held", ctx.tick());
                return SelfTest.StepResult.pending();
            }
            if (ctx.tick() < (int) state.get("held") + SETTLE) {
                return SelfTest.StepResult.pending();
            }
            int frames = RemoteFirstPerson.frames() - (int) state.get("frames");
            Photo on = photo(mc, "funke-hand-an");
            Photo off = (Photo) state.get(BASE);
            double changed = on.changedShare(off, 0.25, 0.6, 0.75, 0.9);
            server.execute(() -> server.getPlayerList().getPlayers().get(0).setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY));
            String report = String.format(Locale.ROOT, "%d Bilder mit Funke in beiden Händen, %.1f %% der Bildmitte verändert, Fotos %s und %s", frames,
                    changed * 100.0, off.file, on.file);
            if (frames < MIN_FRAMES || changed < 0.03) {
                return SelfTest.StepResult.fail("Funke in der ersten Person nicht zu sehen: " + report);
            }
            ctx.log(report);
            return SelfTest.StepResult.pass();
        });
    }

    private static void spawnFreeform(MinecraftServer server, Map<String, Object> state) {
        ServerPlayer player = server.getPlayerList().getPlayers().get(0);
        ServerLevel level = player.serverLevel();
        boolean[] cells = new boolean[FREEFORM_WIDTH * FREEFORM_HEIGHT];
        Arrays.fill(cells, true);
        FreeformRegion region = FreeformRegion.of(FreeformRegion.AXIS_Z, FREEFORM_WIDTH, FREEFORM_HEIGHT, 0, 0, cells);
        GateEntity gate = RaceModule.GATE.get().create(level);
        if (region == null || gate == null) {
            state.put(GATE, "Freiform-Gate nicht erzeugt");
            return;
        }
        gate.setFreeform(region, 0);
        gate.setCourse(GateEntity.NO_COURSE, GateEntity.NO_INDEX);
        gate.moveTo(Math.floor(player.getX()) - FREEFORM_WIDTH / 2.0, Math.floor(player.getY()) + 1.0, Math.floor(player.getZ()) + AHEAD, 0.0F, 0.0F);
        if (!level.addFreshEntity(gate)) {
            state.put(GATE, "addFreshEntity fehlgeschlagen");
            return;
        }
        state.put(GATE, gate.getId());
    }

    private static SelfTest.StepResult combo(SelfTest.StepContext ctx) {
        Minecraft mc = Minecraft.getInstance();
        MinecraftServer server = ctx.server();
        Map<String, Object> state = ctx.state();
        if (server == null || mc.player == null || mc.level == null || mc.getConnection() == null) {
            return SelfTest.StepResult.fail("keine Welt oder kein integrierter Server");
        }
        int recipes = ComboGogglesCheck.recipes(mc.getConnection().getRecipeManager());
        if (!ComboGoggles.createLoaded()) {
            return SelfTest.StepResult.check(recipes == 0, "ohne Create " + recipes + " Kombibrillen-Rezepte am Client");
        }
        if (ctx.tick() == 0) {
            server.execute(() -> state.put("server", Objects.requireNonNullElse(ComboGogglesCheck.check(server), "")));
            return SelfTest.StepResult.pending();
        }
        if (!(state.get("server") instanceof String problem)) {
            return SelfTest.StepResult.pending();
        }
        if (!problem.isEmpty()) {
            return SelfTest.StepResult.fail("Server: " + problem);
        }
        if (!state.containsKey("client")) {
            String wrong = comboClient(mc, recipes);
            if (wrong != null) {
                return SelfTest.StepResult.fail(wrong);
            }
            state.put("client", ctx.tick());
            mc.options.hideGui = true;
            mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
            mc.player.setYRot(0.0F);
            mc.player.yRotO = 0.0F;
            mc.player.setXRot(0.0F);
            mc.player.xRotO = 0.0F;
            server.execute(() -> {
                ServerPlayer player = server.getPlayerList().getPlayers().get(0);
                player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(BuiltInRegistries.ITEM.get(ContentIds.GOGGLES_ANALOG)));
                player.getInventory().setItem(0, new ItemStack(BuiltInRegistries.ITEM.get(ContentIds.GOGGLES_ANALOG)));
                player.getInventory().setItem(1, new ItemStack(BuiltInRegistries.ITEM.get(ContentIds.GOGGLES_DIGITAL)));
                player.getInventory().setItem(2, new ItemStack(BuiltInRegistries.ITEM.get(ContentIds.GOGGLES_CREATIVE)));
            });
            return SelfTest.StepResult.pending();
        }
        int since = ctx.tick() - (int) state.get("client");
        if (since < SETTLE) {
            return SelfTest.StepResult.pending();
        }
        if (!state.containsKey("plain")) {
            if (ComboGoggles.wearsLens(mc.player) || ContentIds.wornGoggles(mc.player).isEmpty()) {
                return SelfTest.StepResult.pending();
            }
            state.put("plain", photo(mc, "kombi-kopf-ohne"));
            state.put("worn", ComboGogglesCheck.wearing(mc.player));
            mc.options.hideGui = false;
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            return SelfTest.StepResult.pending();
        }
        if (!state.containsKey("bar")) {
            if (since < 2 * SETTLE) {
                return SelfTest.StepResult.pending();
            }
            state.put("bar", photo(mc, "kombi-leiste-ohne"));
            mc.options.hideGui = true;
            mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
            server.execute(() -> {
                ServerPlayer player = server.getPlayerList().getPlayers().get(0);
                player.setItemSlot(EquipmentSlot.HEAD, ComboGogglesCheck.combo(ContentIds.GOGGLES_ANALOG));
                for (int i = 0; i < ComboGogglesCheck.GOGGLES.size(); i++) {
                    player.getInventory().setItem(i, ComboGogglesCheck.combo(ComboGogglesCheck.GOGGLES.get(i)));
                }
            });
            state.put("combo", ctx.tick());
            return SelfTest.StepResult.pending();
        }
        if (!ComboGoggles.wearsLens(mc.player) || ctx.tick() - (int) state.get("combo") < SETTLE) {
            return SelfTest.StepResult.pending();
        }
        if (!state.containsKey("head")) {
            state.put("head", photo(mc, "kombi-kopf-mit"));
            mc.options.hideGui = false;
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            state.put("bar-at", ctx.tick());
            return SelfTest.StepResult.pending();
        }
        if (ctx.tick() - (int) state.get("bar-at") < SETTLE) {
            return SelfTest.StepResult.pending();
        }
        Photo bar = photo(mc, "kombi-leiste-mit");
        boolean wearing = ComboGogglesCheck.wearing(mc.player);
        boolean plainWorn = (boolean) state.get("worn");
        double head = ((Photo) state.get("head")).changedShare((Photo) state.get("plain"), 0.35, 0.15, 0.65, 0.65);
        double hotbar = bar.changedShare((Photo) state.get("bar"), 0.3, 0.85, 0.7, 1.0);
        String report = String.format(Locale.ROOT, "%d Rezepte am Client, isWearingGoggles am Client: FPV-Brille %s, Kombibrille %s, "
                + "Kopf %.2f %% anders, Schnellleiste %.2f %% anders, Fotos %s, %s, %s, %s", recipes, plainWorn, wearing, head * 100.0, hotbar * 100.0,
                ((Photo) state.get("plain")).file.getFileName(), ((Photo) state.get("head")).file.getFileName(),
                ((Photo) state.get("bar")).file.getFileName(), bar.file.getFileName());
        ctx.log(report + (jeiRecipes() >= 0 ? ", JEI " + jeiRecipes() + " Rezepte" : ", ohne JEI"));
        server.execute(() -> {
            ServerPlayer player = server.getPlayerList().getPlayers().get(0);
            player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
            for (int i = 0; i < ComboGogglesCheck.GOGGLES.size(); i++) {
                player.getInventory().setItem(i, ItemStack.EMPTY);
            }
        });
        if (plainWorn || !wearing) {
            return SelfTest.StepResult.fail("isWearingGoggles am Client falsch: " + report);
        }
        if (head < 0.003 || hotbar < 0.001) {
            return SelfTest.StepResult.fail("Kombibrille sieht nicht anders aus: " + report);
        }
        return SelfTest.StepResult.pass();
    }

    private static @Nullable String comboClient(Minecraft mc, int recipes) {
        if (recipes != ComboGogglesCheck.RECIPES) {
            return recipes + " Kombibrillen-Rezepte am Client statt " + ComboGogglesCheck.RECIPES;
        }
        int jei = jeiRecipes();
        if (jei >= 0 && jei != ComboGogglesCheck.RECIPES) {
            return jei + " Kombibrillen-Rezepte in JEI statt " + ComboGogglesCheck.RECIPES;
        }
        Component lensLine = Component.translatable("propwash.content.goggles.create_lens");
        for (ResourceLocation id : ComboGogglesCheck.GOGGLES) {
            ItemStack plain = new ItemStack(BuiltInRegistries.ITEM.get(id));
            ItemStack combo = ComboGogglesCheck.combo(id);
            String name = combo.getHoverName().getString();
            if (name.equals(plain.getHoverName().getString()) || name.equals(plain.getItem().getDescriptionId() + ".combo")) {
                return id + ": Name der Kombibrille „" + name + "“";
            }
            List<String> lines = new ArrayList<>();
            for (Component line : combo.getTooltipLines(Item.TooltipContext.of(mc.level), mc.player, TooltipFlag.NORMAL)) {
                lines.add(line.getString());
            }
            if (!lines.contains(lensLine.getString())) {
                return id + ": Tooltip ohne Linsen-Zeile: " + lines;
            }
            ResourceLocation variant = ItemDefinitions.id(combo);
            if (!variant.equals(Constants.id(ComboGoggles.MODEL_FOLDER + id.getPath())) || !ItemDefinitions.id(plain).equals(id)) {
                return id + ": Modell-Variante " + variant;
            }
            ItemNode node = ItemDefinitions.get(variant);
            if (node == null) {
                return id + ": Item-Definition " + variant + " fehlt";
            }
            List<String> gui = models(node, combo, ItemDisplayContext.GUI);
            List<String> worn = models(node, combo, ItemDisplayContext.HEAD);
            if (!gui.equals(List.of(Constants.MOD_ID + ":item/" + ComboGoggles.MODEL_FOLDER + id.getPath()))
                    || !worn.contains(Constants.MOD_ID + ":item/" + id.getPath() + "_worn") || !worn.contains(Constants.MOD_ID + ":item/" + ComboGoggles.MODEL_FOLDER + "lens_worn")) {
                return id + ": Modelle Inventar " + gui + ", Kopf " + worn;
            }
            for (String model : List.of(gui.get(0), worn.get(worn.size() - 1))) {
                if (MeshResources.INSTANCE.quads(model).isEmpty()) {
                    return id + ": Mesh " + model + " ohne Flächen";
                }
            }
        }
        return null;
    }

    private static int jeiRecipes() {
        if (!Services.PLATFORM.isModLoaded("jei")) {
            return -1;
        }
        try {
            Object runtime = Class.forName("mezz.jei.common.Internal").getMethod("getJeiRuntime").invoke(null);
            Object manager = Class.forName("mezz.jei.api.runtime.IJeiRuntime").getMethod("getRecipeManager").invoke(runtime);
            Class<?> type = Class.forName("mezz.jei.api.recipe.RecipeType");
            Object crafting = Class.forName("mezz.jei.api.constants.RecipeTypes").getField("CRAFTING").get(null);
            Object lookup = Class.forName("mezz.jei.api.recipe.IRecipeManager").getMethod("createRecipeLookup", type).invoke(manager, crafting);
            Stream<?> recipes = (Stream<?>) Class.forName("mezz.jei.api.recipe.IRecipeLookup").getMethod("get").invoke(lookup);
            return (int) recipes.filter(recipe -> recipe instanceof RecipeHolder<?> holder && Constants.MOD_ID.equals(holder.id().getNamespace())
                    && holder.id().getPath().startsWith(ComboGoggles.MODEL_FOLDER)).count();
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("JEI-Rezepte nicht lesbar", e);
        }
    }

    private static List<String> models(ItemNode node, ItemStack stack, ItemDisplayContext context) {
        List<String> models = new ArrayList<>();
        for (ItemLayer layer : ItemResolver.resolve(node, new StackContext(stack, context))) {
            models.add(layer.model());
        }
        return models;
    }

    private static SelfTest.StepResult fpv(SelfTest.StepContext ctx, String prefix) {
        Minecraft mc = Minecraft.getInstance();
        MinecraftServer server = ctx.server();
        Map<String, Object> state = ctx.state();
        if (server == null || mc.player == null || mc.level == null) {
            return SelfTest.StepResult.fail("keine Welt oder kein integrierter Server");
        }
        if (!FpvClient.hooksInstalled()) {
            return SelfTest.StepResult.fail("PilotHooks: eine andere Unterklasse ist installiert, Video-Teil nicht angeschlossen");
        }
        if (ctx.tick() == 0) {
            mc.options.hideGui = true;
            mc.player.setYRot(0.0F);
            mc.player.yRotO = 0.0F;
            mc.player.setXRot(10.0F);
            mc.player.xRotO = 10.0F;
            return SelfTest.StepResult.pending();
        }
        if (ctx.tick() < SETTLE) {
            return SelfTest.StepResult.pending();
        }
        if (!state.containsKey(BASE)) {
            state.put(BASE, photo(mc, prefix + "fpv-aus"));
            InputSelfTests.plugRadio();
            server.execute(() -> start(server, state));
            return SelfTest.StepResult.pending();
        }
        Object id = state.get(DRONE);
        if (id instanceof String problem) {
            return finish(mc, server, state, SelfTest.StepResult.fail(problem));
        }
        if (!(id instanceof Integer entityId)) {
            return SelfTest.StepResult.pending();
        }
        PilotSession session = PilotSession.INSTANCE;
        QuadcopterEntity drone = session.drone();
        boolean ready = session.isActive() && session.isFpv() && drone != null && drone.getId() == entityId && mc.getCameraEntity() == drone
                && VideoState.INSTANCE.status() == VideoState.LinkStatus.CONNECTED;
        if (!ready) {
            if (ctx.tick() > 300) {
                return finish(mc, server, state, SelfTest.StepResult.fail("FPV startet nicht: aktiv " + session.isActive() + ", FPV " + session.isFpv()
                        + ", Kamera " + mc.getCameraEntity() + ", Video " + VideoState.INSTANCE.status()));
            }
            return SelfTest.StepResult.pending();
        }
        if (!state.containsKey("since")) {
            state.put("since", ctx.tick());
            state.put("frames", VideoPass.INSTANCE.framesDrawn());
            state.put("lens", VideoPass.INSTANCE.lensFramesDrawn());
            mc.options.keyUp.setDown(true);
            return SelfTest.StepResult.pending();
        }
        long frames = VideoPass.INSTANCE.framesDrawn() - (long) state.get("frames");
        long lens = VideoPass.INSTANCE.lensFramesDrawn() - (long) state.get("lens");
        if ((frames < MIN_FRAMES && lens < MIN_FRAMES) || ctx.tick() < (int) state.get("since") + SETTLE) {
            if (ctx.tick() > 600) {
                return finish(mc, server, state, SelfTest.StepResult.fail("Video-Pass zeichnet nicht: Effekt " + frames + ", Fisheye " + lens
                        + ", Status " + VideoPass.INSTANCE.status() + ", Fehler " + VideoPass.INSTANCE.failure() + " " + VideoPass.INSTANCE.failureDetail()));
            }
            return SelfTest.StepResult.pending();
        }
        Camera camera = mc.gameRenderer.getMainCamera();
        Vec3 eye = camera.getPosition();
        Vec3 body = drone.position();
        double fromDrone = eye.distanceTo(body);
        double fromPilot = eye.distanceTo(mc.player.getEyePosition());
        float fov = VideoState.INSTANCE.cameraFov();
        float captured = LevelView.fov();
        Quaternionf expected = new Quaternionf();
        boolean posed = FpvView.cameraPose(new Vector3d(), expected);
        Vector3f forward = new Vector3f(0.0F, 0.0F, -1.0F).rotate(camera.rotation());
        Vector3f wanted = new Vector3f(0.0F, 0.0F, -1.0F).rotate(expected);
        float aim = forward.angle(wanted);
        Photo fpv = photo(mc, prefix + "fpv-an");
        Photo base = (Photo) state.get(BASE);
        double changed = fpv.changedShare(base);
        double spread = fpv.spread();
        String report = String.format(Locale.ROOT,
                "Kamera %.2f von der Drohne, %.2f vom Piloten, y %.2f (Pilot-Auge %.2f), Abweichung zur FPV-Pose %.1f°, FOV %.1f (Welt %.1f), "
                        + "Effekt %d, Fisheye %d (%s), Bild %.1f %% anders als ohne FPV, Streuung %.1f, Fotos %s und %s",
                fromDrone, fromPilot, eye.y, mc.player.getEyeY(), Math.toDegrees(aim), fov, captured, frames, lens,
                FpvLens.INSTANCE.rendered() != null ? "aktiv" : "aus", changed * 100.0, spread, base.file, fpv.file);
        ctx.log(report);
        if (!PilotBody.idle(mc.player) || mc.player.input.forwardImpulse != 0.0F) {
            return finish(mc, server, state, SelfTest.StepResult.fail("Pilotenkörper nicht ruhig (W gedrückt): Körper " + PilotBody.idle(mc.player)
                    + ", Vorwärts " + mc.player.input.forwardImpulse));
        }
        if (!posed || fromDrone > 1.0 || fromPilot < 2.0 || Math.toDegrees(aim) > 2.0) {
            return finish(mc, server, state, SelfTest.StepResult.fail("Kamera sitzt nicht auf der Drohne: " + report));
        }
        if (fov <= 0.0F || Math.abs(captured - fov) > 0.5F) {
            return finish(mc, server, state, SelfTest.StepResult.fail("FOV der Welt nicht aus dem Video-Zustand: " + report));
        }
        if (FpvPasses.video() == FpvPasses.NO_VIDEO || !FpvPasses.video().active()) {
            return finish(mc, server, state, SelfTest.StepResult.fail("FpvPasses ohne echte Video-Quelle: " + report));
        }
        if (changed < 0.3 || spread < 8.0) {
            return finish(mc, server, state, SelfTest.StepResult.fail("FPV-Bild leer oder unverändert: " + report));
        }
        return finish(mc, server, state, SelfTest.StepResult.pass());
    }

    static void start(MinecraftServer server, Map<String, Object> state) {
        ServerPlayer player = server.getPlayerList().getPlayers().get(0);
        ServerLevel level = player.serverLevel();
        player.setGameMode(GameType.CREATIVE);
        DronePiloting.pilotedBy(player.getUUID()).ifPresent(DronePiloting::release);
        player.setItemSlot(EquipmentSlot.HEAD, state.get(HEAD) instanceof ItemStack head ? head.copy()
                : new ItemStack(BuiltInRegistries.ITEM.get(ContentIds.GOGGLES_ANALOG)));
        BlockPos ground = BlockPos.containing(player.getX(), player.getY() - 0.5, player.getZ() + AHEAD);
        for (int i = 1; i <= PILLAR; i++) {
            level.setBlockAndUpdate(ground.above(i), Blocks.STONE.defaultBlockState());
        }
        state.put("pillar", ground);
        QuadcopterEntity drone = DroneModule.DRONE.get().create(level);
        if (drone == null) {
            state.put(DRONE, "Drohne nicht erzeugt");
            return;
        }
        drone.moveTo(ground.getX() + 0.5, ground.getY() + PILLAR + 1.0, ground.getZ() + 0.5, 180.0F, 0.0F);
        drone.setBuild(DroneBuild.RACER);
        drone.setBatteryCharge(1.0F);
        if (!level.addFreshEntity(drone)) {
            state.put(DRONE, "addFreshEntity fehlgeschlagen");
            return;
        }
        ItemStack remote = new ItemStack(DroneModule.REMOTE.get());
        remote.set(CoreComponents.BOUND_DRONE.get(), DroneInteractions.binding(drone));
        player.setItemInHand(InteractionHand.MAIN_HAND, remote);
        DronePiloting.StartResult result = DronePiloting.tryStart(player, drone, PilotMode.FPV);
        state.put(DRONE, result == DronePiloting.StartResult.STARTED ? (Object) drone.getId() : "DronePiloting.tryStart: " + result);
    }

    static SelfTest.StepResult finish(Minecraft mc, MinecraftServer server, Map<String, Object> state, SelfTest.StepResult result) {
        mc.options.hideGui = false;
        mc.options.keyUp.setDown(false);
        InputSelfTests.unplugRadio();
        Object id = state.get(DRONE);
        Object pillar = state.get("pillar");
        server.execute(() -> {
            ServerPlayer player = server.getPlayerList().getPlayers().get(0);
            ServerLevel level = player.serverLevel();
            if (id instanceof Integer entityId && level.getEntity(entityId) instanceof QuadcopterEntity drone) {
                DronePiloting.release(drone);
                drone.discard();
            }
            if (pillar instanceof BlockPos ground) {
                for (int i = 1; i <= PILLAR; i++) {
                    level.setBlockAndUpdate(ground.above(i), Blocks.AIR.defaultBlockState());
                }
            }
            player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        });
        return result;
    }

    private static Photo photo(Minecraft mc, String name) {
        Path out = mc.gameDirectory.toPath().resolve("screenshots/s2-" + name + ".png");
        try (NativeImage image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            Files.createDirectories(out.getParent());
            image.writeToFile(out);
            int width = image.getWidth();
            int height = image.getHeight();
            int[] rgb = new int[width * height];
            for (int y = 0; y < height; y++) {
                for (int x = 0; x < width; x++) {
                    int abgr = image.getPixelRGBA(x, y);
                    rgb[y * width + x] = (abgr & 0xFF) << 16 | (abgr >> 8 & 0xFF) << 8 | (abgr >> 16 & 0xFF);
                }
            }
            return new Photo(width, height, rgb, out);
        } catch (IOException e) {
            throw new IllegalStateException("Bildschirmfoto " + out + " nicht geschrieben", e);
        }
    }

    private record Photo(int width, int height, int[] rgb, Path file) {
        static int distance(int a, int b) {
            return Math.abs((a >> 16 & 0xFF) - (b >> 16 & 0xFF)) + Math.abs((a >> 8 & 0xFF) - (b >> 8 & 0xFF)) + Math.abs((a & 0xFF) - (b & 0xFF));
        }

        double changedShare(Photo before) {
            if (before.rgb.length != this.rgb.length) {
                return 1.0;
            }
            int changed = 0;
            for (int i = 0; i < this.rgb.length; i++) {
                if (distance(this.rgb[i], before.rgb[i]) > CHANGED) {
                    changed++;
                }
            }
            return changed / (double) this.rgb.length;
        }

        double changedShare(Photo before, double x0, double y0, double x1, double y1) {
            int changed = 0;
            int total = 0;
            for (int y = (int) (this.height * y0); y < (int) (this.height * y1); y++) {
                for (int x = (int) (this.width * x0); x < (int) (this.width * x1); x++) {
                    total++;
                    if (distance(this.rgb[y * this.width + x], before.rgb[y * this.width + x]) > CHANGED) {
                        changed++;
                    }
                }
            }
            return total == 0 ? 0.0 : changed / (double) total;
        }

        double spread() {
            double sum = 0.0;
            double squares = 0.0;
            for (int value : this.rgb) {
                double luma = 0.299 * (value >> 16 & 0xFF) + 0.587 * (value >> 8 & 0xFF) + 0.114 * (value & 0xFF);
                sum += luma;
                squares += luma * luma;
            }
            double mean = sum / this.rgb.length;
            return Math.sqrt(Math.max(0.0, squares / this.rgb.length - mean * mean));
        }
    }
}
