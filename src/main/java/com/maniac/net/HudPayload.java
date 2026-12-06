package com.maniac.net;

import com.maniac.ManiacMod;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/**
 * Сервер каже клієнту стан інтерфейсу.
 * role: 0 нічого, 1 виживший, 2 маньяк.
 * fist, s1, s2, s3: тіків до готовності кулака та скілів.
 * stamina: 0..100.
 * flags: 1 перелом, 2 виснаження, 4 адреналін, 8 лежить/висить/несеться.
 */
public record HudPayload(int role, int fist, int s1, int s2, int s3, int stamina, int flags)
        implements CustomPayload {
    public static final CustomPayload.Id<HudPayload> ID =
            new CustomPayload.Id<>(Identifier.of(ManiacMod.MOD_ID, "hud"));

    public static final PacketCodec<RegistryByteBuf, HudPayload> CODEC = PacketCodec.of(
            (value, buf) -> {
                buf.writeVarInt(value.role());
                buf.writeVarInt(value.fist());
                buf.writeVarInt(value.s1());
                buf.writeVarInt(value.s2());
                buf.writeVarInt(value.s3());
                buf.writeVarInt(value.stamina());
                buf.writeVarInt(value.flags());
            },
            buf -> new HudPayload(buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
                    buf.readVarInt(), buf.readVarInt(), buf.readVarInt()));

    @Override
    public CustomPayload.Id<? extends CustomPayload> getId() {
        return ID;
    }
}
