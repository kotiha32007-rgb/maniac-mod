package com.maniac.client;

import com.maniac.net.MinigameResultPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

import java.util.Random;

/**
 * Мінігра «Дроти» (як в Among Us, але 3 дроти): протягни кожен дріт зліва до розʼєму того ж кольору справа.
 * Одне неправильне зʼєднання або час вийшов, і котушка не запуститься.
 */
public class WiresScreen extends Screen implements Minigame {
    private static final int[] COLORS = {0xFFE84A4A, 0xFF4A86FF, 0xFFF2D43A};
    private static final int TIME_LIMIT = 400; // 20 с

    private final int coil;
    private final int total;
    private final int[] rightColor = new int[3]; // який колір стоїть у правому розʼємі j
    private final int[] target = {-1, -1, -1};   // у який правий розʼєм підключено лівий дріт i
    private int drag = -1;
    private int errors = 0;
    private int time = 0;

    private boolean finished = false;
    private boolean success = false;
    private int endTimer = 0;
    private boolean reported = false;
    private boolean silent = false;

    public WiresScreen(int coil, int total) {
        super(Text.literal("Дроти"));
        this.coil = coil;
        this.total = total;
        Random random = new Random();
        boolean ok = false;
        while (!ok) {
            int[] p = {0, 1, 2};
            for (int i = 2; i > 0; i--) {
                int j = random.nextInt(i + 1);
                int t = p[i];
                p[i] = p[j];
                p[j] = t;
            }
            System.arraycopy(p, 0, rightColor, 0, 3);
            ok = !(p[0] == 0 && p[1] == 1 && p[2] == 2);
        }
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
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

    private int px() {
        return (width - MinigameUi.PW) / 2;
    }

    private int py() {
        return (height - MinigameUi.PH) / 2;
    }

    private int leftX() {
        return px() + 10 + 16;
    }

    private int rightX() {
        return px() + 10 + 182 - 16;
    }

    private int rowY(int i) {
        return py() + 50 + 22 + i * 30;
    }

    private boolean rightUsed(int j) {
        for (int t : target) if (t == j) return true;
        return false;
    }

    private void fail() {
        errors++;
        finished = true;
        success = false;
        drag = -1;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (!finished && button == 0) {
            for (int i = 0; i < 3; i++) {
                if (target[i] < 0 && Math.abs(mx - leftX()) <= 12 && Math.abs(my - rowY(i)) <= 10) {
                    drag = i;
                    return true;
                }
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (drag >= 0) return true;
        return super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        if (drag >= 0 && button == 0) {
            int i = drag;
            drag = -1;
            if (!finished) {
                for (int j = 0; j < 3; j++) {
                    if (!rightUsed(j) && Math.abs(mx - rightX()) <= 14 && Math.abs(my - rowY(j)) <= 10) {
                        if (rightColor[j] == i) {
                            target[i] = j;
                            if (target[0] >= 0 && target[1] >= 0 && target[2] >= 0) {
                                finished = true;
                                success = true;
                            }
                        } else {
                            fail();
                        }
                        break;
                    }
                }
            }
            return true;
        }
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public void tick() {
        if (finished) {
            if (++endTimer >= 18 && client != null) client.setScreen(null);
            return;
        }
        if (++time >= TIME_LIMIT) {
            finished = true;
            success = false;
            drag = -1;
        }
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        int px = px();
        int py = py();
        MinigameUi.frame(ctx, textRenderer, px, py, "ДРОТИ",
                "Протягни кожен дріт до розʼєму", "такого ж кольору. Помилка = збій.");
        MinigameUi.leftPanel(ctx, px, py);

        // правий ряд: розʼєми
        for (int j = 0; j < 3; j++) {
            int c = COLORS[rightColor[j]];
            ctx.fill(rightX() - 8, rowY(j) - 8, rightX() + 8, rowY(j) + 8, 0xFF2A4A58);
            ctx.fill(rightX() - 6, rowY(j) - 6, rightX() + 6, rowY(j) + 6, c);
        }
        // зʼєднані дроти
        for (int i = 0; i < 3; i++) {
            if (target[i] >= 0) {
                MinigameUi.line(ctx, leftX(), rowY(i), rightX(), rowY(target[i]), COLORS[i]);
            }
        }
        // дріт, який тягнуть
        if (drag >= 0) {
            MinigameUi.line(ctx, leftX(), rowY(drag), mouseX, mouseY, COLORS[drag]);
        }
        // лівий ряд: штекери
        for (int i = 0; i < 3; i++) {
            ctx.fill(leftX() - 8, rowY(i) - 8, leftX() + 8, rowY(i) + 8, 0xFF2A4A58);
            ctx.fill(leftX() - 6, rowY(i) - 6, leftX() + 6, rowY(i) + 6, COLORS[i]);
        }

        int done = 0;
        for (int t : target) if (t >= 0) done++;
        String status;
        int statusColor;
        if (finished) {
            status = success ? "Котушку запущено!" : "Збій системи!";
            statusColor = success ? 0xFF7DFF9A : 0xFFFF6B6B;
        } else {
            status = "Дроти: " + done + " / 3";
            statusColor = 0xFFDFF4FA;
        }
        int started = (coil - 1) + (success ? 1 : 0);
        MinigameUi.status(ctx, textRenderer, px, py, status, statusColor, started, total,
                1f - time / (float) TIME_LIMIT, errors, 1);

        int ky = py + 160;
        MinigameUi.key(ctx, textRenderer, px + 14, ky, 34, "ЛКМ", drag >= 0);
        ctx.drawText(textRenderer, "Затисни на дроті й тягни до розʼєму", px + 56, ky + 7, 0xFFB9D6E0, false);
    }
}
