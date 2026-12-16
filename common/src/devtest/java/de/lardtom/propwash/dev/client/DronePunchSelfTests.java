package de.lardtom.propwash.dev.client;

import de.lardtom.propwash.build.DroneBuild;
import de.lardtom.propwash.content.ContentTab;
import de.lardtom.propwash.dev.SelfTest;
import de.lardtom.propwash.drone.QuadcopterEntity;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.GenericMessageScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

public final class DronePunchSelfTests {
    private static final BlockPos STAND = new BlockPos(24, -60, 24);
    private static final BlockPos GROUND = new BlockPos(24, -61, 26);
    private static final AABB AREA = new AABB(GROUND).inflate(4.0);
    private static final int ROUNDS = 4;
    private static final int PUNCHES_PER_ROUND = 4;
    private static final int SETTLE_TICKS = 12;
    private static final int HOLD_TICKS = 4;
    private static final int JOIN_TIMEOUT_TICKS = 1200;
    private static final AtomicReference<String> SERVER = new AtomicReference<>();

    private DronePunchSelfTests() {
    }

    public static void register() {
        SelfTest.step("drohne: Linksklick im Kreativmodus trifft die abgesetzte Drohne, auch gleich nach dem Betreten; mit leerer Hand geht der Block", 9000,
                DronePunchSelfTests::tick);
    }

