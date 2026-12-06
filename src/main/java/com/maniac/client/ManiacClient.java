package com.maniac.client;

import com.maniac.net.HudPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;

public class ManiacClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ClientPlayNetworking.registerGlobalReceiver(HudPayload.ID,
                (payload, context) -> ClientHud.update(payload));
        ClientTickEvents.START_CLIENT_TICK.register(ClientHud::tick);
        HudRenderCallback.EVENT.register(ClientHud::render);
    }
}
