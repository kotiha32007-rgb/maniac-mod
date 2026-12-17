package com.maniac;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

public class ManiacCommands {
    public static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                dispatcher.register(CommandManager.literal("maniac")
                        .requires(src -> src.hasPermissionLevel(2))
                        .then(CommandManager.literal("start")
                                .executes(ctx -> start(ctx.getSource(), 3))
                                .then(CommandManager.argument("generators", IntegerArgumentType.integer(1, 20))
                                        .executes(ctx -> start(ctx.getSource(),
                                                IntegerArgumentType.getInteger(ctx, "generators")))))
                        .then(CommandManager.literal("stop").executes(ctx -> {
                            ManiacGame.stop();
                            ctx.getSource().sendFeedback(() -> Text.literal("Раунд зупинено."), true);
                            return 1;
                        }))
                        .then(CommandManager.literal("status").executes(ctx -> {
                            String s = ManiacGame.status();
                            ctx.getSource().sendFeedback(() -> Text.literal(s), false);
                            return 1;
                        }))
                        // тестовий режим для гри в самотності
                        .then(CommandManager.literal("test")
                                .executes(ctx -> startTest(ctx.getSource(), 3))
                                .then(CommandManager.argument("generators", IntegerArgumentType.integer(1, 20))
                                        .executes(ctx -> startTest(ctx.getSource(),
                                                IntegerArgumentType.getInteger(ctx, "generators")))))
                        .then(CommandManager.literal("maniac").executes(ctx ->
                                result(ctx.getSource(), ManiacGame.testBecomeManiac(ctx.getSource().getPlayerOrThrow()))))
                        .then(CommandManager.literal("survivor").executes(ctx ->
                                result(ctx.getSource(), ManiacGame.testBecomeSurvivor(ctx.getSource().getPlayerOrThrow()))))
                        .then(CommandManager.literal("traps").executes(ctx ->
                                result(ctx.getSource(), TrapManager.openMenu(ctx.getSource().getPlayerOrThrow()))))
                        .then(CommandManager.literal("hit").executes(ctx ->
                                result(ctx.getSource(), ManiacGame.testHit(ctx.getSource().getPlayerOrThrow()))))
                        .then(CommandManager.literal("down").executes(ctx ->
                                result(ctx.getSource(), ManiacGame.testDown(ctx.getSource().getPlayerOrThrow()))))
                        .then(CommandManager.literal("hang").executes(ctx ->
                                result(ctx.getSource(), ManiacGame.testHang(ctx.getSource().getPlayerOrThrow()))))
                        .then(CommandManager.literal("revive").executes(ctx ->
                                result(ctx.getSource(), ManiacGame.testRevive(ctx.getSource().getPlayerOrThrow()))))
                        // тестова команда: видати собі по одному кожного предмета
                        .then(CommandManager.literal("give").executes(ctx -> {
                            ServerPlayerEntity p = ctx.getSource().getPlayerOrThrow();
                            Item[] items = {
                                    ModItems.CROWBAR, ModItems.FLASHLIGHT, ModItems.MEDKIT, ModItems.BANDAGE,
                                    ModItems.WRENCH, ModItems.ADRENALINE, ModItems.SHIELD, ModItems.ENERGY_DRINK,
                                    ModItems.SCISSORS, ModItems.GASOLINE, ModItems.GASOLINE
                            };
                            for (Item item : items) {
                                p.giveItemStack(new ItemStack(item));
                            }
                            ctx.getSource().sendFeedback(() -> Text.literal("Видано всі предмети."), false);
                            return 1;
                        }))));
    }

    private static int start(ServerCommandSource source, int generators) {
        String error = ManiacGame.start(source.getServer(), generators);
        if (error != null) {
            source.sendError(Text.literal(error));
            return 0;
        }
        return 1;
    }

    private static int startTest(ServerCommandSource source, int generators) {
        return result(source, ManiacGame.startTest(source.getServer(), generators));
    }

    private static int result(ServerCommandSource source, String error) {
        if (error != null) {
            source.sendError(Text.literal(error));
            return 0;
        }
        return 1;
    }
}
