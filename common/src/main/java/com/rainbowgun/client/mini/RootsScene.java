package com.rainbowgun.client.mini;

import com.rainbowgun.client.fx.Fx;
import com.rainbowgun.client.fx.FxDraw;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static com.rainbowgun.client.fx.Easing.*;
import static com.rainbowgun.client.mini.MiniParticles.*;
import static com.rainbowgun.client.mini.MiniScene.*;

/** Green: the ground opens, roots wrap the target and drag it under. */
final class RootsScene {
    private RootsScene() {}

    static float sink(float t) {
        return t < 14 ? 0 : (float) ((height + 0.6) * Math.pow(Math.min(1, (t - 14) / (hit - 14f)), 1.4));
    }

    private static float holeRadius(float t) {
        float r = (width * 0.6f + 0.95f) * easeOut(t / 8f);
        if (t > hit + 4) r *= 1 - ease((t - hit - 4) / 12f);
        return r;
    }

    static void tick() {
        if (age < hit) {
            float r = holeRadius(age);
            for (int i = 0; i < 2; i++) {
                double a = RNG.nextDouble() * Math.PI * 2;
                Spark s = spark(ground.add(Math.cos(a) * r, 0.1, Math.sin(a) * r), new Vec3(Math.cos(a) * 0.02, 0.05 + RNG.nextDouble() * 0.05, Math.sin(a) * 0.02), 10 + RNG.nextInt(8), 0x34C759, 0.07f);
                s.grav = 0.006f;
            }
        }
        if (age == hit) {
            shake = 0.5f;
            for (int i = 0; i < 60; i++) {
                double a = RNG.nextDouble() * Math.PI * 2;
                Spark s = spark(ground.add(Math.cos(a) * 0.5, 0.1, Math.sin(a) * 0.5), new Vec3(Math.cos(a) * 0.12, 0.1 + RNG.nextDouble() * 0.2, Math.sin(a) * 0.12), 14 + RNG.nextInt(10), RNG.nextBoolean() ? 0x34C759 : 0xB8F0A0, 0.08f);
                s.grav = 0.02f;
            }
        }
    }

