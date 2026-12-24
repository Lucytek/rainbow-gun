package com.rainbowgun.effect;

import com.rainbowgun.PrismMarks;
import com.rainbowgun.RainbowGun;
import com.rainbowgun.Round;
import com.rainbowgun.Scheduler;
import com.rainbowgun.net.FxPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static com.rainbowgun.effect.EffectKit.*;
import static com.rainbowgun.effect.TargetState.state;

/**
 * Server side of a shot: hit detection, the chains on the same target, marks, damage and messages.
 * Every visual is drawn by the client from {@link FxPayload}s.
 */
public final class PrismEffects {
    public static final double RANGE = 64;
    /** A loose shot, outside of any chain. */
    private static final float ROUND_DAMAGE = 2f;
    /** Hits of a chain only set the target up: they never kill it, the finale does. */
    private static final float CHAIN_DAMAGE = 1f;

    /** Who each shooter is chaining the prism on: 7 hits in a row on the same target, a miss breaks it. */
    private static final Map<UUID, UUID> COMBO = new HashMap<>();

    /** One-colour chain: same target, same colour, one hit per chamber from the first, no miss. */
    private record Mono(UUID victim, Round round, int hits) {}

    private static final Map<UUID, Mono> MONO = new HashMap<>();

    private PrismEffects() {}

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
            hurtSparing(level, target, level.damageSources().indirectMagic(shooter, shooter), CHAIN_DAMAGE);
            MiniFinale.start(level, shooter, target, round);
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

        boolean building = chained || monoHits > 0;
        DamageSource source = level.damageSources().indirectMagic(shooter, shooter);
        if (building) hurtSparing(level, target, source, CHAIN_DAMAGE);
        else hurt(level, target, source, ROUND_DAMAGE);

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
            case RED -> RoundEffects.fireRound(level, target, building);
            case ORANGE -> RoundEffects.blast(level, shooter, target);
            case YELLOW -> RoundEffects.bolt(level, target);
            case GREEN -> RoundEffects.roots(level, target);
            case BLUE -> RoundEffects.ice(level, target);
            case INDIGO -> RoundEffects.lift(level, target);
            case VIOLET -> {
                send(level, center(target), FxPayload.at(FxPayload.VOID, target.getId(), center(target), 0));
                play(level, center(target), SoundEvents.ENDERMAN_TELEPORT, 0.9f, 0.5f);
                play(level, center(target), SoundEvents.BEACON_DEACTIVATE, 0.8f, 1.6f);
                if (marks.complete()) {
                    Scheduler.later(10, () -> PrismFinale.start(level, shooter, target));
                } else {
                    shooter.sendOverlayMessage(Component.translatable("message.rainbowgun.incomplete", marks.count()).withStyle(ChatFormatting.GRAY));
                }
            }
        }
    }
}
