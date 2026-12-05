package com.maniac;

import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.util.Identifier;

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
