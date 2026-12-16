package de.lardtom.propwash.dev.loader;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class CreateItemScene {
    private static final String BELT_CONNECTOR = "com.simibubi.create.content.kinetics.belt.item.BeltConnectorItem";

    private CreateItemScene() {
    }

    public static @Nullable String belt(ServerLevel level, BlockPos start, int length) {
        try {
            Class.forName(BELT_CONNECTOR).getMethod("createBelts", net.minecraft.world.level.Level.class, BlockPos.class, BlockPos.class)
                    .invoke(null, level, start, start.east(length - 1));
            return null;
        } catch (ReflectiveOperationException | RuntimeException e) {
            return "Band: " + e;
        }
    }

    public static @Nullable String place(ServerLevel level, BlockPos pos, String block, String... properties) {
        try {
            level.setBlockAndUpdate(pos, block(block, properties));
            return null;
        } catch (RuntimeException e) {
            return block + ": " + e;
        }
    }

    public static @Nullable String insert(ServerLevel level, BlockPos pos, ItemStack stack) {
        try {
            ItemStack rest = handler(level, pos).insertItem(0, stack.copy(), false);
            return rest.isEmpty() ? null : pos.toShortString() + " nimmt " + rest + " nicht";
        } catch (RuntimeException e) {
            return e.getMessage();
        }
    }

    public static List<String> contents(ServerLevel level, BlockPos pos) {
        IItemHandler handler = handler(level, pos);
        List<String> out = new ArrayList<>();
        for (int slot = 0; slot < handler.getSlots(); slot++) {
            ItemStack in = handler.getStackInSlot(slot);
            if (!in.isEmpty()) {
                out.add(BuiltInRegistries.ITEM.getKey(in.getItem()).toString());
            }
        }
        return out;
    }

    private static IItemHandler handler(ServerLevel level, BlockPos pos) {
        IItemHandler handler = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, Direction.UP);
        if (handler == null) {
            throw new IllegalStateException("kein Item-Handler bei " + pos.toShortString() + " (" + level.getBlockState(pos) + ")");
        }
        return handler;
    }

    private static BlockState block(String id, String... properties) {
        Block block = BuiltInRegistries.BLOCK.get(ResourceLocation.parse(id));
        if (block == Blocks.AIR) {
            throw new IllegalStateException("Block " + id + " fehlt");
        }
        BlockState state = block.defaultBlockState();
        for (int i = 0; i < properties.length; i += 2) {
            state = with(state, state.getBlock().getStateDefinition().getProperty(properties[i]), properties[i + 1]);
        }
        return state;
    }

    private static <T extends Comparable<T>> BlockState with(BlockState state, @Nullable Property<T> property, String value) {
        if (property == null) {
            throw new IllegalStateException(state + ": Eigenschaft für " + value + " fehlt");
        }
        Optional<T> parsed = property.getValue(value);
        return state.setValue(property, parsed.orElseThrow(() -> new IllegalStateException(property.getName() + "=" + value)));
    }
}
