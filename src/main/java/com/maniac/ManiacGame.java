package com.maniac;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import com.maniac.net.HudPayload;
import com.maniac.net.MinigamePayload;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.damage.DamageTypes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.stat.Stats;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameMode;
import net.minecraft.world.GameRules;

import java.util.*;

/** Уся логіка раунду: ролі, удари, стаміна, перелом, лежання, гаки, генератори, втеча, перемога. */
public final class ManiacGame {
    private static final Random RANDOM = new Random();

    // ---- налаштування (легко змінити) ----
    private static final float REPAIR_RATE = 100f / (120 * 20); // % за тік: один генератор ~2 хвилини (без ключа, наодинці)
    private static final int[] SKILLCHECK_AT = {25, 50, 75};    // на яких % зʼявляються перевірки
    private static final int SKILL_BAR_LEN = 20;                // довжина смужки
    private static final int SKILL_ZONE_LEN = 4;                // ширина зеленої зони
    private static final int SKILL_TICKS = 36;                  // (старе) час на реакцію
    private static final int SKILL_TIMEOUT_TICKS = 20 * 30;     // скільки сервер чекає результат мінігри, 30 с
    private static final int GLOW_TICKS = 20 * 10;              // скільки підсвічується генератор після провалу
    private static final int STUN_TICKS = 20 * 5;           // оглушення маньяка ломом, 5 с
    private static final int FIST_COOLDOWN_TICKS = GameConstants.FIST_COOLDOWN_TICKS; // перезарядка кулака після влучання
    private static final int EYE_TICKS = 20 * 5;            // скіл 1: підсвічування, 5 с
    private static final int RUN_TICKS = 20 * 8;            // скіл 2: прискорення, 8 с
    private static final double SPLASH_RADIUS = 4.0;
    private static final List<HammerWave> waves = new ArrayList<>();

    /** Хвиля від удару молотом: кільце, що розходиться по землі й раз б'є кожного, кого зачепить. */
    private record HammerWave(ServerWorld world, double x, double y, double z, long start, UUID owner, Set<UUID> hit) {
        HammerWave(ServerWorld world, double x, double y, double z, long start, UUID owner) {
            this(world, x, y, z, start, owner, new HashSet<>());
        }
    }        // скіл 3: радіус сплеш-атаки
    private static final double VOICE_RANGE = 24.0;         // голос матері чути на такій відстані
    private static final float STAMINA_MAX = 100f;
    private static final float STAMINA_DRAIN = 0.6f;
    private static final float STAMINA_REGEN = 0.35f;
    private static final int STAMINA_REGEN_DELAY = 20;
    private static final float FRACTURE_FALL_DAMAGE = 3.0f;
    private static final int ADRENALINE_TICKS = 20 * 8;     // 8 с
    private static final int LIFT_TICKS = 20 * 6;           // підняти лежачого руками, 6 с
    private static final int RESCUE_TICKS = 20 * 8;         // зняти з гака, 8 с
    private static final int HANG_TICKS = 20 * 60;          // час на гаку, 60 с
    private static final double HOOK_NEAR = 8.0;            // якщо маньяк ближче, таймер стоїть
    private static final int INTERACT_GAP = 8;              // макс. пауза між натисканнями ПКМ (тіки)

    private enum Status { NORMAL, DOWNED, CARRIED, HANGING }

    private static boolean running = false;
    private static boolean testMode = false;
    private static MinecraftServer server;
    private static UUID maniac;
    private static UUID carrying;
    private static int required = 3;
    private static long fistReadyAt = 0;
    private static long stunUntil = 0;
    private static boolean regenOverridden = false;
    private static boolean savedRegen = true;

    private static final Set<UUID> alive = new HashSet<>();
    private static final Set<UUID> escaped = new HashSet<>();
    private static final Map<BlockPos, Float> progress = new HashMap<>();
    private static final Map<BlockPos, Integer> fuel = new HashMap<>();       // скільки каністр залито в генератор
    private static final Map<UUID, PourSession> pourSessions = new HashMap<>();
    private static final int FUEL_NEEDED = 2;      // каністр на генератор
    private static final int POUR_TICKS = 60;      // 3 с на заливання однієї каністри
    private static final Set<BlockPos> done = new HashSet<>();
    private static final Map<UUID, PlayerState> states = new HashMap<>();
    private static final Map<UUID, BlockPos> barriers = new HashMap<>();
    private static final Map<BlockPos, UUID> hookVictims = new HashMap<>();
    private static final Map<UUID, LiftProgress> lifts = new HashMap<>();
    private static final Map<UUID, RescueProgress> rescues = new HashMap<>();
    private static final Map<UUID, RepairSession> repairSessions = new HashMap<>();
    private static final Map<UUID, SkillCheck> skillChecks = new HashMap<>();
    private static final Map<BlockPos, UUID> checkOwner = new HashMap<>();
    private static final Map<BlockPos, Integer> checksPassed = new HashMap<>();
    private static final Map<BlockPos, Long> glowUntil = new HashMap<>();
    private static final Map<BlockPos, ServerWorld> glowWorld = new HashMap<>();
    private static final long[] skillReadyAt = new long[3];
    private static final Map<UUID, Long> nextWhisper = new HashMap<>();
    private static final Map<UUID, Float> wrenchWear = new HashMap<>();

    /** Стан виживаючого. */
    private static final class PlayerState {
        float stamina = STAMINA_MAX;
        boolean exhausted = false;
        boolean fractured = false;
        int sinceSprint = STAMINA_REGEN_DELAY;
        long adrenalineUntil = 0;
        Status status = Status.NORMAL;
        BlockPos hookPos = null;
        int hangTicks = 0;
    }

    private static final class LiftProgress { UUID target; long last; int ticks; }
    private static final class RescueProgress { BlockPos hook; long last; int ticks; }
    private static final class RepairSession { BlockPos pos; long last; }
    private static final class PourSession { BlockPos pos; long last; int ticks; }
    private static final class SkillCheck { BlockPos gen; long start; int zoneStart; int jumpBaseline; }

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
        clearGlow();
        reset();
        running = true;
        required = generators;

        GameRules.BooleanRule rule = srv.getGameRules().get(GameRules.NATURAL_REGENERATION);
        savedRegen = rule.get();
        rule.set(false, srv);
        regenOverridden = true;

        ServerPlayerEntity chosen = players.get(RANDOM.nextInt(players.size()));
        maniac = chosen.getUuid();

