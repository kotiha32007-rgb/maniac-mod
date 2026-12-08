package com.maniac.net;

import com.maniac.ManiacMod;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/** Сервер просить клієнта відкрити вікно мінігри (coil 1..total) або закрити його (coil 0). */
public record MinigamePayload(int coil, int total) implements CustomPayload {
    public static final CustomPayload.Id<MinigamePayload> ID =
            new CustomPayload.Id<>(Identifier.of(ManiacMod.MOD_ID, "minigame"));

    public static final PacketCodec<RegistryByteBuf, MinigamePayload> CODEC = PacketCodec.of(
            (value, buf) -> {
                buf.writeVarInt(value.coil());
                buf.writeVarInt(value.total());
            },
            buf -> new MinigamePayload(buf.readVarInt(), buf.readVarInt()));

    @Override
    public CustomPayload.Id<? extends CustomPayload> getId() {
        return ID;
    }
}