    static void draw(Fx.Ctx ctx, float t) {
        Vec3 cam = ctx.cam();
        float hr = holeRadius(t);
        Random jr = new Random(seed);
        double[] jag = new double[28];
        for (int k = 0; k < jag.length; k++) jag[k] = 1 + (jr.nextDouble() - 0.5) * 0.35;
        int light = FxDraw.light(ctx.level(), ground.add(0, 1, 0), 6);
        if (hr > 0.02f) {
            ctx.draw(FxDraw.OPAQUE, (pose, vc) -> {
                // the dark hole torn in the ground, with a ragged earthen lip and cracks running out
                Vec3 up = new Vec3(0, 1, 0);
                Vec3 mid = ground.add(0, 0.035, 0), lipMid = ground.add(0, 0.025, 0);
                int n = jag.length;
                for (int k = 0; k < n; k++) {
                    double a0 = Math.PI * 2 * k / n, a1 = Math.PI * 2 * (k + 1) / n;
                    double r0 = hr * jag[k], r1 = hr * jag[(k + 1) % n];
                    Vec3 p0 = mid.add(Math.cos(a0) * r0, 0, Math.sin(a0) * r0), p1 = mid.add(Math.cos(a1) * r1, 0, Math.sin(a1) * r1);
                    FxDraw.colorQuad(vc, pose, cam, mid, p0, p1, p1, 0xFF050302, 0xFF140C06, 0xFF140C06, 0xFF140C06, FxDraw.FULL_BRIGHT, up);
                    Vec3 q0 = lipMid.add(Math.cos(a0) * r0 * 1.22, 0, Math.sin(a0) * r0 * 1.22), q1 = lipMid.add(Math.cos(a1) * r1 * 1.22, 0, Math.sin(a1) * r1 * 1.22);
                    Vec3 i0 = lipMid.add(Math.cos(a0) * r0 * 0.9, 0, Math.sin(a0) * r0 * 0.9), i1 = lipMid.add(Math.cos(a1) * r1 * 0.9, 0, Math.sin(a1) * r1 * 0.9);
                    FxDraw.colorQuad(vc, pose, cam, i0, q0, q1, i1, 0xFF3A2612, 0xFF5A3E20, 0xFF5A3E20, 0xFF3A2612, light, up);
                }
                for (int k = 0; k < 7; k++) {
                    double a = Math.PI * 2 * k / 7 + jag[k];
                    float len = (float) (hr * (1.25 + 0.5 * jag[k + 7]));
                    Vec3 d = new Vec3(Math.cos(a), 0, Math.sin(a)), w = new Vec3(-d.z, 0, d.x).scale(0.05);
                    Vec3 a0 = lipMid.add(d.scale(hr * 1.1)), a1 = lipMid.add(d.scale(len));
                    FxDraw.colorQuad(vc, pose, cam, a0.add(w), a0.subtract(w), a1, a1, 0xFF1A120A, 0xFF1A120A, 0xFF1A120A, 0xFF1A120A, light, up);
                }
            });
        }
        // roots: out of the hole, coiling up around the target, then dragging it down with them
        if (t < hit + 8) {
            float down = sink(t) + (t > hit ? (t - hit) * 0.25f : 0);
            float bodyR = width * 0.55f + 0.14f;
            List<List<Vec3>> roots = new ArrayList<>();
            List<float[]> radii = new ArrayList<>();
            Random rr = new Random(seed + 5);
            for (int i = 0; i < 9; i++) {
                double a0 = Math.PI * 2 * i / 9 + rr.nextDouble() * 0.4;
                double spin = (i % 2 == 0 ? 1 : -1) * (1.6 + rr.nextDouble());
                float reach = (float) (0.55 + rr.nextDouble() * 0.45);
                float g = easeOut((t - 3 - i * 0.5f) / 10f);
                if (g <= 0) continue;
                int n = 16;
                List<Vec3> pts = new ArrayList<>();
                float[] rad = new float[n + 1];
                for (int k = 0; k <= n; k++) {
                    float s = k / (float) n * g;
                    double rad0 = Mth.lerp(smooth(s * 3), Math.max(hr, 0.3) * 0.75, bodyR);
                    double a = a0 + s * spin * Math.PI;
                    pts.add(ground.add(Math.cos(a) * rad0, s * height * reach * 1.05 - down - 0.2, Math.sin(a) * rad0));
                    rad[k] = 0.17f - 0.11f * (k / (float) n);
                }
                roots.add(pts);
                radii.add(rad);
            }
            ctx.draw(FxDraw.BARK, (pose, vc) -> {
                for (int i = 0; i < roots.size(); i++) FxDraw.tube(vc, pose, cam, roots.get(i), radii.get(i), 7, 0xFFFFFFFF, light, 0.6f);
            });
            ctx.draw(FxDraw.LEAF, (pose, vc) -> {
                for (List<Vec3> pts : roots)
                    for (int k = 4; k < pts.size(); k += 5)
                        FxDraw.sprite(vc, pose, cam, pts.get(k).add(0.08, 0.05, 0), 0.16f, k * 0.9f, 0xFFFFFFFF, light, ctx.basis());
            });
        }
        ctx.draw(FxDraw.ADD, (pose, vc) -> {
            float glow = t < hit ? clamp01(t / 10f) : 1 - clamp01((t - hit) / 14f);
            if (glow > 0 && hr > 0.05f) FxDraw.disc(vc, pose, cam, ground.add(0, 0.06, 0), new Vector3f(0, 1, 0), hr * 1.6f, FxDraw.argb(0.25f * glow, 0x34C759), FxDraw.argb(0, 0x34C759), 32);
        });
    }
}
