package com.maniac.net;

import com.maniac.ManiacMod;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/** Сервер просить маньяка відкрити вікно вибору пасток; a, b, c це поточний вибір. */
public record TrapMenuPayload(int a, int b, int c) implements CustomPayload {
    public static final CustomPayload.Id<TrapMenuPayload> ID =
            new CustomPayload.Id<>(Identifier.of(ManiacMod.MOD_ID, "trap_menu"));

    public static final PacketCodec<RegistryByteBuf, TrapMenuPayload> CODEC = PacketCodec.of(
            (value, buf) -> {
                buf.writeVarInt(value.a() + 1);
                buf.writeVarInt(value.b() + 1);
                buf.writeVarInt(value.c() + 1);
            },
            buf -> new TrapMenuPayload(buf.readVarInt() - 1, buf.readVarInt() - 1, buf.readVarInt() - 1));

    @Override
    public CustomPayload.Id<? extends CustomPayload> getId() {
        return ID;
    }
}
