package com.maniac.mixin.client;

import com.maniac.client.ClientHud;
import com.maniac.client.JasonMesh;
import com.maniac.client.JasonModel;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Маньяк виглядає як Джейсон.
 * 1) render: малюємо готову 3D-сітку {@link JasonMesh} (а якщо вона не завантажилась, запасну {@link JasonModel}) замість ванільного гравця.
 * 2) getTexture і scale: запасний варіант (скін і зріст), якщо в якійсь позі
 *    (присів, повзе, плаває) лишається ванільна модель, а також для руки від першої особи.
 */
@Mixin(PlayerEntityRenderer.class)
public class PlayerEntityRendererMixin {

    @Inject(method = "render(Lnet/minecraft/client/network/AbstractClientPlayerEntity;FFLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;I)V",
            at = @At("HEAD"), cancellable = true, require = 0)
    private void maniac$jasonRender(AbstractClientPlayerEntity player, float yaw, float tickDelta,
                                    MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light,
                                    CallbackInfo ci) {
        if (ClientHud.isJason(player.getUuid())
                && (JasonMesh.draw(player, tickDelta, matrices, vertexConsumers, light)
                    || JasonModel.draw(player, tickDelta, matrices, vertexConsumers, light))) {
            ci.cancel();
        }
    }

    @Inject(method = "getTexture(Lnet/minecraft/client/network/AbstractClientPlayerEntity;)Lnet/minecraft/util/Identifier;",
            at = @At("HEAD"), cancellable = true, require = 0)
    private void maniac$jasonTexture(AbstractClientPlayerEntity player, CallbackInfoReturnable<Identifier> cir) {
        if (ClientHud.isJason(player.getUuid())) {
            cir.setReturnValue(ClientHud.JASON_TEXTURE);
        }
    }

    @Inject(method = "scale(Lnet/minecraft/client/network/AbstractClientPlayerEntity;Lnet/minecraft/client/util/math/MatrixStack;F)V",
            at = @At("TAIL"), require = 0)
    private void maniac$jasonScale(AbstractClientPlayerEntity player, MatrixStack matrices, float amount, CallbackInfo ci) {
        if (ClientHud.isJason(player.getUuid())) {
            matrices.scale(1.45f, 1.6f, 1.45f);   // ванільна поза: теж ~3 блоки
        }
    }
}
