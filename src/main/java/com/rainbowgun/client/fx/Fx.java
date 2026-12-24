package com.rainbowgun.client.fx;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** One running visual effect: ticks with the game, submits its own geometry every frame. */
public abstract class Fx {
    protected int age;
    /** The entity it is attached to, or -1. */
    public final int entityId;

    protected Fx(int entityId) {
        this.entityId = entityId;
    }

    /** Advances one tick; returns false once the effect is over. */
    public abstract boolean tick(ClientLevel level);

    public abstract void submit(Ctx ctx);

    /** The server ended the effect (roots snapped, ice shattered, target killed by the finale). */
    public void end(ClientLevel level) {}

    protected float time(Ctx ctx) {
        return age + ctx.partial();
    }

    protected @Nullable Entity entity(ClientLevel level) {
        return entityId >= 0 ? level.getEntity(entityId) : null;
    }

    /**
     * Entity layers (horse markings, saddles, armour) are drawn in orders 1 and up. The glows write depth, so
     * drawn before those layers they would hide them: effects always go last.
     */
    private static final int AFTER_ENTITY_LAYERS = 1000;

    /** Everything a frame of drawing needs. */
    public record Ctx(SubmitNodeCollector snc, PoseStack ps, Vec3 cam, float partial, FxDraw.Basis basis, ClientLevel level) {
        public void draw(RenderType type, SubmitNodeCollector.CustomGeometryRenderer renderer) {
            snc.order(AFTER_ENTITY_LAYERS).submitCustomGeometry(ps, type, renderer);
        }
    }
}
