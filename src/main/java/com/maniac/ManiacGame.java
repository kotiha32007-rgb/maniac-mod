package com.maniac;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.GameMode;

import java.util.*;

/** Уся логіка раунду: ролі, генератори, втеча, перемога. */
public final class ManiacGame {
    private static final Random RANDOM = new Random();
    private static final int REPAIR_PER_USE = 2;   // % за одне натискання (~кожні 4 тіки)
    private static final int STUN_TICKS = 20 * 5;  // 5 секунд

    private static boolean running = false;
    private static MinecraftServer server;
    private static UUID maniac;
    private static int required = 3;

    private static final Set<UUID> alive = new HashSet<>();
    private static final Set<UUID> escaped = new HashSet<>();
    private static final Map<BlockPos, Integer> progress = new HashMap<>();
    private static final Set<BlockPos> done = new HashSet<>();

    private ManiacGame() {}

    // ---------- керування раундом ----------

    /** Повертає текст помилки або null, якщо все добре. */
    public static String start(MinecraftServer srv, int generators) {
        List<ServerPlayerEntity> players = new ArrayList<>(srv.getPlayerManager().getPlayerList());
        if (players.size() < 2) return "Потрібно щонайменше 2 гравці.";
        if (running) return "Раунд уже йде. Спочатку /maniac stop.";

        server = srv;
        reset();
        running = true;
        required = generators;

        ServerPlayerEntity chosen = players.get(RANDOM.nextInt(players.size()));
        maniac = chosen.getUuid();

        for (ServerPlayerEntity p : players) {
            p.changeGameMode(GameMode.ADVENTURE);
            p.clearStatusEffects();
            p.setHealth(p.getMaxHealth());
            if (p == chosen) {
                p.giveItemStack(new ItemStack(Items.IRON_SWORD));
                p.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED,
                        StatusEffectInstance.INFINITE, 0, false, false));
                p.sendMessage(Text.literal("§cТи МАНЬЯК! Знайди й убий усіх, не дай їм утекти."), false);
            } else {
                alive.add(p.getUuid());
                p.sendMessage(Text.literal("§aТи ВИЖИВШИЙ! Полагодь генераторів: " + generators + " і втікай через ворота."), false);
            }
        }
        broadcast("§eРаунд почався! Генераторів потрібно полагодити: " + generators);
        return null;
    }

    public static void stop() {
        if (server != null) {
            for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
                p.changeGameMode(GameMode.SURVIVAL);
                p.clearStatusEffects();
            }
            broadcast("§7Раунд зупинено.");
        }
        reset();
    }

    public static String status() {
        if (!running) return "Раунд не йде.";
        return "Живих виживших: " + alive.size() + ", втекло: " + escaped.size()
                + ", генераторів: " + done.size() + "/" + required;
    }

    private static void reset() {
        running = false;
        maniac = null;
        alive.clear();
        escaped.clear();
        progress.clear();
        done.clear();
    }

    // ---------- дії гравців ----------

    public static boolean isManiac(ServerPlayerEntity p) {
        return running && p.getUuid().equals(maniac);
    }

    public static void repair(ServerPlayerEntity p, ServerWorld world, BlockPos pos) {
        if (!running) { p.sendMessage(Text.literal("§7Раунд не почався."), true); return; }
        if (isManiac(p)) { p.sendMessage(Text.literal("§cМаньяк не вміє ремонтувати."), true); return; }
        if (!alive.contains(p.getUuid())) return;
        if (done.contains(pos)) { p.sendMessage(Text.literal("§aЦей генератор уже полагоджено."), true); return; }

        int value = progress.merge(pos.toImmutable(), REPAIR_PER_USE, Integer::sum);
        if (value >= 100) {
            progress.remove(pos);
            done.add(pos.toImmutable());
            world.playSound(null, pos, SoundEvents.BLOCK_BEACON_ACTIVATE, SoundCategory.BLOCKS, 1.0f, 1.0f);
            broadcast("§aГенератор полагоджено! (" + done.size() + "/" + required + ")");
            if (done.size() >= required) {
                broadcast("§6Усі генератори готові! Ворота виходу відкриті, тікайте!");
            }
        } else {
            world.playSound(null, pos, SoundEvents.BLOCK_ANVIL_PLACE, SoundCategory.BLOCKS, 0.3f, 1.6f);
            p.sendMessage(Text.literal("§eРемонт: " + value + "%"), true);
        }
    }

    public static void tryEscape(ServerPlayerEntity p) {
        if (!running || !alive.contains(p.getUuid())) return;
        if (done.size() < required) {
            p.sendMessage(Text.literal("§cВорота зачинені. Генераторів: " + done.size() + "/" + required), true);
            return;
        }
        alive.remove(p.getUuid());
        escaped.add(p.getUuid());
        p.changeGameMode(GameMode.SPECTATOR);
        broadcast("§a" + p.getName().getString() + " утік!");
        checkEnd();
    }

    public static void stun(ServerPlayerEntity maniacPlayer) {
        maniacPlayer.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, STUN_TICKS, 9, false, true));
        maniacPlayer.addStatusEffect(new StatusEffectInstance(StatusEffects.WEAKNESS, STUN_TICKS, 9, false, false));
        maniacPlayer.addStatusEffect(new StatusEffectInstance(StatusEffects.BLINDNESS, 40, 0, false, false));
        broadcast("§bМаньяка оглушено на " + (STUN_TICKS / 20) + " секунд!");
    }

    // ---------- події ----------

    public static void registerEvents() {
        ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) -> {
            if (!running || !(entity instanceof ServerPlayerEntity p)) return true;

            if (alive.contains(p.getUuid())) {
                alive.remove(p.getUuid());
                p.setHealth(p.getMaxHealth());
                p.changeGameMode(GameMode.SPECTATOR);
                broadcast("§c" + p.getName().getString() + " загинув!");
                checkEnd();
                return false; // скасовуємо справжню смерть
            }
            if (p.getUuid().equals(maniac)) {
                p.setHealth(p.getMaxHealth()); // маньяк безсмертний
                return false;
            }
            return true;
        });

        ServerPlayConnectionEvents.DISCONNECT.register((handler, srv) -> {
            if (!running) return;
            UUID id = handler.getPlayer().getUuid();
            if (alive.remove(id)) {
                broadcast("§7" + handler.getPlayer().getName().getString() + " вийшов із гри.");
                checkEnd();
            }
        });
    }

    private static void checkEnd() {
        if (!alive.isEmpty()) return;
        if (escaped.isEmpty()) {
            broadcast("§4§lМАНЬЯК ПЕРЕМІГ! Усіх виживших убито.");
        } else {
            broadcast("§6§lРаунд завершено. Втекло виживших: " + escaped.size());
        }
        stop();
    }

    private static void broadcast(String msg) {
        if (server != null) {
            server.getPlayerManager().broadcast(Text.literal(msg), false);
        }
    }
}
