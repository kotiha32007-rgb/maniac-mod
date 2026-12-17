package com.maniac.mixin.client;

import com.maniac.client.ClientHud;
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

/** Маньяк виглядає як Джейсон: свій скін (хокейна маска, лахміття) і більший зріст. */
@Mixin(PlayerEntityRenderer.class)
public class PlayerEntityRendererMixin {

    @Inject(method = "getTexture(Lnet/minecraft/client/network/AbstractClientPlayerEntity;)Lnet/minecraft/util/Identifier;",
            at = @At("HEAD"), cancellable = true, require = 0)
    private void maniac$jasonTexture(AbstractClientPlayerEntity player, CallbackInfoReturnable<Identifier> cir) {
        if (ClientHud.isJason(player.getUuid())) {
            cir.setReturnValue(ClientHud.JASON_TEXTURE);
        }
    }

    @Inject(method = "render(Lnet/minecraft/client/network/AbstractClientPlayerEntity;FFLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;I)V",
            at = @At("HEAD"), cancellable = true, require = 0)
    private void maniac$hideJasonPlayer(AbstractClientPlayerEntity player, float yaw, float tickDelta,
                                        MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light,
                                        CallbackInfo ci) {
        // замість гравця малюється GeckoLib-тіло Джейсона
        if (ClientHud.isJason(player.getUuid())) {
            ci.cancel();
        }
    }
}
