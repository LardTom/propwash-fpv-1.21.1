package de.lardtom.propwash.dev.client;

import de.lardtom.propwash.bando.BandoMapItem;
import de.lardtom.propwash.bando.BandoModule;
import de.lardtom.propwash.dev.SelfTest;
import de.lardtom.propwash.platform.Services;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import net.minecraft.world.phys.AABB;

import java.io.File;
import java.util.List;

public final class BandoSelfTests {
    private static final String SHOT = "propwash-bando-map.png";
    private static final String FRAME = "frame";

    private BandoSelfTests() {
    }

    public static void register() {
        SelfTest.step("bando: Bando-Karte in Hand und Rahmen", 200, ctx -> {
            Minecraft minecraft = Minecraft.getInstance();
            MinecraftServer server = ctx.server();
            if (server == null || minecraft.player == null || minecraft.level == null) {
                return SelfTest.StepResult.fail("keine Welt");
            }
            if (ctx.tick() == 1) {
                server.execute(() -> setUp(server));
                return SelfTest.StepResult.pending();
            }
            ItemStack held = minecraft.player.getMainHandItem();
            if (!(held.getItem() instanceof BandoMapItem)) {
                return ctx.tick() < 100 ? SelfTest.StepResult.pending() : SelfTest.StepResult.fail("keine Bando-Karte in der Hand: " + held);
            }
            if (MapItem.getSavedData(held, minecraft.level) == null) {
                return ctx.tick() < 150 ? SelfTest.StepResult.pending() : SelfTest.StepResult.fail("Kartendaten der Bando-Karte fehlen am Client");
            }
            List<ItemFrame> frames = minecraft.level.getEntitiesOfClass(ItemFrame.class, new AABB(minecraft.player.blockPosition()).inflate(6.0),
                    frame -> frame.getItem().getItem() instanceof BandoMapItem);
            if (frames.isEmpty() || frames.get(0).getFramedMapId(frames.get(0).getItem()) == null) {
                return ctx.tick() < 150 ? SelfTest.StepResult.pending() : SelfTest.StepResult.fail("keine Bando-Karte im Rahmen");
            }
            if (!ctx.state().containsKey(FRAME)) {
                ctx.state().put(FRAME, ctx.tick());
                return SelfTest.StepResult.pending();
            }
            if (ctx.tick() < (int) ctx.state().get(FRAME) + 20) {
                return SelfTest.StepResult.pending();
            }
            Screenshot.grab(Services.PLATFORM.getGameDir().toFile(), SHOT, minecraft.getMainRenderTarget(), message -> {
            });
            ctx.log("Bando-Karte " + held.get(net.minecraft.core.component.DataComponents.MAP_ID) + " in der Hand mit Kartendaten, Rahmen mit Karte "
                    + frames.get(0).getFramedMapId(frames.get(0).getItem()) + ", Bild " + new File(Services.PLATFORM.getGameDir().toFile(), "screenshots/" + SHOT));
            server.execute(() -> tearDown(server));
            return SelfTest.StepResult.pass();
        });
    }

    private static ItemStack map(ServerLevel level, BlockPos center) {
        ItemStack map = MapItem.create(level, center.getX(), center.getZ(), (byte) 0, true, true).transmuteCopy(BandoModule.MAP.get(), 1);
        MapItem.renderBiomePreviewMap(level, map);
        MapItemSavedData.addTargetDecoration(map, center.offset(32, 0, 0), "+", BuiltInRegistries.MAP_DECORATION_TYPE.wrapAsHolder(BandoModule.MAP_DECORATION.get()));
        return map;
    }

    private static void setUp(MinecraftServer server) {
        ServerPlayer player = server.getPlayerList().getPlayers().get(0);
        ServerLevel level = player.serverLevel();
        BlockPos feet = player.blockPosition();
        player.setItemInHand(InteractionHand.MAIN_HAND, map(level, feet));
        BlockPos wall = feet.north(3).above();
        level.setBlockAndUpdate(wall, Blocks.STONE.defaultBlockState());
        ItemFrame frame = new ItemFrame(level, wall.south(), Direction.SOUTH);
        frame.setItem(map(level, feet.offset(64, 0, 0)), false);
        level.addFreshEntity(frame);
        player.teleportTo(level, feet.getX() + 0.5, feet.getY(), feet.getZ() + 0.5, 180.0F, 10.0F);
    }

    private static void tearDown(MinecraftServer server) {
        ServerPlayer player = server.getPlayerList().getPlayers().get(0);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        for (ItemFrame frame : player.serverLevel().getEntitiesOfClass(ItemFrame.class, new AABB(player.blockPosition()).inflate(6.0))) {
            frame.discard();
        }
    }
}
