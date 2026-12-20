package com.rainbowgun.client.fx;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Red: flames spiralling up around the target. */
public final class FireAura extends Fx {
    private final int duration;

    public FireAura(int entityId, int duration) {
        super(entityId);
        this.duration = duration;
    }

    @Override
    public boolean tick(ClientLevel level) {
        Entity e = entity(level);
        return e != null && e.isAlive() && age < duration;
    }

    @Override
    public void submit(Ctx ctx) {
        Entity e = entity(ctx.level());
        if (e == null) return;
        float t = time(ctx);
        Vec3 base = e.getPosition(ctx.partial());
        float h = e.getBbHeight(), w = e.getBbWidth();
        float fade = Math.min(1, t / 4) * Math.min(1, (duration - t) / 15f);
        if (fade <= 0) return;
        ctx.draw(FxDraw.ADD, (pose, vc) -> {
            for (int k = 0; k < 3; k++) {
                List<Vec3> pts = new ArrayList<>();
                int n = 14;
                float[] wd = new float[n + 1];
                int[] col = new int[n + 1];
                for (int i = 0; i <= n; i++) {
                    float y = (float) i / n;
                    double a = k * Math.PI * 2 / 3 + y * 3.2 - t * 0.38;
                    double r = w * 0.58 * (1 - 0.45 * y) + 0.06;
                    pts.add(base.add(Math.cos(a) * r, y * h * 1.1, Math.sin(a) * r));
                    float flick = 0.75f + 0.25f * (float) Math.sin(t * 2.1 + i + k * 2);
                    wd[i] = (0.42f - 0.34f * y) * flick;
                    col[i] = FxDraw.argb(fade * (1 - y * 0.6f) * 0.85f, FxDraw.lerpRgb(0xFF3B30, 0xFFD60A, y));
                }
                FxDraw.path(vc, pose, ctx.cam(), pts, wd, col);
            }
            for (int i = 0; i < 16; i++) {
                float ph = (t * 0.045f + i / 16f) % 1f;
                double a = i * 2.4 + ph * 4;
                double r = w * 0.45 + 0.1 * Math.sin(i);
                Vec3 p = base.add(Math.cos(a) * r, ph * h * 1.5, Math.sin(a) * r);
                FxDraw.dot(vc, pose, ctx.cam(), p, 0.06f, FxDraw.argb(fade * (1 - ph), i % 2 == 0 ? 0xFFB020 : 0xFF5A1A), ctx.basis());
            }
            FxDraw.dot(vc, pose, ctx.cam(), base.add(0, h * 0.45, 0), w * 0.9f + 0.3f, FxDraw.argb(fade * 0.18f, 0xFF6A1A), ctx.basis());
        });
    }
}
