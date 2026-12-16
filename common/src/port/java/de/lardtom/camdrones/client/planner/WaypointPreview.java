package de.lardtom.camdrones.client.planner;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import de.lardtom.camdrones.logic.mission.Mission;
import de.lardtom.camdrones.logic.mission.PointOfInterest;
import de.lardtom.camdrones.logic.mission.Waypoint;
import de.lardtom.camdrones.logic.mission.WaypointTasks;
import de.lardtom.camdrones.logic.nav.CurvedTurn;
import de.lardtom.camdrones.planner.PlannerItems;
import de.lardtom.camdrones.planner.model.FieldText;
import de.lardtom.camdrones.planner.model.TabletState;
import de.lardtom.camdrones.planner.model.WaypointField;
import de.lardtom.camdrones.planner.model.WaypointPlacement;
import de.lardtom.propwash.core.client.ClientBus;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.OptionalInt;

public final class WaypointPreview {
    public static final double MAX_DISTANCE = 192.0;
    public static final int PATH = 0xFFFFBB00;
    public static final int PATH_LOOP = 0xA0FFBB00;
    public static final int MARKER = 0xFFFFFFFF;
    public static final int MARKER_FIRST = 0xFF5BC85B;
    public static final int MARKER_AIMED = 0xFFF2665E;
    public static final int DROP = 0x80B0B0B0;
    public static final int POI = 0xFF4EA1F3;
    public static final float LINE_WIDTH = 2.5F;
    public static final float MARKER_SIZE = 8.0F;
    public static final float AIMED_SIZE = 12.0F;
    public static final float LABEL_SCALE = 0.5F;
    public static final double LABEL_LIFT = 0.7;
    public static final double TASK_LIFT = 0.45;
    public static final int TASK = 0xFF7FD7FF;
    public static final float TASK_SCALE = 0.5F;

    public static final int CIRCLE_SEGMENTS = 48;
    public static final float TEXT_UNIT = 0.025F;

    private static int drawn;
    private static boolean hooked;
    private static List<Shape> shapes = List.of();

    private WaypointPreview() {
    }

    public static int lastDrawn() {
        return drawn;
    }

