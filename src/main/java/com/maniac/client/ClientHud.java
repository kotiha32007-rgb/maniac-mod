package com.maniac.client;

import com.maniac.GameConstants;
import com.maniac.ManiacMod;
import com.maniac.net.HudPayload;
import com.maniac.net.HoldPayload;
import com.maniac.net.SkillPayload;
import com.maniac.net.TrapHudPayload;
import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;

/**
 * Власний інтерфейс: ромбові слоти (4 штуки), медальйон із серцем, шкали здоров'я й стаміни.
 * У виживших 4 предмети, у маньяка кулак і три скіли.
 */
public final class ClientHud {
    private static int role = 0; // 0 нічого, 1 виживший, 2 маньяк
    private static int fist, s1, s2, s3;
    private static final java.util.Set<java.util.UUID> HANGING = new java.util.HashSet<>();
    public static final Identifier JASON_TEXTURE = Identifier.of(ManiacMod.MOD_ID, "textures/entity/jason.png");
    private static java.util.UUID jason = null;
    private static boolean shocked = false;
    private static int scareTicks = 0;
    private static int scareTotal = 1;
    private static final java.util.Random SCARE_RANDOM = new java.util.Random();
    private static final int[] trapIds = {-1, -1, -1};
    private static final int[] trapCd = new int[3];
    private static int stamina = 100;
    private static int flags = 0;

    /** Чи сховала вставка стандартний хотбар у цьому кадрі. */
    public static boolean hotbarHidden = false;

    private static final Identifier T_SCARE = tex("jumpscare_mask");
    private static final Identifier T_SLOT = tex("slot");
    private static final Identifier T_SEL = tex("slot_sel");
    private static final Identifier T_EMBLEM = tex("hud_emblem");
    private static final Identifier T_RED = tex("seg_red");
    private static final Identifier T_BLUE = tex("seg_blue");
    private static final Identifier T_GOLD = tex("seg_gold");
    private static final Identifier T_EMPTY = tex("seg_empty");
    private static final Identifier[] ICONS = {
            tex("skill_fist"), tex("skill_eye"), tex("skill_run"), tex("skill_machete")
    };
    private static final Identifier[] TRAP_ICONS = {
            tex("trap_0"), tex("trap_1"), tex("trap_2"), tex("trap_3"), tex("trap_4"), tex("trap_5"), tex("trap_6")
    };
    private static final String[] LABELS = {"ЛКМ", "1", "2", "3", "4", "5", "6"};

    private ClientHud() {}

    private static Identifier tex(String name) {
        return Identifier.of(ManiacMod.MOD_ID, "textures/gui/" + name + ".png");
    }

    public static boolean isManiacView() {
        return role == 2;
    }

    public static boolean isActive() {
        return role != 0;
    }

    public static void update(HudPayload p) {
        role = p.role();
        fist = p.fist();
        s1 = p.s1();
        s2 = p.s2();
        s3 = p.s3();
        stamina = p.stamina();
        flags = p.flags();
    }

    public static void setJason(java.util.UUID id) {
        jason = (id == null || (id.getMostSignificantBits() == 0 && id.getLeastSignificantBits() == 0)) ? null : id;
    }

    public static boolean isJason(java.util.UUID id) {
        return jason != null && jason.equals(id);
    }

    public static void setShocked(boolean on) {
        shocked = on;
    }

    public static void setHanging(java.util.UUID id, boolean on) {
        if (on) HANGING.add(id);
        else HANGING.remove(id);
    }

    public static boolean isHanging(java.util.UUID id) {
        return HANGING.contains(id);
    }

    public static void jumpscare(int ticks) {
        scareTicks = ticks;
        scareTotal = Math.max(1, ticks);
    }

    private static void drawJumpscare(DrawContext ctx, int w, int h) {
        float life = scareTicks / (float) scareTotal;      // 1 -> 0
        float alpha = Math.min(1f, life * 2.5f);           // швидко гасне наприкінці
        ctx.fill(0, 0, w, h, ((int) (alpha * 235) << 24) | 0x000000);
        int mh = (int) (h * (1.0f + 0.25f * (1f - life))); // маска наближається
        int mw = mh * 96 / 128;
        int jx = SCARE_RANDOM.nextInt(7) - 3;
        int jy = SCARE_RANDOM.nextInt(7) - 3;
        int x = w / 2 - mw / 2 + jx;
        int y = h / 2 - mh / 2 + jy;
        RenderSystem.setShaderColor(1f, 1f, 1f, alpha);
        ctx.drawTexture(T_SCARE, x, y, mw, mh, 0, 0, 96, 128, 96, 128);
        RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
    }

