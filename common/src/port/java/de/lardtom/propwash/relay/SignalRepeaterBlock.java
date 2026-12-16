package de.lardtom.propwash.relay;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.FaceAttachedHorizontalDirectionalBlock;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.Map;
import java.util.function.Function;

public class SignalRepeaterBlock extends FaceAttachedHorizontalDirectionalBlock implements EntityBlock {
    public static final MapCodec<SignalRepeaterBlock> CODEC = simpleCodec(SignalRepeaterBlock::new);
    public static final double ANTENNA_HEIGHT = 6.0 / 16.0;
    private static final double[][] WALL_NORTH_BOXES = {{3.0, 4.0, 12.5, 13.0, 12.0, 16.0}, {5.0, 7.5, 8.0, 11.0, 8.5, 12.5}};
    private final Function<BlockState, VoxelShape> shapes;

    public SignalRepeaterBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(FACE, AttachFace.FLOOR));
        Map<BlockState, VoxelShape> byState = this.getShapeForEachState(state -> shape(state.getValue(FACE), state.getValue(FACING)));
        this.shapes = byState::get;
    }

    private static VoxelShape shape(AttachFace face, Direction facing) {
        VoxelShape out = Shapes.empty();
        for (double[] box : WALL_NORTH_BOXES) {
            double[] a = turn(face, facing, box[0], box[1], box[2]);
            double[] b = turn(face, facing, box[3], box[4], box[5]);
            out = Shapes.or(out, Block.box(Math.min(a[0], b[0]), Math.min(a[1], b[1]), Math.min(a[2], b[2]),
                    Math.max(a[0], b[0]), Math.max(a[1], b[1]), Math.max(a[2], b[2])));
        }
        return out;
    }

    private static double[] turn(AttachFace face, Direction facing, double x, double y, double z) {
        double cx = x - 8.0;
        double cy = y - 8.0;
        double cz = z - 8.0;
        double fx = face == AttachFace.CEILING ? -cx : cx;
        double fy = face == AttachFace.FLOOR ? -cz : face == AttachFace.CEILING ? cz : cy;
        double fz = face == AttachFace.WALL ? cz : cy;
        return switch (facing) {
            case EAST -> new double[]{8.0 - fz, 8.0 + fy, 8.0 + fx};
            case SOUTH -> new double[]{8.0 - fx, 8.0 + fy, 8.0 - fz};
            case WEST -> new double[]{8.0 + fz, 8.0 + fy, 8.0 - fx};
            default -> new double[]{8.0 + fx, 8.0 + fy, 8.0 + fz};
        };
    }

    @Override
    protected MapCodec<? extends FaceAttachedHorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACE, FACING);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return this.shapes.apply(state);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos worldPosition, BlockState blockState) {
        return new SignalRepeaterBlockEntity(worldPosition, blockState);
    }

    public static Direction outward(BlockState state) {
        return switch (state.getValue(FACE)) {
            case FLOOR -> Direction.UP;
            case CEILING -> Direction.DOWN;
            case WALL -> state.getValue(FACING);
        };
    }

    public static Vec3 antenna(BlockPos pos, BlockState state) {
        Direction out = outward(state);
        double offset = ANTENNA_HEIGHT - 0.5;
        return new Vec3(pos.getX() + 0.5 + out.getStepX() * offset, pos.getY() + 0.5 + out.getStepY() * offset,
                pos.getZ() + 0.5 + out.getStepZ() * offset);
    }
}
