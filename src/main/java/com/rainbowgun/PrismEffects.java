package com.rainbowgun;

import com.rainbowgun.net.FinaleImpactPayload;
import com.rainbowgun.net.FinalePayload;
import com.rainbowgun.net.FxPayload;
import com.rainbowgun.net.MiniFinalePayload;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Server side of the rounds and of the "Prisma completo" finale: hit detection, marks, damage,
 * status effects, sounds. Every visual is drawn by the client from {@link FxPayload}s.
 */
public final class PrismEffects {
    public static final double RANGE = 64;
    private static final double FX_RADIUS = 96;
    /** Low damage on purpose: rounds 1-6 set the target up, the finale kills. */
    private static final float ROUND_DAMAGE = 2f;

    public static final int FIRE_TICKS = 70, ROOT_TICKS = 90, ICE_TICKS = 110, LIFT_TICKS = 60, BOLT_TICKS = 70;
    /** Who each shooter is chaining the prism on: 7 hits in a row on the same target, a miss breaks it. */
    private static final Map<UUID, UUID> COMBO = new HashMap<>();
    /** Finale timeline (ticks): camera + sky 0-30, arc grows 10-46, gathers 46-64, falls 64-76, impact 76. */
    public static final int FINALE_IMPACT = 76;
    /** The camera gives control back at this tick. */
    public static final int FINALE_END = FINALE_IMPACT + 70;

    /** Speed (blocks per tick) of the wave that runs out from the impact and makes the flowers grow. */
    public static final double WAVE_SPEED = 0.42;
    /** Radius of the ring of flowers. */
    public static final double FLOWER_RADIUS = 9.5;

    /** Ticks after the impact when the wave reaches a spot {@code dist} blocks away (a flower grows there). */
    public static int flowerTick(double dist) {
        return 3 + (int) Math.round(dist / WAVE_SPEED);
    }

    private static final class State {
        boolean floating, finale;
        long rootedUntil, icedUntil;
    }

    private static final Map<UUID, State> STATES = new HashMap<>();

    private PrismEffects() {}

    private static State state(LivingEntity e) {
        return STATES.computeIfAbsent(e.getUUID(), k -> new State());
    }

    // ------------------------------------------------------------------ firing

    /** One-colour chain: same target, same colour, one hit per chamber from the first, no miss. */
    private record Mono(UUID victim, Round round, int hits) {}

    private static final Map<UUID, Mono> MONO = new HashMap<>();

