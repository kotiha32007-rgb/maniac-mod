package com.maniac;

import net.minecraft.item.Item;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Identifier;

public class ModItems {
    public static final Item CROWBAR = register("crowbar", new CrowbarItem(new Item.Settings().maxDamage(3)));
    public static final Item FLASHLIGHT = register("flashlight", new FlashlightItem(new Item.Settings().maxDamage(3)));
    public static final Item MEDKIT = register("medkit", new MedkitItem(new Item.Settings().maxCount(1)));
    public static final Item BANDAGE = register("bandage", new BandageItem(new Item.Settings().maxCount(1)));
    // Ключ: міцність 100 = ремонт одного генератора (логіка витрат у ManiacGame.repair)
    public static final Item WRENCH = register("wrench", new Item(new Item.Settings().maxDamage(100)));
    public static final Item ADRENALINE = register("adrenaline", new AdrenalineItem(new Item.Settings().maxCount(1)));
    // Щит: працює, коли в руці, витримує 3 удари маньяка (логіка в ManiacGame)
    public static final Item SHIELD = register("shield", new Item(new Item.Settings().maxDamage(3)));
    public static final Item ENERGY_DRINK = register("energy_drink", new EnergyDrinkItem(new Item.Settings().maxCount(1)));

    // Ножиці: самому зрізати петлю-мотузку (утримувати ПКМ 4 с) або перерізати розтяжку з бляшанками; 3 використання
    public static final Item SCISSORS = register("scissors", new ScissorsItem(new Item.Settings().maxDamage(3)));

    // Каністра з бензином: 2 каністри на кожен генератор, лише потім можна ремонтувати
    public static final Item GASOLINE = register("gasoline", new GasolineItem(new Item.Settings().maxCount(1)));

    private static Item register(String name, Item item) {
        return Registry.register(Registries.ITEM, Identifier.of(ManiacMod.MOD_ID, name), item);
    }

    public static void register() {
        // викликається, щоб завантажити клас і зареєструвати предмети
    }
}
