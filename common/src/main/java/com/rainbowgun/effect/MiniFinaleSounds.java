package com.rainbowgun.effect;

import com.rainbowgun.Round;
import com.rainbowgun.Scheduler;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;

import static com.rainbowgun.effect.EffectKit.*;
import static com.rainbowgun.effect.FinaleTimeline.*;

/** The soundtrack of each colour's mini finale. */
final class MiniFinaleSounds {
    private MiniFinaleSounds() {}

    static void schedule(ServerLevel level, Vec3 c, Round round, int hit) {
        var rnd = level.getRandom();
        switch (round) {
            case RED -> {
                play(level, c, SoundEvents.BLAZE_SHOOT, 2f, 0.5f);
                Scheduler.later(4, () -> play(level, c, SoundEvents.PHANTOM_SWOOP, 3f, 0.6f));
                Scheduler.later(14, () -> play(level, c, SoundEvents.BLAZE_SHOOT, 2.5f, 0.7f));
                Scheduler.later(22, () -> play(level, c, SoundEvents.PHANTOM_SWOOP, 3f, 0.9f));
                Scheduler.later(hit, () -> {
                    play(level, c, SoundEvents.GENERIC_EXPLODE.value(), 3f, 0.7f);
                    play(level, c, SoundEvents.FIRECHARGE_USE, 3f, 0.5f);
                    play(level, c, SoundEvents.BLAZE_DEATH, 1.5f, 0.6f);
                });
                Scheduler.later(hit + 4, () -> play(level, c, SoundEvents.FIRE_AMBIENT, 2f, 0.6f));
                Scheduler.later(hit + 10, () -> play(level, c, SoundEvents.FIRE_EXTINGUISH, 1.5f, 0.6f));
                for (int k = 0; k < 4; k++) Scheduler.later(hit + 12 + k * 3, () -> play(level, c, SoundEvents.SAND_BREAK, 1.5f, 0.5f + rnd.nextFloat() * 0.2f));
            }
            case ORANGE -> {
                play(level, c, SoundEvents.TNT_PRIMED, 2f, 1.4f);
                Scheduler.later(8, () -> play(level, c, SoundEvents.FIREWORK_ROCKET_LAUNCH, 4f, 0.7f));
                Scheduler.later(hit, () -> {
                    Vec3 top = c.add(0, ROCKET_HEIGHT, 0);
                    play(level, top, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 5f, 0.8f);
                    play(level, top, SoundEvents.GENERIC_EXPLODE.value(), 2f, 1.2f);
                });
                Scheduler.later(hit + 8, () -> play(level, c.add(0, ROCKET_HEIGHT, 0), SoundEvents.FIREWORK_ROCKET_TWINKLE, 5f, 1f));
                for (int k = 0; k < 5; k++) Scheduler.later(hit + 24 + k * 2, () -> play(level, c, SoundEvents.STONE_HIT, 1.2f, 0.6f + rnd.nextFloat() * 0.3f));
                Scheduler.later(hit + 26, () -> play(level, c, SoundEvents.FIRE_EXTINGUISH, 1f, 0.8f));
            }
            case YELLOW -> {
                play(level, c, SoundEvents.BEACON_ACTIVATE, 2f, 1.6f);
                for (int k = 10; k < hit; k += 5)
                    Scheduler.later(k, () -> play(level, c, SoundEvents.LIGHTNING_BOLT_IMPACT, 1.2f, 1.4f + rnd.nextFloat() * 0.5f));
                for (int k = 22; k < hit; k += 4) Scheduler.later(k, () -> play(level, c, SoundEvents.BEE_LOOP_AGGRESSIVE, 1.5f, 2f));
                Scheduler.later(hit, () -> {
                    play(level, c, SoundEvents.LIGHTNING_BOLT_THUNDER, 2f, 1.3f);
                    play(level, c, SoundEvents.GENERIC_EXPLODE.value(), 1.5f, 1.5f);
                });
            }
            case GREEN -> {
                play(level, c, SoundEvents.ROOTED_DIRT_BREAK, 2f, 0.6f);
                play(level, c, SoundEvents.GRAVEL_BREAK, 2f, 0.5f);
                Scheduler.later(8, () -> play(level, c, SoundEvents.HANGING_ROOTS_PLACE, 2f, 0.5f));
                Scheduler.later(14, () -> play(level, c, SoundEvents.ROOTED_DIRT_BREAK, 2f, 0.5f));
                for (int k = 18; k < hit; k += 6) Scheduler.later(k, () -> play(level, c, SoundEvents.ROOTED_DIRT_PLACE, 1.5f, 0.5f + rnd.nextFloat() * 0.2f));
                for (int k = 15; k < hit; k += 5) Scheduler.later(k, () -> play(level, c, SoundEvents.BONE_BLOCK_BREAK, 1.6f, 0.5f + rnd.nextFloat() * 0.2f));
                Scheduler.later(hit, () -> play(level, c, SoundEvents.ROOTED_DIRT_BREAK, 2.5f, 0.4f));
            }
            case BLUE -> {
                play(level, c, SoundEvents.PLAYER_HURT_FREEZE, 2f, 0.6f);
                play(level, c, SoundEvents.AMETHYST_BLOCK_RESONATE, 2f, 1.6f);
                Scheduler.later(6, () -> play(level, c, SoundEvents.GLASS_PLACE, 2f, 0.7f));
                Scheduler.later(hit - 6, () -> play(level, c, SoundEvents.AMETHYST_CLUSTER_PLACE, 2f, 0.6f));
                Scheduler.later(hit, () -> {
                    play(level, c, SoundEvents.GLASS_BREAK, 3f, 0.6f);
                    play(level, c, SoundEvents.AMETHYST_CLUSTER_BREAK, 3f, 0.8f);
                });
                Scheduler.later(hit + 6, () -> play(level, c, SoundEvents.POWDER_SNOW_STEP, 1.5f, 0.5f));
                Scheduler.later(miniGone(round), () -> {
                    play(level, c, SoundEvents.GLASS_BREAK, 3f, 0.45f);
                    play(level, c, SoundEvents.STONE_BREAK, 2f, 0.6f);
                    play(level, c, SoundEvents.PLAYER_HURT_FREEZE, 2f, 0.5f);
                });
            }
            case INDIGO -> {
                play(level, c, SoundEvents.BEACON_POWER_SELECT, 2f, 0.6f);
                Scheduler.later(6, () -> play(level, c, SoundEvents.PORTAL_TRIGGER, 1.2f, 1.8f));
                Scheduler.later(hit - 4, () -> play(level, c, SoundEvents.BEACON_DEACTIVATE, 2f, 1.8f));
                Scheduler.later(18, () -> play(level, c, SoundEvents.ELYTRA_FLYING, 1.2f, 1.6f));
                Scheduler.later(hit, () -> {
                    play(level, c, SoundEvents.WARDEN_SONIC_BOOM, 1.5f, 1.6f);
                    play(level, c, SoundEvents.AMETHYST_BLOCK_BREAK, 2f, 1.4f);
                });
            }
            case VIOLET -> {
                play(level, c, SoundEvents.ENDERMAN_TELEPORT, 2f, 0.4f);
                play(level, c, SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), 2f, 0.6f);
                Scheduler.later(10, () -> play(level, c, SoundEvents.PORTAL_AMBIENT, 2f, 0.6f));
                Scheduler.later(hit, () -> {
                    play(level, c, SoundEvents.ENDERMAN_TELEPORT, 2f, 0.3f);
                    play(level, c, SoundEvents.BEACON_DEACTIVATE, 2f, 0.5f);
                });
                Scheduler.later(hit + 8, () -> play(level, c, SoundEvents.AMETHYST_BLOCK_BREAK, 2f, 0.4f));
            }
        }
    }
}
