package com.maniac.client.render;

import com.maniac.ManiacMod;
import com.maniac.client.ClientHud;
import com.maniac.entity.JasonBodyEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/** Малює Джейсона (GeckoLib): модель geo/entity/jason.geo.json, скін textures/entity/jason.png. */
public class JasonBodyRenderer extends GeoEntityRenderer<JasonBodyEntity> {
    public JasonBodyRenderer(EntityRendererFactory.Context context) {
        super(context, new DefaultedEntityGeoModel<>(Identifier.of(ManiacMod.MOD_ID, "jason"), true));
        this.shadowRadius = 0.5f;
        this.withScale(1.1f);
    }

    @Override
    public void render(JasonBodyEntity entity, float entityYaw, float partialTick, MatrixStack poseStack,
                       VertexConsumerProvider bufferSource, int packedLight) {
        MinecraftClient mc = MinecraftClient.getInstance();
        // від першої особи власне тіло не малюємо, щоб голова не закривала огляд
        if (mc.player != null && mc.options.getPerspective().isFirstPerson()
                && ClientHud.isJason(mc.player.getUuid())) {
            return;
        }
        super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
    }
}
