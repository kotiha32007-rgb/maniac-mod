package com.maniac.client;

import com.maniac.net.HudPayload;
import com.maniac.net.MinigamePayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;

public class ManiacClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ClientPlayNetworking.registerGlobalReceiver(HudPayload.ID,
                (payload, context) -> ClientHud.update(payload));

        ClientPlayNetworking.registerGlobalReceiver(MinigamePayload.ID, (payload, context) -> {
            MinecraftClient mc = context.client();
            if (payload.coil() <= 0) {
                if (mc.currentScreen instanceof SkillCheckScreen screen) {
                    screen.closeSilently();
                }
            } else if (!(mc.currentScreen instanceof SkillCheckScreen)) {
                mc.setScreen(new SkillCheckScreen(payload.coil(), payload.total()));
            }
        });

        ClientTickEvents.START_CLIENT_TICK.register(ClientHud::tick);
        HudRenderCallback.EVENT.register(ClientHud::render);
    }
}