    /**
     * @param monoChamber the chamber fired when the drum holds only this colour (and spent casings), else -1
     */
    public static void fire(ServerLevel level, ServerPlayer shooter, Round round, int monoChamber) {
        Vec3 eye = shooter.getEyePosition();
        Vec3 look = shooter.getViewVector(1f);
        Vec3 far = eye.add(look.scale(RANGE));
        HitResult block = level.clip(new ClipContext(eye, far, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, shooter));
        Vec3 end = block.getType() == HitResult.Type.MISS ? far : block.getLocation();
        AABB sweep = shooter.getBoundingBox().expandTowards(look.scale(RANGE)).inflate(1);
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(shooter, eye, end, sweep,
                e -> e instanceof LivingEntity le && le.isAlive() && !e.isSpectator() && e != shooter, eye.distanceToSqr(end));
        Vec3 impact = hit != null ? hit.getLocation() : end;

        // muzzle of the third-person gun; the shooter's own client starts the tracer at its first-person muzzle
        Vec3 right = look.cross(new Vec3(0, 1, 0)).normalize();
        Vec3 muzzle = eye.add(look.scale(0.9)).add(right.scale(0.32)).add(0, -0.22, 0);
        boolean entityHit = hit != null && hit.getEntity() instanceof LivingEntity;
        send(level, muzzle, new FxPayload(FxPayload.SHOT, shooter.getId(), muzzle, impact, round.ordinal() | (entityHit ? 16 : 0)));

        play(level, shooter.position(), RainbowGun.GUN_SHOT.get(), 3f, 0.96f + level.getRandom().nextFloat() * 0.08f);
        play(level, shooter.position(), SoundEvents.NOTE_BLOCK_CHIME.value(), 0.35f, round.pitch);

        LivingEntity victim = entityHit ? (LivingEntity) hit.getEntity() : null;
        UUID me = shooter.getUUID();
        UUID chained = COMBO.get(me);
        // the red round opens a prism on whatever it hits; every next round must hit that same target
        boolean continues = victim != null && chained != null && victim.getUUID().equals(chained) && round != Round.RED;
        boolean broken = false;
        if (chained != null && !continues) {
            if (level.getEntity(chained) instanceof LivingEntity old && !state(old).finale) {
                old.setData(RainbowGun.MARKS, PrismMarks.EMPTY);
                old.syncData(RainbowGun.MARKS);
            }
            COMBO.remove(me);
            broken = round != Round.RED;
        }
        boolean chain = continues;
        if (victim != null && round == Round.RED) {
            victim.setData(RainbowGun.MARKS, PrismMarks.EMPTY);
            COMBO.put(me, victim.getUUID());
            chain = true;
        }
        if (round == Round.VIOLET) COMBO.remove(me);

        // one colour only: 7 hits in a row on the same target, from a full drum of that colour
        Mono mono = MONO.remove(me);
        int monoHits = 0;
        if (victim != null && monoChamber >= 0 && !state(victim).finale) {
            if (monoChamber == 0) monoHits = 1;
            else if (mono != null && mono.victim.equals(victim.getUUID()) && mono.round == round && mono.hits == monoChamber) monoHits = mono.hits + 1;
            if (monoHits > 0) MONO.put(me, new Mono(victim.getUUID(), round, monoHits));
        }
        boolean monoBroken = mono != null && monoHits == 0 && monoChamber > 0;
        if (!System.getProperty("rainbowgun.autotest", "").isEmpty() && monoChamber >= 0)
            System.out.println("[AUTOTEST] mono shot " + round + " chamber " + monoChamber + " victim " + (victim == null ? "none" : victim.getType().toShortString() + (state(victim).finale ? " (finale)" : "")) + " -> hits " + monoHits);
        if (monoHits >= Round.COUNT) {
            MONO.remove(me);
            chain = false;
        }

        if (victim != null) land(level, shooter, victim, round, chain, monoHits);
        if (monoBroken && !broken) {
            shooter.sendOverlayMessage(Component.translatable(victim == null ? "message.rainbowgun.mono_miss" : "message.rainbowgun.broken_switch")
                    .withStyle(ChatFormatting.GRAY));
            play(level, shooter.position(), SoundEvents.AMETHYST_BLOCK_BREAK, 0.9f, 0.6f);
        }
        if (broken) {
            shooter.sendOverlayMessage(Component.translatable(victim == null ? "message.rainbowgun.broken_miss" : "message.rainbowgun.broken_switch")
                    .withStyle(ChatFormatting.GRAY));
            play(level, shooter.position(), SoundEvents.AMETHYST_BLOCK_BREAK, 0.9f, 0.6f);
        }
    }

