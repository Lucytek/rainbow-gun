package com.rainbowgun.effect;

import com.rainbowgun.PrismMarks;
import com.rainbowgun.RainbowGun;
import com.rainbowgun.Round;
import com.rainbowgun.Scheduler;
import com.rainbowgun.net.FinaleImpactPayload;
import com.rainbowgun.net.FinalePayload;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;

import static com.rainbowgun.effect.EffectKit.*;
import static com.rainbowgun.effect.FinaleTimeline.*;
import static com.rainbowgun.effect.TargetState.state;

/** Server side of "Prisma completo": pins the target, kills it at the impact and grows the rainbow of flowers. */
final class PrismFinale {
    /** Small flowers for each slice of the rainbow wheel, red to violet. */
    private static final Block[][] FLOWERS = {
            {Blocks.POPPY, Blocks.RED_TULIP},
            {Blocks.ORANGE_TULIP, Blocks.TORCHFLOWER},
            {Blocks.DANDELION},
            {Blocks.FERN, Blocks.LILY_OF_THE_VALLEY},
            {Blocks.BLUE_ORCHID},
            {Blocks.CORNFLOWER},
            {Blocks.ALLIUM},
    };
    /** Some tall ones among them. */
    private static final Block[] TALL = {Blocks.ROSE_BUSH, null, Blocks.SUNFLOWER, Blocks.LARGE_FERN, null, null, Blocks.LILAC};

    private PrismFinale() {}

