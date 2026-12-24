package com.rainbowgun.fabric.mixin;

import com.rainbowgun.client.RainbowGunClient;
import net.minecraft.client.renderer.ItemInHandRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The camera is somewhere else during the finale: no first-person hands. */
@Mixin(ItemInHandRenderer.class)
public abstract class HandsMixin {
    @Inject(method = "submitArmWithItem", at = @At("HEAD"), cancellable = true)
    private void rainbowgun$hide(CallbackInfo ci) {
        if (RainbowGunClient.directing()) ci.cancel();
    }
}
