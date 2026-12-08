package com.maniac.client;

import com.maniac.ManiacMod;
import com.maniac.net.MinigameResultPayload;
import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

import java.util.Random;

/**
 * Вікно мінігри ремонту генератора: тримай стрілку в зеленому секторі (A і D) і затисни пробіл,
 * щоб зарядити котушку. Дві помилки, і котушка не запуститься.
 */
public class SkillCheckScreen extends Screen {
    private static final int MAX_ERRORS = 2;
    private static final Identifier GEAR = Identifier.of(ManiacMod.MOD_ID, "textures/gui/gear.png");

    private final int coil;
    private final int total;
    private final Random random = new Random();

    private final float zoneCenter;
    private final float zoneHalf = 0.075f;
    private float pos;
    private float prevPos;
    private float vel = 0f;
    private float wind = 0f;
    private float charge = 0f;
    private int errors = 0;
    private int errorCooldown = 0;
    private boolean stable = true;

    private boolean finished = false;
    private boolean success = false;
    private int endTimer = 0;
    private boolean reported = false;
    private boolean silent = false;

    private boolean aDown;
    private boolean dDown;
    private boolean spaceDown;

    public SkillCheckScreen(int coil, int total) {
        super(Text.literal("Стабілізація котушок"));
        this.coil = coil;
        this.total = total;
        this.zoneCenter = 0.3f + random.nextFloat() * 0.4f;
        this.pos = zoneCenter + (random.nextBoolean() ? 0.28f : -0.28f);
        this.prevPos = pos;
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    /** Закрити без відправки результату (сервер сам скасував перевірку). */
    public void closeSilently() {
        silent = true;
        if (client != null) client.setScreen(null);
    }

    @Override
    public void removed() {
        if (!reported && !silent) {
            reported = true;
            ClientPlayNetworking.send(new MinigameResultPayload(success));
        }
        super.removed();
    }

    private static boolean down(long window, int key) {
        return InputUtil.isKeyPressed(window, key);
    }

    @Override
    public void tick() {
        if (client == null) return;
        if (finished) {
            if (++endTimer >= 18) client.setScreen(null);
            return;
        }
        long win = client.getWindow().getHandle();
        aDown = down(win, GLFW.GLFW_KEY_A);
        dDown = down(win, GLFW.GLFW_KEY_D);
        spaceDown = down(win, GLFW.GLFW_KEY_SPACE);

        // стрілка тремтить і зноситься вітром, A і D її підштовхують
        wind += (random.nextFloat() - 0.5f) * 0.0004f;
        wind = Math.max(-0.0025f, Math.min(0.0025f, wind));
        vel += (random.nextFloat() - 0.5f) * 0.002f + wind;
        if (aDown) vel -= 0.0018f;
        if (dDown) vel += 0.0018f;
        vel *= 0.90f;
        prevPos = pos;
        pos += vel;
        if (pos < 0f) { pos = 0f; vel = -vel * 0.3f; }
        if (pos > 1f) { pos = 1f; vel = -vel * 0.3f; }

        boolean inZone = Math.abs(pos - zoneCenter) <= zoneHalf;
        if (errorCooldown > 0) errorCooldown--;

        if (spaceDown) {
            if (inZone) {
                stable = true;
                charge += 0.022f;
            } else {
                stable = false;
                charge = Math.max(0f, charge - 0.04f);
                if (errorCooldown == 0) {
                    errors++;
                    errorCooldown = 20;
                }
            }
        } else {
            stable = true;
            charge = Math.max(0f, charge - 0.015f);
        }

        if (charge >= 1f) {
            finished = true;
            success = true;
        } else if (errors >= MAX_ERRORS) {
            finished = true;
            success = false;
        }
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();

        int pw = 320;
        int ph = 188;
        int px = (width - pw) / 2;
        int py = (height - ph) / 2;

        // рамка й тло
        ctx.fill(px - 2, py - 2, px + pw + 2, py + ph + 2, 0xFF5CB8CC);
        ctx.fill(px, py, px + pw, py + ph, 0xF00D1A26);
        ctx.fill(px, py, px + pw / 3, py + 2, 0xFF7FE0F0);

        ctx.drawText(textRenderer, "СТАБІЛІЗАЦІЯ КОТУШОК", px + 10, py + 8, 0xFFB5F0FA, true);
        String esc = "Esc — вийти";
        ctx.drawText(textRenderer, esc, px + pw - 10 - textRenderer.getWidth(esc), py + 8, 0xFF7C93A0, false);
        ctx.fill(px + 8, py + 20, px + pw - 8, py + 21, 0xFF2A4A5A);
        ctx.drawText(textRenderer, "Тримай стрілку в зеленому секторі (A і D)", px + 10, py + 25, 0xFFDFF4FA, false);
        ctx.drawText(textRenderer, "і затисни пробіл для заряду.", px + 10, py + 35, 0xFFDFF4FA, false);

        // ліва панель: циферблат
        int lx = px + 10;
        int ly = py + 50;
        int lw = 182;
        int lh = 104;
        ctx.fill(lx, ly, lx + lw, ly + lh, 0xFF3F8FA3);
        ctx.fill(lx + 1, ly + 1, lx + lw - 1, ly + lh - 1, 0xFF0A1822);
        ctx.drawTexture(GEAR, lx + 6, ly + 6, 26, 26, 0, 0, 32, 32, 32, 32);
        ctx.drawTexture(GEAR, lx + lw - 36, ly + 8, 30, 30, 0, 0, 32, 32, 32, 32);
        ctx.drawTexture(GEAR, lx + lw - 30, ly + lh - 34, 24, 24, 0, 0, 32, 32, 32, 32);
        float shownPos = prevPos + (pos - prevPos) * delta;
        drawDial(ctx, lx + lw / 2, ly + lh / 2 + 2, 44, shownPos);

        // права панель: стан
        int rx = px + 200;
        int ry = py + 50;
        int rw = 110;
        int rh = 104;
        ctx.fill(rx, ry, rx + rw, ry + rh, 0xFF3F8FA3);
        ctx.fill(rx + 1, ry + 1, rx + rw - 1, ry + rh - 1, 0xFF0A1822);
        int rcx = rx + rw / 2;

        String status;
        int statusColor;
        if (finished) {
            status = success ? "Котушку запущено!" : "Збій системи!";
            statusColor = success ? 0xFF7DFF9A : 0xFFFF6B6B;
        } else if (!stable) {
            status = "Напруга нестабільна!";
            statusColor = 0xFFFF8A5C;
        } else {
            status = "Напруга стабільна";
            statusColor = 0xFFDFF4FA;
        }
        ctx.drawCenteredTextWithShadow(textRenderer, status, rcx, ry + 10, statusColor);

        int started = (coil - 1) + (success ? 1 : 0);
        ctx.drawCenteredTextWithShadow(textRenderer, "Запущено котушок:", rcx, ry + 30, 0xFFDFF4FA);
        ctx.drawCenteredTextWithShadow(textRenderer, started + " / " + total, rcx, ry + 41, 0xFFDFF4FA);

        int barW = 28;
        int gap = 3;
        int bx = rcx - (total * barW + (total - 1) * gap) / 2;
        for (int i = 0; i < total; i++) {
            ctx.fill(bx + i * (barW + gap), ry + 54, bx + i * (barW + gap) + barW, ry + 59,
                    i < started ? 0xFF55D6EE : 0xFF2A4A58);
        }

        int cw = 92;
        int cx0 = rcx - cw / 2;
        ctx.fill(cx0, ry + 66, cx0 + cw, ry + 71, 0xFF4A3A66);
        ctx.fill(cx0, ry + 66, cx0 + (int) (cw * Math.min(1f, charge)), ry + 71, 0xFFF2F8FF);

        ctx.drawCenteredTextWithShadow(textRenderer, "Помилки: " + errors + " / " + MAX_ERRORS, rcx, ry + 82,
                errors > 0 ? 0xFFFF8A5C : 0xFFDFF4FA);

        // нижня панель: клавіші
        int ky = py + 160;
        ctx.fill(px + 8, ky - 4, px + pw - 8, ky + 22, 0xFF11303D);
        drawKey(ctx, px + 14, ky, 20, "A", aDown);
        drawKey(ctx, px + 38, ky, 20, "D", dDown);
        drawKey(ctx, px + 62, ky, 54, "ПРОБІЛ", spaceDown);
        ctx.drawText(textRenderer, "Тримай пробіл, поки стрілка в секторі", px + 124, ky + 7, 0xFFB9D6E0, false);
    }

    private void drawKey(DrawContext ctx, int x, int y, int w, String label, boolean pressed) {
        ctx.fill(x, y, x + w, y + 18, pressed ? 0xFF9FE6F2 : 0xFF6BA9B9);
        ctx.fill(x + 1, y + 1, x + w - 1, y + 17, pressed ? 0xFF58B6CB : 0xFF25404C);
        ctx.drawCenteredTextWithShadow(textRenderer, label, x + w / 2, y + 5, 0xFFFFFFFF);
    }

    // ---------- циферблат ----------

    private static void dot(DrawContext ctx, int x, int y, int color) {
        ctx.fill(x, y, x + 1, y + 1, color);
    }

    private static void disc(DrawContext ctx, int cx, int cy, int r, int color) {
        for (int dy = -r; dy <= r; dy++) {
            int dx = (int) Math.round(Math.sqrt(r * r - dy * dy));
            ctx.fill(cx - dx, cy + dy, cx + dx + 1, cy + dy + 1, color);
        }
    }

    /** Кут стрілки: 0 це лівий нижній край, 1 правий нижній край, 0,5 вгорі. */
    private static double angleOf(float p) {
        return Math.toRadians(225.0 - 270.0 * p);
    }

    private void drawDial(DrawContext ctx, int cx, int cy, int r, float p) {
        disc(ctx, cx, cy, r + 3, 0xFF8FD3E6);
        disc(ctx, cx, cy, r + 1, 0xFF0F2A3A);
        disc(ctx, cx, cy, r - 1, 0xFF0B3A4A);

        // зелений сектор
        double a0 = angleOf(zoneCenter - zoneHalf);
        double a1 = angleOf(zoneCenter + zoneHalf);
        for (double a = a1; a <= a0; a += 0.01) {
            for (int rr = r - 11; rr <= r - 4; rr++) {
                dot(ctx, cx + (int) Math.round(rr * Math.cos(a)), cy - (int) Math.round(rr * Math.sin(a)), 0xFF58F08A);
            }
        }

        // поділки
        for (int i = 0; i <= 18; i++) {
            double a = angleOf(i / 18f);
            int from = r - 3;
            int to = (i % 3 == 0) ? r - 9 : r - 6;
            for (int rr = to; rr <= from; rr++) {
                dot(ctx, cx + (int) Math.round(rr * Math.cos(a)), cy - (int) Math.round(rr * Math.sin(a)), 0xFFB8E8F4);
            }
        }

        // стрілка
        double a = angleOf(p);
        int needle = (spaceDown && !stable) ? 0xFFFF6060 : 0xFFF4FFFF;
        for (int t = 0; t <= r - 8; t++) {
            int nx = cx + (int) Math.round(t * Math.cos(a));
            int ny = cy - (int) Math.round(t * Math.sin(a));
            dot(ctx, nx, ny, needle);
            dot(ctx, nx + 1, ny, needle);
        }
        disc(ctx, cx, cy, 4, 0xFFE8F8FF);
        disc(ctx, cx, cy, 2, 0xFF0F2A3A);
    }
}
