package com.maniac;

import com.maniac.net.HangPayload;
import com.maniac.net.JumpscarePayload;
import com.maniac.net.TrapHudPayload;
import com.maniac.net.TrapMenuPayload;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;

import java.util.*;

/** Пастки маньяка: вибір, розстановка, спрацювання, наслідки. */
public final class TrapManager {
    private static final Random RANDOM = new Random();

    private static final int COOLDOWN_TICKS = GameConstants.TRAP_COOLDOWN_TICKS; // 20 с на слот
    private static final int MAX_ACTIVE = 5;           // не більше 5 активних пасток кожного виду
    private static final int BEAR_HOLD_TICKS = 20 * 120; // капкан тримає 2 хв
    private static final int SMOKE_TICKS = 20 * 8;       // дим 8 с
    private static final double SMOKE_RADIUS = 5.0;
    private static final int NET_TICKS = 20 * 5;         // сітка 5 с
    private static final int MASK_TICKS = 20 * 4;        // маска 4 с
    private static final int UNTANGLE_TICKS = 20 * 6;    // розплутати мотузку 6 с
    private static final int CANS_MARK_TICKS = 20 * 10;  // скільки маньяк бачить місце розтяжки
    private static final int CHOOSE_WINDOW_TICKS = 20 * 60; // на вибір пасток 60 с від початку раунду
    private static final int INTERACT_GAP = 8;

    private static final int[] loadout = {-1, -1, -1};
    private static final long[] readyAt = new long[3];
    private static long chooseUntil = 0;
    private static MinecraftServer srvRef;

    private static final List<Trap> traps = new ArrayList<>();
    private static final Map<UUID, Trap> held = new HashMap<>();        // у капкані
    private static final Map<UUID, double[]> ropes = new HashMap<>();   // повішені мотузкою: точка
    private static final Map<UUID, List<BlockPos>> ropeColumns = new HashMap<>(); // блоки троса над повішеним
    private static final Map<UUID, Untangle> untangles = new HashMap<>();
    private static final List<Cloud> clouds = new ArrayList<>();
    private static final List<Marker> markers = new ArrayList<>();

    private static final class Trap {
        TrapType type;
        ServerWorld world;
        double x, y, z;
        double ceilY;
        BlockPos blockPos;
        boolean triggered;
        UUID victim;
        long heldUntil;
    }

    private static final class Cloud { ServerWorld world; double x, y, z; long until; }
    private static final class Marker { ServerWorld world; double x, y, z; long until; }
    private static final class Untangle { UUID target; long last; int ticks; }

    private TrapManager() {}

    // ---------- вибір пасток ----------

    /** Викликається, коли гравець став маньяком: випадковий вибір за замовчуванням і вікно вибору. */
    public static void onManiacAssigned(ServerPlayerEntity p) {
        srvRef = p.getServer();
        List<Integer> ids = new ArrayList<>(List.of(0, 1, 2, 3, 4, 5));
        Collections.shuffle(ids, RANDOM);
        for (int i = 0; i < 3; i++) loadout[i] = ids.get(i);
        Arrays.fill(readyAt, 0L);
        chooseUntil = ticks() + CHOOSE_WINDOW_TICKS;
        sendMenu(p);
        p.sendMessage(Text.literal("§6Пастки: клавіші 4, 5, 6. Відкрито вікно вибору (є 60 с), інакше лишаться випадкові."), false);
    }

    private static long ticks() {
        return srvRef != null ? srvRef.getTicks() : 0;
    }

    private static void sendMenu(ServerPlayerEntity p) {
        ServerPlayNetworking.send(p, new TrapMenuPayload(loadout[0], loadout[1], loadout[2]));
    }

    /** Команда /maniac traps: відкрити вікно знову. Повертає текст помилки або null. */
    public static String openMenu(ServerPlayerEntity p) {
        if (!ManiacGame.isRunning() || !ManiacGame.isManiac(p)) return "Ти не маньяк.";
        if (!ManiacGame.isTestMode() && ticks() > chooseUntil) return "Час вибору пасток минув.";
        sendMenu(p);
        return null;
    }