        for (ServerPlayerEntity p : players) {
            p.stopRiding();
            p.setNoGravity(false);
            p.changeGameMode(GameMode.ADVENTURE);
            p.clearStatusEffects(); lockJump(p, false);
            p.setHealth(p.getMaxHealth());
            if (p == chosen) {
                p.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED,
                        StatusEffectInstance.INFINITE, 0, false, false));
                p.sendMessage(Text.literal("§cТи ДЖЕЙСОН! Б'єш кулаком (ЛКМ), скіли на клавішах 1, 2, 3, пастки на 4, 5, 6. Поранених піднімай ПКМ і вішай на гаки."), false);
            } else {
                alive.add(p.getUuid());
                p.sendMessage(Text.literal("§aТи ВИЖИВШИЙ! Полагодь генераторів: " + generators + " і втікай через ворота."), false);
            }
        }
        TrapManager.onManiacAssigned(chosen);
        broadcast("§eРаунд почався! Генераторів потрібно полагодити: " + generators);
        return null;
    }

    /** Тестовий режим: усі гравці виживші, маньяка немає. Можна грати одному. */
    public static String startTest(MinecraftServer srv, int generators) {
        if (running) return "Раунд уже йде. Спочатку /maniac stop.";
        List<ServerPlayerEntity> players = new ArrayList<>(srv.getPlayerManager().getPlayerList());
        if (players.isEmpty()) return "Немає гравців.";

        server = srv;
        clearGlow();
        reset();
        running = true;
        testMode = true;
        required = generators;

        GameRules.BooleanRule rule = srv.getGameRules().get(GameRules.NATURAL_REGENERATION);
        savedRegen = rule.get();
        rule.set(false, srv);
        regenOverridden = true;

        maniac = null;
        for (ServerPlayerEntity p : players) {
            p.stopRiding();
            p.setNoGravity(false);
            p.changeGameMode(GameMode.ADVENTURE);
            p.clearStatusEffects(); lockJump(p, false);
            p.setHealth(p.getMaxHealth());
            alive.add(p.getUuid());
            p.sendMessage(Text.literal("§dТЕСТОВИЙ РЕЖИМ: маньяка немає. Команди: /maniac maniac, /maniac survivor, /maniac hit, /maniac down, /maniac hang, /maniac revive, /maniac stop."), false);
        }
        broadcast("§eТестовий раунд почався! Генераторів потрібно полагодити: " + generators);
        return null;
    }

    public static String testHit(ServerPlayerEntity p) {
        if (!running || !testMode) return "Тестовий режим не активний (/maniac test).";
        if (!alive.contains(p.getUuid())) return "Ти не в грі.";
        if (state(p.getUuid()).status != Status.NORMAL) return "Зараз тебе не можна вразити (ти лежиш або висиш).";
        dealHit(null, p);
        return null;
    }

    public static String testDown(ServerPlayerEntity p) {
        if (!running || !testMode) return "Тестовий режим не активний (/maniac test).";
        if (!alive.contains(p.getUuid())) return "Ти не в грі.";
        if (state(p.getUuid()).status != Status.NORMAL) return "Ти вже лежиш або висиш.";
        down(p);
        return null;
    }

    public static String testHang(ServerPlayerEntity p) {
        if (!running || !testMode) return "Тестовий режим не активний (/maniac test).";
        if (!alive.contains(p.getUuid())) return "Ти не в грі.";
        ServerWorld world = p.getServerWorld();
        BlockPos origin = p.getBlockPos();
        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;
        for (BlockPos pos : BlockPos.iterate(origin.add(-6, -6, -6), origin.add(6, 6, 6))) {
            if (world.getBlockState(pos).getBlock() instanceof HookBlock && !hookVictims.containsKey(pos)) {
                double d = pos.getSquaredDistance(origin);
                if (d < bestDist) {
                    bestDist = d;
                    best = pos.toImmutable();
                }
            }
        }
        if (best == null) return "Поруч (6 блоків) немає вільного гака.";
        hang(p, world, best, world.getBlockState(best));
        return null;
    }

    /** Тестовий режим: стати маньяком. Якщо маньяк уже був, він стає виживаючим. */
    public static String testBecomeManiac(ServerPlayerEntity p) {
        if (!running || !testMode) return "Тестовий режим не активний (/maniac test).";
        UUID id = p.getUuid();
        if (id.equals(maniac)) return "Ти вже маньяк.";

        if (maniac != null && server != null) {
            ServerPlayerEntity old = server.getPlayerManager().getPlayer(maniac);
            dropCarried();
            if (old != null) {
                old.clearStatusEffects(); lockJump(old, false);
                states.remove(old.getUuid());
                alive.add(old.getUuid());
                old.setHealth(old.getMaxHealth());
                old.sendMessage(Text.literal("§aТи знову виживший."), false);
            }
        }

        cleanup(p);
        alive.remove(id);
        states.remove(id);
        maniac = id;
        fistReadyAt = 0;
        stunUntil = 0;
        Arrays.fill(skillReadyAt, 0L);

        p.getInventory().clear();
        p.clearStatusEffects(); lockJump(p, false);
        p.setHealth(p.getMaxHealth());
        p.getHungerManager().setFoodLevel(20);
        p.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED,
                StatusEffectInstance.INFINITE, 0, false, false));
        p.sendMessage(Text.literal("§cТЕСТ: ти ДЖЕЙСОН. Кулак ЛКМ, скіли 1, 2, 3, пастки 4, 5, 6. Щоб повернутися: /maniac survivor."), false);
        TrapManager.onManiacAssigned(p);
        return null;
    }

    /** Тестовий режим: знову стати виживаючим. */
    public static String testBecomeSurvivor(ServerPlayerEntity p) {
        if (!running || !testMode) return "Тестовий режим не активний (/maniac test).";
        UUID id = p.getUuid();
        if (alive.contains(id)) return "Ти вже виживший.";

        if (id.equals(maniac)) {
            dropCarried();
            maniac = null;
        }
        states.remove(id);
        alive.add(id);
        p.clearStatusEffects(); lockJump(p, false);
        p.setHealth(p.getMaxHealth());
        p.sendMessage(Text.literal("§aТЕСТ: ти знову ВИЖИВШИЙ."), false);
        return null;
    }

    public static String testRevive(ServerPlayerEntity p) {
        if (!running || !testMode) return "Тестовий режим не активний (/maniac test).";
        if (!alive.contains(p.getUuid())) return "Ти не в грі.";
        revive(p);
        return null;
    }

    public static void stop() {
        if (server != null) {
            clearGlow();
            for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
                ServerPlayNetworking.send(p, new HudPayload(0, 0, 0, 0, 0, 100, 0));
                ServerPlayNetworking.send(p, new com.maniac.net.JasonPayload(new UUID(0L, 0L)));
                p.stopRiding();
                p.setNoGravity(false);
                p.changeGameMode(GameMode.SURVIVAL);
                p.clearStatusEffects(); lockJump(p, false);
                p.getHungerManager().setFoodLevel(20);
            }
            // прибрати невидимі бар'єри, що змушували лежати
            for (UUID id : new ArrayList<>(barriers.keySet())) {
                removeBarrier(id, server.getOverworld());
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
        TrapManager.reset();
        JasonBody.clear();
        running = false;
        testMode = false;
        maniac = null;
        carrying = null;
        fistReadyAt = 0;
        stunUntil = 0;
        alive.clear();
        escaped.clear();
        progress.clear();
        fuel.clear();
        pourSessions.clear();
        done.clear();
        states.clear();
        barriers.clear();
        hookVictims.clear();
        lifts.clear();
        rescues.clear();
        repairSessions.clear();
        skillChecks.clear();
        checkOwner.clear();
        checksPassed.clear();
        glowUntil.clear();
        glowWorld.clear();
        Arrays.fill(skillReadyAt, 0L);
        nextWhisper.clear();
        wrenchWear.clear();
    }

    // ---------- запити для предметів ----------

    public static boolean isManiac(ServerPlayerEntity p) {
        return running && p.getUuid().equals(maniac);
    }

    /** Живий виживший, який може діяти (не лежить, не несеться, не висить). */
    public static boolean isSurvivor(ServerPlayerEntity p) {
        return running && alive.contains(p.getUuid()) && state(p.getUuid()).status == Status.NORMAL;
    }

    public static ServerPlayerEntity getManiac(MinecraftServer srv) {
        if (!running || maniac == null || srv == null) return null;
        return srv.getPlayerManager().getPlayer(maniac);
    }

    public static boolean isRunning() {
        return running;
    }

    public static boolean isTestMode() {
        return running && testMode;
    }

    /** Удар пастки (капкан): як звичайний удар, без маньяка. */
    public static void trapDamage(ServerPlayerEntity victim) {
        if (running && state(victim.getUuid()).status == Status.NORMAL) dealHit(null, victim);
    }

    /** Живі виживші, які можуть діяти (не лежать, не несуться, не висять). */
    public static List<ServerPlayerEntity> normalSurvivors(MinecraftServer srv) {
        List<ServerPlayerEntity> out = new ArrayList<>();
        if (!running || srv == null) return out;
        for (UUID id : new ArrayList<>(alive)) {
            ServerPlayerEntity p = srv.getPlayerManager().getPlayer(id);
            if (p != null && state(id).status == Status.NORMAL) out.add(p);
        }
        return out;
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
        p.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, ADRENALINE_TICKS, 4, false, true));
        p.sendMessage(Text.literal("§6Адреналін! Швидкість ×2 на 8 секунд."), true);
    }

    public static void stun(ServerPlayerEntity maniacPlayer) {
        stunUntil = now() + STUN_TICKS;
        maniacPlayer.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, STUN_TICKS, 9, false, true));
        maniacPlayer.addStatusEffect(new StatusEffectInstance(StatusEffects.WEAKNESS, STUN_TICKS, 9, false, false));
        broadcast("§bМаньяка оглушено на " + (STUN_TICKS / 20) + " секунд!");
    }

    // ---------- генератори й ворота ----------

    public static void repair(ServerPlayerEntity p, ServerWorld world, BlockPos pos) {
        if (!running) { p.sendMessage(Text.literal("§7Раунд не почався."), true); return; }
        if (isManiac(p)) { p.sendMessage(Text.literal("§cМаньяк не вміє ремонтувати."), true); return; }
        if (!isSurvivor(p)) return;
        UUID id = p.getUuid();
        BlockPos key = pos.toImmutable();
        if (done.contains(key)) { p.sendMessage(Text.literal("§aЦей генератор уже полагоджено."), true); return; }
        if (skillChecks.containsKey(id)) return; // іде перевірка, ремонт на паузі
        if (checkOwner.containsKey(key)) {
            p.sendMessage(Text.literal("§7Хтось проходить перевірку на цьому генераторі..."), true);
            return;
        }

        // спочатку в генератор треба залити бензин (2 каністри)
        int gas = fuel.getOrDefault(key, 0);
        if (gas < FUEL_NEEDED) {
            pour(p, world, key, gas);
            return;
        }

        // Прогрес залежить від часу, а не від кількості кліків: швидше клікати немає сенсу
        long t = now();
        RepairSession rs = repairSessions.get(id);
        int dt = (rs != null && rs.pos.equals(key) && t - rs.last <= INTERACT_GAP) ? (int) (t - rs.last) : 4;
        if (rs == null) {
            rs = new RepairSession();
            repairSessions.put(id, rs);
        }
        rs.pos = key;
        rs.last = t;
        if (dt <= 0) return;

        ItemStack held = p.getMainHandStack();
        boolean wrench = held.isOf(ModItems.WRENCH);
        float rate = REPAIR_RATE * (wrench ? 2f : 1f);

        float cur = progress.getOrDefault(key, 0f);
        int passed = checksPassed.getOrDefault(key, 0);
        float next = cur + rate * dt;

        boolean triggerCheck = false;
        if (passed < SKILLCHECK_AT.length && next >= SKILLCHECK_AT[passed]) {
            next = SKILLCHECK_AT[passed];
            triggerCheck = true;
        }
        if (next > 100f) next = 100f;
        float applied = next - cur;
        progress.put(key, next);

        if (wrench && applied > 0) {
            // копичимо дробову частину, інакше при малих кроках округлення давало 0 і ключ майже не псувався
            float acc = wrenchWear.getOrDefault(id, 0f) + applied;
            int dmg = (int) acc;
            wrenchWear.put(id, acc - dmg);
            if (dmg > 0) held.damage(dmg, p, EquipmentSlot.MAINHAND);
        }

        if (triggerCheck) {
            startSkillCheck(p, key);
            return;
        }

        if (next >= 100f) {
            progress.remove(key);
            checksPassed.remove(key);
            done.add(key);
            world.playSound(null, pos, SoundEvents.BLOCK_BEACON_ACTIVATE, SoundCategory.BLOCKS, 1.0f, 1.0f);
            broadcast("§aГенератор полагоджено! (" + done.size() + "/" + required + ")");
            if (done.size() >= required) {
                broadcast("§6Усі генератори готові! Ворота виходу відкриті, тікайте!");
            }
        } else {
            world.playSound(null, pos, SoundEvents.BLOCK_ANVIL_PLACE, SoundCategory.BLOCKS, 0.3f, 1.6f);
            p.sendMessage(Text.literal("§eРемонт: " + (int) next + "%" + (wrench ? " (з ключем)" : "")), true);
        }
    }

    /** Заливання бензину: тримай каністру в руці й затисни ПКМ 3 с, каністра витрачається. */
    private static void pour(ServerPlayerEntity p, ServerWorld world, BlockPos key, int gas) {
        UUID id = p.getUuid();
        ItemStack held = p.getMainHandStack();
        if (!held.isOf(ModItems.GASOLINE)) {
            pourSessions.remove(id);
            p.sendMessage(Text.literal("§cГенератору потрібен бензин: " + gas + "/" + FUEL_NEEDED
                    + ". Візьми каністру в руку й затисни ПКМ."), true);
            return;
        }
        long t = now();
        PourSession ps = pourSessions.computeIfAbsent(id, k -> new PourSession());
        int dt;
        if (ps.pos == null || !ps.pos.equals(key) || t - ps.last > INTERACT_GAP) {
            ps.ticks = 0;
            dt = 4;
        } else {
            dt = (int) (t - ps.last);
        }
        ps.pos = key;
        ps.last = t;
        if (dt <= 0) return;
        ps.ticks += dt;
        if (ps.ticks >= POUR_TICKS) {
            ps.ticks = 0;
            held.decrement(1);
            int now = gas + 1;
            fuel.put(key, now);
            world.playSound(null, key, SoundEvents.ITEM_BUCKET_EMPTY, SoundCategory.BLOCKS, 1.0f, 0.7f);
            if (now >= FUEL_NEEDED) {
                p.sendMessage(Text.literal("§aБензину досить (" + now + "/" + FUEL_NEEDED + "). Тепер можна ремонтувати."), true);
            } else {
                p.sendMessage(Text.literal("§eБензин залито: " + now + "/" + FUEL_NEEDED + ". Потрібна ще одна каністра."), true);
            }
        } else {
            world.playSound(null, key, SoundEvents.BLOCK_POINTED_DRIPSTONE_DRIP_LAVA, SoundCategory.BLOCKS, 0.6f, 1.0f);
            p.sendMessage(Text.literal("§6Заливаєш бензин: " + (ps.ticks * 100 / POUR_TICKS) + "%"), true);
        }
    }

    // ---------- перевірки на вправність (як у DBD) ----------

    private static final net.minecraft.util.Identifier JUMP_LOCK =
            net.minecraft.util.Identifier.of(ManiacMod.MOD_ID, "jump_lock");

    /** Забороняє (або дозволяє) стрибати: сила стрибка множиться на 0. */
    public static void lockJump(ServerPlayerEntity p, boolean on) {
        net.minecraft.entity.attribute.EntityAttributeInstance a =
                p.getAttributeInstance(net.minecraft.entity.attribute.EntityAttributes.GENERIC_JUMP_STRENGTH);
        if (a == null) return;
        a.removeModifier(JUMP_LOCK);
        if (on) {
            a.addTemporaryModifier(new net.minecraft.entity.attribute.EntityAttributeModifier(JUMP_LOCK, -1.0,
                    net.minecraft.entity.attribute.EntityAttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
    }

    private static int jumps(ServerPlayerEntity p) {
        return p.getStatHandler().getStat(Stats.CUSTOM.getOrCreateStat(Stats.JUMP));
    }

    private static void startSkillCheck(ServerPlayerEntity p, BlockPos gen) {
        SkillCheck sc = new SkillCheck();
        sc.gen = gen;
        sc.start = now();
        sc.zoneStart = 7 + RANDOM.nextInt(9); // зона вміщається у смужку
        sc.jumpBaseline = jumps(p);
        skillChecks.put(p.getUuid(), sc);
        checkOwner.put(gen, p.getUuid());
        ServerPlayNetworking.send(p, new MinigamePayload(checksPassed.getOrDefault(gen, 0) + 1, SKILLCHECK_AT.length));
        p.getServerWorld().playSound(null, p.getBlockPos(), SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP,
                SoundCategory.PLAYERS, 1.0f, 0.6f);
    }

    private static void cancelSkillCheck(UUID id) {
        SkillCheck sc = skillChecks.remove(id);
        if (sc == null) return;
        checkOwner.remove(sc.gen);
        if (server != null) {
            ServerPlayerEntity pl = server.getPlayerManager().getPlayer(id);
            if (pl != null) ServerPlayNetworking.send(pl, new MinigamePayload(0, SKILLCHECK_AT.length));
        }
    }

    /** Клієнт надіслав результат мінігри. */
    public static void minigameResult(ServerPlayerEntity p, boolean success) {
        if (!running) return;
        SkillCheck sc = skillChecks.get(p.getUuid());
        if (sc == null) return;
        resolveSkillCheck(p, sc, success);
    }

    private static void tickSkillChecks(MinecraftServer srv, long t) {
        for (UUID id : new ArrayList<>(skillChecks.keySet())) {
            SkillCheck sc = skillChecks.get(id);
            if (sc == null) continue;
            ServerPlayerEntity p = srv.getPlayerManager().getPlayer(id);
            if (p == null) {
                cancelSkillCheck(id);
                continue;
            }
            if (t - sc.start >= SKILL_TIMEOUT_TICKS) {
                resolveSkillCheck(p, sc, false);
            }
        }
    }

    private static void resolveSkillCheck(ServerPlayerEntity p, SkillCheck sc, boolean hit) {
        cancelSkillCheck(p.getUuid());
        BlockPos gen = sc.gen;
        ServerWorld world = p.getServerWorld();
        if (hit) {
            int passed = checksPassed.merge(gen, 1, Integer::sum);
            world.playSound(null, gen, SoundEvents.ENTITY_PLAYER_LEVELUP, SoundCategory.BLOCKS, 0.6f, 1.6f);
            p.sendMessage(Text.literal("§aВлучив! (" + passed + "/" + SKILLCHECK_AT.length + ")"), true);
        } else {
            // відкат до останнього пройденого порога (25/50/75%), а не до нуля
            int passedBefore = checksPassed.getOrDefault(gen, 0);
            int resetTo = passedBefore > 0 ? SKILLCHECK_AT[passedBefore - 1] : 0;
            progress.put(gen, (float) resetTo);
            world.playSound(null, gen, SoundEvents.BLOCK_ANVIL_LAND, SoundCategory.BLOCKS, 1.0f, 0.6f);
            p.sendMessage(Text.literal("§cПровал! Генератор відкотився до " + resetTo + "%."), true);
            broadcast("§c" + p.getName().getString() + " помилився: генератор відкотився до " + resetTo
                    + "% і підсвічений для всіх!");
            highlight(world, gen);
        }
    }

    // ---------- підсвічування генератора (світиться крізь стіни для всіх) ----------

    private static void runCommand(ServerWorld world, String cmd) {
        if (server == null) return;
        try {
            server.getCommandManager().executeWithPrefix(
                    server.getCommandSource().withWorld(world).withSilent(), cmd);
        } catch (Exception ignored) {
            // підсвітка необовʼязкова, гра не повинна падати
        }
    }

    private static void highlight(ServerWorld world, BlockPos pos) {
        BlockPos key = pos.toImmutable();
        if (!glowUntil.containsKey(key)) {
            runCommand(world, "summon minecraft:block_display " + pos.getX() + " " + pos.getY() + " " + pos.getZ()
                    + " {block_state:{Name:\"maniac:generator\"},Glowing:1b,glow_color_override:16711680,"
                    + "Tags:[\"maniac_glow\"],transformation:{left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f],"
                    + "translation:[-0.015f,-0.015f,-0.015f],scale:[1.03f,1.03f,1.03f]}}");
            glowWorld.put(key, world);
        }
        glowUntil.put(key, now() + GLOW_TICKS);
    }

    private static void unhighlight(BlockPos pos) {
        ServerWorld world = glowWorld.remove(pos);
        glowUntil.remove(pos);
        if (world != null) {
            runCommand(world, "kill @e[type=minecraft:block_display,tag=maniac_glow,x=" + pos.getX()
                    + ",y=" + pos.getY() + ",z=" + pos.getZ() + ",distance=..1.5]");
        }
    }

    private static void tickHammerWaves(MinecraftServer srv, long t) {
        Iterator<HammerWave> it = waves.iterator();
        while (it.hasNext()) {
            HammerWave w = it.next();
            double r = (t - w.start()) * 0.7 + 0.5;
            if (r > SPLASH_RADIUS + 1.0 || w.world() == null) { it.remove(); continue; }
            ServerPlayerEntity owner = srv.getPlayerManager().getPlayer(w.owner());
            BlockState ground = w.world().getBlockState(BlockPos.ofFloored(w.x(), w.y() - 0.5, w.z()));
            if (ground.isAir()) ground = Blocks.DIRT.getDefaultState();
            int n = Math.max(8, (int) (r * 10));
            for (int i = 0; i < n; i++) {
                double a = Math.PI * 2 * i / n;
                double px = w.x() + Math.cos(a) * r, pz = w.z() + Math.sin(a) * r;
                w.world().spawnParticles(new net.minecraft.particle.BlockStateParticleEffect(ParticleTypes.BLOCK, ground),
                        px, w.y() + 0.1, pz, 1, 0.1, 0.05, 0.1, 0.02);
                if (i % 3 == 0) w.world().spawnParticles(ParticleTypes.POOF, px, w.y() + 0.1, pz, 1, 0.05, 0.0, 0.05, 0.01);
            }
            if (owner == null) continue;
            for (UUID id : new ArrayList<>(alive)) {
                if (w.hit().contains(id)) continue;
                ServerPlayerEntity v = srv.getPlayerManager().getPlayer(id);
                if (v == null || state(id).status != Status.NORMAL || v.getWorld() != w.world()) continue;
                double dx = v.getX() - w.x(), dz = v.getZ() - w.z();
                double d = Math.sqrt(dx * dx + dz * dz);
                if (Math.abs(d - r) <= 1.0 && Math.abs(v.getY() - w.y()) < 2.5) {
                    w.hit().add(id);
                    dealHit(owner, v);
                }
            }
        }
    }

    private static void tickGlow(long t) {
        for (BlockPos pos : new ArrayList<>(glowUntil.keySet())) {
            if (t >= glowUntil.get(pos)) unhighlight(pos);
        }
    }

    private static void clearGlow() {
        if (server == null) return;
        for (ServerWorld w : server.getWorlds()) {
            runCommand(w, "kill @e[type=minecraft:block_display,tag=maniac_glow]");
        }
        glowUntil.clear();
        glowWorld.clear();
    }

    public static void tryEscape(ServerPlayerEntity p) {
        if (!running || !isSurvivor(p)) return;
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

    // ---------- удар маньяка, лежання, піднімання ----------

    private static void handleManiacHit(ServerPlayerEntity attacker, ServerPlayerEntity victim) {
        PlayerState vs = state(victim.getUuid());
        if (vs.status != Status.NORMAL) return; // лежачих, несених і повішених не б'ємо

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
        fistReadyAt = t + FIST_COOLDOWN_TICKS;
        JasonBody.swing();
        dealHit(attacker, victim);
    }

    /** Сам удар: щит, втрата 1/3 здоров'я, лежання. attacker може бути null (тестовий режим). */
    private static void dealHit(ServerPlayerEntity attacker, ServerPlayerEntity victim) {
        lifts.remove(victim.getUuid()); // удар скидає прогрес піднімання, яке він робив

        for (Hand hand : Hand.values()) {
            ItemStack stack = victim.getStackInHand(hand);
            if (stack.isOf(ModItems.SHIELD)) {
                stack.damage(1, victim, slotFor(hand));
                victim.getWorld().playSound(null, victim.getBlockPos(), SoundEvents.ITEM_SHIELD_BLOCK,
                        SoundCategory.PLAYERS, 1.0f, 1.0f);
                victim.sendMessage(Text.literal("§bЩит поглинув удар!"), true);
                if (attacker != null) attacker.sendMessage(Text.literal("§7Щит заблокував удар."), true);
                return;
            }
        }

        victim.stopUsingItem();
        victim.getWorld().playSound(null, victim.getBlockPos(), SoundEvents.ENTITY_PLAYER_HURT,
                SoundCategory.PLAYERS, 1.0f, 1.0f);
        float newHealth = victim.getHealth() - victim.getMaxHealth() / 3.0f;
        if (newHealth <= 0.1f) {
            down(victim);
        } else {
            victim.setHealth(newHealth);
            if (attacker != null) attacker.sendMessage(Text.literal("§aВлучив!"), true);
        }
    }

    /** Здоров'я скінчилось: гравець лежить на землі й не може рухатися. */
    private static void down(ServerPlayerEntity victim) {
        PlayerState s = state(victim.getUuid());
        s.status = Status.DOWNED;
        cancelSkillCheck(victim.getUuid());
        victim.setHealth(1.0f);
        immobilize(victim);
        placeBarrier(victim);
        victim.sendMessage(Text.literal("§cТи лежиш! Чекай, поки напарник підніме тебе."), false);
        broadcast("§c" + victim.getName().getString() + " поранений і лежить на землі!");
    }

    private static void immobilize(ServerPlayerEntity p) {
        p.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, StatusEffectInstance.INFINITE, 9, false, false));
        lockJump(p, true);
    }

    private static void free(ServerPlayerEntity p) {
        p.removeStatusEffect(StatusEffects.SLOWNESS);
        lockJump(p, false);
    }

    /** Невидимий бар'єр над головою змушує гравця повзти (лежати). */
    private static void placeBarrier(ServerPlayerEntity p) {
        ServerWorld world = p.getServerWorld();
        BlockPos up = p.getBlockPos().up();
        if (world.getBlockState(up).isAir()) {
            world.setBlockState(up, Blocks.BARRIER.getDefaultState());
            barriers.put(p.getUuid(), up);
        }
    }

    private static void removeBarrier(UUID id, ServerWorld world) {
        BlockPos pos = barriers.remove(id);
        if (pos != null && world != null && world.getBlockState(pos).isOf(Blocks.BARRIER)) {
            world.setBlockState(pos, Blocks.AIR.getDefaultState());
        }
    }

    /** Повернути гравцю нормальний фізичний стан (без здоров'я і повідомлень). */
    private static void cleanup(ServerPlayerEntity p) {
        UUID id = p.getUuid();
        p.stopRiding();
        p.setNoGravity(false);
        free(p);
        removeBarrier(id, p.getServerWorld());
        PlayerState s = state(id);
        if (s.hookPos != null) {
            hookVictims.remove(s.hookPos);
            s.hookPos = null;
        }
        s.status = Status.NORMAL;
        if (id.equals(carrying)) carrying = null;
        lifts.values().removeIf(l -> l.target.equals(id));
        rescues.remove(id);
        repairSessions.remove(id);
        cancelSkillCheck(id);
    }

    /** Гравця піднято (руками або знято з гака): 1/3 здоров'я. */
    private static void revive(ServerPlayerEntity p) {
        cleanup(p);
        p.setHealth(p.getMaxHealth() / 3.0f);
        p.sendMessage(Text.literal("§aТебе піднято! Біжи!"), true);
        broadcast("§a" + p.getName().getString() + " знову на ногах!");
    }

    /** Маньяк піднімає лежачого на плечі. */
    private static void pickUp(ServerPlayerEntity m, ServerPlayerEntity victim) {
        if (carrying != null) {
            m.sendMessage(Text.literal("§cТи вже несеш гравця."), true);
            return;
        }
        PlayerState vs = state(victim.getUuid());
        if (vs.status != Status.DOWNED) return;
        removeBarrier(victim.getUuid(), victim.getServerWorld());
        vs.status = Status.CARRIED;
        carrying = victim.getUuid();
        if (!victim.startRiding(m, true)) {
            victim.requestTeleport(m.getX(), m.getY(), m.getZ());
        }
        m.sendMessage(Text.literal("§6Ти несеш " + victim.getName().getString() + ". Підійди до гака й натисни ПКМ."), true);
        victim.sendMessage(Text.literal("§cМаньяк несе тебе до гака!"), true);
    }

    /** Виживший руками піднімає лежачого напарника (утримувати ПКМ). */
    private static void liftStep(ServerPlayerEntity actor, ServerPlayerEntity target) {
        long t = now();
        LiftProgress lp = lifts.get(actor.getUuid());
        if (lp == null || !lp.target.equals(target.getUuid()) || t - lp.last > INTERACT_GAP) {
            lp = new LiftProgress();
            lp.target = target.getUuid();
            lp.last = t;
            lp.ticks = 0;
            lifts.put(actor.getUuid(), lp);
        } else {
            lp.ticks += (int) (t - lp.last);
            lp.last = t;
        }
        if (lp.ticks >= LIFT_TICKS) {
            lifts.remove(actor.getUuid());
            revive(target);
            return;
        }
        actor.sendMessage(Text.literal("§aПіднімаєш: " + (lp.ticks * 100 / LIFT_TICKS) + "%"), true);
    }

    // ---------- скіли маньяка (клавіші 1, 2, 3) ----------

    public static void useSkill(ServerPlayerEntity p, int slot) {
        if (!running || !isManiac(p) || slot < 0 || slot > 5) return;
        if (slot >= 3) { // клавіші 4, 5, 6: пастки
            TrapManager.place(p, slot - 3);
            return;
        }
        long t = now();
        if (t < stunUntil) {
            p.sendMessage(Text.literal("§bТи оглушений!"), true);
            return;
        }
        if (t < skillReadyAt[slot]) {
            long left = (skillReadyAt[slot] - t + 19) / 20;
            p.sendMessage(Text.literal("§cСкіл перезаряджається: " + left + " с"), true);
            return;
        }
        ServerWorld world = p.getServerWorld();
        switch (slot) {
            case 0 -> { // око: підсвічує всіх виживших
                for (UUID id : alive) {
                    ServerPlayerEntity v = server.getPlayerManager().getPlayer(id);
                    if (v != null) {
                        v.addStatusEffect(new StatusEffectInstance(StatusEffects.GLOWING, EYE_TICKS, 0, false, false));
                    }
                }
                world.playSound(null, p.getBlockPos(), SoundEvents.ENTITY_ENDERMAN_STARE, SoundCategory.PLAYERS, 0.6f, 0.7f);
                p.sendMessage(Text.literal("§eТи бачиш усіх виживших!"), true);
            }
            case 1 -> { // біг: швидкість приблизно ×2,5
                p.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, RUN_TICKS, 7, false, true));
                world.playSound(null, p.getBlockPos(), SoundEvents.ENTITY_RAVAGER_ROAR, SoundCategory.PLAYERS, 0.6f, 1.2f);
                p.sendMessage(Text.literal("§6Біг!"), true);
            }
            default -> { // молот: удар об землю, хвиля розходиться по землі
                world.playSound(null, p.getBlockPos(), SoundEvents.BLOCK_ANVIL_LAND, SoundCategory.PLAYERS, 1.0f, 0.6f);
                world.playSound(null, p.getBlockPos(), SoundEvents.ENTITY_IRON_GOLEM_ATTACK, SoundCategory.PLAYERS, 1.0f, 0.6f);
                waves.add(new HammerWave(world, p.getX(), p.getY(), p.getZ(), t, p.getUuid()));
                p.sendMessage(Text.literal("§6Удар молотом!"), true);
            }
        }
        skillReadyAt[slot] = t + GameConstants.SKILL_COOLDOWN[slot];
    }

    // ---------- хотбар на 4 слоти для виживших ----------

    private static void enforceFourSlots(ServerPlayerEntity p) {
        PlayerInventory inv = p.getInventory();
        boolean dropped = false;
        for (int i = 4; i < inv.main.size() + 1; i++) {
            ItemStack st = i < inv.main.size() ? inv.main.get(i) : inv.offHand.get(0);
            if (st.isEmpty()) continue;
            int free = -1;
            for (int j = 0; j < 4; j++) {
                if (inv.main.get(j).isEmpty()) { free = j; break; }
            }
            ItemStack moving = st.copy();
            if (i < inv.main.size()) inv.main.set(i, ItemStack.EMPTY); else inv.offHand.set(0, ItemStack.EMPTY);
            if (free >= 0) {
                inv.main.set(free, moving);
            } else {
                ItemEntity e = p.dropItem(moving, false, true);
                if (e != null) e.setPickupDelay(80);
                dropped = true;
            }
        }
        if (dropped) {
            p.sendMessage(Text.literal("§cУ тебе лише 4 слоти! Зайвий предмет випав."), true);
        }
    }

    // ---------- голос матері: шепіт, коли Джейсон поруч ----------

    private static void motherVoice(ServerPlayerEntity p, ServerPlayerEntity maniacPlayer, long t) {
        if (maniacPlayer == null) return;
        double d = Math.sqrt(p.squaredDistanceTo(maniacPlayer));
        if (d > VOICE_RANGE) return;
        long next = nextWhisper.getOrDefault(p.getUuid(), 0L);
        if (t < next) return;
        float volume = (float) Math.max(0.25, Math.min(1.0, 1.2 - d / VOICE_RANGE));
        if (d <= 10.0) {
            p.playSoundToPlayer(SoundEvents.ENTITY_WARDEN_HEARTBEAT, SoundCategory.AMBIENT, volume, 1.0f);
        } else {
            p.playSoundToPlayer(SoundEvents.ENTITY_WARDEN_NEARBY_CLOSE, SoundCategory.AMBIENT, volume, 1.3f);
        }
        nextWhisper.put(p.getUuid(), t + (long) (20 + 80 * (d / VOICE_RANGE)));
    }

    // ---------- дані для хотбара на клієнті ----------

    private static void sendHud(MinecraftServer srv, long t) {
        if (t % 20 == 0) {
            UUID jid = maniac != null ? maniac : new UUID(0L, 0L);
            for (ServerPlayerEntity p : srv.getPlayerManager().getPlayerList()) {
                ServerPlayNetworking.send(p, new com.maniac.net.JasonPayload(jid));
            }
        }
        if (t % 2 != 0) return;
        int fist = (int) Math.max(0, fistReadyAt - t);
        int s1 = (int) Math.max(0, skillReadyAt[0] - t);
        int s2 = (int) Math.max(0, skillReadyAt[1] - t);
        int s3 = (int) Math.max(0, skillReadyAt[2] - t);
        for (ServerPlayerEntity p : srv.getPlayerManager().getPlayerList()) {
            UUID id = p.getUuid();
            int role = id.equals(maniac) ? 2 : (alive.contains(id) ? 1 : 0);
            int stamina = 100;
            int flags = 0;
            if (role == 1) {
                PlayerState ps = state(id);
                stamina = Math.round(ps.stamina);
                if (ps.fractured) flags |= 1;
                if (ps.exhausted) flags |= 2;
                if (t < ps.adrenalineUntil) flags |= 4;
                if (ps.status != Status.NORMAL) flags |= 8;
            }
            ServerPlayNetworking.send(p, new HudPayload(role, fist, s1, s2, s3, stamina, flags));
        }
    }

    // ---------- гаки ----------

    private static Vec3d hangPosition(BlockPos hook, Direction facing) {
        double x = hook.getX() + 0.5 + facing.getOffsetX() * 0.75;
        double z = hook.getZ() + 0.5 + facing.getOffsetZ() * 0.75;
        return new Vec3d(x, hook.getY() - 0.5, z);
    }

    /** Повісити гравця на гак (використовується маньяком і тестовою командою). */
    private static void hang(ServerPlayerEntity victim, ServerWorld world, BlockPos key, BlockState hookState) {
        Direction facing = hookState.get(HookBlock.FACING);
        PlayerState vs = state(victim.getUuid());
        victim.stopRiding();
        removeBarrier(victim.getUuid(), victim.getServerWorld());
        if (victim.getUuid().equals(carrying)) carrying = null;
        vs.status = Status.HANGING;
        vs.hookPos = key;
        vs.hangTicks = HANG_TICKS;
        hookVictims.put(key, victim.getUuid());
        immobilize(victim);
        victim.setNoGravity(true);
        Vec3d at = hangPosition(key, facing);
        victim.networkHandler.requestTeleport(at.x, at.y, at.z, facing.getOpposite().asRotation(), 0.0f);
        world.playSound(null, key, SoundEvents.BLOCK_CHAIN_PLACE, SoundCategory.BLOCKS, 1.0f, 0.8f);
        broadcast("§4" + victim.getName().getString() + " повішений на гак! Рятуйте за 60 секунд!");
        victim.sendMessage(Text.literal("§cТи висиш на гаку. Чекай порятунку!"), false);
    }

    /** ПКМ по гаку: маньяк вішає, виживший рятує. */
    public static void hookUse(ServerPlayerEntity p, ServerWorld world, BlockPos pos, BlockState hookState) {
        if (!running) { p.sendMessage(Text.literal("§7Раунд не почався."), true); return; }
        BlockPos key = pos.toImmutable();

        if (isManiac(p)) {
            if (carrying == null) {
                p.sendMessage(Text.literal("§7Ти нікого не несеш."), true);
                return;
            }
            if (hookVictims.containsKey(key)) {
                p.sendMessage(Text.literal("§cГак уже зайнятий."), true);
                return;
            }
            ServerPlayerEntity victim = server.getPlayerManager().getPlayer(carrying);
            if (victim == null) { carrying = null; return; }

            hang(victim, world, key, hookState);
            return;
        }

        if (!isSurvivor(p)) return;
        UUID victimId = hookVictims.get(key);
        if (victimId == null) {
            p.sendMessage(Text.literal("§7На цьому гаку нікого немає."), true);
            return;
        }
        ServerPlayerEntity victim = server.getPlayerManager().getPlayer(victimId);
        if (victim == null) return;

        long t = now();
        RescueProgress rp = rescues.get(p.getUuid());
        if (rp == null || !rp.hook.equals(key) || t - rp.last > INTERACT_GAP) {
            rp = new RescueProgress();
            rp.hook = key;
            rp.last = t;
            rp.ticks = 0;
            rescues.put(p.getUuid(), rp);
        } else {
            rp.ticks += (int) (t - rp.last);
            rp.last = t;
        }
        if (rp.ticks >= RESCUE_TICKS) {
            rescues.remove(p.getUuid());
            revive(victim);
            return;
        }
        p.sendMessage(Text.literal("§aРятуєш: " + (rp.ticks * 100 / RESCUE_TICKS) + "%"), true);
    }

    private static void eliminate(ServerPlayerEntity p) {
        cleanup(p);
        alive.remove(p.getUuid());
        p.setHealth(p.getMaxHealth());
        p.changeGameMode(GameMode.SPECTATOR);
        broadcast("§c" + p.getName().getString() + " загинув!");
        checkEnd();
    }

    /** Якщо маньяк пішов, а він ніс гравця, гравець лишається лежати. */
    private static void dropCarried() {
        if (carrying == null) return;
        ServerPlayerEntity v = server != null ? server.getPlayerManager().getPlayer(carrying) : null;
        carrying = null;
        if (v != null) {
            v.stopRiding();
            PlayerState s = state(v.getUuid());
            s.status = Status.DOWNED;
            immobilize(v);
            placeBarrier(v);
        }
    }

    // ---------- події ----------

    public static void registerEvents() {
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
            if (!running || !(entity instanceof ServerPlayerEntity victim)) return true;
            if (!alive.contains(victim.getUuid())) return true;

            PlayerState vs = state(victim.getUuid());
            if (vs.status != Status.NORMAL) {
                // лежачі, несені й повішені незворушні, крім падіння у безодню
                return source.isOf(DamageTypes.OUT_OF_WORLD) || source.isOf(DamageTypes.GENERIC_KILL);
            }

            if (source.isOf(DamageTypes.FALL)) {
                if (amount >= FRACTURE_FALL_DAMAGE) {
                    if (!vs.fractured) {
                        vs.fractured = true;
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
                return false;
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

        // ПКМ по гравцю: маньяк піднімає лежачого, виживший піднімає руками
        UseEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            if (world.isClient || hand != Hand.MAIN_HAND || !running) return ActionResult.PASS;
            if (!(player instanceof ServerPlayerEntity actor) || !(entity instanceof ServerPlayerEntity target)) {
                return ActionResult.PASS;
            }
            if (!alive.contains(target.getUuid())) return ActionResult.PASS;
            if (state(target.getUuid()).status != Status.DOWNED) return ActionResult.PASS;

            if (isManiac(actor)) {
                pickUp(actor, target);
                return ActionResult.SUCCESS;
            }
            if (isSurvivor(actor)) {
                liftStep(actor, target);
                return ActionResult.SUCCESS;
            }
            return ActionResult.PASS;
        });

        ServerTickEvents.END_SERVER_TICK.register(ManiacGame::tick);

        ServerPlayConnectionEvents.DISCONNECT.register((handler, srv) -> {
            if (!running) return;
            ServerPlayerEntity left = handler.getPlayer();
            UUID id = left.getUuid();
            if (id.equals(maniac)) dropCarried();
            cleanup(left);
            states.remove(id);
            if (alive.remove(id)) {
                broadcast("§7" + left.getName().getString() + " вийшов із гри.");
                checkEnd();
            }
        });
    }

    private static void tick(MinecraftServer srv) {
        if (!running) return;
        long t = srv.getTicks();
        ServerPlayerEntity maniacPlayer = getManiac(srv);
        tickSkillChecks(srv, t);
        tickGlow(t);
        tickHammerWaves(srv, t);
        sendHud(srv, t);
        TrapManager.tick(srv, t, maniacPlayer);
        JasonBody.tick(srv, maniacPlayer);

        // несений гравець лишається на плечах маньяка
        if (carrying != null) {
            ServerPlayerEntity cv = srv.getPlayerManager().getPlayer(carrying);
            if (cv == null || maniacPlayer == null) {
                carrying = null;
            } else if (cv.getVehicle() != maniacPlayer) {
                if (!cv.startRiding(maniacPlayer, true)) {
                    cv.requestTeleport(maniacPlayer.getX(), maniacPlayer.getY(), maniacPlayer.getZ());
                }
            }
        }

        // таймери гаків
        for (BlockPos pos : new ArrayList<>(hookVictims.keySet())) {
            UUID vid = hookVictims.get(pos);
            ServerPlayerEntity victim = srv.getPlayerManager().getPlayer(vid);
            if (victim == null) continue;
            PlayerState s = state(vid);
            BlockState hookState = victim.getServerWorld().getBlockState(pos);
            if (!(hookState.getBlock() instanceof HookBlock)) {
                cleanup(victim); // гак зник: гравець падає
                continue;
            }
            boolean near = maniacPlayer != null
                    && maniacPlayer.squaredDistanceTo(Vec3d.ofCenter(pos)) <= HOOK_NEAR * HOOK_NEAR;
            if (!near) s.hangTicks--;
            if (s.hangTicks <= 0) {
                broadcast("§4" + victim.getName().getString() + " не дочекався порятунку.");
                eliminate(victim);
                continue;
            }
            Direction facing = hookState.get(HookBlock.FACING);
            Vec3d at = hangPosition(pos, facing);
            if (victim.squaredDistanceTo(at) > 0.25) {
                victim.networkHandler.requestTeleport(at.x, at.y, at.z, facing.getOpposite().asRotation(), 0.0f);
            }
            victim.sendMessage(Text.literal("§cТи висиш: " + ((s.hangTicks + 19) / 20) + " с"
                    + (near ? " §7(маньяк поруч, таймер стоїть)" : "")), true);
        }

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

            enforceFourSlots(p);
            motherVoice(p, maniacPlayer, t);

            PlayerState s = state(id);
            if (s.status != Status.NORMAL) {
                p.setSprinting(false);
                continue;
            }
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
