package com.rainbowgun.client.fx;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.Random;

import static com.rainbowgun.client.fx.Easing.*;

/** Orange: the concussive blast. */
public final class Blast extends Fx {
    private static final int LIFE = 36;
    private final Vec3 c;
    private final Vec3[] dirs = new Vec3[40];
    private final long seed = (long) (Math.random() * 1e9);

    public Blast(Vec3 center) {
        super(-1);
        this.c = center;
        Random r = new Random(seed);
        for (int i = 0; i < dirs.length; i++) dirs[i] = new Vec3(r.nextGaussian(), Math.abs(r.nextGaussian()) * 0.8 + 0.1, r.nextGaussian()).normalize();
    }

    @Override
    public boolean tick(ClientLevel level) {
        return age < LIFE;
    }

    @Override
    public void submit(Ctx ctx) {
        float t = time(ctx);
        ctx.draw(FxDraw.SMOKE, (pose, vc) -> {
            for (int i = 0; i < 12; i++) {
                Vec3 d = dirs[i];
                float k = easeOut(t / 22);
                Vec3 p = c.add(d.scale(0.4 + 1.3 * k)).add(0, t * 0.025, 0);
                float a = 0.7f * clamp01(1 - t / LIFE) * clamp01(t / 2);
                FxDraw.sprite(vc, pose, ctx.cam(), p, 0.5f + 0.06f * t, i + t * 0.05f, FxDraw.argb(a, i % 3 == 0 ? 0x5A4436 : 0x3A302B), FxDraw.FULL_BRIGHT, ctx.basis());
            }
        });
        ctx.draw(FxDraw.ADD, (pose, vc) -> {
            if (t < 12) {
                float k = easeOut(t / 10);
                float a = clamp01(1 - (t - 3) / 9);
                FxDraw.dot(vc, pose, ctx.cam(), c, 0.5f + 2.6f * k, FxDraw.argb(a * 0.8f, 0xFF7A1A), ctx.basis());
                FxDraw.dot(vc, pose, ctx.cam(), c, 0.3f + 1.4f * k, FxDraw.argb(a, 0xFFE0A0), ctx.basis());
            }
            if (t < 16) {
                float k = easeOut(t / 14);
                FxDraw.ring(vc, pose, ctx.cam(), c.add(0, -0.55, 0), new Vector3f(0, 1, 0), 0.4f + 4.8f * k, 0.35f, FxDraw.argb((1 - k) * 0.9f, 0xFFB060), 40);
                FxDraw.ring(vc, pose, ctx.cam(), c, new Vector3f(ctx.basis().normal()), 0.3f + 3.2f * k, 0.18f, FxDraw.argb((1 - k) * 0.6f, 0xFFFFFF), 32);
            }
            for (int i = 0; i < dirs.length; i++) {
                float life = 14 + (i % 7) * 2;
                if (t > life) continue;
                Vec3 d = dirs[i];
                double dist = 3.4 * (1 - Math.exp(-t * 0.22));
                Vec3 p = c.add(d.scale(dist)).add(0, -0.012 * t * t, 0);
                Vec3 tail = c.add(d.scale(dist * 0.78)).add(0, -0.012 * t * t * 0.8, 0);
                float a = 1 - t / life;
                FxDraw.line(vc, pose, ctx.cam(), tail, p, 0.07f, FxDraw.argb(0, 0xFF8A1F), FxDraw.argb(a, 0xFFE6B0));
            }
        });
    }
}