    public static void choose(ServerPlayerEntity p, int a, int b, int c) {
        if (!ManiacGame.isRunning() || !ManiacGame.isManiac(p)) return;
        if (!ManiacGame.isTestMode() && ticks() > chooseUntil) {
            p.sendMessage(Text.literal("§cЧас вибору пасток минув."), true);
            return;
        }
        int[] v = {a, b, c};
        for (int i = 0; i < 3; i++) {
            if (TrapType.byId(v[i]) == null) return;
            for (int j = 0; j < i; j++) if (v[j] == v[i]) return; // мають бути різні
        }
        System.arraycopy(v, 0, loadout, 0, 3);
        p.sendMessage(Text.literal("§6Пастки обрано: §f" + TrapType.byId(a).title + ", " + TrapType.byId(b).title
                + ", " + TrapType.byId(c).title), false);
    }

    public static void reset() {
        for (Trap tr : new ArrayList<>(traps)) removeBlock(tr.world, tr.blockPos, tr.type);
        if (srvRef != null) {
            for (UUID id : new ArrayList<>(ropes.keySet())) {
                removeColumn(id);
                broadcastHang(id, false);
            }
        }
        ropeColumns.clear();
        traps.clear();
        held.clear();
        ropes.clear();
        untangles.clear();
        clouds.clear();
        markers.clear();
        Arrays.fill(loadout, -1);
        Arrays.fill(readyAt, 0L);
        chooseUntil = 0;
    }

    // ---------- розстановка (клавіші 4, 5, 6) ----------

    public static void place(ServerPlayerEntity p, int slot) {
        if (!ManiacGame.isRunning() || !ManiacGame.isManiac(p) || slot < 0 || slot > 2) return;
        if (ManiacGame.isStunned()) {
            p.sendMessage(Text.literal("§bТи оглушений!"), true);
            return;
        }
        TrapType type = TrapType.byId(loadout[slot]);
        if (type == null) return;
        long t = ticks();
        if (t < readyAt[slot]) {
            long left = (readyAt[slot] - t + 19) / 20;
            p.sendMessage(Text.literal("§cПастка перезаряджається: " + left + " с"), true);
            return;
        }
        if (!p.isOnGround()) {
            p.sendMessage(Text.literal("§cПастку можна ставити лише стоячи на землі."), true);
            return;
        }
        ServerWorld world = p.getServerWorld();
        double x = Math.floor(p.getX()) + 0.5;
        double z = Math.floor(p.getZ()) + 0.5;
        double y = p.getY();

        int active = 0;
        for (Trap tr : traps) {
            if (tr.type == type) active++;
            if (tr.world == world && tr.x == x && tr.z == z && Math.abs(tr.y - y) < 1.5) {
                p.sendMessage(Text.literal("§cТут уже стоїть пастка."), true);
                return;
            }
        }
        if (active >= MAX_ACTIVE) {
            p.sendMessage(Text.literal("§cУже стоїть " + MAX_ACTIVE + " пасток «" + type.title + "»."), true);
            return;
        }

        BlockPos feetPos = new BlockPos((int) Math.floor(x), (int) Math.floor(y), (int) Math.floor(z));
        BlockPos blockPos = feetPos;
        double ceilY = 0;

        BlockState there = world.getBlockState(blockPos);
        if (!there.isAir() && !there.isReplaceable()) {
            p.sendMessage(Text.literal("§cТут не можна поставити пастку."), true);
            return;
        }
        world.setBlockState(blockPos, ModBlocks.TRAPS[type.ordinal()].getDefaultState());

        Trap tr = new Trap();
        tr.blockPos = blockPos;
        tr.type = type;
        tr.world = world;
        tr.x = x;
        tr.y = y;
        tr.z = z;
        tr.ceilY = ceilY;
        traps.add(tr);
        readyAt[slot] = t + COOLDOWN_TICKS;
        world.playSound(null, p.getBlockPos(), SoundEvents.BLOCK_CHAIN_PLACE, SoundCategory.BLOCKS, 0.6f, 1.2f);
        p.sendMessage(Text.literal("§aПастку «" + type.title + "» поставлено."), true);
    }

    // ---------- допоміжне ----------

