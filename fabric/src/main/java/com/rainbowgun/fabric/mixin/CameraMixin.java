package com.rainbowgun.fabric.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.rainbowgun.client.CameraShot;
import com.rainbowgun.client.RainbowGunClient;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Recoil, shaking and the finale's orbiting shot. The vanilla camera cannot tilt sideways, so the roll is added here. */
@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow @Final private static Vector3fc FORWARDS;
    @Shadow @Final private static Vector3fc UP;
    @Shadow @Final private static Vector3fc LEFT;
    @Shadow @Final private Vector3f forwards;
    @Shadow @Final private Vector3f up;
    @Shadow @Final private Vector3f left;
    @Shadow @Final private Quaternionf rotation;
    @Shadow private boolean detached;

    @Shadow public abstract Vec3 position();

    @Shadow public abstract float xRot();

    @Shadow public abstract float yRot();

    @Shadow protected abstract void setPosition(Vec3 position);

    @Shadow protected abstract void setRotation(float yRot, float xRot);

    /** The second call is the one that turns the camera like the player's head (the first is for minecarts). */
    @WrapOperation(method = "alignWithEntity", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;setRotation(FF)V", ordinal = 1))
    private void rainbowgun$kick(Camera self, float yRot, float xRot, Operation<Void> original) {
        RainbowGunClient.CameraKick kick = RainbowGunClient.cameraKick();
        original.call(self, yRot + kick.yaw(), xRot + kick.pitch());
        rainbowgun$roll(kick.roll());
    }

    /** Lets the finale take the shooter's camera, right after vanilla placed it. */
    @Inject(method = "update", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;alignWithEntity(F)V", shift = At.Shift.AFTER))
    private void rainbowgun$director(DeltaTracker deltaTracker, CallbackInfo ci) {
        CameraShot shot = CameraShot.current(position(), yRot(), xRot());
        if (shot == null) return;
        detached = shot.leavesEyes(position());
        setRotation(shot.yaw(), shot.pitch());
        rainbowgun$roll(shot.roll());
        setPosition(shot.pos());
    }

    @ModifyReturnValue(method = "modifyFovBasedOnDeathOrFluid", at = @At("RETURN"))
    private float rainbowgun$fovKick(float fov) {
        return fov + RainbowGunClient.fovKick();
    }

    /** Tilts the camera as it is now: goes right after setRotation, which starts again from an upright one. */
    @Unique
    private void rainbowgun$roll(float degrees) {
        if (degrees == 0) return;
        rotation.rotateZ((float) -Math.toRadians(degrees));
        FORWARDS.rotate(rotation, forwards);
        UP.rotate(rotation, up);
        LEFT.rotate(rotation, left);
    }
}
