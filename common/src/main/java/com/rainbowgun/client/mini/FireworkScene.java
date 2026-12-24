package com.rainbowgun.client.mini;

import com.rainbowgun.client.fx.Fx;
import com.rainbowgun.client.fx.FxDraw;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import static com.rainbowgun.client.fx.Easing.*;
import static com.rainbowgun.client.mini.MiniParticles.*;
import static com.rainbowgun.client.mini.MiniScene.*;

/** Orange: the target shoots up like a rocket and bursts as a firework. */
final class FireworkScene {
    private FireworkScene() {}

    static void tick(ClientLevel level, @Nullable Entity e) {
        Vec3 feet = e != null ? e.position() : lastCenter.subtract(0, height / 2, 0);
        if (age < 8) {
            for (int i = 0; i < 8; i++) {
                Spark s = spark(feet.add(RNG.nextGaussian() * 0.15, 0.1, RNG.nextGaussian() * 0.15),
                        new Vec3(RNG.nextGaussian() * 0.08, 0.15 + RNG.nextDouble() * 0.2, RNG.nextGaussian() * 0.08), 6 + RNG.nextInt(6), RNG.nextBoolean() ? 0xFFF4C0 : 0xFFC040, 0.06f);
                s.grav = 0.03f;
            }
        } else if (age < hit) {
            TRAIL.add(feet);
            for (int i = 0; i < 12; i++) {
                Spark s = spark(feet.add(RNG.nextGaussian() * 0.15, 0, RNG.nextGaussian() * 0.15),
                        new Vec3(RNG.nextGaussian() * 0.06, -0.4 - RNG.nextDouble() * 0.4, RNG.nextGaussian() * 0.06), 8 + RNG.nextInt(8), RNG.nextBoolean() ? 0xFF8A1F : 0xFFC040, 0.1f);
                s.drag = 0.88f;
            }
        }
        if (age == hit) {
            burst = lastCenter;
            flash = 0.3f;
            shake = 0.6f;
            for (int i = 0; i < 340; i++) {
                Spark s = spark(burst, randomDir().scale(0.85 + RNG.nextDouble() * 0.15), 26 + RNG.nextInt(10), i % 3 == 0 ? 0xFFB030 : 0xFF7A14, 0.12f);
                s.drag = 0.9f;
                s.grav = 0.012f;
                s.streak = 2.2f;
            }
            for (int i = 0; i < 140; i++) {
                Spark s = spark(burst, randomDir().scale(0.45 + RNG.nextDouble() * 0.1), 20 + RNG.nextInt(8), 0xFFD060, 0.09f);
                s.drag = 0.9f;
                s.grav = 0.01f;
            }
            // what is left of it rains down, smoking, and lies there
            for (int i = 0; i < 26; i++) {
                Piece p = piece(burst.add(randomDir().scale(0.3)), randomDir().scale(0.15 + RNG.nextDouble() * 0.25).add(0, 0.12, 0), 0.08f + RNG.nextFloat() * 0.1f, 0xFF9A8878, END + 20, true);
                p.grav = 0.03f;
            }
        }
        // crackle: little white stars winking inside the falling sphere
        if (age > hit + 10 && age < hit + 30) {
            for (int i = 0; i < 6; i++) {
                Spark s = spark(burst.add(randomDir().scale(2 + RNG.nextDouble() * 5)).add(0, -(age - hit) * 0.08, 0), Vec3.ZERO, 3 + RNG.nextInt(3), RNG.nextBoolean() ? 0xFFE0A0 : 0xFF9A30, 0.4f);
                s.bit = true;
            }
        }
    }

    static void draw(Fx.Ctx ctx, float t) {
        Vec3 cam = ctx.cam();
        ctx.draw(FxDraw.ADD, (pose, vc) -> {
            if (t >= 8 && !TRAIL.isEmpty()) {
                // the smoke trail, a pale line from the ground to the rocket, fading after the burst
                float fade = t < hit ? 1 : 1 - clamp01((t - hit) / 24f);
                Vec3 top = t < hit ? targetCenter(ctx.level(), ctx.partial()).subtract(0, height / 2, 0) : TRAIL.getLast();
                if (fade > 0) FxDraw.line(vc, pose, cam, ground.add(0, 0.2, 0), top, 0.6f, FxDraw.argb(0.12f * fade, 0xFFE0C0), FxDraw.argb(0.3f * fade, 0xFFE0C0));
                if (t < hit) {
                    FxDraw.dot(vc, pose, cam, top, 1.3f, FxDraw.argb(0.9f, 0xFFD060), ctx.basis());
                    FxDraw.dot(vc, pose, cam, top, 0.5f, FxDraw.argb(1, 0xFFFFFF), ctx.basis());
                }
            } else if (t < 8) {
                FxDraw.dot(vc, pose, cam, ground.add(0, 0.2, 0), 0.6f + 0.2f * (float) Math.sin(t * 3), FxDraw.argb(0.9f, 0xFFE070), ctx.basis());
            }
            if (t >= hit) {
                float tau = t - hit, f = 1 - clamp01(tau / 7f);
                if (f > 0) {
                    FxDraw.dot(vc, pose, cam, burst, 7 * easeOut(tau / 4f), FxDraw.argb(0.4f * f, 0xFF6A14), ctx.basis());
                    FxDraw.dot(vc, pose, cam, burst, 2.5f, FxDraw.argb(0.6f * f, 0xFFB040), ctx.basis());
                }
            }
        });
    }
}