    private static BlockPos blockOf(Trap tr) {
        return new BlockPos((int) Math.floor(tr.x), (int) Math.floor(tr.y), (int) Math.floor(tr.z));
    }

    /** Прибрати блок пастки, якщо там справді стоїть саме він. */
    private static void removeBlock(ServerWorld world, BlockPos pos, TrapType type) {
        if (world == null || pos == null) return;
        if (world.getBlockState(pos).isOf(ModBlocks.TRAPS[type.ordinal()])) {
            world.setBlockState(pos, Blocks.AIR.getDefaultState());
        }
    }

    /** Прибрати трос, що тягнеться вгору від повішеного гравця. */
    private static void removeColumn(UUID id) {
        List<BlockPos> col = ropeColumns.remove(id);
        if (col == null || srvRef == null) return;
        for (BlockPos cp : col) {
            for (ServerWorld w : srvRef.getWorlds()) {
                if (w.getBlockState(cp).isOf(ModBlocks.TRAPS[6])) {
                    w.setBlockState(cp, Blocks.AIR.getDefaultState());
                }
            }
        }
    }

    /** Сказати всім клієнтам, що гравця треба малювати догори ногами (on) або ні. */
    private static void broadcastHang(UUID id, boolean on) {
        if (srvRef == null) return;
        for (ServerPlayerEntity pl : srvRef.getPlayerManager().getPlayerList()) {
            ServerPlayNetworking.send(pl, new HangPayload(id, on));
        }
    }

    private static void dispose(Trap tr) {
        traps.remove(tr);
        removeBlock(tr.world, tr.blockPos, tr.type);
    }

    private static boolean inTrigger(ServerPlayerEntity p, Trap tr) {
        if (p.getServerWorld() != tr.world) return false;
        double dx = p.getX() - tr.x;
        double dz = p.getZ() - tr.z;
        double dy = p.getY() - tr.y;
        return dx * dx + dz * dz <= 0.64 && dy > -0.6 && dy < 1.2;
    }

    // ---------- спрацювання ----------

