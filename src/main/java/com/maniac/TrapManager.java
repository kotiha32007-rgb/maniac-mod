package com.maniac;

import com.maniac.net.HangPayload;
import com.maniac.net.JumpscarePayload;
import com.maniac.net.TrapStatePayload;
import com.maniac.net.TrapHudPayload;
import com.maniac.net.TrapMenuPayload;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.StringNbtReader;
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
    private static final int SHOCK_ESCAPE_TICKS = 20 * 6; // вибратися з електричної розтяжки: ПКМ 6 с
    private static final int ELECTRIC_MAX_LEN = 9;       // макс. відстань між стовпчиками
    private static final int GLASS_GLOW_TICKS = 20 * 20;  // підсвічування від скла 20 с
    private static final int NET_TICKS = 20 * 5;         // сітка 5 с
    private static final int MASK_TICKS = 20 * 8;        // маска 8 с, як була в димової шашки
    private static final int UNTANGLE_TICKS = 20 * 6;    // розплутати мотузку 6 с
    private static final int CHOOSE_WINDOW_TICKS = 20 * 60; // на вибір пасток 60 с від початку раунду
    private static final int INTERACT_GAP = 8;
    private static final int SLAG_TICKS = 20 * 10;       // шлак діє 10 с
    private static final int SLAG_MAX_LEVEL = 5;         // до 5 рівнів повільності
    private static final class Slag {
        final long end; double lx, lz, dist; int level;
        Slag(long end, double x, double z) { this.end = end; this.lx = x; this.lz = z; }
    }
    private static final Map<UUID, Slag> slagged = new HashMap<>();

    private static final int[] loadout = {-1, -1, -1};
    private static final long[] readyAt = new long[3];
    private static long chooseUntil = 0;
    private static MinecraftServer srvRef;

    private static final List<Trap> traps = new ArrayList<>();
    private static final Map<UUID, Trap> held = new HashMap<>();        // у капкані
    private static final Map<UUID, double[]> ropes = new HashMap<>();   // повішені мотузкою: точка
    private static final Map<UUID, List<BlockPos>> ropeColumns = new HashMap<>(); // блоки троса над повішеним
    private static final Map<UUID, Untangle> untangles = new HashMap<>();
    private static final Map<UUID, Shock> shocked = new HashMap<>();    // під струмом
    private static BlockPos pendingA;                                   // перша точка електричної розтяжки
    private static ServerWorld pendingWorld;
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
        BlockPos posB;
        List<BlockPos> wire = new ArrayList<>();
        List<Entity> wireEnts = new ArrayList<>();
    }

    private static final class Shock { Trap trap; int ticks; long last; }
    private static final class Marker { ServerWorld world; double x, y, z; long until; }
    private static final class Untangle { UUID target; long last; int ticks; }

    private TrapManager() {}

    // ---------- вибір пасток ----------

    /** Викликається, коли гравець став маньяком: випадковий вибір за замовчуванням і вікно вибору. */
    public static void onManiacAssigned(ServerPlayerEntity p) {
        srvRef = p.getServer();
        List<Integer> ids = new ArrayList<>(List.of(0, 1, 2, 4, 5, 6));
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
            if (TrapType.byId(v[i]) == null || v[i] == TrapType.NET.ordinal()) return;
            for (int j = 0; j < i; j++) if (v[j] == v[i]) return; // мають бути різні
        }
        System.arraycopy(v, 0, loadout, 0, 3);
        p.sendMessage(Text.literal("§6Пастки обрано: §f" + TrapType.byId(a).title + ", " + TrapType.byId(b).title
                + ", " + TrapType.byId(c).title), false);
    }

    public static void reset() {
        for (Trap tr : new ArrayList<>(traps)) clearBlocks(tr);
        if (srvRef != null) {
            for (UUID id : new ArrayList<>(shocked.keySet())) {
                ServerPlayerEntity sv = srvRef.getPlayerManager().getPlayer(id);
                if (sv != null) ServerPlayNetworking.send(sv, new TrapStatePayload(0));
            }
        }
        shocked.clear();
        pendingA = null;
        pendingWorld = null;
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
        if (type == TrapType.ELECTRIC) {
            placeElectric(p, slot, world, feetPos, t);
            return;
        }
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

    /** Електрична розтяжка: 1-ше натискання задає точку, 2-ге ставить стовпчики й дріт між ними. */
    private static void placeElectric(ServerPlayerEntity p, int slot, ServerWorld world, BlockPos here, long t) {
        if (pendingA == null || pendingWorld != world) {
            pendingA = here;
            pendingWorld = world;
            p.sendMessage(Text.literal("§eТочка 1 задана. Піди на інший кінець (до " + ELECTRIC_MAX_LEN
                    + " блоків, під будь-яким кутом) і натисни ще раз."), true);
            return;
        }
        BlockPos a = pendingA;
        if (a.equals(here)) {
            pendingA = null;
            pendingWorld = null;
            p.sendMessage(Text.literal("§7Точку скасовано."), true);
            return;
        }
        int dx = here.getX() - a.getX();
        int dz = here.getZ() - a.getZ();
        double dist = Math.sqrt((double) dx * dx + (double) dz * dz);
        if (here.getY() != a.getY()) {
            p.sendMessage(Text.literal("§cОбидві точки мають бути на одному рівні."), true);
            return;
        }
        if (dist < 2.0 || dist > ELECTRIC_MAX_LEN) {
            p.sendMessage(Text.literal("§cВідстань між точками від 2 до " + ELECTRIC_MAX_LEN + " блоків (зараз "
                    + String.format(Locale.ROOT, "%.1f", dist) + ")."), true);
            return;
        }
        // уздовж дроту не має бути твердих блоків (будь-який кут)
        int steps = (int) Math.ceil(dist * 2);
        for (int i = 0; i <= steps; i++) {
            double f = i / (double) steps;
            BlockPos bp = BlockPos.ofFloored(a.getX() + 0.5 + dx * f, a.getY() + 0.35, a.getZ() + 0.5 + dz * f);
            BlockState bs = world.getBlockState(bp);
            if (!bs.isAir() && !bs.isReplaceable() && !bs.getBlock().equals(ModBlocks.TRAPS[1])) {
                p.sendMessage(Text.literal("§cНа шляху дроту є блок, дріт не можна натягнути."), true);
                return;
            }
        }
        for (BlockPos bp : new BlockPos[]{a, here}) {
            BlockState bs = world.getBlockState(bp);
            if (!bs.isAir() && !bs.isReplaceable()) {
                p.sendMessage(Text.literal("§cТут зайнято, стовпчик не поставити."), true);
                return;
            }
        }
        world.setBlockState(a, ModBlocks.TRAPS[TrapType.ELECTRIC.ordinal()].getDefaultState());
        world.setBlockState(here, ModBlocks.TRAPS[TrapType.ELECTRIC.ordinal()].getDefaultState());
        Trap tr = new Trap();
        tr.type = TrapType.ELECTRIC;
        tr.world = world;
        tr.blockPos = a;
        tr.posB = here;
        Entity we = spawnWire(world, a, here, "minecraft:light_gray_concrete", 0.04f, false);
        if (we != null) tr.wireEnts.add(we);
        tr.x = a.getX() + 0.5;
        tr.y = a.getY();
        tr.z = a.getZ() + 0.5;
        traps.add(tr);
        pendingA = null;
        pendingWorld = null;
        readyAt[slot] = t + COOLDOWN_TICKS;
        world.playSound(null, here, SoundEvents.BLOCK_CHAIN_PLACE, SoundCategory.BLOCKS, 0.8f, 1.4f);
        p.sendMessage(Text.literal("§aЕлектричну розтяжку натягнуто."), true);
    }

    private static List<BlockPos> electricBlocks(Trap tr) {
        List<BlockPos> l = new ArrayList<>();
        l.add(tr.blockPos);
        l.add(tr.posB);
        return l;
    }

    /** Дріт під будь-яким кутом: тонкий блок-дисплей (його малює ванільний клієнт, без коду на клієнті). */
    private static Entity spawnWire(ServerWorld world, BlockPos a, BlockPos b, String block, float thick, boolean glow) {
        try {
            double dx = b.getX() - a.getX();
            double dz = b.getZ() - a.getZ();
            double len = Math.sqrt(dx * dx + dz * dz);
            double th = Math.atan2(-dz, dx);                 // повертає вісь X дроту на напрям a -> b
            double qy = Math.sin(th / 2), qw = Math.cos(th / 2);
            double cos = Math.cos(th), sin = Math.sin(th);
            // центр блока-дисплея (len/2, t/2, t/2) має опинитися в середині дроту
            double lx = len / 2, lz = thick / 2;
            double tx = -(lx * cos + lz * sin);
            double ty = -thick / 2;
            double tz = -(-lx * sin + lz * cos);
            double mx = (a.getX() + b.getX()) / 2.0 + 0.5;
            double my = a.getY() + 0.35;
            double mz = (a.getZ() + b.getZ()) / 2.0 + 0.5;
            String snbt = String.format(Locale.ROOT,
                    "{Pos:[%fd,%fd,%fd],Tags:[\"maniac_wire\"],block_state:{Name:\"%s\"},"
                            + "transformation:{left_rotation:[0f,%ff,0f,%ff],right_rotation:[0f,0f,0f,1f],"
                            + "scale:[%ff,%ff,%ff],translation:[%ff,%ff,%ff]},"
                            + "brightness:{sky:15,block:15},view_range:2.0f%s}",
                    mx, my, mz, block, qy, qw, len, thick, thick, tx, ty, tz,
                    glow ? ",Glowing:1b,glow_color_override:16776960" : "");
            NbtCompound nbt = StringNbtReader.parse(snbt);
            Entity e = EntityType.BLOCK_DISPLAY.create(world);
            if (e == null) return null;
            e.readNbt(nbt);
            world.spawnEntity(e);
            return e;
        } catch (Exception ex) {
            return null;
        }
    }

    private static void setElectricOn(Trap tr, boolean on) {
        for (Entity e : tr.wireEnts) e.discard();
        tr.wireEnts.clear();
        Entity we = spawnWire(tr.world, tr.blockPos, tr.posB,
                on ? "minecraft:yellow_concrete" : "minecraft:light_gray_concrete", on ? 0.1f : 0.04f, on);
        if (we != null) tr.wireEnts.add(we);
        for (BlockPos bp : electricBlocks(tr)) {
            BlockState bs = tr.world.getBlockState(bp);
            if (bs.getBlock() instanceof TrapBlock) {
                tr.world.setBlockState(bp, bs.with(TrapBlock.CLOSED, on));
            }
        }
    }

    /** Прибрати всі блоки пастки (для електричної: два стовпчики й дріт). */
    private static void clearBlocks(Trap tr) {
        if (tr.type == TrapType.ELECTRIC) {
            for (Entity e : tr.wireEnts) e.discard();
            tr.wireEnts.clear();
            for (BlockPos bp : electricBlocks(tr)) {
                if (tr.world.getBlockState(bp).getBlock() instanceof TrapBlock) {
                    tr.world.setBlockState(bp, Blocks.AIR.getDefaultState());
                }
            }
        } else {
            removeBlock(tr.world, tr.blockPos, tr.type);
        }
    }

    private static boolean inWire(ServerPlayerEntity p, Trap tr) {
        if (p.getServerWorld() != tr.world) return false;
        double dy = p.getY() - tr.blockPos.getY();
        if (dy < -0.5 || dy > 1.0) return false;
        double ax = tr.blockPos.getX() + 0.5, az = tr.blockPos.getZ() + 0.5;
        double vx = tr.posB.getX() - tr.blockPos.getX(), vz = tr.posB.getZ() - tr.blockPos.getZ();
        double len2 = vx * vx + vz * vz;
        if (len2 == 0) return false;
        double u = ((p.getX() - ax) * vx + (p.getZ() - az) * vz) / len2;
        double edge = 0.5 / Math.sqrt(len2);              // біля самих стовпчиків не спрацьовує
        if (u < edge || u > 1 - edge) return false;
        double cx = ax + vx * u - p.getX();
        double cz = az + vz * u - p.getZ();
        return cx * cx + cz * cz <= 0.25;                  // до 0.5 блока від дроту
    }

    /** Звільнити гравця від струму й прибрати розтяжку. */
    private static void releaseShock(UUID id, ServerPlayerEntity v, boolean escaped) {
        Shock sh = shocked.remove(id);
        if (sh == null) return;
        dispose(sh.trap);
        if (v == null) return;
        v.removeStatusEffect(StatusEffects.GLOWING);
        if (ManiacGame.isSurvivor(v)) {
            v.removeStatusEffect(StatusEffects.SLOWNESS);
            ManiacGame.lockJump(v, false);
        }
        ServerPlayNetworking.send(v, new TrapStatePayload(0));
        if (escaped) v.sendMessage(Text.literal("§aТи вибрався з-під струму."), true);
    }

    /** Клієнт шле щотіку, поки гравець під струмом тримає ПКМ. */
    public static void onHold(ServerPlayerEntity p) {
        Shock sh = shocked.get(p.getUuid());
        if (sh == null) return;
        long t = ticks();
        if (sh.last == 0 || t - sh.last > INTERACT_GAP) sh.ticks = 0;
        else sh.ticks += (int) (t - sh.last);
        sh.last = t;
        if (sh.ticks >= SHOCK_ESCAPE_TICKS) {
            releaseShock(p.getUuid(), p, true);
        } else {
            p.sendMessage(Text.literal("§bВибираєшся: " + (sh.ticks * 100 / SHOCK_ESCAPE_TICKS) + "%"), true);
        }
    }

    /** Ножиці: зрізати електричну розтяжку поблизу (звільняє того, хто під струмом). */
    public static boolean scissorsElectric(ServerPlayerEntity p) {
        Trap best = null;
        double bestD = 12.25;
        for (Trap tr : traps) {
            if (tr.type != TrapType.ELECTRIC || tr.world != p.getServerWorld()) continue;
            for (BlockPos bp : electricBlocks(tr)) {
                double d = p.squaredDistanceTo(bp.getX() + 0.5, bp.getY() + 0.5, bp.getZ() + 0.5);
                if (d < bestD) {
                    bestD = d;
                    best = tr;
                }
            }
        }
        if (best == null) return false;
        if (best.victim != null && srvRef != null) {
            releaseShock(best.victim, srvRef.getPlayerManager().getPlayer(best.victim), false);
        } else {
            dispose(best);
        }
        p.getServerWorld().playSound(null, p.getBlockPos(), SoundEvents.ENTITY_SHEEP_SHEAR, SoundCategory.PLAYERS, 1.0f, 1.0f);
        p.sendMessage(Text.literal("§aЕлектричну розтяжку зрізано."), true);
        return true;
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
                if (w.getBlockState(cp).isOf(ModBlocks.TRAPS[7])) {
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
        clearBlocks(tr);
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
                    ManiacGame.lockJump(v, true);
                    consumed = false;
                    BlockState bs = w.getBlockState(tr.blockPos);
                    if (bs.isOf(ModBlocks.TRAPS[0])) {
                        w.setBlockState(tr.blockPos, bs.with(TrapBlock.CLOSED, true));
                    }
                }
                break;
            }
            case ELECTRIC: {
                setElectricOn(tr, true);
                w.playSound(null, bp, SoundEvents.ENTITY_LIGHTNING_BOLT_IMPACT, SoundCategory.BLOCKS, 0.6f, 1.6f);
                v.setSprinting(false);
                v.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS,
                        StatusEffectInstance.INFINITE, 9, false, false));
                ManiacGame.lockJump(v, true);
                v.addStatusEffect(new StatusEffectInstance(StatusEffects.GLOWING,
                        StatusEffectInstance.INFINITE, 0, false, false));
                tr.victim = v.getUuid();
                Shock sh = new Shock();
                sh.trap = tr;
                shocked.put(v.getUuid(), sh);
                ServerPlayNetworking.send(v, new TrapStatePayload(1));
                v.sendMessage(Text.literal("§bЕлектричний розряд! Затисни ПКМ на 6 с, щоб вибратися."), false);
                consumed = false;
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
                        BlockState ns = ModBlocks.TRAPS[7].getDefaultState();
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
                ManiacGame.lockJump(v, true);
                v.addStatusEffect(new StatusEffectInstance(StatusEffects.GLOWING,
                        StatusEffectInstance.INFINITE, 0, false, false));
                v.networkHandler.requestTeleport(spot[0], spot[1], spot[2], v.getYaw(), v.getPitch());
                w.playSound(null, bp, SoundEvents.BLOCK_CHAIN_PLACE, SoundCategory.BLOCKS, 1.0f, 0.6f);
                v.sendMessage(Text.literal("§cПетля схопила тебе за ногу! Нехай напарник розплутає (ПКМ 6 с)."), false);
                break;
            }
            case GLASS: {
                w.playSound(null, bp, SoundEvents.BLOCK_GLASS_BREAK, SoundCategory.BLOCKS, 2.0f, 0.9f);
                w.playSound(null, bp, SoundEvents.BLOCK_AMETHYST_BLOCK_BREAK, SoundCategory.BLOCKS, 2.0f, 0.7f);
                ManiacGame.trapDamage(v);
                v.addStatusEffect(new StatusEffectInstance(StatusEffects.GLOWING, GLASS_GLOW_TICKS, 0, false, false));
                v.sendMessage(Text.literal("§cТи наступив на розсипані деталі!"), true);
                break;
            }
            case NET: {
                v.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, NET_TICKS, 3, false, true));
                w.playSound(null, bp, SoundEvents.BLOCK_COBWEB_PLACE, SoundCategory.BLOCKS, 1.0f, 0.8f);
                v.sendMessage(Text.literal("§7Сітка! Ти сповільнений."), true);
                break;
            }
            case SLAG: {
                w.playSound(null, bp, SoundEvents.BLOCK_LAVA_EXTINGUISH, SoundCategory.BLOCKS, 1.0f, 0.8f);
                w.spawnParticles(ParticleTypes.LAVA, v.getX(), v.getY() + 0.1, v.getZ(), 12, 0.3, 0.1, 0.3, 0.0);
                slagged.put(v.getUuid(), new Slag(t + SLAG_TICKS, v.getX(), v.getZ()));
                v.sendMessage(Text.literal("§6Розпечений шлак! Кожен крок сповільнює дужче."), true);
                break;
            }
            default: {
                v.addStatusEffect(new StatusEffectInstance(StatusEffects.BLINDNESS, MASK_TICKS, 0, false, false));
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
            ManiacGame.lockJump(v, false);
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
            ManiacGame.lockJump(v, false);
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
                    if (ManiacGame.isSurvivor(v)
                            && (tr.type == TrapType.ELECTRIC ? inWire(v, tr) : inTrigger(v, tr))) {
                        trigger(tr, v, maniacP, t);
                        break;
                    }
                }
            }
        }

        // шлак: кожен крок додає рівень повільності
        for (UUID id : new ArrayList<>(slagged.keySet())) {
            Slag sl = slagged.get(id);
            ServerPlayerEntity v = srv.getPlayerManager().getPlayer(id);
            if (v == null || t >= sl.end || !ManiacGame.isSurvivor(v)) {
                slagged.remove(id);
                if (v != null) v.removeStatusEffect(StatusEffects.SLOWNESS);
                continue;
            }
            double dx = v.getX() - sl.lx, dz = v.getZ() - sl.lz;
            sl.lx = v.getX(); sl.lz = v.getZ();
            sl.dist += Math.sqrt(dx * dx + dz * dz);
            if (sl.dist >= 1.0 && sl.level < SLAG_MAX_LEVEL) {
                sl.dist = 0;
                sl.level++;
                v.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, (int) (sl.end - t), sl.level - 1, false, true));
                v.sendMessage(Text.literal("§6Шлак: рівень " + sl.level + "/" + SLAG_MAX_LEVEL), true);
            } else if (sl.dist >= 1.0) {
                sl.dist = 0;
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

        // під струмом
        for (UUID id : new ArrayList<>(shocked.keySet())) {
            Shock sh = shocked.get(id);
            ServerPlayerEntity v = srv.getPlayerManager().getPlayer(id);
            if (sh == null || v == null || !ManiacGame.isSurvivor(v)) {
                releaseShock(id, v, false);
                continue;
            }
            if (t % 10 == 0) {
                sh.trap.world.spawnParticles(ParticleTypes.ELECTRIC_SPARK, v.getX(), v.getY() + 1.0, v.getZ(),
                        8, 0.4, 0.8, 0.4, 0.1);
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
