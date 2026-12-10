package com.maniac.net;

import com.maniac.ManiacMod;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/** Для хотбара маньяка: які пастки в слотах 4, 5, 6 і скільки тіків лишилось до перезарядки. */
public record TrapHudPayload(int a, int b, int c, int cd1, int cd2, int cd3) implements CustomPayload {
    public static final CustomPayload.Id<TrapHudPayload> ID =
            new CustomPayload.Id<>(Identifier.of(ManiacMod.MOD_ID, "trap_hud"));

    public static final PacketCodec<RegistryByteBuf, TrapHudPayload> CODEC = PacketCodec.of(
            (value, buf) -> {
                buf.writeVarInt(value.a() + 1);
                buf.writeVarInt(value.b() + 1);
                buf.writeVarInt(value.c() + 1);
                buf.writeVarInt(value.cd1());
                buf.writeVarInt(value.cd2());
                buf.writeVarInt(value.cd3());
            },
            buf -> new TrapHudPayload(buf.readVarInt() - 1, buf.readVarInt() - 1, buf.readVarInt() - 1,
                    buf.readVarInt(), buf.readVarInt(), buf.readVarInt()));

    @Override
    public CustomPayload.Id<? extends CustomPayload> getId() {
        return ID;
    }
}