    private static void trigger(Trap tr, ServerPlayerEntity v, ServerPlayerEntity maniacP, long t) {
        tr.triggered = true;
        ServerWorld w = tr.world;
        BlockPos bp = blockOf(tr);
        String who = v.getName().getString();
        if (maniacP != null) {
            maniacP.sendMessage(Text.literal("§eПастка «" + tr.type.title + "» спрацювала: " + who), true);
        }
        boolean consumed = true;
        switch (tr.type) {
            case BEAR: {
                w.playSound(null, bp, SoundEvents.BLOCK_IRON_TRAPDOOR_CLOSE, SoundCategory.BLOCKS, 1.0f, 0.6f);
                v.sendMessage(Text.literal("§cКапкан! Тебе тримає. Звільнись ломом (ПКМ) або чекай 2 хвилини."), false);
                ManiacGame.trapDamage(v);
                if (ManiacGame.isSurvivor(v)) {
                    tr.victim = v.getUuid();
                    tr.heldUntil = t + BEAR_HOLD_TICKS;
                    held.put(v.getUuid(), tr);
                    v.setSprinting(false);
                    v.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS,
                            StatusEffectInstance.INFINITE, 9, false, false));
                    v.addStatusEffect(new StatusEffectInstance(StatusEffects.JUMP_BOOST,
                            StatusEffectInstance.INFINITE, 128, false, false));
                    consumed = false;
                    BlockState bs = w.getBlockState(tr.blockPos);
                    if (bs.isOf(ModBlocks.TRAPS[0])) {
                        w.setBlockState(tr.blockPos, bs.with(TrapBlock.CLOSED, true));
                    }
                }
                break;
            }
            case SMOKE: {
                Cloud c = new Cloud();
                c.world = w;
                c.x = tr.x;
                c.y = tr.y;
                c.z = tr.z;
                c.until = t + SMOKE_TICKS;
                clouds.add(c);
                w.playSound(null, bp, SoundEvents.ENTITY_GENERIC_EXTINGUISH_FIRE, SoundCategory.BLOCKS, 1.0f, 0.7f);
                v.sendMessage(Text.literal("§7Димова шашка! Нічого не видно."), true);
                break;
            }
            case ROPE: {
                // петля на землі хапає за ногу й підтягує вгору: гравець висить головою вниз
                double[] spot = {tr.x, tr.y + 1.0, tr.z};
                ropes.put(v.getUuid(), spot);
                removeBlock(w, tr.blockPos, TrapType.ROPE);
                List<BlockPos> col = new ArrayList<>();
                for (int k = 2; k <= 3; k++) {
                    BlockPos cp = tr.blockPos.up(k);
                    BlockState cs = w.getBlockState(cp);
                    if (cs.isAir() || cs.isReplaceable()) {
                        BlockState ns = ModBlocks.TRAPS[6].getDefaultState();
                        if (k == 3) ns = ns.with(TrapBlock.CLOSED, true);
                        w.setBlockState(cp, ns);
                        col.add(cp);
                    }
                }
                ropeColumns.put(v.getUuid(), col);
                broadcastHang(v.getUuid(), true);
                traps.remove(tr);
                consumed = false;
                v.setSprinting(false);
                v.setNoGravity(true);
                v.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS,
                        StatusEffectInstance.INFINITE, 9, false, false));
                v.addStatusEffect(new StatusEffectInstance(StatusEffects.JUMP_BOOST,
                        StatusEffectInstance.INFINITE, 128, false, false));
                v.addStatusEffect(new StatusEffectInstance(StatusEffects.GLOWING,
                        StatusEffectInstance.INFINITE, 0, false, false));
                v.networkHandler.requestTeleport(spot[0], spot[1], spot[2], v.getYaw(), v.getPitch());
                w.playSound(null, bp, SoundEvents.BLOCK_CHAIN_PLACE, SoundCategory.BLOCKS, 1.0f, 0.6f);
                v.sendMessage(Text.literal("§cПетля схопила тебе за ногу! Нехай напарник розплутає (ПКМ 6 с)."), false);
                break;
            }
            case NET: {
                v.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, NET_TICKS, 3, false, true));
                w.playSound(null, bp, SoundEvents.BLOCK_COBWEB_PLACE, SoundCategory.BLOCKS, 1.0f, 0.8f);
                v.sendMessage(Text.literal("§7Сітка! Ти сповільнений."), true);
                break;
            }
            case CANS: {
                Marker m = new Marker();
                m.world = w;
                m.x = tr.x;
                m.y = tr.y;
                m.z = tr.z;
                m.until = t + CANS_MARK_TICKS;
                markers.add(m);
                w.playSound(null, bp, SoundEvents.BLOCK_BELL_USE, SoundCategory.BLOCKS, 3.0f, 0.8f);
                if (maniacP != null) {
                    int dist = (int) Math.sqrt(maniacP.squaredDistanceTo(tr.x, tr.y, tr.z));
                    maniacP.sendMessage(Text.literal("§eБляшанки задзвеніли! Відстань: " + dist + " м"), true);
                }
                break;
            }
            default: {
                v.addStatusEffect(new StatusEffectInstance(StatusEffects.BLINDNESS, MASK_TICKS, 0, false, false));
                v.addStatusEffect(new StatusEffectInstance(StatusEffects.DARKNESS, MASK_TICKS, 0, false, false));
                w.playSound(null, bp, SoundEvents.ENTITY_ENDERMAN_STARE, SoundCategory.BLOCKS, 0.8f, 0.6f);
                v.sendMessage(Text.literal("§8Маска темряви!"), true);
                ServerPlayNetworking.send(v, new JumpscarePayload(30));
                v.playSoundToPlayer(SoundEvents.ENTITY_GHAST_SCREAM, SoundCategory.MASTER, 1.5f, 0.6f);
                break;
            }
        }
        if (consumed) dispose(tr);
    }

    private static void releaseBear(UUID id, Trap tr, ServerPlayerEntity v) {
        held.remove(id);
        if (tr != null) dispose(tr);
        if (v != null && ManiacGame.isSurvivor(v)) {
            v.removeStatusEffect(StatusEffects.SLOWNESS);
            v.removeStatusEffect(StatusEffects.JUMP_BOOST);
            v.sendMessage(Text.literal("§aТи вільний від капкана."), true);
        }
    }

    private static void releaseRope(UUID id, ServerPlayerEntity v, boolean normal) {
        ropes.remove(id);
        removeColumn(id);
        broadcastHang(id, false);
        untangles.values().removeIf(u -> u.target.equals(id));
        if (v == null) return;
        v.setNoGravity(false);
        v.removeStatusEffect(StatusEffects.GLOWING);
        if (normal) {
            v.removeStatusEffect(StatusEffects.SLOWNESS);
            v.removeStatusEffect(StatusEffects.JUMP_BOOST);
        }
    }

    public static boolean isRoped(ServerPlayerEntity p) {
        return ropes.containsKey(p.getUuid());
    }

    /** Ножиці: гравець сам зрізав петлю-мотузку. */
    public static void cutSelf(ServerPlayerEntity p) {
        if (!ropes.containsKey(p.getUuid())) return;
        releaseRope(p.getUuid(), p, true);
        p.getServerWorld().playSound(null, p.getBlockPos(), SoundEvents.ENTITY_SHEEP_SHEAR, SoundCategory.PLAYERS, 1.0f, 1.0f);
        p.sendMessage(Text.literal("§aТи зрізав мотузку й упав."), true);
    }

    /** Ножиці: перерізати розтяжку з бляшанками поблизу. */
    public static boolean scissorsCans(ServerPlayerEntity p) {
        Trap best = null;
        double bestD = 9.0;
        for (Trap tr : traps) {
            if (tr.type != TrapType.CANS || tr.world != p.getServerWorld() || tr.triggered) continue;
            double d = p.squaredDistanceTo(tr.x, tr.y, tr.z);
            if (d < bestD) {
                bestD = d;
                best = tr;
            }
        }
        if (best == null) return false;
        dispose(best);
        p.getServerWorld().playSound(null, p.getBlockPos(), SoundEvents.ENTITY_SHEEP_SHEAR, SoundCategory.PLAYERS, 1.0f, 1.0f);
        p.sendMessage(Text.literal("§aРозтяжку перерізано."), true);
        return true;
    }

    /** ПКМ ломом: знімає капкан поблизу (разом із тим, хто в ньому). Повертає true, якщо щось зроблено. */
    public static boolean crowbarUse(ServerPlayerEntity p) {
        if (!ManiacGame.isSurvivor(p)) return false;
        Trap best = null;
        double bestD = 9.0;
        for (Trap tr : traps) {
            if (tr.type != TrapType.BEAR || tr.world != p.getServerWorld()) continue;
            double d = p.squaredDistanceTo(tr.x, tr.y, tr.z);
            if (d < bestD) {
                bestD = d;
                best = tr;
            }
        }
        if (best == null) return false;
        if (best.victim != null && srvRef != null) {
            releaseBear(best.victim, best, srvRef.getPlayerManager().getPlayer(best.victim));
        } else {
            dispose(best);
        }
        p.getServerWorld().playSound(null, p.getBlockPos(), SoundEvents.ITEM_SHIELD_BREAK, SoundCategory.BLOCKS, 0.8f, 1.2f);
        p.sendMessage(Text.literal("§aКапкан знято ломом."), true);
        return true;
    }

    // ---------- події ----------

    public static void registerEvents() {
        // ПКМ по гравцю, що висить у мотузці: розплутати (утримувати 6 с)
        UseEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            if (world.isClient || hand != Hand.MAIN_HAND || !ManiacGame.isRunning()) return ActionResult.PASS;
            if (!(player instanceof ServerPlayerEntity actor) || !(entity instanceof ServerPlayerEntity target)) {
                return ActionResult.PASS;
            }
            if (!ropes.containsKey(target.getUuid())) return ActionResult.PASS;
            if (!ManiacGame.isSurvivor(actor) || actor == target) return ActionResult.PASS;

            long t = ticks();
            Untangle u = untangles.get(actor.getUuid());
            if (u == null || !u.target.equals(target.getUuid()) || t - u.last > INTERACT_GAP) {
                u = new Untangle();
                u.target = target.getUuid();
                u.last = t;
                u.ticks = 0;
                untangles.put(actor.getUuid(), u);
            } else {
                u.ticks += (int) (t - u.last);
                u.last = t;
            }
            if (u.ticks >= UNTANGLE_TICKS) {
                untangles.remove(actor.getUuid());
                releaseRope(target.getUuid(), target, true);
                target.sendMessage(Text.literal("§aТебе розплутали! Біжи!"), true);
                actor.sendMessage(Text.literal("§aРозплутав!"), true);
            } else {
                actor.sendMessage(Text.literal("§aРозплутуєш: " + (u.ticks * 100 / UNTANGLE_TICKS) + "%"), true);
            }
            return ActionResult.SUCCESS;
        });
    }

    // ---------- щотіку ----------

    public static void tick(MinecraftServer srv, long t, ServerPlayerEntity maniacP) {
        srvRef = srv;
        List<ServerPlayerEntity> surv = ManiacGame.normalSurvivors(srv);

        // спрацювання
        if (!traps.isEmpty()) {
            for (Trap tr : new ArrayList<>(traps)) {
                if (tr.triggered) continue;
                for (ServerPlayerEntity v : surv) {
                    if (ManiacGame.isSurvivor(v) && inTrigger(v, tr)) {
                        trigger(tr, v, maniacP, t);
                        break;
                    }
                }
            }
        }

        // капкани
        for (UUID id : new ArrayList<>(held.keySet())) {
            Trap tr = held.get(id);
            ServerPlayerEntity v = srv.getPlayerManager().getPlayer(id);
            if (tr == null || v == null || t >= tr.heldUntil || !ManiacGame.isSurvivor(v)) {
                releaseBear(id, tr, v);
            }
        }

        // мотузки
        for (UUID id : new ArrayList<>(ropes.keySet())) {
            double[] spot = ropes.get(id);
            ServerPlayerEntity v = srv.getPlayerManager().getPlayer(id);
            if (v == null) {
                ropes.remove(id);
                continue;
            }
            if (!ManiacGame.isSurvivor(v)) {
                releaseRope(id, v, false);
                continue;
            }
            v.setNoGravity(true);
            if (v.squaredDistanceTo(spot[0], spot[1], spot[2]) > 0.25) {
                v.networkHandler.requestTeleport(spot[0], spot[1], spot[2], v.getYaw(), v.getPitch());
            }
            if (t % 20 == 0) {
                v.sendMessage(Text.literal("§cТи заплутався в мотузці! Чекай допомоги."), true);
            }
        }

        // дим
        for (Cloud c : new ArrayList<>(clouds)) {
            if (t >= c.until) {
                clouds.remove(c);
                continue;
            }
            if (t % 2 == 0) {
                c.world.spawnParticles(ParticleTypes.LARGE_SMOKE, c.x, c.y + 1.0, c.z, 14, 2.2, 1.0, 2.2, 0.01);
            }
            if (t % 5 == 0) {
                for (ServerPlayerEntity v : surv) {
                    if (v.getServerWorld() == c.world
                            && v.squaredDistanceTo(c.x, c.y, c.z) <= SMOKE_RADIUS * SMOKE_RADIUS) {
                        v.addStatusEffect(new StatusEffectInstance(StatusEffects.BLINDNESS, 30, 0, false, false));
                    }
                }
            }
        }

        // мітки розтяжок для маньяка
        for (Marker m : new ArrayList<>(markers)) {
            if (t >= m.until) {
                markers.remove(m);
                continue;
            }
            if (t % 5 == 0 && maniacP != null && maniacP.getServerWorld() == m.world) {
                m.world.spawnParticles(maniacP, ParticleTypes.END_ROD, true, m.x, m.y + 1.5, m.z, 6, 0.1, 1.5, 0.1, 0.02);
            }
        }

        // дані для хотбара маньяка
        if (t % 2 == 0 && maniacP != null) {
            ServerPlayNetworking.send(maniacP, new TrapHudPayload(loadout[0], loadout[1], loadout[2],
                    (int) Math.max(0, readyAt[0] - t), (int) Math.max(0, readyAt[1] - t),
                    (int) Math.max(0, readyAt[2] - t)));
        }
    }
}
