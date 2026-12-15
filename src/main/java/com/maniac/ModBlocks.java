package com.maniac;

import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.util.Identifier;
import net.minecraft.util.shape.VoxelShape;

public class ModBlocks {
    // Блоки не ламаються руками (strength -1), тільки через логіку мода
    public static final Block GENERATOR = register("generator",
            new GeneratorBlock(AbstractBlock.Settings.create().strength(-1.0f, 3600000.0f).sounds(BlockSoundGroup.METAL).nonOpaque()));

    public static final Block BOARDS = register("boards",
            new BoardsBlock(AbstractBlock.Settings.create().strength(-1.0f, 3600000.0f).sounds(BlockSoundGroup.WOOD).nonOpaque()));

    public static final Block EXIT_GATE = register("exit_gate",
            new ExitGateBlock(AbstractBlock.Settings.create().strength(-1.0f, 3600000.0f).sounds(BlockSoundGroup.METAL).nonOpaque()));

    public static final Block HOOK = register("hook",
            new HookBlock(AbstractBlock.Settings.create().strength(-1.0f, 3600000.0f).sounds(BlockSoundGroup.CHAIN).nonOpaque()));

    // Пастки маньяка: блоки без предметів і без колізії. Порядок збігається з TrapType.
    public static final Block[] TRAPS = {
            trap("trap_bear", Block.createCuboidShape(1, 0, 1, 15, 4, 15), BlockSoundGroup.CHAIN),
            trap("trap_electric", Block.createCuboidShape(4, 0, 4, 12, 13, 12), BlockSoundGroup.METAL),
            trap("trap_rope", Block.createCuboidShape(5, 0, 5, 11, 16, 11), BlockSoundGroup.WOOL),
            trap("trap_net", Block.createCuboidShape(0, 0, 0, 16, 2, 16), BlockSoundGroup.WOOL),
            trap("trap_glass", Block.createCuboidShape(2, 0, 2, 14, 2, 14), BlockSoundGroup.GLASS),
            trap("trap_mask", Block.createCuboidShape(4, 0, 1, 12, 3, 15), BlockSoundGroup.STONE),
            trap("trap_rope_line", Block.createCuboidShape(6, 0, 6, 10, 16, 10), BlockSoundGroup.WOOL),
            trap("trap_wire_x", Block.createCuboidShape(0, 4, 6, 16, 8, 10), BlockSoundGroup.METAL),
            trap("trap_wire_z", Block.createCuboidShape(6, 4, 0, 10, 8, 16), BlockSoundGroup.METAL)
    };

    private static Block trap(String name, VoxelShape shape, BlockSoundGroup sound) {
        Block block = new TrapBlock(AbstractBlock.Settings.create().strength(-1.0f, 3600000.0f)
                .sounds(sound).nonOpaque().noCollision(), shape);
        return Registry.register(Registries.BLOCK, Identifier.of(ManiacMod.MOD_ID, name), block);
    }

    private static Block register(String name, Block block) {
        Identifier id = Identifier.of(ManiacMod.MOD_ID, name);
        Registry.register(Registries.BLOCK, id, block);
        Registry.register(Registries.ITEM, id, new BlockItem(block, new Item.Settings()));
        return block;
    }

    public static void register() {
        // викликається, щоб завантажити клас і зареєструвати блоки
    }
}
