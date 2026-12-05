package com.maniac;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.ShapeContext;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.EnumProperty;
import net.minecraft.state.property.Properties;
import net.minecraft.util.ActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;

import java.util.EnumMap;
import java.util.Map;

/**
 * Гак для підвішування гравців. Ставиться на стіну або стовп приблизно на 2 блоки вище підлоги.
 * Гравець висить перед гаком, у напрямку, куди повернутий блок (до гравця, який його ставив).
 */
public class HookBlock extends Block {
    public static final EnumProperty<Direction> FACING = Properties.HORIZONTAL_FACING;

    private static final Map<Direction, VoxelShape> SHAPES = new EnumMap<>(Direction.class);

    static {
        for (Direction d : new Direction[]{Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST}) {
            SHAPES.put(d, VoxelShapes.union(
                    rotated(d, 4, 2, 12, 12, 16, 16),   // кріпильна пластина
                    rotated(d, 6.5, 6, 3, 9.5, 15.5, 12) // стрічка гака
            ));
        }
    }

    /** Повертає брусок, заданий для напрямку NORTH, до потрібного напрямку. */
    private static VoxelShape rotated(Direction d, double x1, double y1, double z1, double x2, double y2, double z2) {
        return switch (d) {
            case SOUTH -> Block.createCuboidShape(16 - x2, y1, 16 - z2, 16 - x1, y2, 16 - z1);
            case EAST -> Block.createCuboidShape(16 - z2, y1, x1, 16 - z1, y2, x2);
            case WEST -> Block.createCuboidShape(z1, y1, 16 - x2, z2, y2, 16 - x1);
            default -> Block.createCuboidShape(x1, y1, z1, x2, y2, z2);
        };
    }

    public HookBlock(Settings settings) {
        super(settings);
        setDefaultState(getDefaultState().with(FACING, Direction.NORTH));
    }

    @Override
    protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getPlacementState(ItemPlacementContext ctx) {
        return getDefaultState().with(FACING, ctx.getHorizontalPlayerFacing().getOpposite());
    }

    @Override
    protected VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        return SHAPES.get(state.get(FACING));
    }

    @Override
    protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
        if (!world.isClient && player instanceof ServerPlayerEntity sp) {
            ManiacGame.hookUse(sp, (ServerWorld) world, pos, state);
        }
        return ActionResult.SUCCESS;
    }
}
