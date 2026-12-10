package com.maniac.net;

import com.maniac.ManiacMod;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/** Маньяк обрав три різні пастки для слотів 4, 5, 6. */
public record TrapChoicePayload(int a, int b, int c) implements CustomPayload {
    public static final CustomPayload.Id<TrapChoicePayload> ID =
            new CustomPayload.Id<>(Identifier.of(ManiacMod.MOD_ID, "trap_choice"));

    public static final PacketCodec<RegistryByteBuf, TrapChoicePayload> CODEC = PacketCodec.of(
            (value, buf) -> {
                buf.writeVarInt(value.a() + 1);
                buf.writeVarInt(value.b() + 1);
                buf.writeVarInt(value.c() + 1);
            },
            buf -> new TrapChoicePayload(buf.readVarInt() - 1, buf.readVarInt() - 1, buf.readVarInt() - 1));

    @Override
    public CustomPayload.Id<? extends CustomPayload> getId() {
        return ID;
    }
}
