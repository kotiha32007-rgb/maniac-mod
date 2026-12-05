package com.maniac;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.damage.DamageTypes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.GameMode;
import net.minecraft.world.GameRules;

import java.util.*;

/** Уся логіка раунду: ролі, удари, стаміна, перелом, генератори, втеча, перемога. */
public final class ManiacGame {
    private static final Random RANDOM = new Random();

    // ---- налаштування (легко змінити) ----
    private static final int REPAIR_PER_USE = 2;            // % за одне натискання (без ключа)
    private static final int STUN_TICKS = 20 * 5;           // оглушення маньяка ломом, 5 с
    private static final int FIST_COOLDOWN_TICKS = 20 * 10; // перезарядка кулака після влучання, 10 с
    private static final float STAMINA_MAX = 100f;
    private static final float STAMINA_DRAIN = 0.6f;        // за тік бігу
    private static final float STAMINA_REGEN = 0.35f;       // за тік відпочинку
    private static final int STAMINA_REGEN_DELAY = 20;      // тіків після бігу до відновлення
    private static final float FRACTURE_FALL_DAMAGE = 3.0f; // ~падіння з висоти 6+ блоків
    private static final int ADRENALINE_TICKS = 20 * 8;     // 8 с

    private static boolean running = false;
    private static MinecraftServer server;
    private static UUID maniac;
    private static int required = 3;
    private static long fistReadyAt = 0;
    private static long stunUntil = 0;
    private static boolean regenOverridden = false;
    private static boolean savedRegen = true;

    private static final Set<UUID> alive = new HashSet<>();
    private static final Set<UUID> escaped = new HashSet<>();
    private static final Map<BlockPos, Integer> progress = new HashMap<>();
    private static final Set<BlockPos> done = new HashSet<>();
    private static final Map<UUID, PlayerState> states = new HashMap<>();

    /** Стан виживаючого: стаміна, перелом, адреналін. */
    private static final class PlayerState {
        float stamina = STAMINA_MAX;
        boolean exhausted = false;
        boolean fractured = false;
        int sinceSprint = STAMINA_REGEN_DELAY;
        long adrenalineUntil = 0;
    }

    private ManiacGame() {}

    private static PlayerState state(UUID id) {
        return states.computeIfAbsent(id, k -> new PlayerState());
    }

    private static long now() {
        return server != null ? server.getTicks() : 0;
    }

    public static EquipmentSlot slotFor(Hand hand) {
        return hand == Hand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND;
    }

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

        // вимикаємо природне відновлення здоров'я (лікування лише аптечкою)
        GameRules.BooleanRule rule = srv.getGameRules().get(GameRules.NATURAL_REGENERATION);
        savedRegen = rule.get();
        rule.set(false, srv);
        regenOverridden = true;

        ServerPlayerEntity chosen = players.get(RANDOM.nextInt(players.size()));
        maniac = chosen.getUuid();

