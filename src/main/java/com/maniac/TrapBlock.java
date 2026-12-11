package com.maniac;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.ShapeContext;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.BooleanProperty;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.BlockView;

/** Блок-пастка (лише вигляд). Без колізії: гравець проходить крізь нього, а логіку веде TrapManager. */
public class TrapBlock extends Block {
    public static final BooleanProperty CLOSED = BooleanProperty.of("closed");

    private final VoxelShape shape;

    public TrapBlock(Settings settings, VoxelShape shape) {
        super(settings);
        this.shape = shape;
        setDefaultState(getDefaultState().with(CLOSED, false));
    }

    @Override
    protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
        builder.add(CLOSED);
    }

    @Override
    protected VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        return shape;
    }
}
