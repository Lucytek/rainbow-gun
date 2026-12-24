package com.rainbowgun.client.mini;

import com.rainbowgun.client.fx.Fx;
import com.rainbowgun.client.fx.FxDraw;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static com.rainbowgun.client.fx.Easing.*;
import static com.rainbowgun.client.mini.MiniParticles.*;
import static com.rainbowgun.client.mini.MiniScene.*;

/** Red: a fire phoenix dives onto the target, which is left charred and crumbles into ash. */
final class PhoenixScene {
    private static final int[] FIRE = {0xFFB030, 0xFF8A1F, 0xFF6A14, 0xFF4A12, 0xD8261A};
    private static final List<float[]> CRACKS = new ArrayList<>();

    private PhoenixScene() {}

    /** Glowing cracks for the charred body: random lines over its four sides (face, u, v, u, v ...). */
    static void makeCracks() {
        CRACKS.clear();
        Random cr = new Random(seed + 3);
        for (int i = 0; i < 14; i++) {
            float[] c = new float[11];
            c[0] = cr.nextInt(4);
            float u = cr.nextFloat(), v = cr.nextFloat();
            for (int k = 0; k < 5; k++) {
                c[1 + k * 2] = Mth.clamp(u, 0.05f, 0.95f);
                c[2 + k * 2] = Mth.clamp(v, 0.02f, 0.98f);
                u += (cr.nextFloat() - 0.5f) * 0.3f;
                v += (cr.nextFloat() - 0.5f) * 0.22f;
            }
            CRACKS.add(c);
        }
    }

    /** A random point on the surface of the body box, up to {@code top} of its height. */
    private static Vec3 onBody(Entity e, float top) {
        AABB b = e.getBoundingBox();
        double y = b.minY + RNG.nextDouble() * (b.maxY - b.minY) * top;
        return switch (RNG.nextInt(4)) {
            case 0 -> new Vec3(b.minX, y, Mth.lerp(RNG.nextDouble(), b.minZ, b.maxZ));
            case 1 -> new Vec3(b.maxX, y, Mth.lerp(RNG.nextDouble(), b.minZ, b.maxZ));
            case 2 -> new Vec3(Mth.lerp(RNG.nextDouble(), b.minX, b.maxX), y, b.minZ);
            default -> new Vec3(Mth.lerp(RNG.nextDouble(), b.minX, b.maxX), y, b.maxZ);
        };
    }

    private static int fire() {
        return FIRE[RNG.nextInt(FIRE.length)];
    }

    static Vec3 phoenixAt(float t) {
        double u = Math.pow(Mth.clamp(t / hit, 0, 1), 1.7);
        Vec3 p0 = ground.add(perp.scale(16)).add(side.scale(-7)).add(0, 22, 0);
        Vec3 p1 = ground.add(perp.scale(5)).add(side.scale(-2)).add(0, 17, 0);
        Vec3 p2 = center;
        double a = (1 - u) * (1 - u), b = 2 * (1 - u) * u, c = u * u;
        return p0.scale(a).add(p1.scale(b)).add(p2.scale(c));
    }

