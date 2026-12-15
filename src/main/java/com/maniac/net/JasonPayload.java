package com.maniac.net;

import com.maniac.ManiacMod;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

import java.util.UUID;

/** Для всіх клієнтів: хто зараз маньяк (нульовий UUID = нікого), щоб намалювати його як Джейсона. */
public record JasonPayload(UUID id) implements CustomPayload {
    public static final CustomPayload.Id<JasonPayload> ID =
            new CustomPayload.Id<>(Identifier.of(ManiacMod.MOD_ID, "jason"));

    public static final PacketCodec<RegistryByteBuf, JasonPayload> CODEC = PacketCodec.of(
            (value, buf) -> buf.writeUuid(value.id()),
            buf -> new JasonPayload(buf.readUuid()));

    @Override
    public CustomPayload.Id<? extends CustomPayload> getId() {
        return ID;
    }
}