    public static ItemStack heldPlanner(LocalPlayer player) {
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack stack = player.getItemInHand(hand);
            if (PlannerItems.isPlanner(stack)) {
                return stack;
            }
        }
        return ItemStack.EMPTY;
    }

    public static void tick(LocalPlayer player) {
        drawn = 0;
        shapes = List.of();
        hook();
        if (!PlannerItems.registered() || !CamClientConfig.get().previewMarkers()) {
            return;
        }
        ItemStack stack = heldPlanner(player);
        if (stack.isEmpty()) {
            return;
        }
        TabletState state = PlannerClient.tabletState(player, stack);
        Mission mission = state.activeMission();
        if (mission.isEmpty() && mission.pointsOfInterest().isEmpty()) {
            return;
        }
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getViewVector(1.0F);
        OptionalInt aimed = player.isSecondaryUseActive()
                ? WaypointPlacement.pick(mission.waypoints(), eye.x, eye.y, eye.z, look.x, look.y, look.z, WaypointPlacement.MARKER_REACH,
                WaypointPlacement.MARKER_RADIUS)
                : OptionalInt.empty();
        List<Shape> out = new ArrayList<>();
        emit(player.level(), player.position(), mission, aimed, out);
        shapes = List.copyOf(out);
    }

    static void emit(Level level, Vec3 viewer, Mission mission, OptionalInt aimed, List<Shape> out) {
        List<Waypoint> waypoints = mission.waypoints();
        path(viewer, CurvedTurn.path(mission, null), PATH, out);
        path(viewer, CurvedTurn.loopPath(mission), PATH_LOOP, out);
        for (int i = 0; i < waypoints.size(); i++) {
            Waypoint w = waypoints.get(i);
            Vec3 pos = new Vec3(w.x(), w.y(), w.z());
            if (!near(viewer, pos)) {
                continue;
            }
            boolean hit = aimed.isPresent() && aimed.getAsInt() == i;
            int color = hit ? MARKER_AIMED : i == 0 ? MARKER_FIRST : MARKER;
            out.add(new Point(pos, color, hit ? AIMED_SIZE : MARKER_SIZE));
            int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING, (int) Math.floor(w.x()), (int) Math.floor(w.z()));
            if (ground < pos.y - 0.5) {
                out.add(new Line(pos, new Vec3(pos.x, ground, pos.z), DROP));
            }
            out.add(new Text(Integer.toString(i + 1), pos.add(0.0, LABEL_LIFT, 0.0), color, LABEL_SCALE));
            WaypointTasks.Due due = WaypointTasks.due(mission, i);
            if (due.any()) {
                out.add(new Text(taskLabel(due), pos.add(0.0, LABEL_LIFT + TASK_LIFT, 0.0), TASK, TASK_SCALE));
            }
            drawn++;
        }
        List<PointOfInterest> points = mission.pointsOfInterest();
        for (int i = 0; i < points.size(); i++) {
            PointOfInterest p = points.get(i);
            Vec3 pos = new Vec3(p.x(), p.y(), p.z());
            if (!near(viewer, pos)) {
                continue;
            }
            if (p.radius() > 0.0) {
                circle(pos, p.radius(), POI, out);
            }
            out.add(new Point(pos, POI, MARKER_SIZE));
            out.add(new Text("P" + (i + 1), pos.add(0.0, LABEL_LIFT, 0.0), POI, LABEL_SCALE));
            drawn++;
        }
    }

    private static void path(Vec3 viewer, List<double[]> points, int color, List<Shape> out) {
        for (int i = 1; i < points.size(); i++) {
            double[] a = points.get(i - 1);
            double[] b = points.get(i);
            Vec3 from = new Vec3(a[0], a[1], a[2]);
            Vec3 to = new Vec3(b[0], b[1], b[2]);
            if (near(viewer, from) || near(viewer, to)) {
                out.add(new Line(from, to, color));
            }
        }
    }

    public static String taskLabel(WaypointTasks.Due due) {
        List<String> parts = new ArrayList<>();
        if (due.light() != Waypoint.Light.NONE) {
            String light = I18n.get(FieldText.PREFIX + "value.light." + due.light().name().toLowerCase(Locale.ROOT));
            parts.add(I18n.get(FieldText.PREFIX + "support.marker.light", light));
        }
        if (due.accessory() > 0 && due.everyTicks() > 0) {
            String separator = I18n.get(FieldText.PREFIX + "decimal");
            String seconds = WaypointField.seconds(due.everyTicks(), separator.length() == 1 ? separator.charAt(0) : '.');
            parts.add(I18n.get(FieldText.PREFIX + "support.marker.every", due.accessory(), due.everyTicks(), seconds));
        } else if (due.accessory() > 0) {
            parts.add(I18n.get(FieldText.PREFIX + (due.repeated() ? "support.marker.repeated" : "support.marker.accessory"), due.accessory()));
        }
        if (due.release()) {
            parts.add(I18n.get(FieldText.PREFIX + "support.marker.release"));
        }
        return String.join(" · ", parts);
    }

    private static boolean near(Vec3 viewer, Vec3 pos) {
        return viewer.distanceToSqr(pos) <= MAX_DISTANCE * MAX_DISTANCE;
    }

    private static void circle(Vec3 center, double radius, int color, List<Shape> out) {
        Vec3 last = null;
        for (int i = 0; i <= CIRCLE_SEGMENTS; i++) {
            double a = i * 2.0 * Math.PI / CIRCLE_SEGMENTS;
            Vec3 next = new Vec3(center.x + Math.cos(a) * radius, center.y, center.z + Math.sin(a) * radius);
            if (last != null) {
                out.add(new Line(last, next, color));
            }
            last = next;
        }
    }

    public static List<Shape> shapes() {
        return shapes;
    }

    private static synchronized void hook() {
        if (!hooked) {
            hooked = true;
            ClientBus.SUBMIT_WORLD_GEOMETRY.register(WaypointPreview::submit);
        }
    }

    static void submit(PoseStack poseStack, MultiBufferSource.BufferSource buffers, Camera camera, DeltaTracker deltaTracker) {
        List<Shape> current = shapes;
        Minecraft minecraft = Minecraft.getInstance();
        if (current.isEmpty() || minecraft.player == null || WaypointPreview.heldPlanner(minecraft.player).isEmpty()) {
            return;
        }
        Vec3 eye = camera.getPosition();
        Matrix4f pose = poseStack.last().pose();
        VertexConsumer lines = buffers.getBuffer(RenderType.lines());
        for (Shape shape : current) {
            if (shape instanceof Line line) {
                line(lines, pose, eye, line);
            }
        }
        buffers.endBatch(RenderType.lines());
        double pixel = 2.0 * Math.tan(Math.toRadians(minecraft.options.fov().get()) / 2.0) / Math.max(1, minecraft.getWindow().getHeight());
        Quaternionf facing = camera.rotation();
        VertexConsumer quads = buffers.getBuffer(RenderType.debugQuads());
        for (Shape shape : current) {
            if (shape instanceof Point point) {
                point(quads, eye, facing, pixel, point);
            }
        }
        buffers.endBatch(RenderType.debugQuads());
        Font font = minecraft.font;
        for (Shape shape : current) {
            if (shape instanceof Text text) {
                text(font, buffers, poseStack, eye, facing, text);
            }
        }
        buffers.endBatch();
    }

    private static void line(VertexConsumer buffer, Matrix4f pose, Vec3 eye, Line line) {
        float x0 = (float) (line.from().x - eye.x);
        float y0 = (float) (line.from().y - eye.y);
        float z0 = (float) (line.from().z - eye.z);
        float x1 = (float) (line.to().x - eye.x);
        float y1 = (float) (line.to().y - eye.y);
        float z1 = (float) (line.to().z - eye.z);
        Vector3f normal = new Vector3f(x1 - x0, y1 - y0, z1 - z0);
        if (normal.lengthSquared() < 1.0E-8F) {
            return;
        }
        normal.normalize();
        buffer.addVertex(pose, x0, y0, z0).setColor(line.color()).setNormal(normal.x, normal.y, normal.z);
        buffer.addVertex(pose, x1, y1, z1).setColor(line.color()).setNormal(normal.x, normal.y, normal.z);
    }

    private static void point(VertexConsumer buffer, Vec3 eye, Quaternionf facing, double pixel, Point point) {
        Vec3 rel = point.pos().subtract(eye);
        float half = (float) (point.size() * 0.5 * pixel * rel.length());
        Matrix4f pose = new Matrix4f().translation((float) rel.x, (float) rel.y, (float) rel.z).rotate(facing);
        buffer.addVertex(pose, -half, -half, 0.0F).setColor(point.color());
        buffer.addVertex(pose, -half, half, 0.0F).setColor(point.color());
        buffer.addVertex(pose, half, half, 0.0F).setColor(point.color());
        buffer.addVertex(pose, half, -half, 0.0F).setColor(point.color());
    }

    private static void text(Font font, MultiBufferSource buffers, PoseStack poseStack, Vec3 eye, Quaternionf facing, Text text) {
        if (text.text().isEmpty()) {
            return;
        }
        Vec3 rel = text.pos().subtract(eye);
        float scale = TEXT_UNIT * text.scale() * 2.0F;
        poseStack.pushPose();
        poseStack.translate(rel.x, rel.y, rel.z);
        poseStack.mulPose(facing);
        poseStack.scale(scale, -scale, scale);
        float x = -font.width(text.text()) / 2.0F;
        font.drawInBatch(text.text(), x, -font.lineHeight / 2.0F, text.color(), false, poseStack.last().pose(), buffers,
                Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT);
        poseStack.popPose();
    }

    public sealed interface Shape permits Line, Point, Text {
    }

    public record Line(Vec3 from, Vec3 to, int color) implements Shape {
    }

    public record Point(Vec3 pos, int color, float size) implements Shape {
    }

    public record Text(String text, Vec3 pos, int color, float scale) implements Shape {
    }
}
