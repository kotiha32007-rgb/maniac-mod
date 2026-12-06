package com.maniac.net;

import com.maniac.ManiacMod;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/** Клієнт каже серверу: маньяк натиснув скіл 0, 1 або 2 (клавіші 1, 2, 3). */
public record SkillPayload(int slot) implements CustomPayload {
    public static final CustomPayload.Id<SkillPayload> ID =
            new CustomPayload.Id<>(Identifier.of(ManiacMod.MOD_ID, "skill"));

    public static final PacketCodec<RegistryByteBuf, SkillPayload> CODEC = PacketCodec.of(
            (value, buf) -> buf.writeVarInt(value.slot()),
            buf -> new SkillPayload(buf.readVarInt()));

    @Override
    public CustomPayload.Id<? extends CustomPayload> getId() {
        return ID;
    }
}
