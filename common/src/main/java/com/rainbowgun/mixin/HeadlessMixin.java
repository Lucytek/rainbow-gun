package com.rainbowgun.mixin;

import com.mojang.blaze3d.platform.GLX;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.function.LongSupplier;

/** Development autotest only (env RG_HEADLESS): runs the game on a machine without a screen, with no window at all. */
@Mixin(GLX.class)
public abstract class HeadlessMixin {
    @Inject(method = "_initGlfw", require = 0,
            at = @At(value = "INVOKE", target = "Lorg/lwjgl/glfw/GLFW;glfwInit()Z"))
    private static void rainbowgun$noScreen(CallbackInfoReturnable<LongSupplier> cir) {
        if (Boolean.getBoolean("rainbowgun.headless")) GLFW.glfwInitHint(GLFW.GLFW_PLATFORM, GLFW.GLFW_PLATFORM_NULL);
    }
}
