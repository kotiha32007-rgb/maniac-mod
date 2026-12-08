package com.maniac.client;

import net.minecraft.client.gui.screen.Screen;

import java.util.Random;

/** Спільний інтерфейс вікон мінігри генератора. Гра обирається випадково. */
public interface Minigame {
    /** Закрити без відправки результату (сервер сам скасував перевірку). */
    void closeSilently();

    static Screen create(int coil, int total) {
        switch (new Random().nextInt(3)) {
            case 0:
                return new WiresScreen(coil, total);
            case 1:
                return new CodeScreen(coil, total);
            default:
                return new SkillCheckScreen(coil, total);
        }
    }
}