    static void tick(ClientLevel level) {
        if (age <= hit) {
            Vec3 p = phoenixAt(age);
            TRAIL.add(p);
            if (TRAIL.size() > 18) TRAIL.remove(0);
            for (int i = 0; i < 6; i++) {
                Spark s = spark(p.add(randomDir().scale(1.4 * RNG.nextDouble())), randomDir().scale(0.05).add(0, 0.03, 0), 10 + RNG.nextInt(12), fire(), 0.12f);
                s.grav = -0.004f;
            }
        }
        // charred: embers smoke off it, then it crumbles from the top into ash
        Entity body = age < gone ? target(level) : null;
        if (body != null && age > hit) {
            if (age % 2 == 0) puff(onBody(body, crumble(age)), new Vec3(RNG.nextGaussian() * 0.01, 0.04, RNG.nextGaussian() * 0.01), 0.25f, 0.03f, 24, 0x3A3632);
            if (age > hit + 10) for (int i = 0; i < 3; i++) {
                Vec3 at = onBody(body, crumble(age)).add(0, 0, 0);
                Vec3 out = at.subtract(body.position()).multiply(1, 0, 1).normalize();
                piece(at, out.scale(0.04 + RNG.nextDouble() * 0.06).add(0, 0.02, 0), 0.05f + RNG.nextFloat() * 0.06f, 0xFF2A2420, 30 + RNG.nextInt(15), false);
                if (RNG.nextBoolean()) puff(at, new Vec3(RNG.nextGaussian() * 0.01, -0.02, RNG.nextGaussian() * 0.01), 0.12f, 0.015f, 20, 0x2E2C2A);
            }
        }
        if (age == gone) {
            for (int i = 0; i < 18; i++) {
                Vec3 at = ground.add((RNG.nextDouble() - 0.5) * width, 0.15, (RNG.nextDouble() - 0.5) * width);
                piece(at, new Vec3(RNG.nextGaussian() * 0.06, 0.05 + RNG.nextDouble() * 0.06, RNG.nextGaussian() * 0.06), 0.05f + RNG.nextFloat() * 0.07f, 0xFF2A2420, 26 + RNG.nextInt(14), false);
            }
            for (int i = 0; i < 10; i++) puff(ground.add(RNG.nextGaussian() * 0.4, 0.3, RNG.nextGaussian() * 0.4), new Vec3(RNG.nextGaussian() * 0.03, 0.03, RNG.nextGaussian() * 0.03), 0.4f, 0.04f, 30, 0x3A3632);
        }
        if (age == hit) {
            flash = 0.45f;
            shake = 0.9f;
            burst = center;
            for (int i = 0; i < 300; i++) {
                Spark s = spark(center, randomDir().scale(0.3 + RNG.nextDouble() * 0.9), 16 + RNG.nextInt(20), fire(), 0.1f + RNG.nextFloat() * 0.12f);
                s.drag = 0.86f;
                s.grav = -0.006f;
            }
            for (int i = 0; i < 70; i++) {
                Spark s = spark(center.add(randomDir().scale(RNG.nextDouble() * 2)), new Vec3(RNG.nextGaussian() * 0.04, 0.04 + RNG.nextDouble() * 0.06, RNG.nextGaussian() * 0.04),
                        30 + RNG.nextInt(30), FIRE[1 + RNG.nextInt(3)], 0.08f);
                s.drag = 0.97f;
                s.grav = -0.001f;
                s.streak = 0.6f;
            }
        }
    }

    /** How much of the charred body is still standing (1 = all, crumbling to nothing by the end). */
    static float crumble(float t) {
        return 1 - 0.95f * ease((t - hit - 10) / (gone - hit - 10f));
    }

    /** Glowing ember cracks over the charred body. */
    private static void drawEmbers(Fx.Ctx ctx, float t) {
        Entity e = t < gone ? target(ctx.level()) : null;
        if (e == null || t < hit) return;
        Vec3 cam = ctx.cam();
        Vec3 feet = e.getPosition(ctx.partial());
        float hw = e.getBbWidth() / 2 + 0.02f, h = e.getBbHeight() * crumble(t);
        float glow = 0.55f + 0.35f * (float) Math.sin(t * 0.9) * (float) Math.sin(t * 0.37 + 1);
        float fade = 1 - clamp01((t - (gone - 6)) / 6f);
        ctx.draw(FxDraw.ADD, (pose, vc) -> {
            for (float[] c : CRACKS) {
                int face = (int) c[0];
                Vec3 prev = null;
                for (int k = 0; k < 5; k++) {
                    double u = (c[1 + k * 2] - 0.5) * 2 * hw, y = c[2 + k * 2] * h;
                    Vec3 p = switch (face) {
                        case 0 -> feet.add(hw, y, u);
                        case 1 -> feet.add(-hw, y, u);
                        case 2 -> feet.add(u, y, hw);
                        default -> feet.add(u, y, -hw);
                    };
                    if (prev != null) {
                        FxDraw.line(vc, pose, cam, prev, p, 0.2f, FxDraw.argb(0.35f * glow * fade, 0xE84A12), FxDraw.argb(0.35f * glow * fade, 0xE84A12));
                        FxDraw.line(vc, pose, cam, prev, p, 0.06f, FxDraw.argb(glow * fade, 0xFF9A30), FxDraw.argb(glow * fade, 0xFF9A30));
                    }
                    prev = p;
                }
            }
        });
    }

