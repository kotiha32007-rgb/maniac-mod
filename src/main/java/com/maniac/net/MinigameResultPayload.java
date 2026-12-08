package com.maniac.net;

import com.maniac.ManiacMod;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/** Клієнт повідомляє серверу результат мінігри. */
public record MinigameResultPayload(boolean success) implements CustomPayload {
    public static final CustomPayload.Id<MinigameResultPayload> ID =
            new CustomPayload.Id<>(Identifier.of(ManiacMod.MOD_ID, "minigame_result"));

    public static final PacketCodec<RegistryByteBuf, MinigameResultPayload> CODEC = PacketCodec.of(
            (value, buf) -> buf.writeBoolean(value.success()),
            buf -> new MinigameResultPayload(buf.readBoolean()));

    @Override
    public CustomPayload.Id<? extends CustomPayload> getId() {
        return ID;
    }
}
