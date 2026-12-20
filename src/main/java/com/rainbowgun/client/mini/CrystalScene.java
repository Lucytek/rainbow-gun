package com.rainbowgun.client.mini;

import com.rainbowgun.client.fx.Fx;
import com.rainbowgun.client.fx.FxDraw;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.Random;

import static com.rainbowgun.client.fx.Easing.*;
import static com.rainbowgun.client.mini.MiniParticles.*;
import static com.rainbowgun.client.mini.MiniScene.*;

/** Blue: frozen inside an ice crystal; the statue left behind topples and shatters. */
final class CrystalScene {
    private CrystalScene() {}

    /** Tilt of the frozen statue (degrees) as it topples sideways after the crystal breaks. */
    private static float topple(float t) {
        return 88 * (float) Math.pow(clamp01((t - hit - 2) / (gone - hit - 2f)), 2.2);
    }

    static org.joml.Quaternionf toppleRot(float t) {
        Vector3f axis = new Vector3f(0, 1, 0).cross(new Vector3f((float) perp.x, 0, (float) perp.z)).normalize();
        return new org.joml.Quaternionf().rotateAxis((float) Math.toRadians(topple(t)), axis);
    }

    static void tick(ClientLevel level) {
        if (age == gone) {
            flash = 0.15f;
            shake = 0.7f;
            Vec3 lying = ground.add(perp.scale(width / 2)).add(0, width / 2, 0);
            for (int i = 0; i < 34; i++) {
                Vec3 at = lying.add(perp.scale(RNG.nextDouble() * height)).add(RNG.nextGaussian() * 0.2, RNG.nextGaussian() * 0.15, RNG.nextGaussian() * 0.2);
                Vec3 out = at.subtract(lying).multiply(1, 0, 1).normalize();
                piece(at, out.scale(0.08 + RNG.nextDouble() * 0.15).add(randomDir().scale(0.08)).add(0, 0.15 + RNG.nextDouble() * 0.15, 0), 0.08f + RNG.nextFloat() * 0.1f, 0xFFB4DCFF, 30 + RNG.nextInt(20), false);
            }
            for (int i = 0; i < 50; i++) {
                IceShard s = new IceShard();
                s.pos = lying.add(perp.scale(RNG.nextDouble() * height));
                s.vel = randomDir().scale(0.15 + RNG.nextDouble() * 0.2).add(0, 0.2, 0);
                s.dir = new Vector3f((float) RNG.nextGaussian(), (float) RNG.nextGaussian(), (float) RNG.nextGaussian()).normalize();
                s.len = 0.18f + RNG.nextFloat() * 0.35f;
                s.r = 0.04f + RNG.nextFloat() * 0.07f;
                s.spin = (RNG.nextFloat() - 0.5f) * 0.6f;
                s.max = s.life = 22 + RNG.nextInt(16);
                ICE.add(s);
            }
            for (int i = 0; i < 80; i++) {
                Spark s = spark(lying.add(perp.scale(RNG.nextDouble() * height)), randomDir().scale(0.2 + RNG.nextDouble() * 0.3), 8 + RNG.nextInt(10), RNG.nextBoolean() ? 0xFFFFFF : 0x9AD8FF, 0.06f);
                s.drag = 0.86f;
                s.grav = 0.015f;
            }
        }
        if (age > hit - 10 && age < hit) shake = Math.max(shake, 0.08f + 0.02f * (age - hit + 10));
        if (age == hit) {
            flash = 0.3f;
            shake = 0.7f;
            float r = width * 0.75f + 0.35f;
            for (int i = 0; i < 150; i++) {
                IceShard s = new IceShard();
                double a = RNG.nextDouble() * Math.PI * 2, rad = RNG.nextDouble() * r;
                s.pos = ground.add(Math.cos(a) * rad, RNG.nextDouble() * height * 1.3, Math.sin(a) * rad);
                Vec3 out = new Vec3(Math.cos(a), 0, Math.sin(a));
                s.vel = out.scale(0.2 + RNG.nextDouble() * 0.45).add(0, 0.12 + RNG.nextDouble() * 0.3, 0);
                s.dir = new Vector3f((float) RNG.nextGaussian(), (float) RNG.nextGaussian(), (float) RNG.nextGaussian()).normalize();
                s.len = 0.22f + RNG.nextFloat() * 0.5f;
                s.r = 0.05f + RNG.nextFloat() * 0.09f;
                s.spin = (RNG.nextFloat() - 0.5f) * 0.6f;
                s.max = s.life = 26 + RNG.nextInt(18);
                ICE.add(s);
            }
            for (int i = 0; i < 170; i++) {
                Spark s = spark(center.add(randomDir().scale(RNG.nextDouble() * r)), randomDir().scale(0.3 + RNG.nextDouble() * 0.5), 10 + RNG.nextInt(14), RNG.nextBoolean() ? 0xFFFFFF : 0x9AD8FF, 0.07f);
                s.drag = 0.86f;
                s.grav = 0.015f;
            }
            for (int i = 0; i < 18; i++) {
                Spark s = spark(center.add(randomDir().scale(1.5)), randomDir().scale(0.03), 22 + RNG.nextInt(10), 0xA8E4FF, 1.3f);
                s.bit = true;
                s.drag = 0.95f;
            }
        }
    }

