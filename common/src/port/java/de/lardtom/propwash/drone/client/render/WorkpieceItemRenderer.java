package de.lardtom.propwash.drone.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import de.lardtom.propwash.Constants;
import de.lardtom.propwash.bp.content.line.DroneLine;
import de.lardtom.propwash.bp.content.line.DroneLinePlan;
import de.lardtom.propwash.bp.render.submit.SpecialModelRenderer;
import de.lardtom.propwash.bp.render.submit.SubmitNodeCollector;
import de.lardtom.propwash.build.DroneBuild;
import de.lardtom.propwash.build.DronePaint;
import de.lardtom.propwash.build.FrameType;
import de.lardtom.propwash.build.PartInfo;
import de.lardtom.propwash.build.PartWear;
import de.lardtom.propwash.content.BuildSlots;
import de.lardtom.propwash.content.paint.PaintItems;
import de.lardtom.propwash.core.PartCategory;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

import static de.lardtom.propwash.drone.client.render.DroneVisualScale.MM_TO_UNITS;

public final class WorkpieceItemRenderer implements SpecialModelRenderer<WorkpieceItemRenderer.Look> {
    public static final ResourceLocation TYPE = Constants.id("drone_line");
    private static final Set<PartCategory> BUILT = EnumSet.of(PartCategory.FRAME, PartCategory.STACK, PartCategory.MOTOR, PartCategory.PROP,
            PartCategory.VIDEO, PartCategory.BATTERY);
    private static final int MAX_CACHED = 96;
    private static final Map<Key, DroneRenderState> STATES = new HashMap<>();
    private static int generation = Integer.MIN_VALUE;
    private static @Nullable DroneRenderConfig config;
    private static boolean warned;
    static int submitted;
    static @Nullable Look lastSubmitted;

    private final DroneItemRenderer shape;

    public WorkpieceItemRenderer(boolean wall, boolean ground, boolean icon) {
        this.shape = new DroneItemRenderer(wall, ground, icon);
    }

    public record Look(DroneBuild build, DronePaint paint, Set<PartCategory> present) {
        public static final Look EMPTY = new Look(DroneBuild.FREESTYLE, DronePaint.DEFAULT, EnumSet.of(PartCategory.FRAME));

        public Look {
            present = present.isEmpty() ? EnumSet.of(PartCategory.FRAME) : EnumSet.copyOf(present);
        }

        public static Look of(ItemStack stack) {
            List<ItemStack> stacks = DroneLine.stacks(stack);
            List<@Nullable PartInfo> parts = DroneLine.parts(stacks);
            if (parts.isEmpty() || parts.get(BuildSlots.firstSlot(PartCategory.FRAME)) == null) {
                return EMPTY;
            }
            EnumSet<PartCategory> present = DroneLinePlan.present(parts);
            present.retainAll(BUILT);
            DroneBuild build = filled(parts, filled(parts, DroneBuild.FREESTYLE).frame());
            ItemStack frame = stacks.get(BuildSlots.firstSlot(PartCategory.FRAME));
            return new Look(build, PaintItems.paint(frame), present);
        }

        public boolean complete() {
            return this.present.containsAll(BUILT);
        }
    }

    record Key(Look look, DroneItemRenderer.Mode mode) {
    }

    static DroneBuild template(FrameType frame) {
        DroneBuild best = DroneBuild.FREESTYLE;
        int distance = Integer.MAX_VALUE;
        for (DroneBuild preset : DroneBuild.PRESETS) {
            if (preset.frame() == frame) {
                return preset;
            }
            int d = Math.abs(preset.frame().wheelbaseMm - frame.wheelbaseMm);
            if (d < distance) {
                distance = d;
                best = preset;
            }
        }
        return best;
    }

    private static DroneBuild filled(List<@Nullable PartInfo> parts, FrameType frame) {
        return filled(parts, template(frame));
    }

    private static DroneBuild filled(List<@Nullable PartInfo> parts, DroneBuild template) {
        List<@Nullable PartInfo> filler = BuildSlots.layout(template);
        List<@Nullable PartInfo> slots = new ArrayList<>(BuildSlots.COUNT);
        for (int slot = 0; slot < BuildSlots.COUNT; slot++) {
            PartInfo part = slot < BuildSlots.REQUIRED_COUNT && slot < parts.size() ? parts.get(slot) : null;
            slots.add(part != null || slot >= BuildSlots.REQUIRED_COUNT ? part : filler.get(slot));
        }
        return BuildSlots.check(slots).build().orElse(template);
    }

