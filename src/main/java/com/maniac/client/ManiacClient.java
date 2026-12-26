package com.maniac.client;

import com.maniac.net.HudPayload;
import com.maniac.net.HangPayload;
import com.maniac.net.JasonPayload;
import com.maniac.net.TrapStatePayload;
import com.maniac.net.JumpscarePayload;
import com.maniac.net.MinigamePayload;
import com.maniac.net.TrapHudPayload;
import com.maniac.net.TrapMenuPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;

public class ManiacClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        MeshItem.register(com.maniac.ModItems.SHIELD, "shield", 0.5f);
        MeshItem.register(com.maniac.ModItems.CROWBAR, "crowbar", 0.5f);
        MeshItem.register(com.maniac.ModItems.BANDAGE, "bandage", 0.5f);
        MeshItem.register(com.maniac.ModItems.WRENCH, "wrench", 0.5f);
        MeshItem.register(com.maniac.ModItems.ENERGY_DRINK, "energy_drink", 0.5f);
        ClientPlayNetworking.registerGlobalReceiver(HudPayload.ID,
                (payload, context) -> ClientHud.update(payload));

        ClientPlayNetworking.registerGlobalReceiver(MinigamePayload.ID, (payload, context) -> {
            MinecraftClient mc = context.client();
            if (payload.coil() <= 0) {
                if (mc.currentScreen instanceof Minigame screen) {
                    screen.closeSilently();
                }
            } else if (!(mc.currentScreen instanceof Minigame)) {
                mc.setScreen(Minigame.create(payload.coil(), payload.total()));
            }
        });

        ClientPlayNetworking.registerGlobalReceiver(TrapStatePayload.ID,
                (payload, context) -> ClientHud.setShocked(payload.state() == 1));
        ClientPlayNetworking.registerGlobalReceiver(JasonPayload.ID,
                (payload, context) -> ClientHud.setJason(payload.id()));
        ClientPlayNetworking.registerGlobalReceiver(HangPayload.ID,
                (payload, context) -> ClientHud.setHanging(payload.id(), payload.on()));
        ClientPlayNetworking.registerGlobalReceiver(JumpscarePayload.ID,
                (payload, context) -> ClientHud.jumpscare(payload.ticks()));
        ClientPlayNetworking.registerGlobalReceiver(TrapHudPayload.ID,
                (payload, context) -> ClientHud.updateTraps(payload));
        ClientPlayNetworking.registerGlobalReceiver(TrapMenuPayload.ID, (payload, context) -> {
            MinecraftClient mc = context.client();
            if (!(mc.currentScreen instanceof Minigame)) {
                mc.setScreen(new TrapSelectScreen(payload.a(), payload.b(), payload.c()));
            }
        });

        ClientTickEvents.START_CLIENT_TICK.register(ClientHud::tick);
        HudRenderCallback.EVENT.register(ClientHud::render);
    }
}
