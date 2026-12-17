package com.maniac;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;

/**
 * Раніше: серверне GeckoLib-тіло Джейсона. Тепер вигляд Джейсона робить клієнт
 * (client/JasonMesh.java), тому методи порожні. Їх викликає ManiacGame.
 */
public final class JasonBody {
    private JasonBody() {}

    public static void tick(MinecraftServer srv, ServerPlayerEntity maniac) {
    }

    public static void swing() {
    }

    public static void clear() {
    }
}
