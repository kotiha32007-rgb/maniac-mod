package com.maniac;

/** Види пасток маньяка. Лише назви й описи (без класів Minecraft), щоб клієнт і сервер ділили один список. */
public enum TrapType {
    BEAR("Капкан", "-1/3 здоров'я й тримає 2 хв. Знімають ломом."),
    ELECTRIC("Електрична розтяжка", "Два стовпчики й дріт між ними: оглушує на 6 с без шкоди й підсвічує. Зрізають ножицями."),
    ROPE("Мотузка", "Петля на землі: хапає за ногу й підвішує догори ногами. Розплутують 6 с."),
    NET("Сітка", "Рибальська сітка: сильне сповільнення на 5 с."),
    GLASS("Розсипані деталі", "Майже непомітні залізні деталі: шкода, гучний брязкіт і підсвічування на 20 с."),
    MASK("Маска темряви", "Скример і сліпота на 8 с.");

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
