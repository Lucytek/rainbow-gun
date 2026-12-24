package com.rainbowgun.client.mini;

import com.rainbowgun.Round;
import com.rainbowgun.client.EntitySkins;
import com.rainbowgun.client.fx.Fx;
import com.rainbowgun.client.fx.FxDraw;
import com.rainbowgun.client.fx.FxManager;
import com.rainbowgun.effect.FinaleTimeline;
import com.rainbowgun.net.MiniFinalePayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import static com.rainbowgun.client.fx.Easing.*;
import static com.rainbowgun.client.mini.MiniScene.*;

/**
 * Client side of the one-colour mini finales (7 hits of the same colour on the same target). About three
 * seconds: the camera takes a short shot, the colour's power finishes the target (it is destroyed at
 * {@link FinaleTimeline#miniImpact}), and the title "&lt;COLOUR&gt; COMPLETO" shows.
 * <ul>
 * <li>red: a fire phoenix dives out of the sky onto the target and explodes</li>
 * <li>orange: the target shoots up like a rocket and bursts as a firework</li>
 * <li>yellow: lifted inside a crackling electric sphere, electrocuted, the sphere overloads</li>
 * <li>green: the ground opens, roots wrap the target and drag it under</li>
 * <li>blue: frozen inside an ice crystal that shatters</li>
 * <li>indigo: spirals around a point of light and is crushed into it</li>
 * <li>violet: a crack opens in the air; the target crumbles into it</li>
 * </ul>
 */
public final class MiniCinematic {
    private MiniCinematic() {}

    public static void start(MiniFinalePayload p) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        active = true;
        age = 0;
        targetId = p.entityId();
        round = Round.of(p.round());
        hit = FinaleTimeline.miniImpact(round);
        gone = FinaleTimeline.miniGone(round);
        director = p.shooterId() == mc.player.getId();
        center = p.center();
        height = p.height();
        ground = center.subtract(0, height / 2, 0);
        lastCenter = center;
        Entity e = mc.level.getEntity(p.entityId());
        width = e != null ? e.getBbWidth() : 0.6f;
        hiddenType = e != null ? e.getType() : null;
        pieceType = FxDraw.SOFT;
        if (e != null) {
            Identifier tex = EntitySkins.textureOf(e);
            if (tex != null) pieceType = RenderTypes.entityCutout(tex);
        }
        MiniParticles.clear();
        MiniBody.reset();
        BodyChunks.clear();
        Vec3 toPlayer = mc.player.position().subtract(ground).multiply(1, 0, 1);
        if (toPlayer.lengthSqr() < 1e-4) toPlayer = mc.player.getViewVector(1).scale(-1).multiply(1, 0, 1);
        side = toPlayer.normalize();
        perp = new Vec3(-side.z, 0, side.x);
        seed = RNG.nextLong();
        PhoenixScene.makeCracks();
        TRAIL.clear();
        shake = 0;
        flash = 0;
        FxManager.removeAll(p.entityId());
    }

    public static boolean active() {
        return active;
    }

    public static int age() {
        return age;
    }

    public static Round round() {
        return round;
    }

    public static boolean directing() {
        return active && director && age < END;
    }

    public static float shake() {
        return active ? shake : 0;
    }

    public static float flashAlpha() {
        return active ? flash : 0;
    }

    public static float letterbox() {
        if (!active || !director) return 0;
        float t = time();
        return Math.min(ease(t / 10f), 1 - ease((t - (END - 12)) / 12f));
    }

    /** The target is destroyed at the strike: hide whatever is left of it (dying body, armour). */
    public static boolean hides(EntityRenderState state) {
        // violet: from the first crack on, the body is drawn as its own broken pieces
        if (BodyChunks.broken() && state instanceof LivingEntityRenderState living && MiniBody.isTarget(living)) return true;
        if (!active || age < gone || age > gone + 60 || hiddenType == null || state.entityType != hiddenType) return false;
        double dx = state.x - lastCenter.x, dz = state.z - lastCenter.z;
        double gx = state.x - ground.x, gz = state.z - ground.z;
        return (dx * dx + dz * dz < 4 || gx * gx + gz * gz < 4) && Math.abs(state.y - ground.y) < FinaleTimeline.ROCKET_HEIGHT + 6;
    }

    public static void tick() {
        if (!active) return;
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            active = false;
            return;
        }
        age++;
        shake *= 0.86f;
        flash *= 0.78f;
        if (flash < 0.01f) flash = 0;
        Entity e = age <= hit ? target(level) : null;
        if (e != null) lastCenter = e.position().add(0, e.getBbHeight() / 2, 0);

        switch (round) {
            case RED -> PhoenixScene.tick(level);
            case ORANGE -> FireworkScene.tick(level, e);
            case YELLOW -> SphereScene.tick();
            case GREEN -> RootsScene.tick();
            case BLUE -> CrystalScene.tick(level);
            case INDIGO -> OrbitScene.tick();
            case VIOLET -> CrackScene.tick(level, e);
        }
        MiniParticles.tick();
        if (age > END && MiniParticles.isEmpty()) active = false;
    }

    public static void submit(Fx.Ctx ctx) {
        if (!active) return;
        float t = time();
        switch (round) {
            case RED -> PhoenixScene.draw(ctx, t);
            case ORANGE -> FireworkScene.draw(ctx, t);
            case YELLOW -> SphereScene.draw(ctx, t);
            case GREEN -> RootsScene.draw(ctx, t);
            case BLUE -> CrystalScene.draw(ctx, t);
            case INDIGO -> OrbitScene.draw(ctx, t);
            case VIOLET -> CrackScene.draw(ctx, t);
        }
        MiniParticles.draw(ctx);
    }
}
