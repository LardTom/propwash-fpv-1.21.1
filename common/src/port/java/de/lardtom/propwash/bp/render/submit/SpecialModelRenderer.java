package de.lardtom.propwash.bp.render.submit;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.serialization.MapCodec;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.world.item.ItemStack;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

import java.util.function.Consumer;

public interface SpecialModelRenderer<T> {
    void submit(@Nullable T argument, PoseStack poseStack, SubmitNodeCollector collector, int lightCoords, int overlayCoords, boolean hasFoil,
                int outlineColor);

    void getExtents(Consumer<Vector3fc> output);

    @Nullable T extractArgument(ItemStack stack);

    interface Unbaked<T> {
        @Nullable SpecialModelRenderer<T> bake(BakingContext context);

        MapCodec<? extends Unbaked<T>> type();
    }

    interface BakingContext {
        EntityModelSet entityModelSet();
    }
}