    private static void land(ServerLevel level, ServerPlayer shooter, LivingEntity target, Round round, boolean chained, int monoHits) {
        if (monoHits >= Round.COUNT) {
            // the seventh: no round effect, straight into that colour's mini finale
            target.invulnerableTime = 0;
            target.hurtServer(level, level.damageSources().indirectMagic(shooter, shooter), ROUND_DAMAGE);
            miniFinale(level, shooter, target, round);
            return;
        }
        long now = level.getGameTime();
        PrismMarks marks = target.getData(RainbowGun.MARKS);
        if (!chained || now - marks.lastHit() > PrismMarks.EXPIRE_TICKS) marks = PrismMarks.EMPTY;
        if (chained) {
            marks = marks.with(round, now);
            target.setData(RainbowGun.MARKS, marks);
            target.syncData(RainbowGun.MARKS);
        }

        target.invulnerableTime = 0;
        target.hurtServer(level, level.damageSources().indirectMagic(shooter, shooter), ROUND_DAMAGE);

        MutableComponent msg = Component.translatable(round.translationKey()).withColor(round.color)
                .append(Component.literal(" · ").withStyle(ChatFormatting.GRAY))
                .append(Component.translatable(round.translationKey() + ".effect").withStyle(ChatFormatting.WHITE));
        if (chained) {
            msg.append(Component.literal("   "));
            for (Round r : Round.values())
                msg.append(Component.literal(marks.has(r) ? "■" : "□").withColor(marks.has(r) ? r.color : 0x555555));
        } else if (monoHits > 0) {
            msg.append(Component.literal("   "));
            for (int i = 0; i < Round.COUNT; i++)
                msg.append(Component.literal(i < monoHits ? "■" : "□").withColor(i < monoHits ? round.color : 0x555555));
        }
        shooter.sendOverlayMessage(msg);

        switch (round) {
            case RED -> fireRound(level, target);
            case ORANGE -> blast(level, shooter, target);
            case YELLOW -> bolt(level, target);
            case GREEN -> roots(level, target);
            case BLUE -> ice(level, target);
            case INDIGO -> lift(level, target);
            case VIOLET -> {
                send(level, center(target), FxPayload.at(FxPayload.VOID, target.getId(), center(target), 0));
                play(level, center(target), SoundEvents.ENDERMAN_TELEPORT, 0.9f, 0.5f);
                play(level, center(target), SoundEvents.BEACON_DEACTIVATE, 0.8f, 1.6f);
                if (marks.complete()) {
                    Scheduler.later(10, () -> finale(level, shooter, target));
                } else {
                    shooter.sendOverlayMessage(Component.translatable("message.rainbowgun.incomplete", marks.count()).withStyle(ChatFormatting.GRAY));
                }
            }
        }
    }

    // ------------------------------------------------------------------ the seven effects

    private static void fireRound(ServerLevel level, LivingEntity t) {
        // our own burn (no vanilla fire overlay): 1 damage every 20 ticks while the aura is drawn
        for (int s = 20; s <= FIRE_TICKS; s += 20) {
            Scheduler.later(s, () -> {
                if (t.isAlive() && !state(t).finale) {
                    t.invulnerableTime = 0;
                    t.hurtServer(level, level.damageSources().onFire(), 1f);
                }
            });
        }
        send(level, center(t), FxPayload.at(FxPayload.FIRE, t.getId(), center(t), FIRE_TICKS));
        play(level, t.position(), SoundEvents.FIRECHARGE_USE, 0.9f, 0.8f);
        play(level, t.position(), SoundEvents.BLAZE_SHOOT, 0.6f, 0.7f);
    }

    private static void blast(ServerLevel level, ServerPlayer shooter, LivingEntity t) {
        Vec3 c = center(t);
        send(level, c, FxPayload.at(FxPayload.BLAST, t.getId(), c, 0));
        play(level, c, SoundEvents.GENERIC_EXPLODE.value(), 0.8f, 1.3f);
        State s = state(t);
        if (s.floating || s.rootedUntil > level.getGameTime()) return;
        Vec3 push = t.position().subtract(shooter.position()).multiply(1, 0, 1).normalize().scale(0.55);
        t.push(push.x, 0.18, push.z);
        t.hurtMarked = true;
    }