        for (ServerPlayerEntity p : players) {
            p.changeGameMode(GameMode.ADVENTURE);
            p.clearStatusEffects();
            p.setHealth(p.getMaxHealth());
            if (p == chosen) {
                // маньяк без предметів: б'є кулаком
                p.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED,
                        StatusEffectInstance.INFINITE, 0, false, false));
                p.sendMessage(Text.literal("§cТи МАНЬЯК! Б'єш кулаком: кожен удар забирає 1/3 здоров'я."), false);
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
                p.getHungerManager().setFoodLevel(20);
            }
            if (regenOverridden) {
                server.getGameRules().get(GameRules.NATURAL_REGENERATION).set(savedRegen, server);
                regenOverridden = false;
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
        fistReadyAt = 0;
        stunUntil = 0;
        alive.clear();
        escaped.clear();
        progress.clear();
        done.clear();
        states.clear();
    }

    // ---------- запити для предметів ----------

    public static boolean isManiac(ServerPlayerEntity p) {
        return running && p.getUuid().equals(maniac);
    }

    public static boolean isSurvivor(ServerPlayerEntity p) {
        return running && alive.contains(p.getUuid());
    }

    public static ServerPlayerEntity getManiac(MinecraftServer srv) {
        if (!running || maniac == null || srv == null) return null;
        return srv.getPlayerManager().getPlayer(maniac);
    }

    public static boolean isStunned() {
        return running && now() < stunUntil;
    }

    public static boolean hasFracture(ServerPlayerEntity p) {
        return isSurvivor(p) && state(p.getUuid()).fractured;
    }

    public static void cureFracture(ServerPlayerEntity p) {
        state(p.getUuid()).fractured = false;
    }

    public static void heal(ServerPlayerEntity p) {
        p.heal(p.getMaxHealth() / 3.0f);
    }

    public static void refillStamina(ServerPlayerEntity p) {
        PlayerState s = state(p.getUuid());
        s.stamina = STAMINA_MAX;
        s.exhausted = false;
    }

    public static void useAdrenaline(ServerPlayerEntity p) {
        state(p.getUuid()).adrenalineUntil = now() + ADRENALINE_TICKS;
        // Швидкість V = +100% = ×2
        p.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, ADRENALINE_TICKS, 4, false, true));
        p.sendMessage(Text.literal("§6Адреналін! Швидкість ×2 на 8 секунд."), true);
    }

    public static void stun(ServerPlayerEntity maniacPlayer) {
        stunUntil = now() + STUN_TICKS;
        maniacPlayer.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, STUN_TICKS, 9, false, true));
        maniacPlayer.addStatusEffect(new StatusEffectInstance(StatusEffects.WEAKNESS, STUN_TICKS, 9, false, false));
        broadcast("§bМаньяка оглушено на " + (STUN_TICKS / 20) + " секунд!");
    }

    // ---------- дії гравців ----------

    public static void repair(ServerPlayerEntity p, ServerWorld world, BlockPos pos) {
        if (!running) { p.sendMessage(Text.literal("§7Раунд не почався."), true); return; }
        if (isManiac(p)) { p.sendMessage(Text.literal("§cМаньяк не вміє ремонтувати."), true); return; }
        if (!alive.contains(p.getUuid())) return;
        BlockPos key = pos.toImmutable();
        if (done.contains(key)) { p.sendMessage(Text.literal("§aЦей генератор уже полагоджено."), true); return; }

        // Гайковий ключ у руці: ремонт вдвічі швидший, міцність 100 витрачається пропорційно роботі
        ItemStack held = p.getMainHandStack();
        boolean wrench = held.isOf(ModItems.WRENCH);
        int add = wrench ? REPAIR_PER_USE * 2 : REPAIR_PER_USE;

        int current = progress.getOrDefault(key, 0);
        int updated = Math.min(100, current + add);
        int applied = updated - current;
        progress.put(key, updated);
        if (wrench && applied > 0) {
            held.damage(applied, p, EquipmentSlot.MAINHAND);
        }

        if (updated >= 100) {
            progress.remove(key);
            done.add(key);
            world.playSound(null, pos, SoundEvents.BLOCK_BEACON_ACTIVATE, SoundCategory.BLOCKS, 1.0f, 1.0f);
            broadcast("§aГенератор полагоджено! (" + done.size() + "/" + required + ")");
            if (done.size() >= required) {
                broadcast("§6Усі генератори готові! Ворота виходу відкриті, тікайте!");
            }
        } else {
            world.playSound(null, pos, SoundEvents.BLOCK_ANVIL_PLACE, SoundCategory.BLOCKS, 0.3f, 1.6f);
            p.sendMessage(Text.literal("§eРемонт: " + updated + "%" + (wrench ? " (з ключем)" : "")), true);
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

    // ---------- удар маньяка ----------

    private static void handleManiacHit(ServerPlayerEntity attacker, ServerPlayerEntity victim) {
        long t = now();
        if (t < stunUntil) {
            attacker.sendMessage(Text.literal("§bТи оглушений!"), true);
            return;
        }
        if (t < fistReadyAt) {
            long left = (fistReadyAt - t + 19) / 20;
            attacker.sendMessage(Text.literal("§cКулак перезаряджається: " + left + " с"), true);
            return;
        }
        // влучання по гравцю запускає перезарядку кулака
        fistReadyAt = t + FIST_COOLDOWN_TICKS;

        // Щит у руці поглинає удар
        for (Hand hand : Hand.values()) {
            ItemStack stack = victim.getStackInHand(hand);
            if (stack.isOf(ModItems.SHIELD)) {
                stack.damage(1, victim, slotFor(hand));
                victim.getWorld().playSound(null, victim.getBlockPos(), SoundEvents.ITEM_SHIELD_BLOCK,
                        SoundCategory.PLAYERS, 1.0f, 1.0f);
                victim.sendMessage(Text.literal("§bЩит поглинув удар!"), true);
                attacker.sendMessage(Text.literal("§7Щит заблокував удар."), true);
                return;
            }
        }

        victim.stopUsingItem(); // лікування чи бандаж переривається
        victim.getWorld().playSound(null, victim.getBlockPos(), SoundEvents.ENTITY_PLAYER_HURT,
                SoundCategory.PLAYERS, 1.0f, 1.0f);
        float newHealth = victim.getHealth() - victim.getMaxHealth() / 3.0f;
        if (newHealth <= 0.1f) {
            eliminate(victim);
        } else {
            victim.setHealth(newHealth);
            attacker.sendMessage(Text.literal("§aВлучив!"), true);
        }
    }

    private static void eliminate(ServerPlayerEntity p) {
        alive.remove(p.getUuid());
        p.setHealth(p.getMaxHealth());
        p.changeGameMode(GameMode.SPECTATOR);
        broadcast("§c" + p.getName().getString() + " загинув!");
        checkEnd();
    }

    // ---------- події ----------

    public static void registerEvents() {
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
            if (!running || !(entity instanceof ServerPlayerEntity victim)) return true;
            if (!alive.contains(victim.getUuid())) return true;

            // Падіння: шкоди здоров'ю немає, але з великої висоти буде перелом
            if (source.isOf(DamageTypes.FALL)) {
                if (amount >= FRACTURE_FALL_DAMAGE) {
                    PlayerState s = state(victim.getUuid());
                    if (!s.fractured) {
                        s.fractured = true;
                        victim.sendMessage(Text.literal("§cПерелом! Бігати не можна. Потрібен бандаж."), false);
                    }
                }
                return false;
            }

            Entity attacker = source.getAttacker();
            if (attacker instanceof ServerPlayerEntity a) {
                if (isManiac(a)) {
                    handleManiacHit(a, victim);
                }
                return false; // шкоду між виживаючими блокуємо, удар маньяка рахуємо самі
            }
            return true;
        });

        ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) -> {
            if (!running || !(entity instanceof ServerPlayerEntity p)) return true;
            if (alive.contains(p.getUuid())) {
                eliminate(p);
                return false;
            }
            if (p.getUuid().equals(maniac)) {
                p.setHealth(p.getMaxHealth());
                return false;
            }
            return true;
        });

        ServerTickEvents.END_SERVER_TICK.register(ManiacGame::tick);

        ServerPlayConnectionEvents.DISCONNECT.register((handler, srv) -> {
            if (!running) return;
            UUID id = handler.getPlayer().getUuid();
            states.remove(id);
            if (alive.remove(id)) {
                broadcast("§7" + handler.getPlayer().getName().getString() + " вийшов із гри.");
                checkEnd();
            }
        });
    }

    /** Щотіку: стаміна й перелом виживших, нескінченне здоров'я маньяка. */
    private static void tick(MinecraftServer srv) {
        if (!running) return;
        long t = srv.getTicks();

        for (ServerPlayerEntity p : srv.getPlayerManager().getPlayerList()) {
            UUID id = p.getUuid();

            if (id.equals(maniac)) {
                p.setHealth(p.getMaxHealth());
                p.getHungerManager().setFoodLevel(20);
                if (t < fistReadyAt && t >= stunUntil) {
                    long left = (fistReadyAt - t + 19) / 20;
                    p.sendMessage(Text.literal("§7Кулак: " + left + " с"), true);
                }
                continue;
            }
            if (!alive.contains(id)) continue;

            PlayerState s = state(id);
            boolean adrenaline = t < s.adrenalineUntil;
            boolean sprinting = p.isSprinting();

            if (sprinting && !adrenaline) {
                s.sinceSprint = 0;
                s.stamina -= STAMINA_DRAIN;
                if (s.stamina <= 0) {
                    s.stamina = 0;
                    s.exhausted = true;
                }
            } else {
                s.sinceSprint++;
                if (s.sinceSprint >= STAMINA_REGEN_DELAY) {
                    s.stamina = Math.min(STAMINA_MAX, s.stamina + STAMINA_REGEN);
                }
            }
            if (s.exhausted && s.stamina >= 20f) s.exhausted = false;

            boolean canSprint = !s.fractured && (adrenaline || !s.exhausted);
            if (!canSprint && p.isSprinting()) p.setSprinting(false);

            // Шкала стаміни показується на шкалі голоду. Рівень голоду 6 і менше блокує біг.
            int food;
            if (!canSprint) {
                food = 6;
            } else if (adrenaline) {
                food = 20;
            } else {
                food = 7 + Math.round(s.stamina / STAMINA_MAX * 13f);
            }
            p.getHungerManager().setFoodLevel(food);
        }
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
