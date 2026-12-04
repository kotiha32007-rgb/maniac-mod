package com.maniac;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.item.ItemGroups;

public class ManiacMod implements ModInitializer {
    public static final String MOD_ID = "maniac";

    @Override
    public void onInitialize() {
        ModBlocks.register();
        ModItems.register();
        ManiacCommands.register();
        ManiacGame.registerEvents();

        ItemGroupEvents.modifyEntriesEvent(ItemGroups.TOOLS).register(entries -> {
            entries.add(ModItems.CROWBAR);
            entries.add(ModBlocks.GENERATOR);
            entries.add(ModBlocks.BOARDS);
            entries.add(ModBlocks.EXIT_GATE);
        });
    }
}
