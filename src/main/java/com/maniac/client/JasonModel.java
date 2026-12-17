package com.maniac.client;

import net.minecraft.client.model.Dilation;
import net.minecraft.client.model.ModelData;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.ModelPartBuilder;
import net.minecraft.client.model.ModelPartData;
import net.minecraft.client.model.ModelTransform;
import net.minecraft.client.model.TexturedModelData;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.EntityPose;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;

/**
 * Власна 3D-модель Джейсона (без GeckoLib, лише ванільні ModelPart).
 * Горбата постава, товсті руки й ноги, хокейна маска, мачете в правій руці.
 * Малюється замість ванільного гравця з PlayerEntityRendererMixin.
 * Текстура: textures/entity/jason.png (64x64, мачете в зоні x 56..64).
 */
public final class JasonModel {
    /**
     * Розмір моделі. Без масштабу модель заввишки ~32.4 пікселя (2.03 блока), тому
     * SCALE_Y 1.48 дає РІВНО ~3 блоки. SCALE_XZ це ширина й товщина (1.25 = кремезний, не ходяча жердина).
     * Хітбокс гравця при цьому лишається ванільним (1.8 блока).
     */
    public static final float SCALE_Y = 1.48f;
    private static final float SCALE_XZ = 1.25f;
    /** Нахил тулуба вперед (легкий горб), радіани. */
    private static final float LEAN = 0.16f;
    private static final float RAD = (float) (Math.PI / 180.0);

    private static JasonModel model;
    private static boolean failed = false;

    private final ModelPart root;
    private final ModelPart torso;
    private final ModelPart head;
    private final ModelPart armR;
    private final ModelPart armL;
    private final ModelPart legR;
    private final ModelPart legL;

    private JasonModel(ModelPart root) {
        this.root = root;
        this.torso = root.getChild("torso");
        this.head = torso.getChild("head");
        this.armR = torso.getChild("arm_r");
        this.armL = torso.getChild("arm_l");
        this.legR = root.getChild("leg_r");
        this.legL = root.getChild("leg_l");
    }

    private static TexturedModelData createModelData() {
        ModelData data = new ModelData();
        ModelPartData root = data.getRoot();

        // ноги: основа + шар штанів, піднято на 0.8, щоб підошви стояли на землі
        root.addChild("leg_r", ModelPartBuilder.create()
                        .uv(0, 16).cuboid(-2.0f, 0.0f, -2.0f, 4.0f, 12.0f, 4.0f, new Dilation(0.5f))
                        .uv(0, 32).cuboid(-2.0f, 0.0f, -2.0f, 4.0f, 12.0f, 4.0f, new Dilation(0.8f)),
                ModelTransform.pivot(-2.9f, 11.2f, 0.0f));
        root.addChild("leg_l", ModelPartBuilder.create()
                        .uv(16, 48).cuboid(-2.0f, 0.0f, -2.0f, 4.0f, 12.0f, 4.0f, new Dilation(0.5f))
                        .uv(0, 48).cuboid(-2.0f, 0.0f, -2.0f, 4.0f, 12.0f, 4.0f, new Dilation(0.8f)),
                ModelTransform.pivot(2.9f, 11.2f, 0.0f));

        // тулуб (пивот у стегнах): сорочка + куртка зверху
        ModelPartData torso = root.addChild("torso", ModelPartBuilder.create()
                        .uv(16, 16).cuboid(-4.0f, -12.0f, -2.0f, 8.0f, 12.0f, 4.0f, new Dilation(0.6f))
                        .uv(16, 32).cuboid(-4.0f, -12.0f, -2.0f, 8.0f, 12.0f, 4.0f, new Dilation(0.9f)),
                ModelTransform.pivot(0.0f, 12.0f, 0.0f));

        // голова трохи висунута вперед; шар hat це хокейна маска
        ModelPartData head = torso.addChild("head", ModelPartBuilder.create()
                        .uv(0, 0).cuboid(-4.0f, -8.0f, -4.0f, 8.0f, 8.0f, 8.0f),
                ModelTransform.pivot(0.0f, -12.2f, -0.8f));
        head.addChild("hat", ModelPartBuilder.create()
                        .uv(32, 0).cuboid(-4.0f, -8.0f, -4.0f, 8.0f, 8.0f, 8.0f, new Dilation(0.5f)),
                ModelTransform.NONE);

        // руки: основа + рукав куртки; права тримає мачете
        ModelPartData armR = torso.addChild("arm_r", ModelPartBuilder.create()
                        .uv(40, 16).cuboid(-2.0f, -2.0f, -2.0f, 4.0f, 12.0f, 4.0f, new Dilation(0.3f))
                        .uv(40, 32).cuboid(-2.0f, -2.0f, -2.0f, 4.0f, 12.0f, 4.0f, new Dilation(0.6f)),
                ModelTransform.pivot(-7.2f, -9.5f, 0.0f));
        torso.addChild("arm_l", ModelPartBuilder.create()
                        .uv(32, 48).cuboid(-2.0f, -2.0f, -2.0f, 4.0f, 12.0f, 4.0f, new Dilation(0.3f))
                        .uv(48, 48).cuboid(-2.0f, -2.0f, -2.0f, 4.0f, 12.0f, 4.0f, new Dilation(0.6f)),
                ModelTransform.pivot(7.2f, -9.5f, 0.0f));

        // мачете: руків'я 2x5x2 (uv 56,34) і клинок 1x14x3 (uv 56,16), у кисті, нахилене вперед
        armR.addChild("machete", ModelPartBuilder.create()
                        .uv(56, 34).cuboid(-1.0f, -2.0f, -1.0f, 2.0f, 5.0f, 2.0f)
                        .uv(56, 16).cuboid(-0.5f, 3.0f, -1.5f, 1.0f, 13.0f, 3.0f, new Dilation(0.5f)),
                ModelTransform.of(0.0f, 8.5f, 0.0f, -0.85f, 0.0f, -0.35f));

        return TexturedModelData.of(data, 64, 64);
    }