    private static SelfTest.StepResult tick(SelfTest.StepContext ctx) {
        Minecraft minecraft = Minecraft.getInstance();
        Map<String, Object> state = ctx.state();
        String phase = (String) state.getOrDefault("phase", "setup");
        int since = (int) state.getOrDefault("since", 0);
        int t = ctx.tick() - since;
        @SuppressWarnings("unchecked")
        List<String> misses = (List<String>) state.computeIfAbsent("misses", key -> new ArrayList<String>());
        int round = (int) state.getOrDefault("round", 0);
        int punch = (int) state.getOrDefault("punch", 0);
        switch (phase) {
            case "setup" -> {
                if (t == 0) {
                    SERVER.set(null);
                    MinecraftServer server = ctx.server();
                    if (server == null) {
                        return SelfTest.StepResult.fail("kein integrierter Server");
                    }
                    state.put("world", server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().getFileName().toString());
                    server.execute(() -> SERVER.set(setup(server)));
                    return SelfTest.StepResult.pending();
                }
                String result = SERVER.get();
                if (result == null) {
                    return SelfTest.StepResult.pending();
                }
                if (!result.equals("OK")) {
                    return SelfTest.StepResult.fail(result);
                }
                next(ctx, "place");
            }
            case "place" -> {
                if (minecraft.player == null || minecraft.gameMode == null) {
                    return SelfTest.StepResult.pending();
                }
                if (t == 0) {
                    if (clientDrones(minecraft).size() > 0 || serverDrones(ctx) > 0) {
                        return SelfTest.StepResult.fail("Runde " + round + ": vor dem Absetzen liegt schon eine Drohne");
                    }
                    minecraft.player.getInventory().selected = 0;
                    Vec3 top = Vec3.atCenterOf(GROUND).add(0.0, 0.5, 0.0);
                    minecraft.gameMode.useItemOn(minecraft.player, InteractionHand.MAIN_HAND, new BlockHitResult(top, Direction.UP, GROUND, false));
                    return SelfTest.StepResult.pending();
                }
                if (clientDrones(minecraft).isEmpty()) {
                    return t < 100 ? SelfTest.StepResult.pending() : SelfTest.StepResult.fail("Runde " + round + ": Drohne erscheint nicht am Client");
                }
                next(ctx, punch >= PUNCHES_PER_ROUND ? "leave" : "aim");
            }
            case "aim" -> {
                if (t == 0) {
                    SERVER.set(null);
                    MinecraftServer server = ctx.server();
                    if (server == null) {
                        return SelfTest.StepResult.fail("kein integrierter Server");
                    }
                    server.execute(() -> SERVER.set(serverBox(server)));
                    return SelfTest.StepResult.pending();
                }
                String box = SERVER.get();
                if (box == null) {
                    return SelfTest.StepResult.pending();
                }
                if (box.startsWith("FEHLT")) {
                    return SelfTest.StepResult.fail("Runde " + round + ": " + box);
                }
                String[] parts = box.split(",");
                Vec3 center = new Vec3(Double.parseDouble(parts[0]), Double.parseDouble(parts[1]), Double.parseDouble(parts[2]));
                look(minecraft, center);
                state.put("serverBox", box);
                next(ctx, "punch");
            }
            case "punch" -> {
                if (t == 0) {
                    String diag = diagnose(minecraft, (String) state.get("serverBox"));
                    state.put("diag", diag);
                    press(minecraft);
                    return SelfTest.StepResult.pending();
                }
                if (t == HOLD_TICKS) {
                    release(minecraft);
                }
                if (t < SETTLE_TICKS) {
                    return SelfTest.StepResult.pending();
                }
                if (t == SETTLE_TICKS) {
                    SERVER.set(null);
                    MinecraftServer server = ctx.server();
                    if (server == null) {
                        return SelfTest.StepResult.fail("kein integrierter Server");
                    }
                    server.execute(() -> SERVER.set(afterPunch(server)));
                    return SelfTest.StepResult.pending();
                }
                String after = SERVER.get();
                if (after == null) {
                    return SelfTest.StepResult.pending();
                }
                String line = String.format(Locale.ROOT, "Runde %d Schlag %d: %s | %s", round, punch + 1, after, state.get("diag"));
                ctx.log(line);
                if (!after.startsWith("OK")) {
                    misses.add(line);
                }
                state.put("punch", punch + 1);
                next(ctx, Boolean.TRUE.equals(state.get("last")) ? "empty" : "place");
            }
            case "leave" -> {
                if (t == 0) {
                    ctx.log("Runde " + round + ": verlasse die Welt mit liegender Drohne");
                    minecraft.tell(() -> {
                        boolean local = minecraft.isLocalServer();
                        if (minecraft.level != null) {
                            minecraft.level.disconnect();
                        }
                        if (local) {
                            minecraft.disconnect(new GenericMessageScreen(Component.translatable("menu.savingLevel")));
                        } else {
                            minecraft.disconnect();
                        }
                        minecraft.setScreen(new TitleScreen());
                    });
                    return SelfTest.StepResult.pending();
                }
                if (minecraft.level != null || minecraft.player != null || minecraft.getSingleplayerServer() != null) {
                    return t < JOIN_TIMEOUT_TICKS ? SelfTest.StepResult.pending() : SelfTest.StepResult.fail("Welt nicht verlassen");
                }
                String world = (String) state.get("world");
                minecraft.tell(() -> minecraft.createWorldOpenFlows().openWorld(world, () -> minecraft.setScreen(new TitleScreen())));
                next(ctx, "join");
            }
            case "join" -> {
                if (minecraft.player == null || minecraft.level == null || ctx.server() == null || minecraft.screen != null) {
                    return t < JOIN_TIMEOUT_TICKS ? SelfTest.StepResult.pending()
                            : SelfTest.StepResult.fail("Welt nicht wieder betreten, Screen " + (minecraft.screen == null ? "-" : minecraft.screen.getClass().getSimpleName()));
                }
                state.put("round", round + 1);
                state.put("punch", 0);
                ctx.log("Runde " + (round + 1) + ": Welt betreten nach " + t + " Ticks");
                next(ctx, "lying");
            }
            case "lying" -> {
                if (clientDrones(minecraft).isEmpty()) {
                    return t < 200 ? SelfTest.StepResult.pending() : SelfTest.StepResult.fail("Runde " + round + ": liegende Drohne nach dem Betreten nicht am Client");
                }
                state.put("punch", 0);
                if (round >= ROUNDS) {
                    state.put("last", true);
                }
                next(ctx, "aim");
            }
            case "empty" -> {
                return emptyHand(ctx, minecraft, misses);
            }
            default -> {
            }
        }
        return SelfTest.StepResult.pending();
    }

