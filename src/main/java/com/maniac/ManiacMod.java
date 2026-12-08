package com.maniac;

import com.maniac.net.HudPayload;
import com.maniac.net.MinigamePayload;
import com.maniac.net.MinigameResultPayload;
import com.maniac.net.SkillPayload;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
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

        PayloadTypeRegistry.playS2C().register(HudPayload.ID, HudPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(SkillPayload.ID, SkillPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(MinigamePayload.ID, MinigamePayload.CODEC);
        PayloadTypeRegistry.playC2S().register(MinigameResultPayload.ID, MinigameResultPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(MinigameResultPayload.ID,
                (payload, context) -> ManiacGame.minigameResult(context.player(), payload.success()));
        ServerPlayNetworking.registerGlobalReceiver(SkillPayload.ID,
                (payload, context) -> ManiacGame.useSkill(context.player(), payload.slot()));

        ItemGroupEvents.modifyEntriesEvent(ItemGroups.TOOLS).register(entries -> {
            entries.add(ModItems.CROWBAR);
            entries.add(ModItems.FLASHLIGHT);
            entries.add(ModItems.MEDKIT);
            entries.add(ModItems.BANDAGE);
            entries.add(ModItems.WRENCH);
            entries.add(ModItems.ADRENALINE);
            entries.add(ModItems.SHIELD);
            entries.add(ModItems.ENERGY_DRINK);
            entries.add(ModBlocks.GENERATOR);
            entries.add(ModBlocks.BOARDS);
            entries.add(ModBlocks.EXIT_GATE);
            entries.add(ModBlocks.HOOK);
        });
    }
}
