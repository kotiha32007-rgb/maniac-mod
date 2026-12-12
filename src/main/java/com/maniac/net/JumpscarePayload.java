package com.maniac.net;

import com.maniac.ManiacMod;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/** Скример: показати на екрані хокейну маску на вказану кількість тіків. */
public record JumpscarePayload(int ticks) implements CustomPayload {
    public static final CustomPayload.Id<JumpscarePayload> ID =
            new CustomPayload.Id<>(Identifier.of(ManiacMod.MOD_ID, "jumpscare"));

    public static final PacketCodec<RegistryByteBuf, JumpscarePayload> CODEC = PacketCodec.of(
            (value, buf) -> buf.writeVarInt(value.ticks()),
            buf -> new JumpscarePayload(buf.readVarInt()));

    @Override
    public CustomPayload.Id<? extends CustomPayload> getId() {
        return ID;
    }
}