    private static SelfTest.StepResult emptyHand(SelfTest.StepContext ctx, Minecraft minecraft, List<String> misses) {
        Map<String, Object> state = ctx.state();
        int step = (int) state.getOrDefault("empty", 0);
        state.put("empty", step + 1);
        if (step == 0) {
            minecraft.player.getInventory().selected = 1;
            look(minecraft, Vec3.atCenterOf(GROUND).add(0.0, 0.5, 0.0));
            return SelfTest.StepResult.pending();
        }
        if (step == 1) {
            HitResult hit = minecraft.hitResult;
            state.put("emptyHit", hit == null ? "null" : hit.getType().name());
            press(minecraft);
            return SelfTest.StepResult.pending();
        }
        if (step == HOLD_TICKS + 1) {
            release(minecraft);
        }
        if (step < SETTLE_TICKS) {
            return SelfTest.StepResult.pending();
        }
        if (step == SETTLE_TICKS) {
            SERVER.set(null);
            MinecraftServer server = ctx.server();
            if (server == null) {
                return SelfTest.StepResult.fail("kein integrierter Server");
            }
            server.execute(() -> {
                ServerLevel level = server.overworld();
                boolean gone = level.getBlockState(GROUND).isAir();
                level.setBlockAndUpdate(GROUND, Blocks.GRASS_BLOCK.defaultBlockState());
                SERVER.set(gone ? "OK" : "Block blieb: " + level.getBlockState(GROUND));
            });
            return SelfTest.StepResult.pending();
        }
        String result = SERVER.get();
        if (result == null) {
            return SelfTest.StepResult.pending();
        }
        minecraft.player.getInventory().selected = 0;
        if (!result.equals("OK")) {
            misses.add("Gegenprobe leere Hand (Ziel " + state.get("emptyHit") + "): " + result);
        }
        if (!misses.isEmpty()) {
            return SelfTest.StepResult.fail(misses.size() + " Fehlschläge: " + String.join(" ; ", misses));
        }
        ctx.log(ROUNDS + " Runden mit je " + PUNCHES_PER_ROUND + " Schlägen und liegender Drohne nach dem Betreten, Gegenprobe leere Hand bricht den Block");
        return SelfTest.StepResult.pass();
    }

    private static void press(Minecraft minecraft) {
        InputConstants.Key key = InputConstants.getKey(minecraft.options.keyAttack.saveString());
        KeyMapping.set(key, true);
        KeyMapping.click(key);
    }

    private static void release(Minecraft minecraft) {
        KeyMapping.set(InputConstants.getKey(minecraft.options.keyAttack.saveString()), false);
    }

    private static void next(SelfTest.StepContext ctx, String phase) {
        ctx.state().put("phase", phase);
        ctx.state().put("since", ctx.tick() + 1);
    }

    private static String setup(MinecraftServer server) {
        ServerLevel level = server.overworld();
        List<ServerPlayer> players = server.getPlayerList().getPlayers();
        if (players.isEmpty()) {
            return "kein Spieler";
        }
        ServerPlayer player = players.get(0);
        for (BlockPos pos : BlockPos.betweenClosed(GROUND.offset(-4, 1, -4), GROUND.offset(4, 4, 4))) {
            level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
        }
        for (BlockPos pos : BlockPos.betweenClosed(GROUND.offset(-4, 0, -4), GROUND.offset(4, 0, 4))) {
            level.setBlockAndUpdate(pos, Blocks.GRASS_BLOCK.defaultBlockState());
        }
        for (QuadcopterEntity drone : level.getEntitiesOfClass(QuadcopterEntity.class, AREA)) {
            drone.discard();
        }
        player.setGameMode(GameType.CREATIVE);
        player.teleportTo(level, STAND.getX() + 0.5, STAND.getY(), STAND.getZ() + 0.5, 0.0F, 30.0F);
        player.getInventory().setItem(0, ContentTab.presetDrone(DroneBuild.RACER));
        player.getInventory().setItem(1, ItemStack.EMPTY);
        player.getInventory().selected = 0;
        player.inventoryMenu.broadcastChanges();
        return "OK";
    }

