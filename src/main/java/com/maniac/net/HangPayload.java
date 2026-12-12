package com.maniac.net;

import com.maniac.ManiacMod;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

import java.util.UUID;

/** Для всіх клієнтів: цей гравець висить у мотузці догори ногами (on) або вже ні. */
public record HangPayload(UUID id, boolean on) implements CustomPayload {
    public static final CustomPayload.Id<HangPayload> ID =
            new CustomPayload.Id<>(Identifier.of(ManiacMod.MOD_ID, "hang"));

    public static final PacketCodec<RegistryByteBuf, HangPayload> CODEC = PacketCodec.of(
            (value, buf) -> {
                buf.writeUuid(value.id());
                buf.writeBoolean(value.on());
            },
            buf -> new HangPayload(buf.readUuid(), buf.readBoolean()));

    @Override
    public CustomPayload.Id<? extends CustomPayload> getId() {
        return ID;
    }
}
