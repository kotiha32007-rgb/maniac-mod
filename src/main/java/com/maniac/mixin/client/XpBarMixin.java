package com.maniac.mixin.client;

import net.minecraft.client.network.ClientPlayerInteractionManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Ванільний HUD вважає, що смужки досвіду немає: вона зникає разом із рівнем. */
@Mixin(ClientPlayerInteractionManager.class)
public class XpBarMixin {
    @Inject(method = "hasExperienceBar()Z", at = @At("HEAD"), cancellable = true, require = 0)
    private void maniac$noXp(CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(false);
    }
}