    public static void updateTraps(TrapHudPayload p) {
        trapIds[0] = p.a();
        trapIds[1] = p.b();
        trapIds[2] = p.c();
        trapCd[0] = p.cd1();
        trapCd[1] = p.cd2();
        trapCd[2] = p.cd3();
    }

    public static void tick(MinecraftClient client) {
        if (scareTicks > 0) scareTicks--;
        if (client.player == null) {
            shocked = false;
        } else if (shocked && client.currentScreen == null && client.options.useKey.isPressed()) {
            ClientPlayNetworking.send(new HoldPayload(0)); // тримає ПКМ під струмом: сервер рахує 6 с
        }
        if (client.player == null) {
            role = 0;
            return;
        }
        if (client.currentScreen != null) return;

        if (role == 2) {
            // Цифри 1-3 вмикають скіли маньяка, 4-6 пастки, замість вибору слота
            for (int i = 0; i < 6; i++) {
                while (client.options.hotbarKeys[i].wasPressed()) {
                    ClientPlayNetworking.send(new SkillPayload(i));
                }
            }
        } else if (role == 1) {
            // Виживший має лише 4 слоти: колесо й цифри не виходять за них
            PlayerInventory inv = client.player.getInventory();
            if (inv.selectedSlot > 3) {
                inv.selectedSlot = (inv.selectedSlot == 8) ? 3 : 0;
            }
        }
    }

    public static void render(DrawContext ctx, RenderTickCounter tickCounter) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (role == 0 || mc.player == null || mc.options.hudHidden) {
            hotbarHidden = false;
            return;
        }
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();

        int w = ctx.getScaledWindowWidth();
        int h = ctx.getScaledWindowHeight();

