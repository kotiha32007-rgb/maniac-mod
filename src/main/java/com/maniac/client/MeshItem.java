package com.maniac.client;

import com.maniac.ManiacMod;
import net.fabricmc.fabric.api.client.rendering.v1.BuiltinItemRendererRegistry;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.Item;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;

import java.io.InputStream;
import java.nio.ByteBuffer;

/** Предмет як 3D-сітка, вбудований рендер. */
public final class MeshItem {
    private final Identifier texture;
    private final String bin;
    private final float scale;
    private float[] tris;
    private boolean failed = false;

    private MeshItem(String name, float scale) {
        this.texture = Identifier.of(ManiacMod.MOD_ID, "textures/entity/" + name + "_mesh.png");
        this.bin = "/assets/" + ManiacMod.MOD_ID + "/models/" + name + ".bin";
        this.scale = scale;
    }

    /** Реєструє предмет, який малюється 3D-сіткою name.bin + textures/entity/name_mesh.png. */
    public static void register(Item item, String name, float scale) {
        MeshItem m = new MeshItem(name, scale);
        BuiltinItemRendererRegistry.INSTANCE.register(item, (stack, mode, matrices, vcp, light, overlay) -> m.render(matrices, vcp, light, overlay));
    }

    private void render(MatrixStack matrices, net.minecraft.client.render.VertexConsumerProvider vcp, int light, int overlay) {
        if (failed) return;
        try {
            if (tris == null) load();
            matrices.push();
            matrices.translate(0.5, 0.5, 0.5);
            matrices.scale(scale, scale, scale);
            VertexConsumer vc = vcp.getBuffer(RenderLayer.getEntityCutoutNoCull(texture));
            MatrixStack.Entry e = matrices.peek();
            Matrix4f pm = e.getPositionMatrix();
            for (int i = 0; i < tris.length; i += 24) {
                for (int c = 0; c < 4; c++) {
                    int o = i + 8 * Math.min(c, 2);
                    vc.vertex(pm, tris[o + 3], tris[o + 4], tris[o + 5])
                            .color(255, 255, 255, 255)
                            .texture(tris[o + 6], tris[o + 7])
                            .overlay(overlay)
                            .light(light)
                            .normal(e, tris[o], tris[o + 1], tris[o + 2]);
                }
            }
            matrices.pop();
        } catch (Throwable t) {
            failed = true;
        }
    }

    /** Формат 1 (...31): нормаль на трикутник; формат 2 (...32): нормаль на вершину. У пам'яті: 3 x [nx ny nz x y z u v]. */
    private void load() throws Exception {
        try (InputStream in = MeshItem.class.getResourceAsStream(bin)) {
            ByteBuffer b = ByteBuffer.wrap(in.readAllBytes());
            int magic = b.getInt();
            b.getInt();
            int n = b.getInt();
            b.getFloat();
            b.getFloat();
            b.getFloat();
            float[] a = new float[n * 24];
            for (int t = 0; t < n; t++) {
                if (magic == 0x4A534E32) {
                    for (int i = 0; i < 24; i++) a[t * 24 + i] = b.getFloat();
                } else {
                    float nx = b.getFloat(), ny = b.getFloat(), nz = b.getFloat();
                    for (int v = 0; v < 3; v++) {
                        int o = t * 24 + v * 8;
                        a[o] = nx;
                        a[o + 1] = ny;
                        a[o + 2] = nz;
                        for (int i = 3; i < 8; i++) a[o + i] = b.getFloat();
                    }
                }
            }
            tris = a;
        }
    }
}
