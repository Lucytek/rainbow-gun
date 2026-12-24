package com.rainbowgun.client.fx;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import static com.rainbowgun.client.fx.Easing.*;

/** Indigo: the gravity field holding the target up. */
public final class Lift extends Fx {
    private final Vec3 ground;
    private final int duration;
    private int endAge = -1;

    public Lift(int entityId, Vec3 ground, int duration) {
        super(entityId);
        this.ground = ground;
        this.duration = duration;
    }

    @Override
    public void end(ClientLevel level) {
        if (endAge < 0) endAge = age;
    }

    @Override
    public boolean tick(ClientLevel level) {
        if (endAge < 0 && (age >= duration || entity(level) == null)) endAge = age;
        return endAge < 0 || age - endAge < 12;
    }

    @Override
    public void submit(Ctx ctx) {
        Entity e = entity(ctx.level());
        if (e == null) return;
        float t = time(ctx);
        float fade = Math.min(1, t / 8) * (endAge < 0 ? 1 : clamp01(1 - (t - endAge) / 12f));
        Vec3 feet = e.getPosition(ctx.partial());
        float w = e.getBbWidth(), h = e.getBbHeight();
        Vec3 g = new Vec3(feet.x, ground.y + 0.02, feet.z);
        ctx.draw(FxDraw.ADD, (pose, vc) -> {
            double span = Math.max(0.2, feet.y - g.y);
            FxDraw.column(vc, pose, ctx.cam(), g, feet.add(0, h * 0.5, 0), w * 0.65f, FxDraw.argb(0.22f * fade, 0x5856D6), FxDraw.argb(0, 0x5856D6), 16);
            FxDraw.column(vc, pose, ctx.cam(), g, feet, 0.12f, FxDraw.argb(0.5f * fade, 0xB0AEFF), FxDraw.argb(0.1f * fade, 0xB0AEFF), 8);
            for (int i = 0; i < 3; i++) {
                float ph = (t * 0.035f + i / 3f) % 1f;
                FxDraw.ring(vc, pose, ctx.cam(), g.add(0, ph * span, 0), new Vector3f(0, 1, 0), w * 0.8f + 0.35f * (1 - ph), 0.09f,
                        FxDraw.argb(fade * (1 - ph), 0x8F8BFF), 32);
            }
            for (int i = 0; i < 2; i++) {
                double a = t * 0.07 + i * Math.PI;
                Vector3f n = new Vector3f((float) Math.cos(a) * 0.6f, 1, (float) Math.sin(a) * 0.6f);
                FxDraw.ring(vc, pose, ctx.cam(), feet.add(0, h * 0.5, 0), n, w * 0.75f + 0.3f, 0.06f, FxDraw.argb(0.8f * fade, i == 0 ? 0x5856D6 : 0xBF5AF2), 36);
            }
            for (int i = 0; i < 18; i++) {
                float ph = (t * 0.03f + i / 18f) % 1f;
                double a = i * 2.1 + ph * 6;
                Vec3 p = g.add(Math.cos(a) * w * 0.7, ph * (span + h), Math.sin(a) * w * 0.7);
                FxDraw.dot(vc, pose, ctx.cam(), p, 0.05f, FxDraw.argb(fade * (1 - ph), 0xCFCBFF), ctx.basis());
            }
        });
    }
}
