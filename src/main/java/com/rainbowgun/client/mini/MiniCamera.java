package com.rainbowgun.client.mini;

import com.rainbowgun.client.CameraShot;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.Random;

import static com.rainbowgun.client.fx.Easing.*;
import static com.rainbowgun.client.mini.MiniScene.*;

/** The short shot the shooter's camera takes during a mini finale. */
public final class MiniCamera {
    private MiniCamera() {}

    /** What the shot looks at, and from how far / how high. */
    private static Vec3[] framing(float t, ClientLevel level, float partial) {
        Vec3 c = t < hit ? targetCenter(level, partial) : lastCenter;
        double dist = 7.5, up = 1.6;
        Vec3 focus = c;
        switch (round) {
            case RED -> {
                Vec3 ph = t < hit ? PhoenixScene.phoenixAt(t) : center;
                focus = c.add(ph.subtract(c).scale(0.45 * (1 - clamp01((t - hit + 4) / 10f))));
                dist = 10;
                up = 1.0;
            }
            case ORANGE -> {
                focus = t < hit ? c : burst.add(0, -(t - hit) * 0.05, 0);
                dist = Mth.lerp(ease((t - 6) / 24f), 7.5, 14);
                up = 0.8;
            }
            case YELLOW -> dist = 7;
            case GREEN -> {
                focus = ground.add(0, Math.max(0.3, height * 0.45 - RootsScene.sink(t) * 0.5), 0);
                dist = 6.5;
                up = 3.4;
            }
            case BLUE -> dist = 6.5;
            case INDIGO -> {
                focus = OrbitScene.orbitPoint();
                dist = 6.2;
                up = 1.6;
            }
            case VIOLET -> {
                focus = c.add(CrackScene.crackCenter()).scale(0.5);
                dist = 7.5;
            }
        }
        return new Vec3[]{focus, new Vec3(dist, up, 0)};
    }

    public static @Nullable CameraShot camera(Vec3 playerEye, float playerYaw, float playerPitch) {
        if (!MiniCinematic.directing()) return null;
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        Entity viewer = mc.player;
        if (level == null || viewer == null) return null;
        float t = time();
        float w = Math.min(ease(t / 10f), 1 - ease((t - (END - 14)) / 14f));
        if (w <= 0) return null;
        float partial = mc.isPaused() ? 0 : mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        Vec3[] fr = framing(t, level, partial);
        Vec3 focus = fr[0];
        Vec3 dir = CameraShot.rotY(side, Math.toRadians(35 + 18 * ease(t / (float) END)));
        Vec3 want = ground.add(dir.scale(fr[1].x)).add(0, fr[1].y, 0);
        Vec3 from = ground.add(0, 1.5, 0);
        HitResult hitR = level.clip(new ClipContext(from, want, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, viewer));
        if (hitR.getType() != HitResult.Type.MISS) want = hitR.getLocation().add(from.subtract(want).normalize().scale(0.4));

        Random r = new Random((long) (t * 3));
        float s = shake * 0.4f;
        want = want.add((r.nextFloat() - 0.5) * s, (r.nextFloat() - 0.5) * s, (r.nextFloat() - 0.5) * s);
        Vec3 d = focus.subtract(want);
        float yaw = (float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90;
        float pitch = (float) -(Mth.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)) * Mth.RAD_TO_DEG);
        pitch = Mth.clamp(pitch, -80, 80);
        yaw += (r.nextFloat() - 0.5f) * shake * 3;
        pitch += (r.nextFloat() - 0.5f) * shake * 3;

        // blend around the target, never straight through it
        double pa = Math.atan2(playerEye.z - ground.z, playerEye.x - ground.x);
        double pr = Math.max(Math.hypot(playerEye.x - ground.x, playerEye.z - ground.z), 2.5);
        double wa = Math.atan2(want.z - ground.z, want.x - ground.x);
        double wr = Math.hypot(want.x - ground.x, want.z - ground.z);
        double da = Mth.wrapDegrees(Math.toDegrees(wa - pa));
        double ba = pa + Math.toRadians(da) * w;
        double br = Mth.lerp(w, pr, wr);
        Vec3 pos = w >= 1 ? want : new Vec3(ground.x + Math.cos(ba) * br, Mth.lerp(w, playerEye.y, want.y), ground.z + Math.sin(ba) * br);
        return new CameraShot(pos, playerYaw + Mth.wrapDegrees(yaw - playerYaw) * w, Mth.lerp(w, playerPitch, pitch), 0);
    }
}
