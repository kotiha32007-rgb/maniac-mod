package com.maniac.net;

import com.maniac.ManiacMod;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/** Клієнт щотіку шле, поки гравець під струмом тримає ПКМ (це не можна визначити на сервері з порожньою рукою). */
public record HoldPayload(int unused) implements CustomPayload {
    public static final CustomPayload.Id<HoldPayload> ID =
            new CustomPayload.Id<>(Identifier.of(ManiacMod.MOD_ID, "hold"));

    public static final PacketCodec<RegistryByteBuf, HoldPayload> CODEC = PacketCodec.of(
            (value, buf) -> buf.writeVarInt(value.unused()),
            buf -> new HoldPayload(buf.readVarInt()));

    @Override
    public CustomPayload.Id<? extends CustomPayload> getId() {
        return ID;
    }
}
