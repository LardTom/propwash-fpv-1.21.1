package de.lardtom.propwash.fabric.bp.render;

import de.lardtom.propwash.Constants;
import de.lardtom.propwash.bp.render.client.FpvClient;
import de.lardtom.propwash.bp.render.client.MeshResources;
import de.lardtom.propwash.bp.render.client.RenderSetup;
import de.lardtom.propwash.bp.render.item.ItemMeshRenderer;
import de.lardtom.propwash.drone.DroneModule;
import de.lardtom.propwash.drone.client.render.DroneRenderClient;
import de.lardtom.propwash.drone.client.render.QuadcopterRenderer;
import de.lardtom.propwash.race.RaceModule;
import de.lardtom.propwash.race.client.GateRenderer;
import net.fabricmc.fabric.api.client.model.loading.v1.PreparableModelLoadingPlugin;
import net.fabricmc.fabric.api.client.rendering.v1.BuiltinItemRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ModelState;
import net.minecraft.client.resources.model.UnbakedModel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.Item;
import org.jspecify.annotations.Nullable;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
import de.lardtom.propwash.content.ContentBlocks;
import de.lardtom.propwash.content.client.ChargerPackTint;
import net.fabricmc.fabric.api.client.rendering.v1.ColorProviderRegistry;

public final class FabricRender {
    private FabricRender() {
    }

    public static void init() {
        ColorProviderRegistry.BLOCK.register(ChargerPackTint.COLOR, ContentBlocks.BATTERY_CHARGER.block().get());
        ResourceManagerHelper.get(PackType.CLIENT_RESOURCES).registerReloadListener(new SimpleSynchronousResourceReloadListener() {
            @Override
            public ResourceLocation getFabricId() {
                return Constants.id("mesh");
            }

            @Override
            public void onResourceManagerReload(ResourceManager manager) {
                RenderSetup.reload();
            }
        });
        PreparableModelLoadingPlugin.register(
                (manager, executor) -> CompletableFuture.supplyAsync(() -> RenderSetup.meshStubs(manager), executor),
                (Map<ResourceLocation, String> stubs, net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin.Context context) ->
                        context.modifyModelOnLoad().register((model, ctx) -> {
                            ResourceLocation id = ctx.resourceId();
                            String mesh = id == null ? null : stubs.get(id);
                            return mesh == null ? model : new Unbaked(mesh, model);
                        }));
        List<Item> items = RenderSetup.items();
        for (Item item : items) {
            BuiltinItemRendererRegistry.INSTANCE.register(item, (stack, context, poseStack, buffers, light, overlay) ->
                    ItemMeshRenderer.render(stack, context, poseStack, buffers, light, overlay));
        }
        DroneRenderClient.init();
        FpvClient.init();
        EntityRendererRegistry.register(DroneModule.DRONE.get(), QuadcopterRenderer::new);
        EntityRendererRegistry.register(RaceModule.GATE.get(), GateRenderer::new);
    }

    private record Unbaked(String mesh, UnbakedModel original) implements UnbakedModel {
        @Override
        public Collection<ResourceLocation> getDependencies() {
            return List.of();
        }

        @Override
        public void resolveParents(Function<ResourceLocation, UnbakedModel> resolver) {
        }

        @Override
        public @Nullable BakedModel bake(ModelBaker baker, Function<Material, TextureAtlasSprite> sprites, ModelState state) {
            return new FabricMeshModel(MeshResources.INSTANCE.models().model(this.mesh), state.getRotation().getMatrix(),
                    sprite -> sprites.apply(new Material(InventoryMenu.BLOCK_ATLAS, ResourceLocation.parse(sprite))));
        }
    }
}
