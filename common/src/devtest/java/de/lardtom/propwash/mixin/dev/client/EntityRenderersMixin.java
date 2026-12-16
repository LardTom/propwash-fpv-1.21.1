package de.lardtom.propwash.mixin.dev.client;

import de.lardtom.propwash.drone.DroneModule;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraft.world.entity.EntityType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.HashMap;
import java.util.Map;

@Mixin(EntityRenderers.class)
public abstract class EntityRenderersMixin {
    @Inject(method = "createEntityRenderers", at = @At("RETURN"), cancellable = true)
    private static void propwash$invisibleDroneUntilRendered(EntityRendererProvider.Context context,
                                                             CallbackInfoReturnable<Map<EntityType<?>, EntityRenderer<?>>> cir) {
        EntityType<?> drone = DroneModule.DRONE.get();
        if (cir.getReturnValue().containsKey(drone)) {
            return;
        }
        Map<EntityType<?>, EntityRenderer<?>> renderers = new HashMap<>(cir.getReturnValue());
        renderers.put(drone, new NoopRenderer<>(context));
        cir.setReturnValue(Map.copyOf(renderers));
    }
}
