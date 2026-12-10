package com.maniac;

/** Види пасток маньяка. Лише назви й описи (без класів Minecraft), щоб клієнт і сервер ділили один список. */
public enum TrapType {
    BEAR("Капкан", "-1/3 здоров'я й тримає 2 хв. Знімають ломом."),
    SMOKE("Димова шашка", "Дим радіусом 5 блоків на 8 с засліплює."),
    ROPE("Мотузка", "Лише під стелею. Підвішує й підсвічує. Розплутують 6 с."),
    NET("Сітка", "Рибальська сітка: сильне сповільнення на 5 с."),
    CANS("Бляшанки", "Розтяжка: дзвін, а маньяк бачить місце."),
    MASK("Маска темряви", "На 2 с повністю закриває огляд.");

    public final String title;
    public final String desc;

    TrapType(String title, String desc) {
        this.title = title;
        this.desc = desc;
    }

    public static TrapType byId(int id) {
        TrapType[] v = values();
        return id >= 0 && id < v.length ? v[id] : null;
    }
}