    static void start(ServerLevel level, ServerPlayer shooter, LivingEntity t) {
        TargetState s = state(t);
        if (s.finale || !t.isAlive()) return;
        s.finale = true;
        s.floating = false;
        // nothing else may kill it before the impact (daylight, other mobs)
        t.setInvulnerable(true);
        // whatever it was doing (floating, drifting), the prism pins it to the ground under it
        Vec3 from = t.position();
        HitResult floor = level.clip(new ClipContext(from.add(0, 0.5, 0), from.add(0, -24, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, t));
        Vec3 hold = floor.getType() == HitResult.Type.MISS ? from : floor.getLocation();
        Vec3 c = hold.add(0, t.getBbHeight() / 2, 0);
        List<ServerPlayer> viewers = new ArrayList<>();
        for (ServerPlayer p : level.players()) if (p.distanceToSqr(c) < 160 * 160) viewers.add(p);
        FinalePayload payload = new FinalePayload(t.getId(), shooter.getId(), c, t.getBbHeight());
        for (ServerPlayer p : viewers) PacketDistributor.sendToPlayer(p, payload);

        Scheduler.every(k -> {
            if (k >= FINALE_IMPACT || !t.isAlive()) return false;
            t.setNoGravity(true);
            t.setDeltaMovement(Vec3.ZERO);
            double y = Mth.lerp(Math.min(1, k / 6.0), from.y, hold.y);
            t.setPos(hold.x, y, hold.z);
            t.hurtMarked = true;
            return true;
        });

        // the sky darkens with a low rumble, then opens: a heavenly choir and bells as the light descends
        // storm clouds roll in with distant thunder; then they tear open and a choir sings
        play(level, c, SoundEvents.BEACON_DEACTIVATE, 2f, 0.5f);
        play(level, c, SoundEvents.LIGHTNING_BOLT_THUNDER, 1.2f, 0.55f);
        Scheduler.later(6, () -> play(level, c, SoundEvents.LIGHTNING_BOLT_THUNDER, 0.8f, 0.7f));
        Scheduler.later(12, () -> play(level, c, RainbowGun.FX_CHOIR.get(), 4f, 1f));
        for (Round r : Round.values())
            Scheduler.later(16 + r.ordinal() * 4, () -> play(level, c, SoundEvents.NOTE_BLOCK_CHIME.value(), 1.4f, r.pitch));
        Scheduler.later(50, () -> play(level, c, SoundEvents.BEACON_POWER_SELECT, 2f, 0.7f));
        Scheduler.later(60, () -> play(level, c, RainbowGun.FX_FALL.get(), 3f, 1f));

        Scheduler.later(FINALE_IMPACT, () -> impact(level, shooter, t, s, c, viewers));
    }

    private static void impact(ServerLevel level, ServerPlayer shooter, LivingEntity t, TargetState s, Vec3 c, List<ServerPlayer> viewers) {
        Vec3 at = t.isAlive() ? center(t) : c;
        List<BlockPos> flowers = flowerSpots(level, BlockPos.containing(t.getX(), t.getY() + 0.2, t.getZ()));
        FinaleImpactPayload payload = new FinaleImpactPayload(t.getId(), at, flowers);
        for (ServerPlayer p : viewers) PacketDistributor.sendToPlayer(p, payload);

        play(level, at, RainbowGun.FX_IMPACT.get(), 4f, 1f);
        play(level, at, SoundEvents.GENERIC_EXPLODE.value(), 2.5f, 0.6f);
        play(level, at, SoundEvents.FIREWORK_ROCKET_TWINKLE, 2.5f, 1f);

        // shattered: nothing of the body is left to see, only the flying pieces the clients draw
        t.setInvisible(true);
        s.floating = false;
        s.rootedUntil = 0;
        s.icedUntil = 0;
        t.setNoGravity(false);
        t.setData(RainbowGun.MARKS, PrismMarks.EMPTY);
        t.syncData(RainbowGun.MARKS);

        // instant kill, credited to the shooter (loot + experience)
        t.setInvulnerable(false);
        if (t.isAlive()) {
            t.setLastHurtByPlayer(shooter, 100);
            t.invulnerableTime = 0;
            t.hurtServer(level, level.damageSources().indirectMagic(shooter, shooter), Float.MAX_VALUE);
            if (t.isAlive()) t.kill(level);
        }

        // the wave runs out from the impact: a wheel of rainbow flowers grows behind it, one colour per slice
        Vec3 o = new Vec3(t.getX(), t.getY(), t.getZ());
        var rnd = level.getRandom();
        int planted = 0;
        for (BlockPos pos : flowers) {
            double dx = pos.getX() + 0.5 - o.x, dz = pos.getZ() + 0.5 - o.z;
            double dist = Math.sqrt(dx * dx + dz * dz);
            int slice = Math.floorMod((int) Math.floor((Math.atan2(dz, dx) + Math.PI) / (Math.PI * 2) * 7), 7);
            Block[] kinds = FLOWERS[slice];
            boolean tall = TALL[slice] != null && rnd.nextFloat() < 0.18f;
            Block flower = tall ? TALL[slice] : kinds[rnd.nextInt(kinds.length)];
            Scheduler.later(flowerTick(dist), () -> {
                if (!level.getBlockState(pos).canBeReplaced() || !level.getFluidState(pos).isEmpty()) return;
                BlockState state = flower.defaultBlockState();
                if (!state.canSurvive(level, pos)) return;
                if (flower instanceof DoublePlantBlock && level.getBlockState(pos.above()).canBeReplaced() && level.getFluidState(pos.above()).isEmpty())
                    DoublePlantBlock.placeAt(level, state, pos, Block.UPDATE_ALL);
                else if (!(flower instanceof DoublePlantBlock)) level.setBlockAndUpdate(pos, state);
                else level.setBlockAndUpdate(pos, Blocks.POPPY.defaultBlockState());
            });
            planted++;
        }
        RainbowGun.LOGGER.debug("Prisma: {} flowers around {}", planted, o);
        for (int k = 0; k < 4; k++)
            Scheduler.later(4 + k * 6, () -> play(level, c, SoundEvents.AZALEA_LEAVES_PLACE, 1.5f, 0.9f + rnd.nextFloat() * 0.5f));
        Scheduler.later(8, () -> play(level, c, SoundEvents.AMETHYST_BLOCK_RESONATE, 2f, 1.2f));
        Scheduler.later(60, () -> TargetState.forget(t));
    }

    /**
     * Spots around the target where a flower can grow (checked with the flowers' own rule: grass, dirt,
     * moss...), dense near the middle, up to {@link #FLOWER_RADIUS}.
     */
    private static List<BlockPos> flowerSpots(ServerLevel level, BlockPos origin) {
        List<BlockPos> out = new ArrayList<>();
        var rnd = level.getRandom();
        int r = (int) Math.ceil(FLOWER_RADIUS);
        BlockState probe = Blocks.POPPY.defaultBlockState();
        for (int x = -r; x <= r; x++)
            for (int z = -r; z <= r; z++) {
                double d = Math.sqrt(x * x + z * z);
                if (d > FLOWER_RADIUS || d < 0.8 || rnd.nextFloat() > 0.62) continue;
                for (int dy = 3; dy >= -4; dy--) {
                    BlockPos pos = origin.offset(x, dy, z);
                    BlockState here = level.getBlockState(pos);
                    if (!here.canBeReplaced() || !level.getFluidState(pos).isEmpty()) continue;
                    if (level.getBlockState(pos.below()).canBeReplaced()) continue;
                    if (probe.canSurvive(level, pos)) out.add(pos);
                    break;
                }
            }
        // nearest first: the pieces of the target fly to the first ones
        out.sort((a, b) -> Double.compare(a.distSqr(origin), b.distSqr(origin)));
        return out.size() > 180 ? out.subList(0, 180) : out;
    }
}