    private static void bolt(ServerLevel level, LivingEntity t) {
        send(level, center(t), FxPayload.at(FxPayload.BOLT, t.getId(), t.position(), BOLT_TICKS));
        play(level, t.position(), RainbowGun.FX_ZAP.get(), 1.4f, 1f);
        play(level, t.position(), SoundEvents.LIGHTNING_BOLT_THUNDER, 0.6f, 1.6f);
        // disoriented, not stopped: it forgets its target and staggers around in random directions
        if (t instanceof net.minecraft.world.entity.player.Player) t.addEffect(new MobEffectInstance(MobEffects.NAUSEA, BOLT_TICKS + 60, 0));
        var rnd = level.getRandom();
        Scheduler.every(k -> {
            State s = state(t);
            if (k > BOLT_TICKS || !t.isAlive() || s.finale) return false;
            if (t instanceof net.minecraft.world.entity.Mob mob) {
                mob.setTarget(null);
                if (k % 14 == 0) {
                    double a = rnd.nextDouble() * Math.PI * 2;
                    mob.getNavigation().moveTo(t.getX() + Math.cos(a) * 5, t.getY(), t.getZ() + Math.sin(a) * 5, 1.15);
                }
            }
            if (k % 9 == 0 && s.rootedUntil < level.getGameTime() && !s.floating && t.onGround()) {
                double a = rnd.nextDouble() * Math.PI * 2;
                t.push(Math.cos(a) * 0.32, 0.08, Math.sin(a) * 0.32);
                t.setYRot(t.getYRot() + (rnd.nextFloat() - 0.5f) * 140);
                t.setYHeadRot(t.getYRot());
                t.hurtMarked = true;
            }
            return true;
        });
    }

