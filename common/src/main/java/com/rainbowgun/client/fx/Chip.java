package com.rainbowgun.client.fx;

import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/** A small chip of geometry flying away with gravity (bark, ice). */
final class Chip {
    Vec3 pos, vel;
    float size, rx, ry, spin;
    int life;
    float u0, v0;

    void step(double gravity, double floor) {
        vel = vel.add(0, -gravity, 0).scale(0.96);
        pos = pos.add(vel);
        if (pos.y < floor) {
            pos = new Vec3(pos.x, floor, pos.z);
            vel = new Vec3(vel.x * 0.5, -vel.y * 0.3, vel.z * 0.5);
        }
        rx += spin;
        ry += spin * 0.7f;
        life--;
    }

    Quaternionf rot() {
        return new Quaternionf().rotateX(rx).rotateY(ry);
    }
}
