package com.maniac.client;

import com.maniac.ManiacMod;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.EntityPose;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import org.joml.Matrix4f;

import java.io.InputStream;
import java.nio.ByteBuffer;

/**
 * Джейсон як готова 3D-сітка (white_mesh.glb), розфарбована скриптом tools/bake_jason_mesh.py.
 * Дані: assets/maniac/models/jason.bin (трикутники з UV, 4 групи), текстура: jason_mesh.png.
 * Групи: 0 тулуб+руки+мачете, 1 голова, 2 права нога, 3 ліва нога. Анімація: ходьба ногами,
 * повертання голови, нахил тулуба під час удару. Якщо щось іде не так, draw() повертає false,
 * і PlayerEntityRendererMixin лишає запасну модель {@link JasonModel}.
 */
public final class JasonMesh {
    private static final Identifier TEXTURE = Identifier.of(ManiacMod.MOD_ID, "textures/entity/jason_mesh.png");
    /** Висота сітки 1.962 одиниці; 1.53 дає ~3 блоки. Хітбокс гравця лишається ванільним. */
    public static final float SCALE = 1.53f;
    /** Зсув сітки (в її одиницях), щоб підошви стояли на землі в центрі між ногами. */
    private static final float OFF_X = 0.02f, OFF_Y = 1.0008f, OFF_Z = 0.336f;

    private static float[][] tris;     // по групах: 18 float на трикутник (нормаль + 3 x [x y z u v])
    private static float[][] pivots;   // по групах: центр обертання
    private static boolean failed = false;
    /** Дно голови: у сітки голова знизу відкрита (порожня всередині), тож закриваємо її пласкою кришкою. */
    private static float[] cap;       // x0, x1, y, z0, z1, u, v

    private JasonMesh() {}