    private static void roots(ServerLevel level, LivingEntity t) {
        State s = state(t);
        s.rootedUntil = level.getGameTime() + ROOT_TICKS;
        t.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, ROOT_TICKS, 7));
        t.setDeltaMovement(Vec3.ZERO);
        t.hurtMarked = true;
        send(level, center(t), FxPayload.at(FxPayload.ROOTS, t.getId(), t.position(), ROOT_TICKS));
        play(level, t.position(), SoundEvents.ROOTED_DIRT_PLACE, 1.2f, 0.7f);
        play(level, t.position(), SoundEvents.BIG_DRIPLEAF_PLACE, 1f, 0.6f);
        Scheduler.later(8, () -> play(level, t.position(), SoundEvents.HANGING_ROOTS_PLACE, 1f, 0.8f));
    }

    private static void ice(ServerLevel level, LivingEntity t) {
        State s = state(t);
        long until = level.getGameTime() + ICE_TICKS;
        s.icedUntil = until;
        // frost on the legs: it keeps moving, but slowly
        t.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, ICE_TICKS, 2));
        send(level, center(t), FxPayload.at(FxPayload.ICE, t.getId(), t.position(), ICE_TICKS));
        play(level, t.position(), SoundEvents.GLASS_PLACE, 1f, 0.6f);
        play(level, t.position(), SoundEvents.POWDER_SNOW_PLACE, 1f, 0.8f);
        play(level, t.position(), SoundEvents.AMETHYST_BLOCK_RESONATE, 1f, 1.6f);
        Scheduler.later(ICE_TICKS, () -> {
            if (s.icedUntil != until || !t.isAlive()) return;
            s.icedUntil = 0;
            send(level, center(t), FxPayload.at(FxPayload.ICE_SHATTER, t.getId(), center(t), 0));
            play(level, t.position(), SoundEvents.GLASS_BREAK, 1.2f, 0.9f);
        });
    }

    private static void lift(ServerLevel level, LivingEntity t) {
        State s = state(t);
        if (s.rootedUntil > level.getGameTime()) {
            s.rootedUntil = 0;
            t.removeEffect(MobEffects.SLOWNESS);
            send(level, center(t), FxPayload.at(FxPayload.ROOTS_BREAK, t.getId(), t.position(), 0));
            play(level, t.position(), SoundEvents.ROOTED_DIRT_BREAK, 1.2f, 0.8f);
        }
        if (s.floating) return;
        s.floating = true;
        double baseY = t.getY();
        t.setNoGravity(true);
        send(level, center(t), FxPayload.at(FxPayload.LIFT, t.getId(), t.position(), LIFT_TICKS));
        play(level, t.position(), SoundEvents.BEACON_ACTIVATE, 0.9f, 1.4f);
        play(level, t.position(), SoundEvents.ENDER_EYE_DEATH, 0.8f, 0.6f);
        Scheduler.every(k -> {
            if (s.finale) return false;
            if (!t.isAlive() || k > LIFT_TICKS || !s.floating) {
                t.setNoGravity(false);
                s.floating = false;
                if (t.isAlive()) send(level, center(t), FxPayload.at(FxPayload.LIFT_END, t.getId(), center(t), 0));
                return false;
            }
            double ease = 1 - Math.pow(1 - Math.min(1, k / 16.0), 3);
            double targetY = baseY + 1.3 * ease + (k > 16 ? Math.sin(k * 0.25) * 0.1 : 0);
            // a short float, drifting and spinning: not a sitting duck
            double drift = Math.sin(k * 0.11 + baseY) * 0.06;
            t.setDeltaMovement(drift, (targetY - t.getY()) * 0.6, Math.cos(k * 0.09) * 0.06);
            t.setYRot(t.getYRot() + 6);
            t.hurtMarked = true;
            return true;
        });
    }

    // ------------------------------------------------------------------ finale

    private static void finale(ServerLevel level, ServerPlayer shooter, LivingEntity t) {
        State s = state(t);
        if (s.finale || !t.isAlive()) return;
        s.finale = true;
        s.floating = false;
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

    private static void impact(ServerLevel level, ServerPlayer shooter, LivingEntity t, State s, Vec3 c, List<ServerPlayer> viewers) {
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
        Scheduler.later(60, () -> STATES.remove(t.getUUID()));
    }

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

    // ------------------------------------------------------------------ one-colour mini finales

    /** Mini cinematic length (ticks): the camera gives control back here. */
    public static final int MINI_END = 72;

    /**
     * Tick when what is left of the body is gone (the target is killed and hidden). Between the strike and this,
     * the client plays the death on the real body: charred and crumbling, the frozen statue toppling...
     */
    public static int miniGone(Round r) {
        return switch (r) {
            case RED -> 54;       // charred, it crumbles into ash
            case BLUE -> 44;      // the frozen statue topples and shatters on the ground
            default -> miniImpact(r);
        };
    }

    /** Tick of each colour's mini finale when the target is destroyed (and disappears). */
    public static int miniImpact(Round r) {
        return switch (r) {
            case RED -> 32;       // the phoenix strikes
            case ORANGE -> 30;    // the rocket bursts high up
            case YELLOW -> 38;    // the sphere overloads
            case GREEN -> 38;     // pulled all the way under
            case BLUE -> 30;      // the crystal shatters
            case INDIGO -> 36;    // crushed into the point of light
            case VIOLET -> 36;    // the last of it is sucked into the crack
        };
    }

    /** Height above the ground of the indigo point of light the target orbits. */
    public static double orbitHeight(float h) {
        return Math.max(2.6, h / 2 + 0.9);
    }

    /** Height above its feet where the firework rocket bursts. */
    public static final double ROCKET_HEIGHT = 16;

    private static final net.minecraft.resources.Identifier SHRINK = RainbowGun.id("mini_finale_shrink");

    private static void miniFinale(ServerLevel level, ServerPlayer shooter, LivingEntity t, Round round) {
        State s = state(t);
        if (s.finale || !t.isAlive()) return;
        s.finale = true;
        s.floating = false;
        s.rootedUntil = 0;
        s.icedUntil = 0;
        t.setData(RainbowGun.MARKS, PrismMarks.EMPTY);
        t.syncData(RainbowGun.MARKS);
        if (t instanceof net.minecraft.world.entity.Mob mob) mob.setNoAi(true);

        Vec3 from = t.position();
        HitResult floor = level.clip(new ClipContext(from.add(0, 0.5, 0), from.add(0, -24, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, t));
        Vec3 base = floor.getType() == HitResult.Type.MISS ? from : floor.getLocation();
        float h = t.getBbHeight();
        Vec3 c = base.add(0, h / 2, 0);
        int hit = miniImpact(round), gone = miniGone(round);
        t.setInvulnerable(true);
        MiniFinalePayload payload = new MiniFinalePayload(t.getId(), shooter.getId(), round.ordinal(), c, h);
        for (ServerPlayer p : level.players()) if (p.distanceToSqr(c) < 160 * 160) PacketDistributor.sendToPlayer(p, payload);

        var shrink = t.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.SCALE);
        Scheduler.every(k -> {
            if (k >= gone || !t.isAlive()) return false;
            float f = Math.min(1, k / (float) hit);
            Vec3 at = base;
            double scale = 0;
            switch (round) {
                case ORANGE -> {
                    // a beat on the ground while the fuse fizzes, then up like a rocket
                    double up = k < 8 ? 0 : ROCKET_HEIGHT * Math.pow((k - 8) / (double) (hit - 8), 1.6);
                    at = base.add(0, up, 0);
                }
                case YELLOW -> {
                    double up = 2.2 * Math.min(1, k / 14.0);
                    double j = k > 14 ? 0.06 : 0;
                    at = base.add((level.getRandom().nextDouble() - 0.5) * j, up, (level.getRandom().nextDouble() - 0.5) * j);
                }
                case GREEN -> {
                    double down = k < 14 ? 0 : (h + 0.6) * Math.pow((k - 14) / (double) (hit - 14), 1.4);
                    at = base.add(0, -down, 0);
                }
                case INDIGO -> {
                    // spirals in around a point of light above the ground, ever tighter and faster
                    double lift = Math.min(1, k / 10.0);
                    double r = 2.4 * (1 - Math.pow(f, 1.3)) * lift;
                    double a = 9 * f * f + f * 3;
                    at = base.add(Math.cos(a) * r, (orbitHeight(h) - h / 2) * lift, Math.sin(a) * r);
                }
                case VIOLET -> {
                    at = base.add(0, 0.3 * Math.min(1, k / 10.0), 0);
                    scale = k < 10 ? 0 : -0.9 * Math.pow((k - 10) / (double) (hit - 10), 1.2);
                }
                default -> {}
            }
            t.setNoGravity(true);
            t.setDeltaMovement(Vec3.ZERO);
            t.setPos(at.x, at.y, at.z);
            if (round == Round.INDIGO) t.setYRot(t.getYRot() + 25);
            if (shrink != null && scale != 0) shrink.addOrReplacePermanentModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(
                    SHRINK, scale, net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            t.hurtMarked = true;
            return true;
        });

        miniSounds(level, c, round, hit);

        Scheduler.later(gone, () -> {
            Vec3 at = t.isAlive() ? center(t) : c;
            t.setInvulnerable(false);
            t.setInvisible(true);
            if (shrink != null) shrink.removeModifier(SHRINK);
            // the loot lands where it can be picked up: on the ground under it (the rocket's rains down)
            if (round != Round.ORANGE) t.setPos(base.x, base.y, base.z);
            t.setNoGravity(false);
            if (t.isAlive()) {
                t.setLastHurtByPlayer(shooter, 100);
                t.invulnerableTime = 0;
                t.hurtServer(level, level.damageSources().indirectMagic(shooter, shooter), Float.MAX_VALUE);
                if (t.isAlive()) t.kill(level);
            }
            RainbowGun.LOGGER.debug("Mini finale {} at {}", round, at);
            Scheduler.later(60, () -> STATES.remove(t.getUUID()));
        });
    }

    private static void miniSounds(ServerLevel level, Vec3 c, Round round, int hit) {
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

    // ------------------------------------------------------------------ helpers

    private static Vec3 center(LivingEntity t) {
        return t.getBoundingBox().getCenter();
    }

    private static void send(ServerLevel level, Vec3 at, CustomPacketPayload payload) {
        PacketDistributor.sendToPlayersNear(level, null, at.x, at.y, at.z, FX_RADIUS, payload);
    }

    private static void play(ServerLevel level, Vec3 at, SoundEvent sound, float volume, float pitch) {
        level.playSound(null, at.x, at.y, at.z, sound, SoundSource.PLAYERS, volume, pitch);
    }
}
