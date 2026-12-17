package com.maniac;

import com.maniac.entity.JasonBodyEntity;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Identifier;

public final class ModEntities {
    public static final EntityType<JasonBodyEntity> JASON_BODY = Registry.register(Registries.ENTITY_TYPE,
            Identifier.of(ManiacMod.MOD_ID, "jason_body"),
            EntityType.Builder.create(JasonBodyEntity::new, SpawnGroup.MISC)
                    .dimensions(0.6f, 1.95f)
                    .maxTrackingRange(10)
                    .trackingTickInterval(1)
                    .disableSaving()
                    .disableSummon()
                    .build("jason_body"));

    private ModEntities() {}

    public static void register() {
        FabricDefaultAttributeRegistry.register(JASON_BODY, JasonBodyEntity.createAttributes());
    }
}
