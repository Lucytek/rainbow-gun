package com.rainbowgun.mixin;

import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Development autotest only, see {@link HeadlessMixin}: with no screen this call reports a resize before the game is ready. */
@Mixin(Minecraft.class)
public abstract class HeadlessStartMixin {
    @Redirect(method = "<init>", require = 0,
            at = @At(value = "INVOKE", target = "Lorg/lwjgl/glfw/GLFW;glfwSetWindowSizeLimits(JIIII)V"))
    private void rainbowgun$noLimits(long window, int minWidth, int minHeight, int maxWidth, int maxHeight) {
        if (!Boolean.getBoolean("rainbowgun.headless")) GLFW.glfwSetWindowSizeLimits(window, minWidth, minHeight, maxWidth, maxHeight);
    }
}
