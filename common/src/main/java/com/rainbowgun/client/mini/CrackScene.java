package com.rainbowgun.client.mini;

import com.rainbowgun.client.fx.Fx;
import com.rainbowgun.client.fx.FxDraw;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static com.rainbowgun.client.fx.Easing.*;
import static com.rainbowgun.client.mini.MiniParticles.*;
import static com.rainbowgun.client.mini.MiniScene.*;

/** Violet: a crack opens in the air, the target breaks apart and its pieces are sucked in one by one. */
final class CrackScene {
    /** The body starts to break. */
    private static final int BREAK = 10;

    private CrackScene() {}

    static Vec3 crackCenter() {
        return center.subtract(side.scale(Math.max(1.9, width * 0.5 + 1.4))).add(0, 0.25, 0);
    }

    private static float crackLength() {
        return Math.max(2.6f, height * 1.2f);
    }

    private static float crackOpen(float t) {
        float w = 0.55f * easeOut(t / 10f) * (1 + 0.12f * (float) Math.sin(t * 0.8));
        if (t > hit) w *= 1 + 0.5f * (1 - clamp01((t - hit) / 4f));
        if (t > hit + 3) w *= 1 - ease((t - hit - 3) / 10f);
        return w;
    }

    static void tick(ClientLevel level, @Nullable Entity e) {
        Vec3 k = crackCenter();
        if (age == BREAK && e != null) BodyChunks.shatter(e, k, side.scale(-1), crackLength() * 0.3, BREAK, hit);
        if (age >= BREAK && age < hit && e != null) {
            AABB box = e.getBoundingBox();
            float f = (age - 10) / (float) (hit - 10);
            for (int i = 0; i < 3 + (int) (5 * f); i++) {
                Spark m = new Spark();
                m.pos = new Vec3(Mth.lerp(RNG.nextDouble(), box.minX, box.maxX), Mth.lerp(RNG.nextDouble(), box.minY, box.maxY), Mth.lerp(RNG.nextDouble(), box.minZ, box.maxZ));
                m.vel = randomDir().scale(0.03);
                m.max = m.life = 40;
                m.color = RNG.nextInt(3) == 0 ? 0xE0A8FF : 0xBF5AF2;
                m.width = 0.05f + RNG.nextFloat() * 0.06f;
                m.bit = RNG.nextInt(3) != 0;
                m.u0 = RNG.nextFloat() * 0.85f;
                m.v0 = RNG.nextFloat() * 0.6f;
                MOTES.add(m);
            }
        }
        float len = crackLength();
        for (Spark m : MOTES) {
            Vec3 aim = k.add(0, Mth.clamp(m.pos.y - k.y, -len * 0.35, len * 0.35), 0);
            Vec3 to = aim.subtract(m.pos);
            double d = to.length();
            double swirl = 0.015 * Math.min(1, d / 1.5);
            m.vel = m.vel.scale(0.9).add(to.normalize().scale(0.07)).add(to.cross(new Vec3(0, 1, 0)).normalize().scale(swirl));
            m.pos = m.pos.add(m.vel);
            m.life--;
            if (d < 0.55 || age > hit + 12) m.life = 0;
        }
        MOTES.removeIf(m -> m.life <= 0);
        if (age == hit) {
            shake = 0.5f;
            flash = 0.2f;
            for (int i = 0; i < 30; i++) {
                Spark m = new Spark();
                // the last pieces are in: a puff of crumbs at the mouth of the crack
                m.pos = k.add(randomDir().scale(0.7 + RNG.nextDouble() * 0.6));
                m.vel = randomDir().scale(0.1);
                m.max = m.life = 30;
                m.color = RNG.nextBoolean() ? 0xBF5AF2 : 0xE0A8FF;
                m.width = 0.06f;
                m.bit = RNG.nextBoolean();
                m.u0 = RNG.nextFloat() * 0.85f;
                m.v0 = RNG.nextFloat() * 0.6f;
                MOTES.add(m);
            }
        }
        if (age == hit + 13) {
            for (int i = 0; i < 40; i++) {
                Spark s = spark(k.add(0, (RNG.nextDouble() - 0.5) * len, 0), perp.scale(RNG.nextGaussian() * 0.15).add(side.scale(RNG.nextGaussian() * 0.1)), 8 + RNG.nextInt(8), 0xE0A8FF, 0.06f);
                s.drag = 0.85f;
            }
        }
    }