    private static String serverBox(MinecraftServer server) {
        List<QuadcopterEntity> drones = server.overworld().getEntitiesOfClass(QuadcopterEntity.class, AREA);
        if (drones.isEmpty()) {
            return "FEHLT: keine Drohne am Server";
        }
        AABB box = drones.get(0).getBoundingBox();
        Vec3 c = box.getCenter();
        return String.format(Locale.ROOT, "%.4f,%.4f,%.4f,%s", c.x, c.y, c.z, fmt(box));
    }

    private static String afterPunch(MinecraftServer server) {
        ServerLevel level = server.overworld();
        int drones = level.getEntitiesOfClass(QuadcopterEntity.class, AREA).size();
        boolean grass = level.getBlockState(GROUND).is(Blocks.GRASS_BLOCK);
        if (!grass) {
            level.setBlockAndUpdate(GROUND, Blocks.GRASS_BLOCK.defaultBlockState());
        }
        for (QuadcopterEntity drone : level.getEntitiesOfClass(QuadcopterEntity.class, AREA)) {
            drone.discard();
        }
        if (drones == 0 && grass) {
            return "OK";
        }
        return (drones == 0 ? "Drohne weg" : "Drohne liegt noch") + ", " + (grass ? "Block da" : "BLOCK ZERSTÖRT");
    }

    private static int serverDrones(SelfTest.StepContext ctx) {
        MinecraftServer server = ctx.server();
        if (server == null) {
            return 0;
        }
        return server.submit(() -> server.overworld().getEntitiesOfClass(QuadcopterEntity.class, AREA).size()).join();
    }

    private static List<QuadcopterEntity> clientDrones(Minecraft minecraft) {
        return minecraft.level == null ? List.of() : minecraft.level.getEntitiesOfClass(QuadcopterEntity.class, AREA);
    }

    private static void look(Minecraft minecraft, Vec3 target) {
        Vec3 eye = minecraft.player.getEyePosition();
        Vec3 d = target.subtract(eye);
        float yaw = (float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90.0F;
        float pitch = (float) (-(Mth.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)) * Mth.RAD_TO_DEG));
        minecraft.player.setYRot(yaw);
        minecraft.player.setXRot(pitch);
        minecraft.player.yRotO = yaw;
        minecraft.player.xRotO = pitch;
        minecraft.player.setYHeadRot(yaw);
        minecraft.player.yHeadRotO = yaw;
    }

    private static String diagnose(Minecraft minecraft, @Nullable String serverBox) {
        List<QuadcopterEntity> drones = clientDrones(minecraft);
        StringBuilder out = new StringBuilder();
        HitResult hit = minecraft.hitResult;
        out.append("Ziel ").append(hit == null ? "null" : hit.getType().name());
        if (hit instanceof EntityHitResult entityHit) {
            out.append(' ').append(entityHit.getEntity().getClass().getSimpleName());
        }
        Entity picked = minecraft.crosshairPickEntity;
        out.append(", Pick ").append(picked == null ? "-" : picked.getClass().getSimpleName());
        out.append(", Client ").append(drones.size());
        for (QuadcopterEntity drone : drones) {
            out.append(' ').append(fmt(drone.getBoundingBox())).append(" id ").append(drone.getId()).append(" alter ").append(drone.tickCount);
        }
        out.append(", Server ").append(serverBox == null ? "-" : serverBox.substring(serverBox.indexOf('[')));
        out.append(", Maus gefangen ").append(minecraft.mouseHandler.isMouseGrabbed());
        return out.toString();
    }

    private static String fmt(AABB box) {
        return String.format(Locale.ROOT, "[%.3f %.3f %.3f .. %.3f %.3f %.3f]", box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ);
    }
}
