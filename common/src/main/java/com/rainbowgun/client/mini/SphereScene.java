package com.rainbowgun.client.mini;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.rainbowgun.Round;
import com.rainbowgun.client.fx.Fx;
import com.rainbowgun.client.fx.FxDraw;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.Random;

import static com.rainbowgun.client.fx.Easing.*;
import static com.rainbowgun.client.mini.MiniParticles.*;
import static com.rainbowgun.client.mini.MiniScene.*;

/** Yellow: lifted inside an electric sphere, electrocuted until the sphere overloads. */
final class SphereScene {
    private SphereScene() {}

    private static float sphereRadius(float t) {
        float r = Math.max(width, height) * 0.62f + 0.55f;
        r *= easeOut(t / 10f);
        if (t > hit - 6) r *= 1 - 0.25f * ease((t - (hit - 6)) / 6f);
        return r;
    }

    static void tick() {
        if (age < hit) {
            float r = sphereRadius(age);
            for (int i = 0; i < 4; i++) {
                Vec3 d = randomDir();
                Spark s = spark(lastCenter.add(d.scale(r)), d.cross(randomDir()).scale(0.08), 4 + RNG.nextInt(4), RNG.nextBoolean() ? 0xFFFFFF : 0xFFE860, 0.06f);
                s.drag = 0.8f;
            }
            if (age > 12 && age % 4 == 0) shake = Math.max(shake, 0.12f);
        }
        if (age == hit) {
            for (int i = 0; i < 30; i++)
                piece(lastCenter.add(randomDir().scale(RNG.nextDouble() * 0.5)), randomDir().scale(0.2 + RNG.nextDouble() * 0.4).add(0, 0.12, 0), 0.07f + RNG.nextFloat() * 0.08f, 0xFF2E2622, 40 + RNG.nextInt(20), true);
        }
        if (age == hit) {
            burst = lastCenter;
            flash = 0.55f;
            shake = 0.8f;
            for (int i = 0; i < 240; i++) {
                Spark s = spark(burst, randomDir().scale(0.4 + RNG.nextDouble() * 0.7), 12 + RNG.nextInt(16), i % 3 == 0 ? 0xFFFFFF : 0xFFD60A, 0.08f);
                s.drag = 0.88f;
                s.grav = 0.02f;
            }
        }
    }

    /** A jagged lightning path from a to b. */
    private static void bolt(VertexConsumer vc, PoseStack.Pose pose, Vec3 cam, Vec3 a, Vec3 b, Random r, int segs, double jag, float w, float alpha) {
        Vec3 prev = a;
        Vec3 d = b.subtract(a);
        for (int i = 1; i <= segs; i++) {
            Vec3 p = a.add(d.scale(i / (double) segs));
            if (i < segs) p = p.add(new Vec3(r.nextGaussian(), r.nextGaussian(), r.nextGaussian()).scale(jag));
            FxDraw.line(vc, pose, cam, prev, p, w * 3, FxDraw.argb(0.35f * alpha, 0xFFD60A), FxDraw.argb(0.35f * alpha, 0xFFD60A));
            FxDraw.line(vc, pose, cam, prev, p, w, FxDraw.argb(alpha, 0xFFFFF0), FxDraw.argb(alpha, 0xFFFFF0));
            prev = p;
        }
    }

    /** X-ray: the body flashes black with its skeleton glowing through. */
    static boolean xray(float t) {
        if (round != Round.YELLOW || t < 22 || t >= hit) return false;
        return t > hit - 8 ? ((int) t) % 2 == 0 : ((int) (t / 2)) % 2 == 0;
    }

    private static void drawSkeleton(Fx.Ctx ctx, float t) {
        if (!xray(t)) return;
        Entity e = target(ctx.level());
        if (!(e instanceof net.minecraft.world.entity.LivingEntity le)) return;
        Vec3 cam = ctx.cam();
        Vec3 feet = e.getPosition(ctx.partial());
        float w = e.getBbWidth(), h = e.getBbHeight();
        double yaw = Math.toRadians(Mth.rotLerp(ctx.partial(), le.yBodyRotO, le.yBodyRot));
        Vec3 right = new Vec3(Math.cos(yaw), 0, Math.sin(yaw));
        // drawn just in front of the body, toward the camera, so the dark body does not hide it
        Vec3 front = cam.subtract(feet.add(0, h / 2, 0)).multiply(1, 0, 1).normalize().scale(w * 0.55);
        java.util.function.BiFunction<Double, Double, Vec3> at = (x, y) -> feet.add(front).add(right.scale(x * w)).add(0, y * h, 0);
        ctx.draw(FxDraw.ADD, (pose, vc) -> {
            double[][] bones = {
                    {-0.22, 0.98, 0.22, 0.98}, {0.22, 0.98, 0.22, 0.8}, {0.22, 0.8, -0.22, 0.8}, {-0.22, 0.8, -0.22, 0.98},
                    {0, 0.8, 0, 0.45},
                    {-0.34, 0.72, 0, 0.69}, {0, 0.69, 0.34, 0.72}, {-0.32, 0.65, 0, 0.62}, {0, 0.62, 0.32, 0.65}, {-0.28, 0.58, 0, 0.55}, {0, 0.55, 0.28, 0.58},
                    {-0.28, 0.45, 0.28, 0.45},
                    {-0.18, 0.45, -0.2, 0.02}, {0.18, 0.45, 0.2, 0.02},
                    {-0.42, 0.76, -0.55, 0.4}, {0.42, 0.76, 0.55, 0.4}, {-0.42, 0.76, 0.42, 0.76}};
            for (double[] b : bones) {
                Vec3 a = at.apply(b[0], b[1]), c = at.apply(b[2], b[3]);
                FxDraw.line(vc, pose, cam, a, c, 0.3f, FxDraw.argb(0.4f, 0xFFD60A), FxDraw.argb(0.4f, 0xFFD60A));
                FxDraw.line(vc, pose, cam, a, c, 0.09f, FxDraw.argb(1, 0xFFFFF4), FxDraw.argb(1, 0xFFFFF4));
            }
            FxDraw.dot(vc, pose, cam, at.apply(-0.09, 0.9), 0.07f, FxDraw.argb(1, 0x000000), ctx.basis());
        });
    }

