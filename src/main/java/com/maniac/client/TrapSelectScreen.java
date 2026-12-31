package com.maniac.client;

import com.maniac.ManiacMod;
import com.maniac.TrapType;
import com.maniac.net.TrapChoicePayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;

/** Вікно вибору трьох різних пасток для слотів 4, 5, 6. Esc залишає поточний (випадковий) вибір. */
public class TrapSelectScreen extends Screen {
    private static final int PW = 332;
    private static final int PH = 206;
    private static final int CW = 100;
    private static final int CH = 64;
    private static final int GAP = 6;

    /** Показані пастки: сітку (id 3) прибрано. */
    private static final int[] SHOWN = {0, 1, 2, 4, 5, 6};

    private static int slot(int id) {
        for (int k = 0; k < SHOWN.length; k++) if (SHOWN[k] == id) return k;
        return 0;
    }

    private final List<Integer> chosen = new ArrayList<>();

    public TrapSelectScreen(int a, int b, int c) {
        super(Text.literal("Вибір пасток"));
        for (int id : new int[]{a, b, c}) {
            if (TrapType.byId(id) != null && id != 3 && !chosen.contains(id)) chosen.add(id);
        }
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    public static Identifier icon(int id) {
        return Identifier.of(ManiacMod.MOD_ID, "textures/gui/trap_" + id + ".png");
    }

    private int px() {
        return (width - PW) / 2;
    }

    private int py() {
        return (height - PH) / 2;
    }

    private int cardX(int i) {
        return px() + (PW - (3 * CW + 2 * GAP)) / 2 + (slot(i) % 3) * (CW + GAP);
    }

    private int cardY(int i) {
        return py() + 40 + (slot(i) / 3) * (CH + GAP);
    }

    private int btnX() {
        return px() + PW / 2 - 50;
    }

    private int btnY() {
        return py() + 182;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0) {
            for (int k = 0; k < SHOWN.length; k++) {
                int i = SHOWN[k];
                if (mx >= cardX(i) && mx <= cardX(i) + CW && my >= cardY(i) && my <= cardY(i) + CH) {
                    Integer id = i;
                    if (chosen.contains(id)) chosen.remove(id);
                    else if (chosen.size() < 3) chosen.add(id);
                    return true;
                }
            }
            if (chosen.size() == 3 && mx >= btnX() && mx <= btnX() + 100 && my >= btnY() && my <= btnY() + 18) {
                ClientPlayNetworking.send(new TrapChoicePayload(chosen.get(0), chosen.get(1), chosen.get(2)));
                if (client != null) client.setScreen(null);
                return true;
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    private List<String> wrap(String s, int maxW) {
        List<String> lines = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        for (String word : s.split(" ")) {
            String test = cur.length() == 0 ? word : cur + " " + word;
            if (textRenderer.getWidth(test) > maxW && cur.length() > 0) {
                lines.add(cur.toString());
                cur = new StringBuilder(word);
            } else {
                cur = new StringBuilder(test);
            }
        }
        if (cur.length() > 0) lines.add(cur.toString());
        return lines;
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        int px = px();
        int py = py();
        ctx.fill(px - 2, py - 2, px + PW + 2, py + PH + 2, 0xFF5CB8CC);
        ctx.fill(px, py, px + PW, py + PH, 0xF00D1A26);
        ctx.fill(px, py, px + PW / 3, py + 2, 0xFF7FE0F0);
        ctx.drawText(textRenderer, "ПАСТКИ МАНЬЯКА", px + 10, py + 8, 0xFFB5F0FA, true);
        String esc = "Esc — лишити як є";
        ctx.drawText(textRenderer, esc, px + PW - 10 - textRenderer.getWidth(esc), py + 8, 0xFF7C93A0, false);
        ctx.fill(px + 8, py + 20, px + PW - 8, py + 21, 0xFF2A4A5A);
        ctx.drawText(textRenderer, "Обери 3 різні пастки. Порядок вибору це слоти 4, 5, 6.", px + 10, py + 26, 0xFFDFF4FA, false);

        for (int k = 0; k < SHOWN.length; k++) {
            int i = SHOWN[k];
            TrapType type = TrapType.byId(i);
            int x = cardX(i);
            int y = cardY(i);
            int idx = chosen.indexOf(i);
            boolean sel = idx >= 0;
            ctx.fill(x - 1, y - 1, x + CW + 1, y + CH + 1, sel ? 0xFF58F08A : 0xFF3F8FA3);
            ctx.fill(x, y, x + CW, y + CH, sel ? 0xFF123A2A : 0xFF0A1822);
            ctx.drawTexture(icon(i), x + 4, y + 4, 0, 0, 16, 16, 16, 16);
            ctx.drawText(textRenderer, type.title, x + 24, y + 8, 0xFFFFFFFF, false);
            int ly = y + 24;
            for (String line : wrap(type.desc, CW - 8)) {
                if (ly > y + CH - 9) break;
                ctx.drawText(textRenderer, line, x + 4, ly, 0xFFB9D6E0, false);
                ly += 10;
            }
            if (sel) {
                String badge = "Слот " + (idx + 4);
                ctx.drawText(textRenderer, badge, x + CW - 4 - textRenderer.getWidth(badge), y + CH - 11, 0xFF7DFF9A, false);
            }
        }

        boolean ready = chosen.size() == 3;
        int bx = btnX();
        int by = btnY();
        ctx.fill(bx, by, bx + 100, by + 18, ready ? 0xFF9FE6F2 : 0xFF3A4A52);
        ctx.fill(bx + 1, by + 1, bx + 99, by + 17, ready ? 0xFF58B6CB : 0xFF1B2830);
        ctx.drawCenteredTextWithShadow(textRenderer, "Готово (" + chosen.size() + "/3)", bx + 50, by + 5,
                ready ? 0xFFFFFFFF : 0xFF7C93A0);
    }
}
