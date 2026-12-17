package com.maniac;

import com.maniac.entity.JasonBodyEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;

/** Серверна частина: тримає візуальне тіло Джейсона на місці маньяка. */
public final class JasonBody {
    private static JasonBodyEntity body;

    private JasonBody() {}

    /** Викликається щотіку. maniac == null означає, що тіла бути не повинно. */
    public static void tick(MinecraftServer srv, ServerPlayerEntity maniac) {
        if (maniac == null || !maniac.isAlive()) {
            clear();
            return;
        }
        ServerWorld world = maniac.getServerWorld();
        if (body != null && (body.isRemoved() || body.getWorld() != world)) {
            clear();
        }
        if (body == null) {
            JasonBodyEntity e = ModEntities.JASON_BODY.create(world);
            if (e == null) return;
            e.refreshPositionAndAngles(maniac.getX(), maniac.getY(), maniac.getZ(), maniac.getYaw(), 0.0f);
            world.spawnEntity(e);
            body = e;
        }
        body.refreshPositionAndAngles(maniac.getX(), maniac.getY(), maniac.getZ(), maniac.getYaw(), maniac.getPitch());
        body.setHeadYaw(maniac.getHeadYaw());
        body.setBodyYaw(maniac.getBodyYaw());
    }

    /** Замах мачете (при ударі кулаком). */
    public static void swing() {
        if (body != null && !body.isRemoved()) {
            body.triggerAnim("attack", "swing");
        }
    }

    public static void clear() {
        if (body != null) {
            body.discard();
            body = null;
        }
    }
}
