package com.maniac;

import net.minecraft.item.Item;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Identifier;

public class ModItems {
    public static final Item CROWBAR = Registry.register(Registries.ITEM,
            Identifier.of(ManiacMod.MOD_ID, "crowbar"),
            new CrowbarItem(new Item.Settings().maxCount(1)));

    public static void register() {
        // викликається, щоб завантажити клас і зареєструвати предмети
    }
}
