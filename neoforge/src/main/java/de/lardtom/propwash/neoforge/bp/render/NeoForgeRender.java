package de.lardtom.propwash.neoforge.bp.render;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.vertex.PoseStack;
import de.lardtom.propwash.Constants;
import de.lardtom.propwash.bp.render.client.FpvClient;
import de.lardtom.propwash.bp.render.client.MeshResources;
import de.lardtom.propwash.bp.render.client.RenderSetup;
import de.lardtom.propwash.bp.render.item.ItemMeshRenderer;
import de.lardtom.propwash.bp.render.mesh.MeshModel;
import de.lardtom.propwash.drone.DroneModule;
import de.lardtom.propwash.drone.client.render.DroneRenderClient;
import de.lardtom.propwash.drone.client.render.QuadcopterRenderer;
import de.lardtom.propwash.race.RaceModule;
import de.lardtom.propwash.race.client.GateRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ModelState;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.client.model.geometry.IGeometryBakingContext;
import net.neoforged.neoforge.client.model.geometry.IGeometryLoader;
import net.neoforged.neoforge.client.model.geometry.IUnbakedGeometry;

import java.util.List;
import java.util.function.Function;
import de.lardtom.propwash.content.ContentBlocks;
import de.lardtom.propwash.content.client.ChargerPackTint;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;

public final class NeoForgeRender {
    private static BlockEntityWithoutLevelRenderer renderer;

    private NeoForgeRender() {
    }

    public static void init() {
        IEventBus bus = ModList.get().getModContainerById(Constants.MOD_ID).orElseThrow().getEventBus();
        bus.addListener(NeoForgeRender::loaders);
        bus.addListener(NeoForgeRender::reloads);
        bus.addListener(NeoForgeRender::extensions);
        bus.addListener(NeoForgeRender::renderers);
        bus.addListener(NeoForgeRender::blockColors);
        DroneRenderClient.init();
        FpvClient.init();
    }

    private static void blockColors(RegisterColorHandlersEvent.Block event) {
        event.register(ChargerPackTint.COLOR, ContentBlocks.BATTERY_CHARGER.block().get());
    }

    private static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(DroneModule.DRONE.get(), QuadcopterRenderer::new);
        event.registerEntityRenderer(RaceModule.GATE.get(), GateRenderer::new);
    }

    private static void loaders(ModelEvent.RegisterGeometryLoaders event) {
        event.register(ResourceLocation.parse(RenderSetup.LOADER), new Loader());
    }

    private static void reloads(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener) manager -> RenderSetup.reload());
    }

    private static void extensions(RegisterClientExtensionsEvent event) {
        List<Item> items = RenderSetup.items();
        if (items.isEmpty()) {
            return;
        }
        IClientItemExtensions extensions = new IClientItemExtensions() {
            @Override
            public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                if (renderer == null) {
                    Minecraft mc = Minecraft.getInstance();
                    renderer = new BlockEntityWithoutLevelRenderer(mc.getBlockEntityRenderDispatcher(), mc.getEntityModels()) {
                        @Override
                        public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack poseStack, MultiBufferSource buffers,
                                                 int light, int overlay) {
                            ItemMeshRenderer.render(stack, context, poseStack, buffers, light, overlay);
                        }
                    };
                }
                return renderer;
            }
        };
        event.registerItem(extensions, items.toArray(Item[]::new));
    }

    private static final class Loader implements IGeometryLoader<Geometry> {
        @Override
        public Geometry read(JsonObject json, JsonDeserializationContext context) {
            return new Geometry(json.get("mesh").getAsString());
        }
    }

    private record Geometry(String mesh) implements IUnbakedGeometry<Geometry> {
        @Override
        public BakedModel bake(IGeometryBakingContext context, ModelBaker baker, Function<Material, TextureAtlasSprite> sprites, ModelState state,
                               ItemOverrides overrides) {
            MeshModel model = MeshResources.INSTANCE.models().model(this.mesh);
            return new NeoMeshModel(model, state.getRotation().getMatrix(),
                    sprite -> sprites.apply(new Material(InventoryMenu.BLOCK_ATLAS, ResourceLocation.parse(sprite))));
        }
    }
}