    private static boolean tryLoad() {
        try (InputStream in = JasonMesh.class.getResourceAsStream("/assets/" + ManiacMod.MOD_ID + "/models/jason.bin")) {
            if (in == null) return false;
            ByteBuffer b = ByteBuffer.wrap(in.readAllBytes());   // big-endian
            if (b.getInt() != 0x4A534E31) return false;
            int groups = b.getInt();
            int[] counts = new int[groups];
            float[][] piv = new float[groups][3];
            for (int g = 0; g < groups; g++) {
                counts[g] = b.getInt();
                piv[g][0] = b.getFloat();
                piv[g][1] = b.getFloat();
                piv[g][2] = b.getFloat();
            }
            float[][] t = new float[groups][];
            for (int g = 0; g < groups; g++) {
                float[] a = new float[counts[g] * 18];
                for (int i = 0; i < a.length; i++) a[i] = b.getFloat();
                t[g] = a;
            }
            pivots = piv;
            tris = t;
            buildCap(t[1]);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    /** Знаходить низ голови (група 1) і готує кришку для закриття порожнини. */
    private static void buildCap(float[] a) {
        float ymin = Float.MAX_VALUE;
        for (int i = 0; i < a.length; i += 18) {
            for (int c = 0; c < 3; c++) ymin = Math.min(ymin, a[i + 3 + 5 * c + 1]);
        }
        float x0 = Float.MAX_VALUE, x1 = -Float.MAX_VALUE, z0 = Float.MAX_VALUE, z1 = -Float.MAX_VALUE;
        float u = 0.5f, v = 0.5f;
        for (int i = 0; i < a.length; i += 18) {
            for (int c = 0; c < 3; c++) {
                int o = i + 3 + 5 * c;
                if (a[o + 1] < ymin + 0.04f) {
                    x0 = Math.min(x0, a[o]);
                    x1 = Math.max(x1, a[o]);
                    z0 = Math.min(z0, a[o + 2]);
                    z1 = Math.max(z1, a[o + 2]);
                    u = a[o + 3];
                    v = a[o + 4];
                }
            }
        }
        float cx = (x0 + x1) / 2, cz = (z0 + z1) / 2;
        float hx = (x1 - x0) / 2 * 0.7f, hz = (z1 - z0) / 2 * 0.7f;   // з відступом, щоб кути не стирчали
        cap = new float[]{cx - hx, cx + hx, ymin + 0.05f, cz - hz, cz + hz, u, v};
    }

    private static void drawCap(Matrix4f pm, MatrixStack.Entry e, VertexConsumer vc, int light) {
        if (cap == null) return;
        float[][] q = {{cap[0], cap[3]}, {cap[0], cap[4]}, {cap[1], cap[4]}, {cap[1], cap[3]}};
        for (float[] c : q) {
            vc.vertex(pm, c[0], cap[2], c[1])
                    .color(255, 255, 255, 255)
                    .texture(cap[5], cap[6])
                    .overlay(OverlayTexture.DEFAULT_UV)
                    .light(light)
                    .normal(e, 0.0f, -1.0f, 0.0f);
        }
    }

    private static void drawGroup(int g, MatrixStack m, VertexConsumer vc, int light, float rotX, float rotY) {
        m.push();
        float[] pv = pivots[g];
        m.translate(pv[0], pv[1], pv[2]);
        if (rotY != 0.0f) m.multiply(RotationAxis.POSITIVE_Y.rotation(rotY));
        if (rotX != 0.0f) m.multiply(RotationAxis.POSITIVE_X.rotation(rotX));
        m.translate(-pv[0], -pv[1], -pv[2]);

        MatrixStack.Entry e = m.peek();
        Matrix4f pm = e.getPositionMatrix();
        float[] a = tris[g];
        for (int i = 0; i < a.length; i += 18) {
            float nx = a[i], ny = a[i + 1], nz = a[i + 2];
            for (int c = 0; c < 4; c++) {                    // трикутник як виродженій чотирикутник
                int o = i + 3 + 5 * Math.min(c, 2);
                vc.vertex(pm, a[o], a[o + 1], a[o + 2])
                        .color(255, 255, 255, 255)
                        .texture(a[o + 3], a[o + 4])
                        .overlay(OverlayTexture.DEFAULT_UV)
                        .light(light)
                        .normal(e, nx, ny, nz);
            }
        }
        if (g == 1) drawCap(pm, e, vc, light);
        m.pop();
    }

    /** true, якщо намалював сам (ванільний рендер скасовується). */
    public static boolean draw(AbstractClientPlayerEntity player, float tickDelta, MatrixStack matrices,
                               VertexConsumerProvider vertexConsumers, int light) {
        if (failed) return false;
        if (player.isInvisible() || player.isSpectator() || player.getPose() != EntityPose.STANDING) return false;
        if (tris == null && !tryLoad()) {
            failed = true;
            return false;
        }
        matrices.push();
        try {
            float bodyYaw = MathHelper.lerpAngleDegrees(tickDelta, player.prevBodyYaw, player.bodyYaw);
            float headYaw = MathHelper.lerpAngleDegrees(tickDelta, player.prevHeadYaw, player.headYaw);
            float netHeadYaw = 0.0f;   // голова нерухома відносно тулуба
            float pitch = 0.0f;        // і не піднімається/опускається
            float limbSpeed = Math.min(player.limbAnimator.getSpeed(tickDelta), 1.0f);
            float limbPos = player.limbAnimator.getPos(tickDelta);
            float swing = player.getHandSwingProgress(tickDelta);
            float chop = MathHelper.sin(swing * (float) Math.PI);
            float legSwing = MathHelper.cos(limbPos * 0.6662f) * 0.6f * limbSpeed;

            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-bodyYaw));
            matrices.scale(SCALE, SCALE, SCALE);
            matrices.translate(OFF_X, OFF_Y, OFF_Z);

            VertexConsumer vc = vertexConsumers.getBuffer(RenderLayer.getEntityCutoutNoCull(TEXTURE));

            // тулуб і голова нерухомі; б'є права рука, а не все тіло
            drawGroup(0, matrices, vc, light, 0.0f, 0.0f);
            drawGroup(1, matrices, vc, light, pitch * 0.0174533f, -netHeadYaw * 0.0174533f);
            float armWalk = legSwing * 0.8f;
            drawGroup(4, matrices, vc, light, -armWalk - chop * 2.2f, 0.0f);
            drawGroup(5, matrices, vc, light, armWalk, 0.0f);
            drawGroup(2, matrices, vc, light, legSwing, 0.0f);
            drawGroup(3, matrices, vc, light, -legSwing, 0.0f);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    /** Знаходить низ голови (група 1) і готує кришку для закриття порожнини. */
    private static void buildCap(float[] a) {
        float ymin = Float.MAX_VALUE;
        for (int i = 0; i < a.length; i += 18) {
            for (int c = 0; c < 3; c++) ymin = Math.min(ymin, a[i + 3 + 5 * c + 1]);
        }
        float x0 = Float.MAX_VALUE, x1 = -Float.MAX_VALUE, z0 = Float.MAX_VALUE, z1 = -Float.MAX_VALUE;
        float u = 0.5f, v = 0.5f;
        for (int i = 0; i < a.length; i += 18) {
            for (int c = 0; c < 3; c++) {
                int o = i + 3 + 5 * c;
                if (a[o + 1] < ymin + 0.04f) {
                    x0 = Math.min(x0, a[o]);
                    x1 = Math.max(x1, a[o]);
                    z0 = Math.min(z0, a[o + 2]);
                    z1 = Math.max(z1, a[o + 2]);
                    u = a[o + 3];
                    v = a[o + 4];
                }
            }
        }
        float cx = (x0 + x1) / 2, cz = (z0 + z1) / 2;
        float hx = (x1 - x0) / 2 * 0.7f, hz = (z1 - z0) / 2 * 0.7f;   // з відступом, щоб кути не стирчали
        cap = new float[]{cx - hx, cx + hx, ymin + 0.05f, cz - hz, cz + hz, u, v};
    }

    private static void drawCap(Matrix4f pm, MatrixStack.Entry e, VertexConsumer vc, int light) {
        if (cap == null) return;
        float[][] q = {{cap[0], cap[3]}, {cap[0], cap[4]}, {cap[1], cap[4]}, {cap[1], cap[3]}};
        for (float[] c : q) {
            vc.vertex(pm, c[0], cap[2], c[1])
                    .color(255, 255, 255, 255)
                    .texture(cap[5], cap[6])
                    .overlay(OverlayTexture.DEFAULT_UV)
                    .light(light)
                    .normal(e, 0.0f, -1.0f, 0.0f);
        }
    }

    private static void drawGroup(int g, MatrixStack m, VertexConsumer vc, int light, float rotX, float rotY) {
        m.push();
        float[] pv = pivots[g];
        m.translate(pv[0], pv[1], pv[2]);
        if (rotY != 0.0f) m.multiply(RotationAxis.POSITIVE_Y.rotation(rotY));
        if (rotX != 0.0f) m.multiply(RotationAxis.POSITIVE_X.rotation(rotX));
        m.translate(-pv[0], -pv[1], -pv[2]);

        MatrixStack.Entry e = m.peek();
        Matrix4f pm = e.getPositionMatrix();
        float[] a = tris[g];
        for (int i = 0; i < a.length; i += 18) {
            float nx = a[i], ny = a[i + 1], nz = a[i + 2];
            for (int c = 0; c < 4; c++) {                    // трикутник як виродженій чотирикутник
                int o = i + 3 + 5 * Math.min(c, 2);
                vc.vertex(pm, a[o], a[o + 1], a[o + 2])
                        .color(255, 255, 255, 255)
                        .texture(a[o + 3], a[o + 4])
                        .overlay(OverlayTexture.DEFAULT_UV)
                        .light(light)
                        .normal(e, nx, ny, nz);
            }
        }
        if (g == 1) drawCap(pm, e, vc, light);
        m.pop();
    }

    /** true, якщо намалював сам (ванільний рендер скасовується). */
    public static boolean draw(AbstractClientPlayerEntity player, float tickDelta, MatrixStack matrices,
                               VertexConsumerProvider vertexConsumers, int light) {
        if (failed) return false;
        if (player.isInvisible() || player.isSpectator() || player.getPose() != EntityPose.STANDING) return false;
        if (tris == null && !tryLoad()) {
            failed = true;
            return false;
        }
        matrices.push();
        try {
            float bodyYaw = MathHelper.lerpAngleDegrees(tickDelta, player.prevBodyYaw, player.bodyYaw);
            float headYaw = MathHelper.lerpAngleDegrees(tickDelta, player.prevHeadYaw, player.headYaw);
            float netHeadYaw = 0.0f;   // голова нерухома відносно тулуба
            float pitch = 0.0f;        // і не піднімається/опускається
            float limbSpeed = Math.min(player.limbAnimator.getSpeed(tickDelta), 1.0f);
            float limbPos = player.limbAnimator.getPos(tickDelta);
            float swing = player.getHandSwingProgress(tickDelta);
            float chop = MathHelper.sin(swing * (float) Math.PI);
            float legSwing = MathHelper.cos(limbPos * 0.6662f) * 0.6f * limbSpeed;

            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-bodyYaw));
            matrices.scale(SCALE, SCALE, SCALE);
            matrices.translate(OFF_X, OFF_Y, OFF_Z);

            VertexConsumer vc = vertexConsumers.getBuffer(RenderLayer.getEntityCutoutNoCull(TEXTURE));

            // верх тулуба (з головою) нахиляється в стегнах під час удару
            matrices.push();
            float[] hip = pivots[0];
            matrices.translate(hip[0], hip[1], hip[2]);
            matrices.multiply(RotationAxis.POSITIVE_X.rotation(chop * 0.3f));
            matrices.translate(-hip[0], -hip[1], -hip[2]);
            drawGroup(0, matrices, vc, light, 0.0f, 0.0f);
            drawGroup(1, matrices, vc, light, pitch * 0.0174533f, -netHeadYaw * 0.0174533f);
            matrices.pop();

            drawGroup(2, matrices, vc, light, legSwing, 0.0f);
            drawGroup(3, matrices, vc, light, -legSwing, 0.0f);
            return true;
        } catch (Throwable t) {
            failed = true;      // більше не пробуємо: лишиться запасна модель
            return false;
        } finally {
            matrices.pop();
        }
    }
}