    private void pose(float limbPos, float limbSpeed, float age, float netHeadYaw, float pitch, float swing) {
        float lp = limbPos * 0.6662f;
        float breath = MathHelper.sin(age * 0.08f) * 0.03f;
        float chop = MathHelper.sin(swing * (float) Math.PI);   // 0 -> 1 -> 0 під час удару

        legR.pitch = MathHelper.cos(lp) * 1.3f * limbSpeed;
        legL.pitch = MathHelper.cos(lp + (float) Math.PI) * 1.3f * limbSpeed;

        torso.pitch = LEAN + breath + chop * 0.35f;
        torso.yaw = chop * 0.4f;
        torso.roll = 0.0f;

        armL.pitch = MathHelper.cos(lp) * 0.9f * limbSpeed + 0.1f - breath * 2.0f;
        armL.roll = -0.06f - MathHelper.cos(age * 0.09f) * 0.03f;
        armL.yaw = 0.0f;

        armR.pitch = -0.45f + MathHelper.cos(lp + (float) Math.PI) * 0.5f * limbSpeed - chop * 1.7f;
        armR.roll = 0.06f + MathHelper.cos(age * 0.09f) * 0.03f;
        armR.yaw = -chop * 0.45f;

        head.yaw = netHeadYaw * RAD - torso.yaw;
        head.pitch = pitch * RAD - torso.pitch * 0.8f;
        head.roll = 0.0f;
    }

    /**
     * Малює Джейсона. Повертає true, якщо намалював сам (тоді ванільний рендер скасовується),
     * і false, якщо треба лишити ванільний (інша поза, невидимість, помилка).
     */
    public static boolean draw(AbstractClientPlayerEntity player, float tickDelta, MatrixStack matrices,
                               VertexConsumerProvider vertexConsumers, int light) {
        if (failed) return false;
        if (player.isInvisible() || player.isSpectator() || player.getPose() != EntityPose.STANDING) return false;
        matrices.push();
        try {
            if (model == null) {
                model = new JasonModel(createModelData().createModel());
            }
            float bodyYaw = MathHelper.lerpAngleDegrees(tickDelta, player.prevBodyYaw, player.bodyYaw);
            float headYaw = MathHelper.lerpAngleDegrees(tickDelta, player.prevHeadYaw, player.headYaw);
            float netHeadYaw = MathHelper.clamp(MathHelper.wrapDegrees(headYaw - bodyYaw), -75.0f, 75.0f);
            float pitch = MathHelper.lerp(tickDelta, player.prevPitch, player.getPitch());
            float age = player.age + tickDelta;
            float limbSpeed = Math.min(player.limbAnimator.getSpeed(tickDelta), 1.0f);
            float limbPos = player.limbAnimator.getPos(tickDelta);
            float swing = player.getHandSwingProgress(tickDelta);

            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180.0f - bodyYaw));
            matrices.scale(-1.0f, -1.0f, 1.0f);
            matrices.scale(SCALE_XZ, SCALE_Y, SCALE_XZ);
            matrices.translate(0.0f, -1.501f, 0.0f);

            model.pose(limbPos, limbSpeed, age, netHeadYaw, pitch, swing);
            VertexConsumer vc = vertexConsumers.getBuffer(RenderLayer.getEntityCutoutNoCull(ClientHud.JASON_TEXTURE));
            model.root.render(matrices, vc, light, OverlayTexture.DEFAULT_UV);
            return true;
        } catch (Throwable t) {
            // якщо щось із памʼяті не те з API: більше не пробуємо, Джейсон лишається зі скіном
            failed = true;
            return false;
        } finally {
            matrices.pop();
        }
    }
}
