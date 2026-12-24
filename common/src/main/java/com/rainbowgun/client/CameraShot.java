package com.rainbowgun.client;

import com.rainbowgun.client.finale.FinaleCamera;
import com.rainbowgun.client.mini.MiniCamera;
import net.minecraft.world.phys.Vec3;

/** Where a cinematic wants the shooter's camera this frame. */
public record CameraShot(Vec3 pos, float yaw, float pitch, float roll) {
    /** {@code v} turned by {@code a} radians around the vertical axis. */
    public static Vec3 rotY(Vec3 v, double a) {
        double c = Math.cos(a), s = Math.sin(a);
        return new Vec3(v.x * c - v.z * s, v.y, v.x * s + v.z * c);
    }

    /** The shot of the cinematic that is playing, or null when the camera is the player's. */
    public static CameraShot current(Vec3 position, float yaw, float pitch) {
        CameraShot shot = FinaleCamera.camera(position, yaw, pitch);
        return shot != null ? shot : MiniCamera.camera(position, yaw, pitch);
    }

    /** Close to the eyes (leaving or coming back) the camera stays "inside": never the player's own face. */
    public boolean leavesEyes(Vec3 eyes) {
        return pos.distanceToSqr(eyes) > 2.2 * 2.2;
    }
}
