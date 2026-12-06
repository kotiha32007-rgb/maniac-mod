package com.maniac.client;

import com.maniac.GameConstants;
import com.maniac.ManiacMod;
import com.maniac.net.HudPayload;
import com.maniac.net.SkillPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;

/** Власний хотбар: у виживших 4 слоти, у маньяка кулак і три скіли з перезарядками. */
public final class ClientHud {
    private static int role = 0; // 0 нічого, 1 виживший, 2 маньяк
    private static int fist, s1, s2, s3;

    private static final Identifier[] ICONS = {
            Identifier.of(ManiacMod.MOD_ID, "textures/gui/skill_fist.png"),
            Identifier.of(ManiacMod.MOD_ID, "textures/gui/skill_eye.png"),
            Identifier.of(ManiacMod.MOD_ID, "textures/gui/skill_run.png"),
            Identifier.of(ManiacMod.MOD_ID, "textures/gui/skill_machete.png")
    };
    private static final String[] LABELS = {"ЛКМ", "1", "2", "3"};

    private ClientHud() {}

    public static void update(HudPayload p) {
        role = p.role();
        fist = p.fist();
        s1 = p.s1();
        s2 = p.s2();
        s3 = p.s3();
    }

    public static void tick(MinecraftClient client) {
        if (client.player == null) {
            role = 0;
            return;
        }
        if (client.currentScreen != null) return;

        if (role == 2) {
            // Цифри 1, 2, 3 вмикають скіли маньяка замість вибору слота
            for (int i = 0; i < 3; i++) {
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
        if (role == 0 || mc.player == null || mc.options.hudHidden) return;

        int w = ctx.getScaledWindowWidth();
        int h = ctx.getScaledWindowHeight();
        int slot = 22;
        int gap = 3;
        int count = 4;
        int total = count * slot + (count - 1) * gap;
        int x0 = w / 2 - total / 2;
        int y0 = h - slot - 2;

        // закрити стандартний хотбар і намалювати власну панель
        ctx.fill(w / 2 - 93, h - 25, w / 2 + 93, h, 0xFF101014);
        ctx.fill(x0 - 5, y0 - 2, x0 + total + 5, y0 + slot + 2, 0xFF1C1C22);

        int[] left = {fist, s1, s2, s3};
        int[] max = {GameConstants.FIST_COOLDOWN_TICKS, GameConstants.SKILL_COOLDOWN[0],
                GameConstants.SKILL_COOLDOWN[1], GameConstants.SKILL_COOLDOWN[2]};

        for (int i = 0; i < count; i++) {
            int sx = x0 + i * (slot + gap);
            boolean selected = role == 1 && mc.player.getInventory().selectedSlot == i;
            ctx.fill(sx, y0, sx + slot, y0 + slot, selected ? 0xFFE6C84A : 0xFF4A4A55);
            ctx.fill(sx + 1, y0 + 1, sx + slot - 1, y0 + slot - 1, 0xFF26262D);

            if (role == 1) {
                ItemStack stack = mc.player.getInventory().main.get(i);
                if (!stack.isEmpty()) {
                    ctx.drawItem(stack, sx + 3, y0 + 3);
                    ctx.drawStackOverlay(mc.textRenderer, stack, sx + 3, y0 + 3);
                }
            } else {
                ctx.drawTexture(ICONS[i], sx + 3, y0 + 3, 0, 0, 16, 16, 16, 16);
                if (left[i] > 0) {
                    float ratio = Math.min(1.0f, left[i] / (float) max[i]);
                    int coverH = (int) ((slot - 2) * ratio);
                    ctx.fill(sx + 1, y0 + 1, sx + slot - 1, y0 + 1 + coverH, 0xB0000000);
                    ctx.drawCenteredTextWithShadow(mc.textRenderer, String.valueOf((left[i] + 19) / 20),
                            sx + slot / 2, y0 + 7, 0xFFFFFF);
                }
                ctx.drawCenteredTextWithShadow(mc.textRenderer, LABELS[i], sx + slot / 2, y0 - 11, 0xFFCCCCCC);
            }
        }
    }
}
