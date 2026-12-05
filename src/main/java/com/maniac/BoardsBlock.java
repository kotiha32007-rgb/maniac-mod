package com.maniac;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.ShapeContext;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.EnumProperty;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.BlockView;

/** Забиті дошки: тонка панель посередині блока, повертається за напрямком гравця. */
public class BoardsBlock extends Block {
    public static final EnumProperty<Direction.Axis> AXIS = Properties.HORIZONTAL_AXIS;

    // Видима форма: висота 16 пікселів, товщина 3 пікселі по центру
    private static final VoxelShape SHAPE_Z = Block.createCuboidShape(0, 0, 6.5, 16, 16, 9.5);
    private static final VoxelShape SHAPE_X = Block.createCuboidShape(6.5, 0, 0, 9.5, 16, 16);
    // Форма колізії вища (24 пікселі = 1,5 блока), щоб не можна було перестрибнути
    private static final VoxelShape COLLISION_Z = Block.createCuboidShape(0, 0, 6.5, 16, 24, 9.5);
    private static final VoxelShape COLLISION_X = Block.createCuboidShape(6.5, 0, 0, 9.5, 24, 16);

    public BoardsBlock(Settings settings) {
        super(settings);
        setDefaultState(getDefaultState().with(AXIS, Direction.Axis.Z));
    }

    @Override
    protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
        builder.add(AXIS);
    }

    @Override
    public BlockState getPlacementState(ItemPlacementContext ctx) {
        return getDefaultState().with(AXIS, ctx.getHorizontalPlayerFacing().getAxis());
    }

    @Override
    protected VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        return state.get(AXIS) == Direction.Axis.X ? SHAPE_X : SHAPE_Z;
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        return state.get(AXIS) == Direction.Axis.X ? COLLISION_X : COLLISION_Z;
    }
}
