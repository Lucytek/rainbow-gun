package com.rainbowgun.client;

import net.minecraft.world.phys.Vec3;

/** Where a cinematic wants the shooter's camera this frame. */
public record CameraShot(Vec3 pos, float yaw, float pitch, float roll) {
    /** {@code v} turned by {@code a} radians around the vertical axis. */
    public static Vec3 rotY(Vec3 v, double a) {
        double c = Math.cos(a), s = Math.sin(a);
        return new Vec3(v.x * c - v.z * s, v.y, v.x * s + v.z * c);
    }
}
