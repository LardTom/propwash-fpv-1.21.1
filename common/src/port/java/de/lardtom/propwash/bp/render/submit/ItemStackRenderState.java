package de.lardtom.propwash.bp.render.submit;

import com.mojang.blaze3d.vertex.PoseStack;
import de.lardtom.propwash.bp.render.mesh.MeshTransform;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

import java.util.Arrays;
import java.util.function.Consumer;
import java.util.function.Supplier;

public class ItemStackRenderState {
    ItemDisplayContext displayContext = ItemDisplayContext.NONE;
    private int activeLayerCount;
    private boolean animated;
    private @Nullable AABB cachedModelBoundingBox;
    private LayerRenderState[] layers = new LayerRenderState[]{new LayerRenderState()};
    private ItemStack fallback = ItemStack.EMPTY;

    public void ensureCapacity(int requestedCount) {
        int current = this.layers.length;
        int required = this.activeLayerCount + requestedCount;
        if (required > current) {
            this.layers = Arrays.copyOf(this.layers, required);
            for (int i = current; i < required; i++) {
                this.layers[i] = new LayerRenderState();
            }
        }
    }

    public LayerRenderState newLayer() {
        this.ensureCapacity(1);
        return this.layers[this.activeLayerCount++];
    }

    public void clear() {
        this.displayContext = ItemDisplayContext.NONE;
        for (int i = 0; i < this.activeLayerCount; i++) {
            this.layers[i].clear();
        }
        this.activeLayerCount = 0;
        this.animated = false;
        this.cachedModelBoundingBox = null;
        this.fallback = ItemStack.EMPTY;
    }

    public void setFallback(ItemStack stack, ItemDisplayContext context) {
        this.fallback = stack;
        this.displayContext = context;
    }

    public ItemDisplayContext displayContext() {
        return this.displayContext;
    }

    public void setAnimated() {
        this.animated = true;
    }

    public boolean isAnimated() {
        return this.animated;
    }

    public boolean isEmpty() {
        return this.activeLayerCount == 0;
    }

    public boolean usesBlockLight() {
        return this.layers[0].usesBlockLight;
    }