    static void draw(Fx.Ctx ctx, float t) {
        Vec3 cam = ctx.cam();
        Vec3 k = crackCenter();
        float len = crackLength();
        float w = crackOpen(t);
        int n = 12;
        Random jr = new Random(seed);
        Vec3[] spine = new Vec3[n + 1];
        float[] env = new float[n + 1];
        for (int i = 0; i <= n; i++) {
            float s = i / (float) n;
            spine[i] = k.add(0, (s - 0.5) * len, 0).add(perp.scale((jr.nextDouble() - 0.5) * 0.45 + (s - 0.5) * 0.3));
            env[i] = (float) Math.pow(Math.sin(Math.PI * s), 0.7) * (0.75f + 0.5f * jr.nextFloat());
        }
        if (w > 0.005f) {
            ctx.draw(FxDraw.OPAQUE, (pose, vc) -> {
                for (int i = 0; i < n; i++) {
                    Vec3 l0 = spine[i].subtract(perp.scale(w * env[i])), r0 = spine[i].add(perp.scale(w * env[i]));
                    Vec3 l1 = spine[i + 1].subtract(perp.scale(w * env[i + 1])), r1 = spine[i + 1].add(perp.scale(w * env[i + 1]));
                    FxDraw.colorQuad(vc, pose, cam, l0, l1, r1, r0, 0xFF0A0012, 0xFF0A0012, 0xFF0A0012, 0xFF0A0012, FxDraw.FULL_BRIGHT, side);
                }
            });
        }
        ctx.draw(FxDraw.ADD, (pose, vc) -> {
            if (w > 0.005f) {
                for (int s = -1; s <= 1; s += 2) {
                    List<Vec3> edge = new ArrayList<>();
                    float[] wd = new float[n + 1], glow = new float[n + 1];
                    int[] c = new int[n + 1], cg = new int[n + 1];
                    for (int i = 0; i <= n; i++) {
                        edge.add(spine[i].add(perp.scale(s * w * env[i])).add(side.scale(0.02)));
                        wd[i] = 0.16f;
                        glow[i] = 0.9f;
                        c[i] = FxDraw.argb(1, 0xF0D0FF);
                        cg[i] = FxDraw.argb(0.4f, 0xBF5AF2);
                    }
                    FxDraw.path(vc, pose, cam, edge, glow, cg);
                    FxDraw.path(vc, pose, cam, edge, wd, c);
                }
                FxDraw.dot(vc, pose, cam, k, len * 0.6f, FxDraw.argb(0.18f, 0xBF5AF2), ctx.basis());
            }
            if (t >= hit + 12 && t < hit + 18) {
                float f = 1 - (t - hit - 12) / 6f;
                FxDraw.line(vc, pose, cam, spine[0], spine[n], 0.25f, FxDraw.argb(f, 0xFFFFFF), FxDraw.argb(f, 0xFFFFFF));
                FxDraw.ring(vc, pose, cam, k, new Vector3f((float) side.x, 0, (float) side.z), 0.3f + 2.5f * (1 - f), 0.15f, FxDraw.argb(0.8f * f, 0xE0A8FF), 40);
            }
            // wisps streaming off the body into the crack
            if (t >= 10 && t < hit) {
                Vec3 from = targetCenter(ctx.level(), ctx.partial());
                for (int i = 0; i < 3; i++) {
                    List<Vec3> pts = new ArrayList<>();
                    float[] wd = new float[9];
                    int[] c = new int[9];
                    for (int j = 0; j <= 8; j++) {
                        float s = j / 8f;
                        Vec3 p = from.add(k.subtract(from).scale(s)).add(perp.scale(Math.sin(s * Math.PI) * (i - 1) * 0.9)).add(0, Math.sin(s * 6 + t * 0.4 + i) * 0.2, 0);
                        pts.add(p);
                        wd[j] = 0.35f * (1 - s * 0.6f);
                        c[j] = FxDraw.argb(0.25f * (float) Math.sin(s * Math.PI), 0xBF5AF2);
                    }
                    FxDraw.path(vc, pose, cam, pts, wd, c);
                }
            }
            for (Spark m : MOTES) {
                float a = Math.min(1, m.life / 6f);
                FxDraw.dot(vc, pose, cam, m.pos, m.width * 2.6f, FxDraw.argb(0.7f * a, m.color), ctx.basis());
            }
        });
        BodyChunks.draw(ctx, t);
        // the crumbs of the body: little cubes of its own skin, sucked toward the crack
        int light = FxDraw.light(ctx.level(), center, 10);
        ctx.draw(pieceType, (pose, vc) -> {
            for (Spark m : MOTES) if (m.bit) {
                float s = m.width * 1.1f * Math.min(1, m.life / 6f);
                org.joml.Quaternionf q = new org.joml.Quaternionf().rotateXYZ(m.life * 0.3f, m.life * 0.2f, 0);
                FxDraw.box(vc, pose, cam, m.pos, q, s, s, s, m.u0, m.v0, m.u0 + 0.1f, m.v0 + 0.1f, 0xFFD8B8F0, light);
            }
        });
    }
}
