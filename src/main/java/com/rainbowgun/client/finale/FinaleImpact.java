package com.rainbowgun.client.finale;

import com.rainbowgun.Round;
import com.rainbowgun.client.fx.Fx;
import com.rainbowgun.client.fx.FxDraw;
import com.rainbowgun.effect.FinaleTimeline;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import static com.rainbowgun.client.fx.Easing.*;
import static com.rainbowgun.client.finale.FinaleScene.*;

/** What is drawn from the impact on, and the sparkles that drift around before it. */
final class FinaleImpact {
    private FinaleImpact() {}

    /** Sparkles and dust. */
    static void drawDrift(Fx.Ctx ctx) {
        if (!GLITTER.isEmpty()) ctx.draw(FxDraw.ADD, (pose, vc) -> {
            for (Shard m : GLITTER) {
                float a = Math.min(1, m.life / 12f);
                FxDraw.star(vc, pose, ctx.cam(), m.pos, m.width * 2.2f, m.life * 0.2f, FxDraw.argb(a, m.color), ctx.basis());
            }
        });
        if (!DUST.isEmpty()) ctx.draw(FxDraw.SMOKE, (pose, vc) -> {
            for (Shard d : DUST) {
                float a = 0.3f * Math.min(1, d.life / 14f) * Math.min(1, (d.max - d.life) / 4f);
                FxDraw.sprite(vc, pose, ctx.cam(), d.pos, d.width, d.life * 0.04f, FxDraw.argb(a, d.color), FxDraw.FULL_BRIGHT, ctx.basis());
            }
        });
    }

    static void drawImpact(Fx.Ctx ctx, float tau) {
        Vec3 base = ground.add(0, 0.06, 0);
        Vec3 cam = ctx.cam();
        ctx.draw(FxDraw.ADD, (pose, vc) -> {
            // the wave: seven rainbow rings racing out along the ground, flowers grow behind them
            double front = FinaleTimeline.WAVE_SPEED * tau;
            float wk = clamp01((float) (1 - (front - FinaleTimeline.FLOWER_RADIUS) / 4));
            if (wk > 0) {
                // side by side (no overlap), each a hair higher, lifted off the grass: no flicker
                for (Round r : Round.values()) {
                    int i = r.ordinal();
                    float sr = (float) (front - i * 0.34);
                    if (sr < 0.2f) continue;
                    FxDraw.ring(vc, pose, cam, base.add(0, 0.14 + i * 0.012, 0), new Vector3f(0, 1, 0), sr, 0.17f, FxDraw.argb(0.95f * wk, r.color), 128);
                }
                FxDraw.ring(vc, pose, cam, base.add(0, 0.24, 0), new Vector3f(0, 1, 0), (float) front + 0.34f, 0.17f, FxDraw.argb(0.8f * wk, 0xFFFFFF), 128);
            }
            if (tau < 16) {
                float k = tau / 16f;
                FxDraw.dot(vc, pose, cam, center, 3 + 7 * easeOut(k), FxDraw.argb(1 - k, 0xFFFFFF), ctx.basis());
                FxDraw.disc(vc, pose, cam, base.add(0, 0.1, 0), new Vector3f(0, 1, 0), 2 + 6 * easeOut(k), FxDraw.argb(0.9f * (1 - k), WARM), FxDraw.argb(0, GOLD), 40);
            }
            for (Shard s : SHARDS) {
                float a = (float) s.life / s.max;
                FxDraw.line(vc, pose, cam, s.pos.subtract(s.vel.scale(2.5)), s.pos, s.width, FxDraw.argb(0, s.color), FxDraw.argb(a, s.color));
            }
            // each flower springs up with a little burst of its colour
            for (Sprout sp : SPROUTS) {
                float since = tau - sp.tick;
                if (since < 0 || since > 14) continue;
                float k = since / 14f;
                FxDraw.ring(vc, pose, cam, sp.pos.add(0, 0.03, 0), new Vector3f(0, 1, 0), 0.1f + 0.6f * easeOut(k), 0.1f, FxDraw.argb(1 - k, sp.color), 16);
                FxDraw.dot(vc, pose, cam, sp.pos.add(0, 0.35 + 0.4 * k, 0), 0.55f * (1 - k), FxDraw.argb(1 - k, sp.color), ctx.basis());
                FxDraw.star(vc, pose, cam, sp.pos.add(0, 0.6 + 0.5 * k, 0), 0.5f * (1 - k), since * 0.25f, FxDraw.argb(1 - k, 0xFFFFFF), ctx.basis());
            }
        });
        if (!PETALS.isEmpty()) {
            ctx.draw(FxDraw.PETAL, (pose, vc) -> {
                for (Petal p : PETALS) {
                    float a = Math.min(1, p.life / 10f);
                    FxDraw.sprite(vc, pose, cam, p.pos, p.size, p.rot, FxDraw.argb(a, p.color), FxDraw.FULL_BRIGHT, ctx.basis());
                }
            });
        }
        // lit by the divine light itself, not by the night around it
        int light = FxDraw.FULL_BRIGHT;
        if (!PIECES.isEmpty() && tau < 60) {
            ctx.draw(pieceType, (pose, vc) -> {
                for (Piece pc : PIECES) {
                    if (tau > pc.land + 3) continue;
                    float k = Math.min(1, tau / pc.land);
                    double arcH = 1.8 + pc.from.distanceTo(pc.to) * 0.3;
                    Vec3 pos = lerp(pc.from, pc.to, k).add(0, 4 * arcH * k * (1 - k), 0);
                    float s = pc.size * (tau > pc.land ? Math.max(0, 1 - (tau - pc.land) / 3f) : 1);
                    Quaternionf rot = new Quaternionf().rotateX(pc.spinX * tau).rotateY(pc.spinY * tau);
                    FxDraw.box(vc, pose, cam, pos, rot, s, s, s, pc.u0, pc.v0, pc.u0 + pc.du, pc.v0 + pc.dv, 0xFFFFFFFF, light);
                }
            });
        }
    }
}
