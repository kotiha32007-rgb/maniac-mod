package com.maniac.net;

import com.maniac.ManiacMod;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/** Сервер каже гравцеві, що його вдарило струмом (state 1: треба затискати ПКМ) або вже відпустило (0). */
public record TrapStatePayload(int state) implements CustomPayload {
    public static final CustomPayload.Id<TrapStatePayload> ID =
            new CustomPayload.Id<>(Identifier.of(ManiacMod.MOD_ID, "trap_state"));

    public static final PacketCodec<RegistryByteBuf, TrapStatePayload> CODEC = PacketCodec.of(
            (value, buf) -> buf.writeVarInt(value.state()),
            buf -> new TrapStatePayload(buf.readVarInt()));

    @Override
    public CustomPayload.Id<? extends CustomPayload> getId() {
        return ID;
    }
}