        drawHotbar(ctx, mc, w, h);
        if (role == 1) {
            drawVitals(ctx, mc, h);
        }
        if (scareTicks > 0) {
            drawJumpscare(ctx, w, h);
        }
        hotbarHidden = false;
    }

    // ---------- ромбовий хотбар ----------

    private static void drawHotbar(DrawContext ctx, MinecraftClient mc, int w, int h) {
        final int size = 32;
        final int step = 28;
        final int count = role == 2 ? 7 : 4;
        int total = step * (count - 1) + size;
        int x0 = w / 2 - total / 2;
        int y0 = h - size - 4;

        // запасний варіант: якщо стандартний хотбар не вдалося сховати, закриваємо його панеллю
        if (!hotbarHidden) {
            ctx.fill(w / 2 - 93, h - 25, w / 2 + 93, h, 0xFF101014);
        }

        int[] left = {fist, s1, s2, s3, trapCd[0], trapCd[1], trapCd[2]};
        int[] max = {GameConstants.FIST_COOLDOWN_TICKS, GameConstants.SKILL_COOLDOWN[0],
                GameConstants.SKILL_COOLDOWN[1], GameConstants.SKILL_COOLDOWN[2],
                GameConstants.TRAP_COOLDOWN_TICKS, GameConstants.TRAP_COOLDOWN_TICKS,
                GameConstants.TRAP_COOLDOWN_TICKS};
        int selectedIndex = role == 1 ? mc.player.getInventory().selectedSlot : -1;

        // спочатку звичайні слоти, потім вибраний (щоб біла рамка була зверху)
        for (int pass = 0; pass < 2; pass++) {
            for (int i = 0; i < count; i++) {
                boolean selected = i == selectedIndex;
                if ((pass == 0) == selected) continue;
                int sx = x0 + i * step;
                ctx.drawTexture(selected ? T_SEL : T_SLOT, sx, y0, 0, 0, size, size, size, size);

                int ix = sx + size / 2 - 8;
                int iy = y0 + size / 2 - 8;
                if (role == 1) {
                    ItemStack stack = mc.player.getInventory().main.get(i);
                    if (!stack.isEmpty()) {
                        ctx.drawItem(stack, ix, iy);
                        ctx.drawItemInSlot(mc.textRenderer, stack, ix, iy);
                    }
                } else {
                    Identifier icon = i < 4 ? ICONS[i]
                            : (trapIds[i - 4] >= 0 && trapIds[i - 4] < TRAP_ICONS.length ? TRAP_ICONS[trapIds[i - 4]] : null);
                    if (icon != null) ctx.drawTexture(icon, ix, iy, 0, 0, 16, 16, 16, 16);
                    if (left[i] > 0) {
                        float ratio = Math.min(1.0f, left[i] / (float) max[i]);
                        ctx.fill(ix, iy, ix + 16, iy + (int) (16 * ratio), 0xB0000000);
                        ctx.drawCenteredTextWithShadow(mc.textRenderer, String.valueOf((left[i] + 19) / 20),
                                sx + size / 2, y0 + size / 2 - 4, 0xFFFFFF);
                    }
                }
            }
        }
        if (role == 2) {
            for (int i = 0; i < count; i++) {
                ctx.drawCenteredTextWithShadow(mc.textRenderer, LABELS[i], x0 + i * step + size / 2, y0 - 9, 0xFFCCCCCC);
            }
        }
    }

    // ---------- медальйон, здоров'я, стаміна ----------

    private static void drawVitals(DrawContext ctx, MinecraftClient mc, int h) {
        final int ex = 6;
        final int ey = h - 40;
        ctx.drawTexture(T_EMBLEM, ex, ey, 0, 0, 32, 32, 32, 32);

        final int bx = ex + 30;
        final int healthY = ey + 5;
        final int staminaY = ey + 18;
        final int barW = 10 * 9 + 3;

        drawBarFrame(ctx, bx, healthY, barW);
        drawBarFrame(ctx, bx, staminaY, barW);

        float healthFrac = clamp01(mc.player.getHealth() / mc.player.getMaxHealth());
        drawSegments(ctx, bx + 2, healthY + 2, healthFrac, T_RED);

        float staminaFrac = clamp01(stamina / 100.0f);
        boolean adrenaline = (flags & 4) != 0;
        drawSegments(ctx, bx + 2, staminaY + 2, staminaFrac, adrenaline ? T_GOLD : T_BLUE);

        if ((flags & 1) != 0) {
            ctx.drawText(mc.textRenderer, "ПЕРЕЛОМ", bx + 2, healthY - 10, 0xFFFF5555, true);
        } else if ((flags & 8) != 0) {
            ctx.drawText(mc.textRenderer, "ПОРАНЕНИЙ", bx + 2, healthY - 10, 0xFFFF5555, true);
        } else if ((flags & 2) != 0) {
            ctx.drawText(mc.textRenderer, "ВИСНАЖЕНИЙ", bx + 2, healthY - 10, 0xFFFFAA55, true);
        }
    }

    private static void drawBarFrame(DrawContext ctx, int x, int y, int width) {
        ctx.fill(x, y, x + width, y + 11, 0xFF3A3A46);
        ctx.fill(x + 1, y + 1, x + width - 1, y + 10, 0xFF121218);
    }

    private static void drawSegments(DrawContext ctx, int x, int y, float frac, Identifier filled) {
        for (int i = 0; i < 10; i++) {
            int sx = x + i * 9;
            float f = frac * 10 - i;
            if (f >= 1.0f) {
                ctx.drawTexture(filled, sx, y, 0, 0, 8, 6, 8, 6);
            } else if (f > 0.0f) {
                int part = Math.max(1, Math.min(7, Math.round(f * 8)));
                ctx.drawTexture(filled, sx, y, 0, 0, part, 6, 8, 6);
                ctx.drawTexture(T_EMPTY, sx + part, y, part, 0, 8 - part, 6, 8, 6);
            } else {
                ctx.drawTexture(T_EMPTY, sx, y, 0, 0, 8, 6, 8, 6);
            }
        }
    }

    private static float clamp01(float v) {
        return Math.max(0.0f, Math.min(1.0f, v));
    }
}
