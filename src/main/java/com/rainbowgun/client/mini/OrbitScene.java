package com.rainbowgun.client.mini;

import com.rainbowgun.client.fx.Fx;
import com.rainbowgun.client.fx.FxDraw;
import com.rainbowgun.effect.FinaleTimeline;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

import static com.rainbowgun.client.fx.Easing.*;
import static com.rainbowgun.client.mini.MiniParticles.*;
import static com.rainbowgun.client.mini.MiniScene.*;

/** Indigo: spirals around a point of light and is crushed into it. */
final class OrbitScene {
    private OrbitScene() {}

    static Vec3 orbitPoint() {
        return ground.add(0, FinaleTimeline.orbitHeight(height), 0);
    }

    static void tick() {
        Vec3 l = orbitPoint();
        if (age <= hit) {
            TRAIL.add(lastCenter);
            if (TRAIL.size() > 14) TRAIL.remove(0);
            float f = age / (float) hit;
            for (int i = 0; i < 2 + (int) (3 * f); i++) {
                Vec3 d = randomDir().multiply(1, 0.4, 1).normalize();
                Spark m = new Spark();
                m.pos = l.add(d.scale(4.5 + RNG.nextDouble() * 2.5));
                m.vel = d.cross(new Vec3(0, 1, 0)).scale(0.18);
                m.max = m.life = 40;
                m.color = RNG.nextInt(3) == 0 ? 0xB8B0FF : RNG.nextBoolean() ? 0x5856D6 : 0x7C74FF;
                m.width = 0.07f;
                MOTES.add(m);
            }
        }
        for (Spark m : MOTES) {
            Vec3 to = l.subtract(m.pos);
            double d = to.length();
            m.vel = m.vel.scale(0.94).add(to.scale(0.035 / Math.max(0.5, d) * 2)).add(to.cross(new Vec3(0, 1, 0)).normalize().scale(0.012));
            m.pos = m.pos.add(m.vel);
            m.life--;
            if (d < 0.3) m.life = 0;
        }
        MOTES.removeIf(m -> m.life <= 0);
        if (age > hit - 8 && age < hit) shake = Math.max(shake, 0.1f);
        if (age == hit) {
            flash = 0.5f;
            shake = 0.9f;
            burst = l;
            for (int i = 0; i < 220; i++) {
                Vec3 d = randomDir();
                Spark s = spark(l, d.multiply(1, 0.35, 1).scale(0.6 + RNG.nextDouble() * 0.7), 12 + RNG.nextInt(16), RNG.nextInt(3) == 0 ? 0xB8B0FF : 0x5856D6, 0.09f);
                s.drag = 0.87f;
            }
        }
    }

    static void draw(Fx.Ctx ctx, float t) {
        Vec3 cam = ctx.cam();
        Vec3 l = orbitPoint();
        float f = clamp01(t / hit);
        ctx.draw(FxDraw.ADD, (pose, vc) -> {
            if (t < hit + 10) {
                float core = t < hit ? easeOut(t / 6f) * (0.6f + 0.5f * f) : 1 - clamp01((t - hit) / 10f);
                FxDraw.dot(vc, pose, cam, l, 3.2f * core, FxDraw.argb(0.35f, 0x5856D6), ctx.basis());
                FxDraw.dot(vc, pose, cam, l, 1.2f * core, FxDraw.argb(0.6f, 0x7C74FF), ctx.basis());
                FxDraw.dot(vc, pose, cam, l, 0.4f * core, FxDraw.argb(0.9f, 0xE0DCFF), ctx.basis());
                FxDraw.star(vc, pose, cam, l, 2.2f * core, t * 0.08f, FxDraw.argb(0.55f, 0x9A8CFF), ctx.basis());
            }
            if (t < hit) {
                // the pull: rings closing in on the point, faster and faster
                for (int i = 0; i < 3; i++) {
                    float ph = (float) ((t * (0.05 + 0.08 * f) + i / 3.0) % 1.0);
                    float rad = 4.5f * (1 - ph);
                    Vector3f n = new Vector3f((float) Math.sin(i * 1.7), 2.2f, (float) Math.cos(i * 1.7));
                    FxDraw.ring(vc, pose, cam, l, n, rad, 0.12f, FxDraw.argb(0.5f * ph, 0x7C74FF), 48);
                }
                if (TRAIL.size() > 1) {
                    List<Vec3> pts = new ArrayList<>(TRAIL);
                    pts.add(targetCenter(ctx.level(), ctx.partial()));
                    float[] w = new float[pts.size()];
                    int[] c = new int[pts.size()];
                    for (int i = 0; i < pts.size(); i++) {
                        float k = i / (float) (pts.size() - 1);
                        w[i] = 0.9f * k;
                        c[i] = FxDraw.argb(0.5f * k, FxDraw.lerpRgb(0x5856D6, 0xBF5AF2, k));
                    }
                    FxDraw.path(vc, pose, cam, pts, w, c);
                }
                for (Spark m : MOTES) {
                    float a = Math.min(1, m.life / 8f);
                    FxDraw.line(vc, pose, cam, m.pos, m.pos.subtract(m.vel.scale(1.2)), m.width, FxDraw.argb(0.7f * a, m.color), FxDraw.argb(0, m.color));
                }
            } else {
                float tau = t - hit, rf = 1 - clamp01(tau / 12f);
                if (rf > 0) {
                    FxDraw.ring(vc, pose, cam, l, new Vector3f(0, 1, 0), 0.3f + 9 * easeOut(tau / 12f), 0.5f, FxDraw.argb(0.8f * rf, 0xB8B0FF), 64);
                    FxDraw.ring(vc, pose, cam, l, new Vector3f(0.2f, 1, 0.1f), 0.2f + 6 * easeOut(tau / 10f), 0.3f, FxDraw.argb(0.6f * rf, 0x5856D6), 64);
                }
            }
        });
    }
}
