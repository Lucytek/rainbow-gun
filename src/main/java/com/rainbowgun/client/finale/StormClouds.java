package com.rainbowgun.client.finale;

import com.rainbowgun.client.fx.Fx;
import com.rainbowgun.client.fx.FxDraw;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.List;

import static com.rainbowgun.client.fx.Easing.*;
import static com.rainbowgun.client.finale.FinaleScene.*;

final class StormClouds {
    private StormClouds() {}

    /** The storm clouds, the tear above the target, the golden light behind it and the soft shafts below. */
    static void draw(Fx.Ctx ctx, float t) {
        float fade = impactAge < 0 ? 1 : 1 - ease((t - impactAge - 18) / 30f);
        if (fade <= 0 || PUFFS.isEmpty()) return;
        Vec3 cam = ctx.cam();
        double hole = holeRadius(t);
        float open = clamp01((t - 12) / 10f);
        float flash = lightning(t);
        ctx.draw(FxDraw.OPAQUE, (pose, vc) -> {
            for (Puff pf : PUFFS) {
                float in = clamp01((t - pf.delay) / 5f);
                if (in <= 0) continue;
                // puffs inside the tear are pushed out to its edge, as if the clouds part
                double half = Math.max(pf.hx, pf.hz);
                double d = Math.max(pf.d0, hole + half * 0.7);
                if (d > 95) continue;
                double x = Math.cos(pf.ang) * d, z = Math.sin(pf.ang) * d;
                Vec3 c = ground.add(x, pf.y + (1 - in) * 6, z);
                float edge = (float) clamp01(1 - (float) ((d - half * 0.5 - hole) / 4)) * open * 0.8f;
                int base = FxDraw.lerpRgb(0x3C3E48, 0x9AA2BC, flash * (0.6f + 0.4f * (float) Math.sin(pf.ang * 3 + pf.d0)));
                base = FxDraw.lerpRgb(base, 0xFFD88C, edge * 0.85f);
                // opaque: they roll in by growing and clear away by shrinking
                float s = (0.15f + 0.85f * easeOut(in)) * fade;
                if (s < 0.03f) continue;
                int a = 255;
                int top = a << 24 | FxDraw.lerpRgb(base, 0xFFFFFF, 0.08f) & 0xFFFFFF;
                int sideC = a << 24 | scale(base, pf.shade * 0.9f);
                int bottom = a << 24 | scale(base, pf.shade * 0.72f);
                FxDraw.shadedBox(vc, pose, cam, c, pf.hx * s, pf.hy * s, pf.hz * s, top, sideC, bottom, FxDraw.FULL_BRIGHT);
            }
        });
        if (open <= 0) return;
        float k = open * fade;
        Vec3 sky = ground.add(0, CLOUD_Y + 14, 0);
        ctx.draw(FxDraw.ADD, (pose, vc) -> {
            // no visible source: only a faint warm haze behind the tear, wider than it, so it has no edge
            FxDraw.disc(vc, pose, cam, sky, new Vector3f(0, 1, 0), (float) hole + 16, FxDraw.argb(0.3f * k, WARM), FxDraw.argb(0, GOLD), 48);
            // soft shafts of light falling from the tear onto the ground
            for (Ray ray : RAYS) {
                double a = ray.angle + t * 0.004 + Math.sin(t * 0.03 + ray.phase) * 0.06;
                Vec3 top = ground.add(Math.cos(a) * hole * 0.6, CLOUD_Y, Math.sin(a) * hole * 0.6);
                Vec3 bot = ground.add(Math.cos(a) * ray.groundR, 0.3, Math.sin(a) * ray.groundR);
                float grow = easeOut((t - 14 - (float) ray.phase * 0.4f) / 16f);
                if (grow <= 0) continue;
                Vec3 b = lerp(top, bot, grow);
                float flick = 0.8f + 0.2f * (float) Math.sin(t * 0.09 + ray.phase * 2);
                FxDraw.path(vc, pose, cam, List.of(top, lerp(top, b, 0.5), b), new float[]{ray.width, ray.width * 1.3f, ray.width * 1.7f},
                        new int[]{FxDraw.argb(ray.alpha * k * flick, WARM), FxDraw.argb(ray.alpha * 0.7f * k * flick, GOLD), FxDraw.argb(0, GOLD)});
            }
            // the light gathering on the ground round the target
            float ck = ease((t - 20) / 16f) * k;
            if (ck > 0 && impactAge < 0) {
                FxDraw.disc(vc, pose, cam, ground.add(0, 0.12, 0), new Vector3f(0, 1, 0), 4.5f, FxDraw.argb(0.35f * ck, WARM), FxDraw.argb(0, GOLD), 40);
                FxDraw.ring(vc, pose, cam, ground.add(0, 0.18, 0), new Vector3f(0, 1, 0), 3.6f + 0.15f * (float) Math.sin(t * 0.25), 0.25f, FxDraw.argb(0.8f * ck, WARM), 64);
            }
        });
    }

    private static int scale(int rgb, float k) {
        int r = Math.min(255, (int) ((rgb >> 16 & 255) * k)), g = Math.min(255, (int) ((rgb >> 8 & 255) * k)), b = Math.min(255, (int) ((rgb & 255) * k));
        return r << 16 | g << 8 | b;
    }
}
