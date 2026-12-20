package com.rainbowgun.client.finale;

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
import static com.rainbowgun.client.finale.FinaleScene.*;

public final class FinaleCamera {
    private FinaleCamera() {}

    /**
     * Where the shooter's camera is this frame, or null when the player has it. Low, close to the target,
     * looking up at the sky and the beam coming down; then down onto the target; then back to show the flowers.
     */
    public static @Nullable CameraShot camera(Vec3 playerEye, float playerYaw, float playerPitch) {
        if (!FinaleCinematic.directing()) return null;
        float t = time();
        float w = Math.min(ease(t / 18f), 1 - ease((t - (END - 28)) / 28f));
        if (w <= 0) return null;

        Vec3 dir = CameraShot.rotY(side, Math.toRadians(40 + 30 * ease(t / (float) END)));
        Vec3 want, focus;
        if (impactAge < 0) {
            want = ground.add(dir.scale(Mth.lerp(ease((t - 50) / 24f), 15, 9))).add(0, 1.3, 0);
            float dive = ease((t - 52) / 22f);
            double fy;
            if (t < 16) fy = Mth.lerp(ease(t / 12f), 2, CLOUD_Y * 0.7);
            else fy = Mth.lerp(ease((t - 16) / 8f), CLOUD_Y * 0.7, headHeight(t) * Mth.lerp(dive, 1.05, 0.45) + 1.5);
            focus = ground.add(0, fy, 0);
        } else {
            float tau = t - impactAge;
            float k = easeOut(tau / 50f);
            want = ground.add(dir.scale(Mth.lerp(k, 7.5, 15))).add(0, Mth.lerp(k, 1.1, 8), 0);
            focus = ground.add(0, Mth.lerp(k, 1.0, 0.2), 0);
        }
        // never put the camera inside a wall
        ClientLevel level = Minecraft.getInstance().level;
        Entity viewer = Minecraft.getInstance().player;
        if (level != null && viewer != null) {
            Vec3 from = ground.add(0, 1.5, 0);
            HitResult hit = level.clip(new ClipContext(from, want, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, viewer));
            if (hit.getType() != HitResult.Type.MISS) want = hit.getLocation().add(from.subtract(want).normalize().scale(0.4));
        }

        Random r = new Random((long) (t * 3));
        float s = shake * 0.45f;
        want = want.add((r.nextFloat() - 0.5) * s, (r.nextFloat() - 0.5) * s, (r.nextFloat() - 0.5) * s);
        Vec3 d = focus.subtract(want);
        float yaw = (float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90;
        float pitch = (float) -(Mth.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)) * Mth.RAD_TO_DEG);
        pitch = Math.max(pitch, -80);
        float roll = impactAge < 0 && t > 56 ? 3 * (float) Math.sin((t - 56) / 20f * Math.PI) : 0;
        yaw += (r.nextFloat() - 0.5f) * shake * 3;
        pitch += (r.nextFloat() - 0.5f) * shake * 3;

        // blend around the target (polar), never straight through it
        double pa = Math.atan2(playerEye.z - center.z, playerEye.x - center.x);
        double pr = Math.max(Math.hypot(playerEye.x - center.x, playerEye.z - center.z), 2.5);
        double wa = Math.atan2(want.z - center.z, want.x - center.x);
        double wr = Math.hypot(want.x - center.x, want.z - center.z);
        double da = Mth.wrapDegrees(Math.toDegrees(wa - pa));
        double ba = pa + Math.toRadians(da) * w;
        double br = Mth.lerp(w, pr, wr);
        Vec3 pos = w >= 1 ? want : new Vec3(center.x + Math.cos(ba) * br, Mth.lerp(w, playerEye.y, want.y), center.z + Math.sin(ba) * br);
        return new CameraShot(pos, playerYaw + Mth.wrapDegrees(yaw - playerYaw) * w, Mth.lerp(w, playerPitch, pitch), roll * w);
    }
}
