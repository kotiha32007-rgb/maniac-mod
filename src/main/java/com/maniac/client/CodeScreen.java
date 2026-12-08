package com.maniac.client;

import com.maniac.net.MinigameResultPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.Random;

/**
 * Мінігра «Код»: 4 лампочки загораються в певному порядку, треба повторити цю послідовність
 * (мишкою або клавішами 1 до 4). Помилка або час вийшов, і котушка не запуститься.
 */
public class CodeScreen extends Screen implements Minigame {
    private static final int[] BRIGHT = {0xFFFF5A5A, 0xFF5AF08A, 0xFF5A8CFF, 0xFFFFE05A};
    private static final int[] DIM = {0xFF4A2020, 0xFF1E4A2C, 0xFF20304F, 0xFF4F4620};
    private static final int LEN = 4;
    private static final int START_DELAY = 20;
    private static final int STEP = 20;
    private static final int LIT = 14;
    private static final int INPUT_LIMIT = 400; // 20 с на введення

    private final int coil;
    private final int total;
    private final int[] seq = new int[LEN];
    private int t = 0;
    private int inputIdx = 0;
    private int inputTime = 0;
    private int flashPad = -1;
    private int flashTimer = 0;
    private int errors = 0;

    private boolean finished = false;
    private boolean success = false;
    private int endTimer = 0;
    private boolean reported = false;
    private boolean silent = false;

    public CodeScreen(int coil, int total) {
        super(Text.literal("Код"));
        this.coil = coil;
        this.total = total;
        Random random = new Random();
        for (int i = 0; i < LEN; i++) seq[i] = random.nextInt(4);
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

    private int padX(int i) {
        return px() + 10 + 7 + i * 44;
    }

    private int padY() {
        return py() + 50 + 24;
    }

    private boolean showing() {
        return t < START_DELAY + LEN * STEP;
    }

    private int litPad() {
        if (t < START_DELAY) return -1;
        int idx = (t - START_DELAY) / STEP;
        if (idx >= LEN) return -1;
        return ((t - START_DELAY) % STEP) < LIT ? seq[idx] : -1;
    }

    private void press(int pad) {
        if (finished || showing()) return;
        flashPad = pad;
        flashTimer = 6;
        if (pad == seq[inputIdx]) {
            inputIdx++;
            if (inputIdx >= LEN) {
                finished = true;
                success = true;
            }
        } else {
            errors++;
            finished = true;
            success = false;
        }
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0) {
            for (int i = 0; i < 4; i++) {
                if (mx >= padX(i) && mx <= padX(i) + 36 && my >= padY() && my <= padY() + 44) {
                    press(i);
                    return true;
                }
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        int pad = -1;
        if (keyCode >= GLFW.GLFW_KEY_1 && keyCode <= GLFW.GLFW_KEY_4) pad = keyCode - GLFW.GLFW_KEY_1;
        else if (keyCode >= GLFW.GLFW_KEY_KP_1 && keyCode <= GLFW.GLFW_KEY_KP_4) pad = keyCode - GLFW.GLFW_KEY_KP_1;
        if (pad >= 0) {
            press(pad);
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void tick() {
        if (flashTimer > 0) flashTimer--;
        if (finished) {
            if (++endTimer >= 18 && client != null) client.setScreen(null);
            return;
        }
        t++;
        if (!showing()) {
            if (++inputTime >= INPUT_LIMIT) {
                finished = true;
                success = false;
            }
        }
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        int px = px();
        int py = py();
        MinigameUi.frame(ctx, textRenderer, px, py, "КОД",
                "Запамʼятай порядок лампочок", "і повтори його. Помилка = збій.");
        MinigameUi.leftPanel(ctx, px, py);

        int lx = px + 10;
        int ly = py + 50;
        String phase;
        if (finished) phase = success ? "Код прийнято" : "Код хибний";
        else if (showing()) phase = "Дивись…";
        else phase = "Повтори!";
        ctx.drawCenteredTextWithShadow(textRenderer, phase, lx + 91, ly + 8, 0xFFDFF4FA);

        int lit = finished ? -1 : litPad();
        for (int i = 0; i < 4; i++) {
            boolean on = (i == lit) || (i == flashPad && flashTimer > 0);
            int x = padX(i);
            int y = padY();
            ctx.fill(x - 1, y - 1, x + 37, y + 45, 0xFF2A4A58);
            ctx.fill(x, y, x + 36, y + 44, on ? BRIGHT[i] : DIM[i]);
            ctx.drawCenteredTextWithShadow(textRenderer, String.valueOf(i + 1), x + 18, y + 49, 0xFFB9D6E0);
        }
        // прогрес введення
        for (int i = 0; i < LEN; i++) {
            int x = lx + 91 - (LEN * 10 - 4) / 2 + i * 10;
            ctx.fill(x, ly + 92, x + 6, ly + 98, i < inputIdx ? 0xFF55D6EE : 0xFF2A4A58);
        }

        String status;
        int statusColor;
        if (finished) {
            status = success ? "Котушку запущено!" : "Збій системи!";
            statusColor = success ? 0xFF7DFF9A : 0xFFFF6B6B;
        } else {
            status = showing() ? "Запамʼятовуй" : "Твоя черга";
            statusColor = 0xFFDFF4FA;
        }
        int started = (coil - 1) + (success ? 1 : 0);
        float frac = showing() ? 1f : 1f - inputTime / (float) INPUT_LIMIT;
        MinigameUi.status(ctx, textRenderer, px, py, status, statusColor, started, total, frac, errors, 1);

        int ky = py + 160;
        MinigameUi.key(ctx, textRenderer, px + 14, ky, 44, "1 – 4", false);
        ctx.drawText(textRenderer, "або клікай по лампочках мишкою", px + 66, ky + 7, 0xFFB9D6E0, false);
    }
}
