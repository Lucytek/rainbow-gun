package com.rainbowgun.client.fx;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.Random;

import static com.rainbowgun.client.fx.Easing.*;

/** Violet: the void implosion. */
public final class VoidBurst extends Fx {
    private static final int LIFE = 28;
    private final Vec3 c;

    public VoidBurst(Vec3 c) {
        super(-1);
        this.c = c;
    }

    @Override
    public boolean tick(ClientLevel level) {
        return age < LIFE;
    }

    @Override
    public void submit(Ctx ctx) {
        float t = time(ctx);
        if (t < 13) {
            float k = easeIn(t / 12);
            float r = 2.4f * (1 - k) + 0.05f;
            ctx.draw(FxDraw.SMOKE, (pose, vc) -> {
                FxDraw.sprite(vc, pose, ctx.cam(), c, r, t * 0.2f, FxDraw.argb(0.9f, 0x0C0214), FxDraw.FULL_BRIGHT, ctx.basis());
                FxDraw.sprite(vc, pose, ctx.cam(), c, r * 0.7f, -t * 0.3f, FxDraw.argb(0.95f, 0x05000A), FxDraw.FULL_BRIGHT, ctx.basis());
            });
            ctx.draw(FxDraw.ADD, (pose, vc) -> {
                FxDraw.ring(vc, pose, ctx.cam(), c, new Vector3f(ctx.basis().normal()), r * 0.85f, 0.14f, FxDraw.argb(0.9f, 0xBF5AF2), 40);
                Random rr = new Random(99);
                for (int i = 0; i < 26; i++) {
                    Vec3 d = new Vec3(rr.nextGaussian(), rr.nextGaussian(), rr.nextGaussian()).normalize();
                    double out = 3.2 * (1 - k), in = out * 0.55;
                    FxDraw.line(vc, pose, ctx.cam(), c.add(d.scale(out)), c.add(d.scale(in)), 0.06f, FxDraw.argb(0, 0xE3A6FF), FxDraw.argb(0.9f, 0xE3A6FF));
                }
            });
        } else {
            float k = (t - 13) / (LIFE - 13);
            ctx.draw(FxDraw.ADD, (pose, vc) -> {
                FxDraw.dot(vc, pose, ctx.cam(), c, 0.4f + 1.4f * (1 - k), FxDraw.argb(1 - k, 0xF2D0FF), ctx.basis());
                FxDraw.ring(vc, pose, ctx.cam(), c, new Vector3f(ctx.basis().normal()), 0.2f + 2.8f * easeOut(k), 0.2f, FxDraw.argb(1 - k, 0xBF5AF2), 40);
                FxDraw.ring(vc, pose, ctx.cam(), c, new Vector3f(0, 1, 0), 0.2f + 3.6f * easeOut(k), 0.12f, FxDraw.argb((1 - k) * 0.7f, 0x8A3FD1), 40);
            });
        }
    }
}
