package de.lardtom.propwash.dev.client.render;

import com.mojang.blaze3d.platform.NativeImage;
import de.lardtom.propwash.dev.SelfTest;
import de.lardtom.propwash.race.CourseElement;
import de.lardtom.propwash.race.CourseRegistry;
import de.lardtom.propwash.race.GateEntity;
import de.lardtom.propwash.race.GateMount;
import de.lardtom.propwash.race.GateSize;
import de.lardtom.propwash.race.RaceModule;
import de.lardtom.propwash.race.client.GateRenderer;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class GateChecks {
    private static final int SETTLE = 20;
    private static final int CHANGED = 40;
    private static final double MIN_SHARE = 0.02;
    private static final double MAX_MAGENTA = 0.05;
    private static final double DISTANCE = 12.0;
    private static final String IDS = "gates";
    private static final String COURSE = "course";
    private static final Placed[] PLACED = {
            new Placed("Kurs-Element Würfel", 11.5, 3.0, CourseElement.CUBE, null, 1),
            new Placed("Gate mittel", 6.5, 4.0, CourseElement.GATE, GateSize.MEDIUM, 2),
            new Placed("Gate groß (Start)", 0.0, 6.0, CourseElement.GATE, GateSize.LARGE, 0),
            new Placed("Gate klein", -6.0, 3.0, CourseElement.GATE, GateSize.SMALL, 3),
            new Placed("Gate-Pol", -10.5, 1.0, CourseElement.GATE_POLE, null, -1)
    };

    private record Placed(String name, double x, double width, CourseElement kind, GateSize size, int index) {
    }

    private GateChecks() {
    }

    public static void register() {
        SelfTest.step("render: Gates klein/mittel/groß, Kurs-Element und Gate-Pol in der Welt (GateRenderer), Bildschirmfoto mit Pixelprüfung", 600,
                ctx -> {
                    Minecraft mc = Minecraft.getInstance();
                    MinecraftServer server = ctx.server();
                    Map<String, Object> state = ctx.state();
                    if (server == null || mc.player == null || mc.level == null) {
                        return SelfTest.StepResult.fail("keine Welt oder kein integrierter Server");
                    }
                    pose(mc);
                    if (ctx.tick() < SETTLE) {
                        return SelfTest.StepResult.pending();
                    }
                    if (!state.containsKey("off")) {
                        state.put("off", photo(mc, "gates-aus"));
                        server.execute(() -> spawn(server, state));
                        return SelfTest.StepResult.pending();
                    }
                    Object ids = state.get(IDS);
                    if (ids instanceof String problem) {
                        return SelfTest.StepResult.fail(problem);
                    }
                    if (!(ids instanceof int[] entityIds)) {
                        return SelfTest.StepResult.pending();
                    }
                    for (int i = 0; i < entityIds.length; i++) {
                        if (!(mc.level.getEntity(entityIds[i]) instanceof GateEntity gate) || gate.inCourse() != PLACED[i].index >= 0) {
                            return SelfTest.StepResult.pending();
                        }
                    }
                    int since = (int) state.computeIfAbsent("seen", key -> ctx.tick());
                    if (ctx.tick() - since < SETTLE) {
                        return SelfTest.StepResult.pending();
                    }
                    Photo off = (Photo) state.get("off");
                    Photo on = photo(mc, "gates-an");
                    Entity first = mc.level.getEntity(entityIds[0]);
                    Object renderer = mc.getEntityRenderDispatcher().getRenderer(first);
                    cleanup(mc, server, entityIds, (Integer) state.get(COURSE));
                    if (!(renderer instanceof GateRenderer)) {
                        return SelfTest.StepResult.fail("Renderer der Gates ist " + renderer.getClass().getName());
                    }
                    double fov = mc.options.fov().get();
                    double halfHeight = Math.tan(Math.toRadians(fov) * 0.5);
                    double halfWidth = halfHeight * on.width() / (double) on.height();
                    List<String> empty = new ArrayList<>();
                    StringBuilder report = new StringBuilder();
                    int magenta = 0;
                    int changed = 0;
                    for (Placed placed : PLACED) {
                        double center = 0.5 - 0.5 * placed.x / (DISTANCE * halfWidth);
                        double half = 0.4 * placed.width / (DISTANCE * halfWidth);
                        int x0 = (int) Math.round((center - half * 0.5) * on.width());
                        int x1 = (int) Math.round((center + half * 0.5) * on.width());
                        int[] counts = on.changes(off, x0, 0, x1, on.height());
                        int pixels = Math.max(1, (x1 - x0) * on.height());
                        double share = counts[0] / (double) pixels;
                        changed += counts[0];
                        magenta += counts[1];
                        report.append(String.format(Locale.ROOT, "%s %.1f %% (x %d–%d), ", placed.name, share * 100.0, x0, x1));
                        if (share < MIN_SHARE) {
                            empty.add(placed.name);
                        }
                    }
                    double magentaShare = changed == 0 ? 0.0 : magenta / (double) changed;
                    report.append(String.format(Locale.ROOT, "Magenta %.1f %%, Fotos %s und %s", magentaShare * 100.0, off.file(), on.file()));
                    if (!empty.isEmpty()) {
                        return SelfTest.StepResult.fail("nicht zu sehen: " + empty + ": " + report);
                    }
                    if (magentaShare > MAX_MAGENTA) {
                        return SelfTest.StepResult.fail("fehlende Texturen: " + report);
                    }
                    ctx.log(report.toString());
                    return SelfTest.StepResult.pass();
                });
        TrailChecks.register();
        RemoteChecks.register();
    }

    private static void spawn(MinecraftServer server, Map<String, Object> state) {
        ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
        ServerLevel level = player.serverLevel();
        CourseRegistry registry = CourseRegistry.get();
        if (registry == null) {
            state.put(IDS, "keine Kurs-Verwaltung auf dem Server");
            return;
        }
        int course = registry.createCourse(CourseRegistry.dimensionOf(level), player);
        state.put(COURSE, course);
        int[] ids = new int[PLACED.length];
        GateEntity[] gates = new GateEntity[PLACED.length];
        for (int i = 0; i < PLACED.length; i++) {
            Placed placed = PLACED[i];
            GateEntity gate = RaceModule.GATE.get().create(level);
            if (gate == null) {
                state.put(IDS, "kein Gate erzeugt");
                return;
            }
            gate.setSize(placed.size == null ? GateSize.MEDIUM : placed.size);
            if (placed.kind != CourseElement.GATE) {
                gate.setKind(placed.kind, 0);
            }
            gate.setMount(GateMount.STANDING, false);
            gate.setCourse(GateEntity.NO_COURSE, GateEntity.NO_INDEX);
            gate.moveTo(player.getX() + placed.x, player.getY(), player.getZ() + DISTANCE, 0.0F, 0.0F);
            level.addFreshEntity(gate);
            ids[i] = gate.getId();
            gates[i] = gate;
        }
        for (int index = 0; index < PLACED.length; index++) {
            for (int i = 0; i < PLACED.length; i++) {
                if (PLACED[i].index == index && registry.appendGate(course, gates[i]) != index) {
                    state.put(IDS, "Gate " + PLACED[i].name + " nicht als Nummer " + (index + 1) + " im Kurs");
                    return;
                }
            }
        }
        state.put(IDS, ids);
    }

    private static void pose(Minecraft mc) {
        LocalPlayer player = mc.player;
        if (player == null) {
            return;
        }
        mc.options.hideGui = true;
        mc.options.setCameraType(CameraType.FIRST_PERSON);
        player.setYRot(0.0F);
        player.yRotO = 0.0F;
        player.setXRot(0.0F);
        player.xRotO = 0.0F;
    }

    private static void cleanup(Minecraft mc, MinecraftServer server, int[] ids, int course) {
        mc.options.hideGui = false;
        server.execute(() -> {
            CourseRegistry registry = CourseRegistry.get();
            if (registry != null) {
                registry.deleteCourse(course);
            }
            for (ServerLevel level : server.getAllLevels()) {
                for (int id : ids) {
                    Entity entity = level.getEntity(id);
                    if (entity != null) {
                        entity.discard();
                    }
                }
            }
        });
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
        int[] changes(Photo before, int x0, int y0, int x1, int y1) {
            int changed = 0;
            int magenta = 0;
            for (int y = Math.max(0, y0); y < Math.min(this.height, y1); y++) {
                for (int x = Math.max(0, x0); x < Math.min(this.width, x1); x++) {
                    int a = this.rgb[y * this.width + x];
                    int b = before.rgb[y * this.width + x];
                    int distance = Math.abs((a >> 16 & 0xFF) - (b >> 16 & 0xFF)) + Math.abs((a >> 8 & 0xFF) - (b >> 8 & 0xFF))
                            + Math.abs((a & 0xFF) - (b & 0xFF));
                    if (distance > CHANGED) {
                        changed++;
                        if ((a >> 16 & 0xFF) > 200 && (a >> 8 & 0xFF) < 60 && (a & 0xFF) > 200) {
                            magenta++;
                        }
                    }
                }
            }
            return new int[]{changed, magenta};
        }
    }
}
