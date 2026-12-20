package com.rainbowgun.client.finale;

import com.rainbowgun.client.fx.FxDraw;
import com.rainbowgun.effect.FinaleTimeline;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import static com.rainbowgun.client.fx.Easing.*;

/** The finale being played: its state, its particles and where each thing is at a given time. */
final class FinaleScene {
    static final int IMPACT = FinaleTimeline.FINALE_IMPACT, END = FinaleTimeline.FINALE_END;
    static final int SKY_BACK = IMPACT + 25, SKY_END = SKY_BACK + 50;
    static final int GOLD = 0xFFD9A0, WARM = 0xFFF4DC;
    /** Height of the storm cloud layer above the ground, and the beam's band width. */
    static final double CLOUD_Y = 30;
    static final float BW = 0.85f;

    static boolean active, director;
    static int age, targetId, impactAge = -1;
    static Vec3 center = Vec3.ZERO, ground = Vec3.ZERO, side = new Vec3(1, 0, 0);
    static double groundY;
    static float shake;
    static @Nullable EntityType<?> hiddenType;
    static Vec3 hiddenAt = Vec3.ZERO;
    static final List<Puff> PUFFS = new ArrayList<>();
    static final List<Ray> RAYS = new ArrayList<>();
    static final List<Shard> SHARDS = new ArrayList<>();
    static final List<Shard> GLITTER = new ArrayList<>();
    static final List<Petal> PETALS = new ArrayList<>();
    static final List<Piece> PIECES = new ArrayList<>();
    static final List<Sprout> SPROUTS = new ArrayList<>();
    static final List<Shard> DUST = new ArrayList<>();
    static final Map<Identifier, RenderType> PIECE_TYPES = new HashMap<>();
    static RenderType pieceType = FxDraw.SOFT;
    static final Random RNG = new Random();
    static long flashSeed;

    private FinaleScene() {}

    static final class Puff {
        double x, y, z, d0, ang;
        float hx, hy, hz, shade, delay;
    }

    static final class Ray {
        double angle, groundR, phase;
        float width, alpha;
    }

    static final class Shard {
        Vec3 pos, vel;
        int life, max, color;
        float width;
    }

    static final class Petal {
        Vec3 pos, vel;
        int life, max, color;
        float size, rot, spin;
        boolean landed;
    }

    static final class Piece {
        Vec3 from, to;
        int land, color;
        float size, u0, v0, du, dv, spinX, spinY;
    }

    static final class Sprout {
        Vec3 pos;
        int tick, color;
    }

    static float time() {
        Minecraft mc = Minecraft.getInstance();
        return age + (mc.isPaused() ? 0 : mc.getDeltaTracker().getGameTimeDeltaPartialTick(false));
    }

    /** Height above the ground of the beam's tip: comes out of the clouds, nearly stops under the title, dives. */
    static double headHeight(float t) {
        if (t < 16) return CLOUD_Y;
        if (t < 30) return Mth.lerp(easeOut((t - 16) / 14f), CLOUD_Y, 15);
        if (t < 54) return Mth.lerp((t - 30) / 24f, 15, 13);
        float k = clamp01((t - 54) / (IMPACT - 54f));
        return 13 * (1 - Math.pow(k, 2.3));
    }

    static Vec3 head(float t) {
        return ground.add(0, headHeight(t), 0);
    }

    /** Radius of the tear in the clouds. */
    static double holeRadius(float t) {
        double r = 22 * easeOut((t - 12) / 16f) + 3 * clamp01((t - 28) / 30f);
        if (impactAge >= 0) r += 60 * ease((t - impactAge - 20) / 50f);   // the storm clears away
        return r;
    }

    /** Lightning inside the clouds while the storm gathers: 0..1. */
    static float lightning(float t) {
        if (t > 14 || !active) return 0;
        int tick = (int) t;
        Random r = new Random(flashSeed + tick);
        return (tick == 3 || tick == 4 || tick == 9 || (tick > 0 && r.nextFloat() < 0.12f)) ? 0.7f + r.nextFloat() * 0.3f : 0;
    }

    static Vec3 lerp(Vec3 a, Vec3 b, double k) {
        return a.add(b.subtract(a).scale(k));
    }
}
