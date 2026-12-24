package com.rainbowgun.client.fx.trail;

import com.rainbowgun.client.fx.Easing;
import net.minecraft.world.phys.Vec3;

/** The straight line one round flies along, and when it passes each point of it. */
public record ShotPath(Vec3 from, Vec3 to, Vec3 dir, Vec3 e1, Vec3 e2, double length, long seed) {
    /** Ticks the round takes to reach the target. */
    public static final float TRAVEL = 2f;

    public static ShotPath between(Vec3 from, Vec3 to, long seed) {
        Vec3 way = to.subtract(from);
        double length = Math.max(0.01, way.length());
        Vec3 dir = way.scale(1 / length);
        Vec3 e1 = dir.cross(Math.abs(dir.y) < 0.9 ? new Vec3(0, 1, 0) : new Vec3(1, 0, 0)).normalize();
        return new ShotPath(from, to, dir, e1, dir.cross(e1).normalize(), length, seed);
    }

    public Vec3 at(double s) {
        return from.add(dir.scale(s));
    }

    /** Direction square to the line, at an angle around it. */
    public Vec3 out(double angle) {
        return e1.scale(Math.cos(angle)).add(e2.scale(Math.sin(angle)));
    }

    public Vec3 around(double s, double angle, double radius) {
        return at(s).add(out(angle).scale(radius));
    }

    /** How far the round is at time {@code t}. */
    public double head(float t) {
        return length * Math.min(1, t / TRAVEL);
    }

    /** Ticks since the round passed point {@code s} (negative: not there yet). */
    public float since(double s, float t) {
        return t - (float) (s / length) * TRAVEL;
    }

    /** Everything is slim at the muzzle, right in front of your eyes, and full size a few blocks away. */
    public float girth(double s) {
        return 0.12f + 0.88f * Easing.smooth((float) (s / 3.5));
    }

    /** Spacing of the pieces of a trail: wider on very long shots, so they stay cheap to draw. */
    public double step(double wanted, int most) {
        return Math.max(wanted, length / most);
    }

    /** A steady random number in 0..1 for piece {@code i}; {@code k} tells its uses apart. */
    public float random(int i, int k) {
        long h = seed + i * 0x9E3779B97F4A7C15L + k * 0xC2B2AE3D27D4EB4FL;
        h = (h ^ h >>> 30) * 0xBF58476D1CE4E5B9L;
        h = (h ^ h >>> 27) * 0x94D049BB133111EBL;
        return ((h ^ h >>> 31) >>> 40) / (float) (1 << 24);
    }
}