    static void draw(Fx.Ctx ctx, float t) {
        drawSkeleton(ctx, t);
        Vec3 cam = ctx.cam();
        Vec3 c = t < hit ? targetCenter(ctx.level(), ctx.partial()) : burst;
        ctx.draw(FxDraw.ADD, (pose, vc) -> {
            if (t < hit) {
                float r = sphereRadius(t);
                float power = 0.5f + 0.5f * clamp01(t / hit);
                FxDraw.dot(vc, pose, cam, c, r * 1.25f, FxDraw.argb(0.2f * power, 0xFFE860), ctx.basis());
                for (int i = 0; i < 5; i++) {
                    double a = i * 1.3 + t * 0.06 * (i + 1), b = i * 0.7 + t * 0.045 * (i + 2);
                    Vector3f n = new Vector3f((float) (Math.sin(a) * Math.cos(b)), (float) Math.cos(a), (float) (Math.sin(a) * Math.sin(b)));
                    FxDraw.ring(vc, pose, cam, c, n, r, 0.07f, FxDraw.argb(0.55f * power, 0xFFF3A0), 48);
                }
                // arcs crawling over the sphere and striking the target inside, new every two ticks
                Random rr = new Random(seed + (long) (t / 2));
                for (int i = 0; i < 7; i++) {
                    Vec3 d0 = new Vec3(rr.nextGaussian(), rr.nextGaussian(), rr.nextGaussian()).normalize();
                    Vec3 d1 = d0.add(new Vec3(rr.nextGaussian(), rr.nextGaussian(), rr.nextGaussian()).scale(0.8)).normalize();
                    Vec3 prev = c.add(d0.scale(r));
                    for (int k = 1; k <= 6; k++) {
                        Vec3 d = d0.scale(1 - k / 6.0).add(d1.scale(k / 6.0)).normalize();
                        Vec3 p = c.add(d.scale(r * (1 + rr.nextGaussian() * 0.05)));
                        FxDraw.line(vc, pose, cam, prev, p, 0.1f, FxDraw.argb(power, 0xFFFFF0), FxDraw.argb(power, 0xFFFFF0));
                        FxDraw.line(vc, pose, cam, prev, p, 0.35f, FxDraw.argb(0.3f * power, 0xFFD60A), FxDraw.argb(0.3f * power, 0xFFD60A));
                        prev = p;
                    }
                }
                if (t > 8) for (int i = 0; i < 3; i++) {
                    Vec3 d = new Vec3(rr.nextGaussian(), rr.nextGaussian(), rr.nextGaussian()).normalize();
                    bolt(vc, pose, cam, c.add(d.scale(r)), c.add(d.scale(0.2)), rr, 5, 0.18, 0.08f, power);
                }
                if (t > 10 && ((int) t) % 3 != 0) {
                    double a = rr.nextDouble() * Math.PI * 2;
                    Vec3 g = new Vec3(c.x + Math.cos(a) * (1.5 + rr.nextDouble() * 1.5), ground.y + 0.05, c.z + Math.sin(a) * (1.5 + rr.nextDouble() * 1.5));
                    bolt(vc, pose, cam, c.add(0, -r, 0), g, rr, 6, 0.25, 0.09f, 0.8f);
                }
            } else {
                // overload: bolts lash out in every direction, and the shell flies apart
                float tau = t - hit, f = 1 - clamp01(tau / 9f);
                if (f > 0) {
                    Random rr = new Random(seed + 99 + (long) (tau / 2));
                    for (int i = 0; i < 10; i++) {
                        Vec3 d = new Vec3(rr.nextGaussian(), rr.nextGaussian() * 0.6, rr.nextGaussian()).normalize();
                        bolt(vc, pose, cam, c, c.add(d.scale(5 + rr.nextDouble() * 3)), rr, 8, 0.35, 0.1f, f);
                    }
                    FxDraw.dot(vc, pose, cam, c, 3 + 4 * easeOut(tau / 5f), FxDraw.argb(0.35f * f, 0xFFD60A), ctx.basis());
                    for (int i = 0; i < 3; i++)
                        FxDraw.ring(vc, pose, cam, c, new Vector3f((float) Math.sin(i * 2.1), 1, (float) Math.cos(i * 2.1)), 1 + 6 * easeOut(tau / 8f), 0.25f, FxDraw.argb(0.7f * f, 0xFFF3A0), 48);
                }
            }
        });
    }
}
