package de.lardtom.propwash.dev.client.render;

import com.mojang.blaze3d.platform.NativeImage;
import de.lardtom.propwash.build.DroneBuild;
import de.lardtom.propwash.dev.SelfTest;
import de.lardtom.propwash.drone.DroneModule;
import de.lardtom.propwash.drone.QuadcopterEntity;
import de.lardtom.propwash.drone.client.trail.TrailClient;
import de.lardtom.propwash.drone.client.trail.TrailConfig;
import de.lardtom.propwash.drone.client.trail.TrailRenderer;
import de.lardtom.propwash.server.WorldRules;
import de.lardtom.propwash.server.WorldRulesS2C;
import de.lardtom.propwash.server.client.ClientWorldRules;
import de.lardtom.propwash.server.rules.WorldRuleSpecs;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Entity;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;

public final class TrailChecks {
    private static final int SETTLE = 20;
    private static final int FLIGHT = 80;
    private static final int CHANGED = 30;
    private static final double MIN_SHARE = 0.0005;
    private static final double AHEAD = 9.0;
    private static final double RADIUS = 3.5;
    private static final double LIFT = 3.0;
    private static final String DRONE = "drone";
    private static final String RULE = "rule";
    private static final String KNOWN = "known";
    private static final String ENABLED = "enabled";
    private static final String START = "start";
    private static final String FROZEN = "frozen";
    private static final String WITH = "with";

    private TrailChecks() {
    }

    public static void register() {
        SelfTest.step("render: Drohnen-Spur hinter einer kreisenden Drohne (TrailRenderer, RenderType wie drone_trail), Bildschirmfoto mit und ohne Spur",
                900, ctx -> {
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
                    if (!state.containsKey(RULE)) {
                        state.put(ENABLED, TrailConfig.get().enabled);
                        state.put(RULE, WorldRules.get(server, WorldRuleSpecs.DRONE_TRAILS));
                        state.put(KNOWN, ClientWorldRules.INSTANCE.known());
                        setRule(mc, server, 1, true);
                        TrailClient.setEnabled(true);
                        return SelfTest.StepResult.pending();
                    }
                    if (!TrailClient.ruleOn()) {
                        return ctx.tick() > 200 ? finish(mc, server, state, SelfTest.StepResult.fail("Welt-Regel drone_trails kommt nicht am Client an"))
                                : SelfTest.StepResult.pending();
                    }
                    if (!state.containsKey(DRONE)) {
                        QuadcopterEntity drone = DroneModule.DRONE.get().create(mc.level);
                        if (drone == null) {
                            return finish(mc, server, state, SelfTest.StepResult.fail("keine Drohne erzeugt"));
                        }
                        drone.setBuild(DroneBuild.FREESTYLE);
                        drone.setArmed(true);
                        place(drone, mc.player, 0.0, true);
                        mc.level.addEntity(drone);
                        state.put(DRONE, drone);
                        state.put(START, ctx.tick());
                        return SelfTest.StepResult.pending();
                    }
                    QuadcopterEntity drone = (QuadcopterEntity) state.get(DRONE);
                    int flown = ctx.tick() - (int) state.get(START);
                    if (flown < FLIGHT) {
                        drone.setArmed(true);
                        place(drone, mc.player, flown * 0.09, false);
                        return SelfTest.StepResult.pending();
                    }
                    place(drone, mc.player, FLIGHT * 0.09, true);
                    if (!state.containsKey(FROZEN)) {
                        state.put(FROZEN, ctx.tick());
                        return SelfTest.StepResult.pending();
                    }
                    int frozen = ctx.tick() - (int) state.get(FROZEN);
                    if (frozen < 2) {
                        return SelfTest.StepResult.pending();
                    }
                    if (!state.containsKey(WITH)) {
                        boolean drawn = TrailRenderer.drawn(drone.getId());
                        String describe = TrailRenderer.describe(drone.getId()) + ", Quads " + TrailRenderer.lastQuads() + ", Spuren "
                                + TrailRenderer.lastTrailsDrawn();
                        if (!drawn || TrailRenderer.lastQuads() <= 0) {
                            return finish(mc, server, state, SelfTest.StepResult.fail("Spur nicht gezeichnet: " + describe));
                        }
                        state.put(WITH, photo(mc, "spur-an"));
                        state.put("describe", describe);
                        TrailClient.setEnabled(false);
                        return SelfTest.StepResult.pending();
                    }
                    if (frozen < 6) {
                        return SelfTest.StepResult.pending();
                    }
                    Photo with = (Photo) state.get(WITH);
                    Photo without = photo(mc, "spur-aus");
                    int changed = with.changed(without);
                    double share = changed / (double) (with.width() * with.height());
                    String report = String.format(Locale.ROOT, "%s, %d Pixel nur mit Spur (%.2f %%), Fotos %s und %s", state.get("describe"), changed,
                            share * 100.0, with.file(), without.file());
                    if (share < MIN_SHARE) {
                        return finish(mc, server, state, SelfTest.StepResult.fail("Spur nicht zu sehen: " + report));
                    }
                    ctx.log(report);
                    return finish(mc, server, state, SelfTest.StepResult.pass());
                });
    }

