package com.rainbowgun.client.fx.trail;

import com.rainbowgun.Round;
import com.rainbowgun.client.fx.Canvas;
import com.rainbowgun.client.fx.Easing;
import com.rainbowgun.client.fx.Fx;
import com.rainbowgun.client.fx.FxDraw;
import com.rainbowgun.client.fx.Glow;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.List;

/**
 * What a round leaves behind it in the air, in the style of its power. Every piece is a 3D shape whose place and
 * size depend only on the time, so a trail has no state of its own.
 */
public abstract class Trail {
    /** Ticks until the last piece is gone. */
    public static final int LIFE = 26;

    protected final ShotPath path;

    protected Trail(ShotPath path) {
        this.path = path;
    }

    public static Trail of(Round round, ShotPath path) {
        return switch (round) {
            case RED -> new FlameTrail(path);
            case ORANGE -> new SmokeTrail(path);
            case YELLOW -> new LightningTrail(path);
            case GREEN -> new VineTrail(path);
            case BLUE -> new FrostTrail(path);
            case INDIGO -> new GravityTrail(path);
            case VIOLET -> new VoidTrail(path);
        };
    }

    /** The solid pieces, drawn with {@link FxDraw#OPAQUE}. */
    protected abstract void solids(Canvas c, float t);

    /** The light around them, drawn with {@link Glow#TYPE}. */
    protected abstract void glows(Canvas c, float t);

    public void submit(Fx.Ctx ctx, float t) {
        int light = shines() ? FxDraw.FULL_BRIGHT : FxDraw.light(ctx.level(), path.at(path.length() / 2), 10);
        ctx.draw(FxDraw.OPAQUE, (pose, vc) -> solids(new Canvas(vc, pose, ctx.cam(), light), t));
        ctx.draw(Glow.TYPE, (pose, vc) -> glows(new Canvas(vc, pose, ctx.cam(), light), t));
    }

    /** Whether the pieces give light themselves instead of taking the light of the place. */
    protected boolean shines() {
        return true;
    }

    /** Streak of light along the path that dies out {@code life} ticks after the round has passed. */
    protected void streak(Canvas c, float t, float radius, float life, float strength, int rgb) {
        double head = path.head(t);
        int n = (int) Math.max(4, Math.min(40, head / 0.5));
        List<Vec3> points = new ArrayList<>();
        float[] r = new float[n + 1];
        int[] colors = new int[n + 1];
        for (int i = 0; i <= n; i++) {
            double s = head * i / n;
            float left = Easing.clamp01(1 - path.since(s, t) / life);
            points.add(path.at(s));
            r[i] = radius * path.girth(s) * (0.4f + 0.6f * left);
            colors[i] = FxDraw.argb(strength * left * left, rgb);
        }
        Glow.tube(c, points, r, colors, 12);
    }

    protected static Quaternionf tumble(double angle, float seed) {
        return new Quaternionf().rotateXYZ((float) angle + seed * 6, (float) angle * 0.7f + seed * 11, seed * 17);
    }

    /** One colour for every point of a profile, darkened toward its end. */
    protected static int[] shades(float[] profile, int from, int to) {
        int n = profile.length / 2;
        int[] colors = new int[n];
        for (int i = 0; i < n; i++) colors[i] = FxDraw.lerpRgb(from, to, i / (float) (n - 1));
        return colors;
    }
}
