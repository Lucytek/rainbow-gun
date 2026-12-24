package com.rainbowgun.client.fx;

import com.rainbowgun.Round;
import com.rainbowgun.client.fx.trail.ShotPath;
import com.rainbowgun.client.fx.trail.Trail;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;

import java.util.List;

import static com.rainbowgun.client.fx.Easing.*;

/**
 * One shot: the round that races to the target, the {@link Trail} it leaves in the style of its power, then the
 * impact. Everything here is drawn by hand; no vanilla particles.
 */
public final class ShotFx extends Fx {
    private static final float TRAVEL = ShotPath.TRAVEL, IMPACT_LIFE = 14;
    private static final int BRASS = 0xD9A441;
    private static final int SPLINTERS = 18;

    private final ShotPath path;
    private final Trail trail;
    private final Round round;
    private final boolean hit;
    /** Just before the surface, or the wall would cut the flash. */
    private final Vec3 impact;

    public ShotFx(int shooterId, Vec3 muzzle, Vec3 target, Round round, boolean hit) {
        super(-1);
        this.path = ShotPath.between(visibleMuzzle(shooterId, muzzle), target, (long) (Math.random() * Long.MAX_VALUE));
        this.trail = Trail.of(round, path);
        this.round = round;
        this.hit = hit;
        this.impact = target.subtract(path.dir().scale(0.2));
    }

    /** Our own shot starts at the first-person muzzle on screen. */
    private static Vec3 visibleMuzzle(int shooterId, Vec3 muzzle) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.player.getId() != shooterId || !mc.options.getCameraType().isFirstPerson()) return muzzle;
        Vec3 look = mc.player.getViewVector(1f);
        Vec3 right = look.cross(new Vec3(0, 1, 0)).normalize();
        Vec3 up = right.cross(look).normalize();
        // the hand is always drawn with a 70 degree view, the world with the one in the options
        double wide = Math.tan(Math.toRadians(mc.options.fov().get() / 2.0)) / Math.tan(Math.toRadians(35));
        return mc.player.getEyePosition(1f).add(look.scale(1.15)).add(right.scale(0.55 * wide)).add(up.scale(-0.27 * wide));
    }

    @Override
    public boolean tick(ClientLevel level) {
        return age < TRAVEL + Trail.LIFE;
    }

    @Override
    public void submit(Ctx ctx) {
        float t = time(ctx);
        trail.submit(ctx, t);
        ctx.draw(FxDraw.OPAQUE, (pose, vc) -> {
            Canvas c = new Canvas(vc, pose, ctx.cam(), FxDraw.FULL_BRIGHT);
            if (t < TRAVEL) bullet(c, t);
            else impactSolids(c, t - TRAVEL);
        });
        ctx.draw(Glow.TYPE, (pose, vc) -> {
            Canvas c = new Canvas(vc, pose, ctx.cam(), FxDraw.FULL_BRIGHT);
            if (t < TRAVEL) bulletGlow(c, t);
            else impactGlow(c, t - TRAVEL);
        });
    }

    /** Brass case end, tip in the colour of the round, spinning as it flies. */
    private void bullet(Canvas c, float t) {
        int tip = round.color, light = FxDraw.lerpRgb(tip, 0xFFFFFF, 0.5f);
        int[] colors = {BRASS, BRASS, BRASS, BRASS, tip, tip, light, 0xFFFFFF};
        double s = path.head(t);
        float girth = path.girth(s);
        Solid.centered(c, path.at(s), path.dir(), 0.5f * girth, 0.5f * girth, t * 2, Solid.BULLET, colors, 10);
    }

    private void bulletGlow(Canvas c, float t) {
        double s = path.head(t);
        float girth = path.girth(s);
        Glow.ball(c, path.at(s), 0.55f * girth, FxDraw.argb(0.9f, FxDraw.lerpRgb(round.color, 0xFFFFFF, 0.4f)));
        List<Vec3> wake = List.of(path.at(Math.max(0, s - 2.4)), path.at(Math.max(0, s - 1)), path.at(s));
        Glow.tube(c, wake, new float[]{0, 0.09f * girth, 0.16f * girth},
                new int[]{FxDraw.argb(0, round.color), FxDraw.argb(0.6f, round.color), 0xFFFFFFFF}, 10);
    }

    /** A shock ring and splinters of the round's colour, thrown back from the target. */
    private void impactSolids(Canvas c, float age) {
        float k = age / IMPACT_LIFE;
        if (k >= 1) return;
        float size = hit ? 1 : 0.65f;
        int light = FxDraw.lerpRgb(round.color, 0xFFFFFF, 0.6f);
        float wave = age / 7;
        if (wave < 1) Solid.torus(c, impact, path.dir(), size * (0.1f + 0.85f * easeOut(wave)), 0.05f * size * (1 - wave), light, round.color, 30);
        int dark = FxDraw.lerpRgb(round.color, 0x000000, 0.35f);
        for (int i = 0; i < SPLINTERS; i++) {
            Vec3 way = path.out(i * 2.4 + path.random(i, 90)).add(path.dir().scale(-0.2 - 0.9 * path.random(i, 91))).normalize();
            Vec3 p = impact.add(way.scale(size * (0.1 + (0.6 + 0.9 * path.random(i, 92)) * easeOut(k)))).add(0, -0.9 * k * k, 0);
            float length = size * (1 - k) * (0.12f + 0.16f * path.random(i, 93));
            Solid.centered(c, p, way.add(path.out(age * 0.4 + i).scale(k)), length, length * 0.7f, age * 0.6 + i, Solid.GEM, new int[]{dark, round.color, light}, 4);
        }
    }

    private void impactGlow(Canvas c, float age) {
        float k = age / 8;
        if (k >= 1) return;
        float size = (hit ? 2.2f : 1.4f) * (0.5f + 0.7f * easeOut(k)), left = (1 - k) * (1 - k);
        Glow.ball(c, impact, size, FxDraw.argb(0.8f * left, round.color));
        Glow.ball(c, impact, size * 0.5f, FxDraw.argb(left, 0xFFFFFF));
    }
}
