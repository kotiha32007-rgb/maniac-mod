package com.maniac.client;

import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;

/** Спільне оформлення вікон мінігри: рамка, права панель стану, клавіша, лінія. */
final class MinigameUi {
    static final int PW = 320;
    static final int PH = 188;

    private MinigameUi() {
    }

    static void frame(DrawContext ctx, TextRenderer tr, int px, int py, String title, String line1, String line2) {
        ctx.fill(px - 2, py - 2, px + PW + 2, py + PH + 2, 0xFF5CB8CC);
        ctx.fill(px, py, px + PW, py + PH, 0xF00D1A26);
        ctx.fill(px, py, px + PW / 3, py + 2, 0xFF7FE0F0);
        ctx.drawText(tr, title, px + 10, py + 8, 0xFFB5F0FA, true);
        String esc = "Esc — вийти";
        ctx.drawText(tr, esc, px + PW - 10 - tr.getWidth(esc), py + 8, 0xFF7C93A0, false);
        ctx.fill(px + 8, py + 20, px + PW - 8, py + 21, 0xFF2A4A5A);
        ctx.drawText(tr, line1, px + 10, py + 25, 0xFFDFF4FA, false);
        ctx.drawText(tr, line2, px + 10, py + 35, 0xFFDFF4FA, false);
        // нижня панель
        ctx.fill(px + 8, py + 156, px + PW - 8, py + 182, 0xFF11303D);
    }

    /** Ліва ігрова панель 182x104. */
    static void leftPanel(DrawContext ctx, int px, int py) {
        int lx = px + 10;
        int ly = py + 50;
        ctx.fill(lx, ly, lx + 182, ly + 104, 0xFF3F8FA3);
        ctx.fill(lx + 1, ly + 1, lx + 181, ly + 103, 0xFF0A1822);
    }

    static void status(DrawContext ctx, TextRenderer tr, int px, int py, String status, int statusColor,
                       int started, int total, float timeFrac, int errors, int maxErrors) {
        int rx = px + 200;
        int ry = py + 50;
        int rw = 110;
        ctx.fill(rx, ry, rx + rw, ry + 104, 0xFF3F8FA3);
        ctx.fill(rx + 1, ry + 1, rx + rw - 1, ry + 103, 0xFF0A1822);
        int rcx = rx + rw / 2;
        ctx.drawCenteredTextWithShadow(tr, status, rcx, ry + 10, statusColor);
        ctx.drawCenteredTextWithShadow(tr, "Запущено котушок:", rcx, ry + 30, 0xFFDFF4FA);
        ctx.drawCenteredTextWithShadow(tr, started + " / " + total, rcx, ry + 41, 0xFFDFF4FA);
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
        ctx.fill(cx0, ry + 66, cx0 + (int) (cw * Math.max(0f, Math.min(1f, timeFrac))), ry + 71, 0xFFF2F8FF);
        ctx.drawCenteredTextWithShadow(tr, "Помилки: " + errors + " / " + maxErrors, rcx, ry + 82,
                errors > 0 ? 0xFFFF8A5C : 0xFFDFF4FA);
    }

    static void key(DrawContext ctx, TextRenderer tr, int x, int y, int w, String label, boolean pressed) {
        ctx.fill(x, y, x + w, y + 18, pressed ? 0xFF9FE6F2 : 0xFF6BA9B9);
        ctx.fill(x + 1, y + 1, x + w - 1, y + 17, pressed ? 0xFF58B6CB : 0xFF25404C);
        ctx.drawCenteredTextWithShadow(tr, label, x + w / 2, y + 5, 0xFFFFFFFF);
    }

    static void line(DrawContext ctx, int x1, int y1, int x2, int y2, int color) {
        int steps = Math.max(Math.abs(x2 - x1), Math.abs(y2 - y1));
        if (steps == 0) steps = 1;
        for (int i = 0; i <= steps; i++) {
            int x = x1 + (x2 - x1) * i / steps;
            int y = y1 + (y2 - y1) * i / steps;
            ctx.fill(x - 1, y - 1, x + 2, y + 2, color);
        }
    }
}