    private static void place(QuadcopterEntity drone, LocalPlayer player, double angle, boolean hold) {
        double x = player.getX() + RADIUS * Math.cos(angle);
        double y = player.getY() + LIFT + 0.8 * Math.sin(angle * 2.0);
        double z = player.getZ() + AHEAD + RADIUS * Math.sin(angle);
        if (hold) {
            drone.setPos(x, y, z);
            drone.xo = x;
            drone.yo = y;
            drone.zo = z;
            drone.xOld = x;
            drone.yOld = y;
            drone.zOld = z;
            return;
        }
        drone.xOld = drone.getX();
        drone.yOld = drone.getY();
        drone.zOld = drone.getZ();
        drone.xo = drone.getX();
        drone.yo = drone.getY();
        drone.zo = drone.getZ();
        drone.setPos(x, y, z);
    }

    private static SelfTest.StepResult finish(Minecraft mc, MinecraftServer server, Map<String, Object> state, SelfTest.StepResult result) {
        mc.options.hideGui = false;
        if (state.get(DRONE) instanceof QuadcopterEntity drone && mc.level != null) {
            mc.level.removeEntity(drone.getId(), Entity.RemovalReason.DISCARDED);
        }
        if (state.get(ENABLED) instanceof Boolean enabled) {
            TrailClient.setEnabled(enabled);
        }
        if (state.get(RULE) instanceof Integer rule) {
            setRule(mc, server, rule, Boolean.TRUE.equals(state.get(KNOWN)));
        }
        return result;
    }

    private static void setRule(Minecraft mc, MinecraftServer server, int value, boolean send) {
        server.execute(() -> {
            WorldRules.set(server, WorldRuleSpecs.DRONE_TRAILS, value);
            WorldRulesS2C payload = new WorldRulesS2C(false, WorldRules.entries(server));
            mc.execute(() -> {
                if (send) {
                    ClientWorldRules.INSTANCE.accept(payload);
                } else {
                    ClientWorldRules.INSTANCE.clear();
                }
            });
        });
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
        player.setXRot(-10.0F);
        player.xRotO = -10.0F;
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
        int changed(Photo other) {
            int changed = 0;
            for (int i = 0; i < this.rgb.length; i++) {
                int a = this.rgb[i];
                int b = other.rgb[i];
                int distance = Math.abs((a >> 16 & 0xFF) - (b >> 16 & 0xFF)) + Math.abs((a >> 8 & 0xFF) - (b >> 8 & 0xFF))
                        + Math.abs((a & 0xFF) - (b & 0xFF));
                if (distance > CHANGED) {
                    changed++;
                }
            }
            return changed;
        }
    }
}
