package com.maniac;

/** Спільні числа для сервера й клієнта (щоб інтерфейс показував правильні перезарядки). */
public final class GameConstants {
    public static final int FIST_COOLDOWN_TICKS = 20 * 10;                 // кулак, 10 с
    public static final int[] SKILL_COOLDOWN = {20 * 40, 20 * 60, 20 * 60}; // око 40 с, біг 60 с, мачете 60 с

    public static final int TRAP_COOLDOWN_TICKS = 20 * 20;                 // пастка, 20 с на слот

    private GameConstants() {}
}
