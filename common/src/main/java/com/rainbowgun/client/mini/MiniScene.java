package com.rainbowgun.client.mini;

import com.rainbowgun.Round;
import com.rainbowgun.client.fx.FxDraw;
import com.rainbowgun.effect.FinaleTimeline;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** The mini finale being played: who, where and when. Every colour's scene reads it. */
final class MiniScene {
    static final int END = FinaleTimeline.MINI_END;

    static boolean active, director;
    static int age, targetId, hit, gone;
    static RenderType pieceType = FxDraw.SOFT;
    static Round round = Round.RED;
    static Vec3 center = Vec3.ZERO, ground = Vec3.ZERO, side = new Vec3(1, 0, 0), perp = new Vec3(0, 0, 1);
    static Vec3 lastCenter = Vec3.ZERO, burst = Vec3.ZERO;
    static float height = 1.8f, width = 0.6f, shake, flash;
    static long seed;
    static @Nullable EntityType<?> hiddenType;
    static final List<Vec3> TRAIL = new ArrayList<>();
    static final Random RNG = new Random();

    private MiniScene() {}

    static float time() {
        Minecraft mc = Minecraft.getInstance();
        return age + (mc.isPaused() ? 0 : mc.getDeltaTracker().getGameTimeDeltaPartialTick(false));
    }

    static @Nullable Entity target(ClientLevel level) {
        Entity e = level.getEntity(targetId);
        return e != null && e.isAlive() ? e : null;
    }

    /** Centre of the target this frame (it is moved by the server), or where it was last seen. */
    static Vec3 targetCenter(ClientLevel level, float partial) {
        Entity e = age < hit ? target(level) : null;
        if (e == null) return lastCenter;
        return e.getPosition(partial).add(0, e.getBbHeight() / 2, 0);
    }

    static Vec3 randomDir() {
        return new Vec3(RNG.nextGaussian(), RNG.nextGaussian(), RNG.nextGaussian()).normalize();
    }
}