    @Override
    public void submit(@Nullable Look argument, PoseStack poseStack, SubmitNodeCollector submitNodeCollector, int lightCoords,
                       int overlayCoords, boolean hasFoil, int outlineColor) {
        Look look = argument != null ? argument : Look.EMPTY;
        try {
            DroneRenderState state = state(look, this.shape.mode());
            state.lightCoords = lightCoords;
            state.outlineColor = outlineColor;
            poseStack.pushPose();
            if (this.shape.wall() || this.shape.ground()) {
                poseStack.translate(0.5F, 0.5F, 0.5F);
            } else {
                DroneItemRenderer.Reference ref = DroneItemRenderer.reference();
                poseStack.translate(0.5F + ref.x() * MM_TO_UNITS, 0.5F + ref.bottom() * MM_TO_UNITS, 0.5F + ref.z() * MM_TO_UNITS);
            }
            DroneVisuals.submit(state, poseStack, submitNodeCollector);
            poseStack.popPose();
            lastSubmitted = look;
            submitted++;
        } catch (RuntimeException e) {
            if (!warned) {
                warned = true;
                Constants.LOG.error("Werkstück der Drohnen-Linie konnte nicht gezeichnet werden", e);
            }
        }
    }

    @Override
    public void getExtents(Consumer<Vector3fc> output) {
        this.shape.getExtents(output);
    }

    @Override
    public Look extractArgument(ItemStack stack) {
        return Look.of(stack);
    }

    static synchronized DroneRenderState state(Look look, DroneItemRenderer.Mode mode) {
        DroneRenderResources res = DroneVisuals.resources();
        DroneRenderConfig current = DroneRenderConfig.get();
        if (res.generation() != generation || current != config) {
            generation = res.generation();
            config = current;
            STATES.clear();
        }
        Key key = new Key(look, mode);
        DroneRenderState cached = STATES.get(key);
        if (cached != null) {
            return cached;
        }
        DroneItemRenderer.Look full = new DroneItemRenderer.Look(look.build(), PartWear.PRISTINE, look.paint(), true);
        DroneItemRenderer.Fitted fitted = switch (mode) {
            case SLOT -> DroneItemRenderer.fitted(full);
            case ICON -> DroneItemRenderer.iconFitted(full);
            case WALL -> DroneItemRenderer.wallFitted(full);
            case GROUND -> DroneItemRenderer.groundFitted(full);
        };
        DroneRenderState state = new DroneRenderState();
        DroneVisuals.fillPreview(state, look.build(), PartWear.PRISTINE, look.paint(), false);
        state.orientation.identity();
        state.originY = 0.0F;
        state.hidden = false;
        state.isInvisible = false;
        state.pivot.set(fitted.state().pivot);
        state.poseScale = fitted.state().poseScale;
        if (mode == DroneItemRenderer.Mode.ICON && fitted.scale() < DroneItemRenderer.ICON_SHAPES_BELOW) {
            DroneItemRenderer.readableShapes(state, look.build(), res);
        }
        strip(state, look.present());
        if (STATES.size() >= MAX_CACHED) {
            STATES.clear();
        }
        STATES.put(key, state);
        return state;
    }

    static void strip(DroneRenderState state, Set<PartCategory> present) {
        if (!present.contains(PartCategory.STACK)) {
            clear(state.stack);
            clear(state.powerLead.stack);
        }
        if (!present.contains(PartCategory.MOTOR)) {
            for (int i = 0; i < state.motors.length; i++) {
                clear(state.motors[i]);
                state.fpvMotors[i] = FpvGuardMesh.EMPTY;
            }
            state.motorGlow = Shape.EMPTY;
        }
        if (!present.contains(PartCategory.PROP)) {
            for (int i = 0; i < state.props.length; i++) {
                clear(state.props[i]);
                state.propBlur[i] = false;
            }
        }
        if (!present.contains(PartCategory.VIDEO)) {
            clear(state.video);
            clear(state.transmitter);
            clear(state.antenna);
        }
        if (!present.contains(PartCategory.BATTERY)) {
            state.batteryMissing = true;
            clear(state.battery);
        }
    }

    private static void clear(DroneRenderState.PartSlot slot) {
        slot.item = DroneRenderState.PartSlot.NO_ITEM;
        slot.useItem = false;
        slot.solid = Shape.EMPTY;
        slot.translucent = Shape.EMPTY;
    }

    public static int submitted() {
        return submitted;
    }

    public static @Nullable Look lastSubmitted() {
        return lastSubmitted;
    }

    public record Unbaked(boolean wall, boolean ground, boolean icon) implements SpecialModelRenderer.Unbaked<Look> {
        public static final MapCodec<Unbaked> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Codec.BOOL.optionalFieldOf("wall", false).forGetter(Unbaked::wall),
                Codec.BOOL.optionalFieldOf("ground", false).forGetter(Unbaked::ground),
                Codec.BOOL.optionalFieldOf("icon", false).forGetter(Unbaked::icon)
        ).apply(i, Unbaked::new));

        @Override
        public SpecialModelRenderer<Look> bake(SpecialModelRenderer.BakingContext context) {
            return new WorkpieceItemRenderer(this.wall, this.ground, this.icon);
        }

        @Override
        public MapCodec<Unbaked> type() {
            return MAP_CODEC;
        }
    }
}
