package com.rainbowgun.neoforge.mixin;

import com.rainbowgun.client.CameraShot;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Lets the finale take the shooter's camera for its orbiting shot, right after vanilla placed it. */
@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow private boolean detached;

    @Shadow public abstract Vec3 position();

    @Shadow public abstract float xRot();

    @Shadow public abstract float yRot();

    @Shadow protected abstract void setPosition(Vec3 position);

    @Shadow protected abstract void setRotation(float yRot, float xRot, float roll);

    @Inject(method = "update", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;alignWithEntity(F)V", shift = At.Shift.AFTER))
    private void rainbowgun$director(DeltaTracker deltaTracker, CallbackInfo ci) {
        CameraShot shot = CameraShot.current(position(), yRot(), xRot());
        if (shot == null) return;
        detached = shot.leavesEyes(position());
        setRotation(shot.yaw(), shot.pitch(), shot.roll());
        setPosition(shot.pos());
    }
}
