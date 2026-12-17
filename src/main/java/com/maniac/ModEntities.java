package com.maniac;

/**
 * Раніше тут реєструвалась GeckoLib-сутність JasonBodyEntity. Тепер Джейсон малюється
 * клієнтською моделлю (client/JasonMesh.java), тому сутностей мод не додає.
 * Метод register() лишено порожнім, бо його викликає ManiacMod.
 */
public final class ModEntities {
    private ModEntities() {}

    public static void register() {
    }
}