    static void draw(Fx.Ctx ctx, float t) {
        Vec3 cam = ctx.cam();
        int light = FxDraw.light(ctx.level(), ground.add(0, height + 0.5, 0), 12);
        float r = width * 0.75f + 0.35f;
        if (t < hit) {
            Random rr = new Random(seed);
            ctx.draw(FxDraw.ICE, (pose, vc) -> {
                float g = easeOut(t / 10f);
                FxDraw.crystal(vc, pose, cam, ground.add(0, -0.3, 0), new Vector3f(0, 1, 0), (height * 1.35f + 0.6f) * g, r * g, 0xB4FFFFFF, light);
                for (int k = 0; k < 8; k++) {
                    double a = Math.PI * 2 * k / 8 + rr.nextDouble() * 0.5;
                    float gk = easeOut((t - 2 - k) / 8f);
                    if (gk <= 0) continue;
                    Vector3f dir = new Vector3f((float) Math.cos(a) * 0.6f, 1, (float) Math.sin(a) * 0.6f);
                    float len = (float) (0.5 + rr.nextDouble() * 0.7) * height * gk;
                    FxDraw.crystal(vc, pose, cam, ground.add(Math.cos(a) * r * 0.85, -0.1, Math.sin(a) * r * 0.85), dir, len, (0.22f + rr.nextFloat() * 0.18f) * gk, 0xD0FFFFFF, light);
                }
            });
            ctx.draw(FxDraw.ADD, (pose, vc) -> {
                FxDraw.disc(vc, pose, cam, ground.add(0, 0.05, 0), new Vector3f(0, 1, 0), 2.8f * easeOut(t / 10f), FxDraw.argb(0.35f, 0xA8E4FF), FxDraw.argb(0, 0xA8E4FF), 32);
                Random gr = new Random(seed + (long) (t / 3));
                for (int i = 0; i < 4; i++) {
                    Vec3 p = ground.add((gr.nextDouble() - 0.5) * r * 1.6, gr.nextDouble() * height * 1.2, (gr.nextDouble() - 0.5) * r * 1.6);
                    FxDraw.star(vc, pose, cam, p, 0.35f, (float) (t * 0.1), FxDraw.argb(0.8f, 0xFFFFFF), ctx.basis());
                }
                // cracks spreading over the crystal just before it breaks
                float ck = clamp01((t - (hit - 10)) / 10f);
                if (ck > 0) {
                    Random cr = new Random(seed + 7);
                    for (int i = 0; i < 9; i++) {
                        double a = cr.nextDouble() * Math.PI * 2;
                        Vec3 p = ground.add(Math.cos(a) * r * 0.95, 0.3 + cr.nextDouble() * height, Math.sin(a) * r * 0.95);
                        int segs = Math.max(1, (int) (6 * ck));
                        for (int k = 0; k < segs; k++) {
                            a += (cr.nextDouble() - 0.5) * 0.5;
                            Vec3 q = new Vec3(ground.x + Math.cos(a) * r * 0.95, p.y + (cr.nextDouble() - 0.4) * 0.35, ground.z + Math.sin(a) * r * 0.95);
                            FxDraw.line(vc, pose, cam, p, q, 0.06f, FxDraw.argb(0.9f, 0xFFFFFF), FxDraw.argb(0.9f, 0xE0F4FF));
                            p = q;
                        }
                    }
                }
            });
        }
        // the frozen statue: a frosted crust around the body, toppling with it
        Entity statue = t >= hit && t < gone ? target(ctx.level()) : null;
        if (statue != null) {
            Vec3 feet = statue.getPosition(ctx.partial());
            float hw = statue.getBbWidth() / 2 + 0.1f, hh = statue.getBbHeight() / 2 + 0.08f;
            org.joml.Quaternionf q = toppleRot(t);
            Vector3f off = q.transform(new Vector3f(-(float) perp.x * statue.getBbWidth() / 2, statue.getBbHeight() / 2, -(float) perp.z * statue.getBbWidth() / 2));
            Vec3 mid = feet.add(perp.scale(statue.getBbWidth() / 2)).add(off.x, off.y, off.z);
            ctx.draw(FxDraw.ICE, (pose, vc) -> FxDraw.box(vc, pose, cam, mid, q, hw, hh, hw, 0, 0, 1, 1, 0x9CE0F4FF, light));
        }
        if (!ICE.isEmpty()) {
            float pt = ctx.partial();
            ctx.draw(FxDraw.ICE, (pose, vc) -> {
                for (IceShard s : ICE) {
                    float k = Math.min(1, s.life / 8f);
                    FxDraw.crystal(vc, pose, cam, s.pos.add(s.vel.scale(pt)), s.dir, s.len * k, s.r * k, 0xE0FFFFFF, light);
                }
            });
        }
    }
}
