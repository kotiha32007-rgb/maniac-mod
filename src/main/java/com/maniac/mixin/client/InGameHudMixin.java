package com.maniac.mixin.client;

import com.maniac.client.ClientHud;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.render.RenderTickCounter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Ховає стандартний хотбар, серця та голод, поки в раунді працює власний інтерфейс. */
@Mixin(InGameHud.class)
public class InGameHudMixin {

    @Inject(method = "renderHotbar(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/client/render/RenderTickCounter;)V",
            at = @At("HEAD"), cancellable = true, require = 0)
    private void maniac$hideHotbar(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {
        if (ClientHud.isActive()) {
            ClientHud.hotbarHidden = true;
            ci.cancel();
        }
    }

    @Inject(method = "renderStatusBars(Lnet/minecraft/client/gui/DrawContext;)V",
            at = @At("HEAD"), cancellable = true, require = 0)
    private void maniac$hideStatusBars(DrawContext context, CallbackInfo ci) {
        if (ClientHud.isActive()) {
            ci.cancel();
        }
    }
}