    public void visitExtents(Consumer<Vector3fc> output) {
        Vector3f scratch = new Vector3f();
        for (int i = 0; i < this.activeLayerCount; i++) {
            LayerRenderState layer = this.layers[i];
            PoseStack.Pose pose = new PoseStack().last();
            layer.applyTransform(pose);
            Matrix4f transform = pose.pose();
            for (Vector3fc extent : layer.extents.get()) {
                output.accept(scratch.set(extent).mulPosition(transform));
            }
        }
    }

    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int lightCoords, int overlayCoords, int outlineColor) {
        if (this.activeLayerCount == 0 && !this.fallback.isEmpty() && collector instanceof ImmediateCollector immediate) {
            Minecraft minecraft = Minecraft.getInstance();
            minecraft.getItemRenderer().renderStatic(this.fallback, this.displayContext, lightCoords, overlayCoords, poseStack, immediate.buffers(),
                    minecraft.level, 0);
            return;
        }
        for (int i = 0; i < this.activeLayerCount; i++) {
            this.layers[i].submit(poseStack, collector, lightCoords, overlayCoords, outlineColor);
        }
    }

    public AABB getModelBoundingBox() {
        if (this.cachedModelBoundingBox != null) {
            return this.cachedModelBoundingBox;
        }
        float[] box = {Float.MAX_VALUE, Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE};
        this.visitExtents(v -> {
            box[0] = Math.min(box[0], v.x());
            box[1] = Math.min(box[1], v.y());
            box[2] = Math.min(box[2], v.z());
            box[3] = Math.max(box[3], v.x());
            box[4] = Math.max(box[4], v.y());
            box[5] = Math.max(box[5], v.z());
        });
        AABB aabb = box[0] <= box[3] ? new AABB(box[0], box[1], box[2], box[3], box[4], box[5]) : AABB.ofSize(Vec3.ZERO, 0.0, 0.0, 0.0);
        this.cachedModelBoundingBox = aabb;
        return aabb;
    }

    public enum FoilType {
        NONE,
        STANDARD,
        SPECIAL
    }

    public class LayerRenderState {
        private static final float DEG = (float) (Math.PI / 180.0);
        private static final Vector3fc[] NO_EXTENTS = new Vector3fc[0];
        public static final Supplier<Vector3fc[]> NO_EXTENTS_SUPPLIER = () -> NO_EXTENTS;
        public static final int[] EMPTY_TINTS = new int[0];
        private ItemQuads quads = ItemQuads.EMPTY;
        private boolean usesBlockLight;
        private MeshTransform itemTransform = MeshTransform.NONE;
        private boolean noTransform = true;
        private final Matrix4f localTransform = new Matrix4f();
        private FoilType foilType = FoilType.NONE;
        private @Nullable IntList tintLayers;
        private @Nullable SpecialModelRenderer<Object> specialRenderer;
        private @Nullable Object argumentForSpecialRendering;
        private Supplier<Vector3fc[]> extents = NO_EXTENTS_SUPPLIER;

        public void clear() {
            this.quads = ItemQuads.EMPTY;
            this.foilType = FoilType.NONE;
            this.specialRenderer = null;
            this.argumentForSpecialRendering = null;
            if (this.tintLayers != null) {
                this.tintLayers.clear();
            }
            this.usesBlockLight = false;
            this.itemTransform = MeshTransform.NONE;
            this.noTransform = true;
            this.localTransform.identity();
            this.extents = NO_EXTENTS_SUPPLIER;
        }

        public void setQuads(ItemQuads quads) {
            this.quads = quads;
        }

        public void setUsesBlockLight(boolean usesBlockLight) {
            this.usesBlockLight = usesBlockLight;
        }

        public void setExtents(Supplier<Vector3fc[]> extents) {
            this.extents = extents;
        }

        public void setItemTransform(@Nullable MeshTransform transform) {
            this.noTransform = transform == null;
            this.itemTransform = transform == null ? MeshTransform.NONE : transform;
        }

        public void setLocalTransform(Matrix4fc transform) {
            this.localTransform.set(transform);
        }

        public void setFoilType(FoilType foilType) {
            this.foilType = foilType;
        }

        public IntList tintLayers() {
            if (this.tintLayers == null) {
                this.tintLayers = new IntArrayList();
            }
            return this.tintLayers;
        }

        @SuppressWarnings("unchecked")
        public <T> void setupSpecialModel(SpecialModelRenderer<T> renderer, @Nullable T argument) {
            this.specialRenderer = (SpecialModelRenderer<Object>) renderer;
            this.argumentForSpecialRendering = argument;
        }

        void submit(PoseStack poseStack, SubmitNodeCollector collector, int lightCoords, int overlayCoords, int outlineColor) {
            poseStack.pushPose();
            this.applyTransform(poseStack.last());
            if (this.specialRenderer != null) {
                this.specialRenderer.submit(this.argumentForSpecialRendering, poseStack, collector, lightCoords, overlayCoords,
                        this.foilType != FoilType.NONE, outlineColor);
            } else {
                int[] tints = this.tintLayers != null ? this.tintLayers.toIntArray() : EMPTY_TINTS;
                collector.submitItem(poseStack, ItemStackRenderState.this.displayContext, lightCoords, overlayCoords, outlineColor, tints, this.quads,
                        this.foilType);
            }
            poseStack.popPose();
        }

        private void applyTransform(PoseStack.Pose pose) {
            Matrix4f matrix = new Matrix4f();
            if (!this.noTransform && this.itemTransform != MeshTransform.NONE) {
                ItemDisplayContext context = ItemStackRenderState.this.displayContext;
                boolean left = context == ItemDisplayContext.THIRD_PERSON_LEFT_HAND || context == ItemDisplayContext.FIRST_PERSON_LEFT_HAND;
                Vector3fc t = this.itemTransform.translation();
                Vector3fc r = this.itemTransform.rotation();
                Vector3fc s = this.itemTransform.scale();
                matrix.translate(left ? -t.x() : t.x(), t.y(), t.z());
                matrix.rotate(new Quaternionf().rotationXYZ(r.x() * DEG, (left ? -r.y() : r.y()) * DEG, (left ? -r.z() : r.z()) * DEG));
                matrix.scale(s.x(), s.y(), s.z());
            }
            matrix.translate(-0.5F, -0.5F, -0.5F);
            matrix.mul(this.localTransform);
            pose.pose().mul(matrix);
            pose.normal().mul(new org.joml.Matrix3f(matrix).invert().transpose());
        }
    }
}
