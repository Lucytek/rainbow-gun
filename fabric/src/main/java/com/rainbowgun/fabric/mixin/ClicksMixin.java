package com.rainbowgun.fabric.mixin;

import com.rainbowgun.client.RainbowGunClient;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Right click fires before the game looks at what is in front; nothing works during a finale. */
@Mixin(Minecraft.class)
public abstract class ClicksMixin {
    @Inject(method = "startUseItem", cancellable = true,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/InteractionHand;values()[Lnet/minecraft/world/InteractionHand;"))
    private void rainbowgun$fire(CallbackInfo ci) {
        if (RainbowGunClient.takesUse(InteractionHand.MAIN_HAND)) ci.cancel();
    }

    @Inject(method = "pickBlockOrEntity", at = @At("HEAD"), cancellable = true)
    private void rainbowgun$noPick(CallbackInfo ci) {
        if (RainbowGunClient.directing()) ci.cancel();
    }
}
