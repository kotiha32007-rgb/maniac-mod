package com.maniac;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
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
}