    static void draw(Fx.Ctx ctx, float t) {
        drawEmbers(ctx, t);
        Vec3 cam = ctx.cam();
        if (t < hit) {
            Vec3 p = phoenixAt(t);
            Vec3 dir = phoenixAt(t + 0.5f).subtract(phoenixAt(t - 0.5f));
            dir = dir.lengthSqr() < 1e-6 ? new Vec3(0, -1, 0) : dir.normalize();
            Vec3 right = dir.cross(new Vec3(0, 1, 0));
            right = right.lengthSqr() < 1e-4 ? perp : right.normalize();
            Vec3 up = right.cross(dir).normalize();
            double u = Math.pow(Mth.clamp(t / hit, 0, 1), 1.7);
            float fold = smooth((float) (u - 0.55) / 0.35f);
            float appear = easeOut(t / 5f);
            float S = 3.4f * appear;
            double flap = Math.sin(t * 0.75) * 0.75 * (1 - fold);
            Vec3 shoulder = p.subtract(dir.scale(0.5));
            Vec3 fp = p, fdir = dir, fr = right, fu = up;
            ctx.draw(FxDraw.ADD, (pose, vc) -> {
                // halo
                FxDraw.dot(vc, pose, cam, fp, 4.5f * appear, FxDraw.argb(0.16f, 0xE84A18), ctx.basis());
                // wings: feathers swept back, flapping while it glides, folded for the dive
                for (int s = -1; s <= 1; s += 2) {
                    Vec3 wd = fr.scale(s * Math.cos(flap)).add(fu.scale(Math.sin(flap) + 0.15));
                    wd = wd.scale(1 - fold * 0.75).add(fdir.scale(-fold * 0.9)).normalize();
                    Vec3 prevTip = null;
                    for (int k = 0; k <= 6; k++) {
                        float kk = k / 6f;
                        Vec3 root = shoulder.add(wd.scale(S * 0.55 * kk)).subtract(fdir.scale(0.15 * k));
                        Vec3 tip = shoulder.add(wd.scale(S * (1 - kk * 0.35))).subtract(fdir.scale(0.4 + kk * 2.2));
                        int inner = FxDraw.lerpRgb(0xFFA030, 0xFF5A14, kk);
                        int outer = FxDraw.lerpRgb(0xE8401A, 0xB01810, kk);
                        FxDraw.line(vc, pose, cam, root, tip, 0.55f - kk * 0.15f, FxDraw.argb(0.6f, inner), FxDraw.argb(0.35f, outer));
                        if (prevTip != null)
                            FxDraw.glowQuad(vc, pose, cam, shoulder, prevTip, tip, tip,
                                    FxDraw.argb(0.3f, 0xFF7A20), FxDraw.argb(0.14f, 0xE83A14), FxDraw.argb(0.14f, 0xE83A14), FxDraw.argb(0.14f, 0xE83A14));
                        prevTip = tip;
                    }
                }
                // body and head
                FxDraw.line(vc, pose, cam, fp.add(fdir.scale(0.4)), fp.subtract(fdir.scale(2.4)), 1.1f * appear, FxDraw.argb(0.75f, 0xFFB040), FxDraw.argb(0.45f, 0xE84A18));
                FxDraw.dot(vc, pose, cam, fp.add(fdir.scale(0.55)), 0.45f * appear, FxDraw.argb(0.9f, 0xFFE0A0), ctx.basis());
                FxDraw.dot(vc, pose, cam, fp, 1.6f * appear, FxDraw.argb(0.45f, 0xFF7A20), ctx.basis());
                // tail: three flame ribbons along its path
                List<Vec3> pts = new ArrayList<>(TRAIL);
                pts.add(fp.subtract(fdir.scale(1.6)));
                java.util.Collections.reverse(pts);
                for (int r = -1; r <= 1; r++) {
                    List<Vec3> tail = new ArrayList<>();
                    float[] w = new float[pts.size()];
                    int[] c = new int[pts.size()];
                    for (int i = 0; i < pts.size(); i++) {
                        float k = i / (float) Math.max(1, pts.size() - 1);
                        double wave = Math.sin(t * 0.5 + i * 0.7 + r * 2) * 0.5 * k;
                        tail.add(pts.get(i).add(fr.scale(r * 0.6 * k + wave)).add(fu.scale(-0.4 * k * Math.abs(r))));
                        w[i] = (r == 0 ? 1.4f : 0.9f) * (1 - k) * appear;
                        c[i] = FxDraw.argb(0.6f * (1 - k), FxDraw.lerpRgb(0xFF9A28, 0xC81E14, k));
                    }
                    FxDraw.path(vc, pose, cam, tail, w, c);
                }
            });
        } else {
            float tau = t - hit;
            ctx.draw(FxDraw.ADD, (pose, vc) -> {
                // the fireball, swelling and burning out
                float k = easeOut(tau / 8f), fade = 1 - clamp01(tau / 16f);
                if (fade > 0) {
                    FxDraw.dot(vc, pose, ctx.cam(), burst, 5.5f * k, FxDraw.argb(0.45f * fade, 0xC81E14), ctx.basis());
                    FxDraw.dot(vc, pose, ctx.cam(), burst, 4f * k, FxDraw.argb(0.45f * fade, 0xFF5A14), ctx.basis());
                    FxDraw.dot(vc, pose, ctx.cam(), burst, 2.2f * k, FxDraw.argb(0.5f * fade, 0xFFB040), ctx.basis());
                }
                // a ring of fire runs over the ground
                float rk = easeOut(tau / 14f), rf = 1 - clamp01(tau / 18f);
                if (rf > 0) FxDraw.ring(vc, pose, ctx.cam(), ground.add(0, 0.12, 0), new Vector3f(0, 1, 0), 0.5f + 7 * rk, 0.6f, FxDraw.argb(0.8f * rf, 0xFF6A1A), 64);
            });
        }
    }
}
