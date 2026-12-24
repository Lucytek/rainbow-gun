package com.rainbowgun.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import org.jspecify.annotations.Nullable;

/** Finds the texture an entity is drawn with, to dress the pieces it breaks into. */
public final class EntitySkins {
    private EntitySkins() {}

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static @Nullable Identifier textureOf(Entity e) {
        try {
            EntityRenderer<?, ?> renderer = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(e);
            if (renderer instanceof LivingEntityRenderer lr) {
                EntityRenderState state = ((EntityRenderer) lr).createRenderState(e, 1f);
                return lr.getTextureLocation((LivingEntityRenderState) state);
            }
        } catch (RuntimeException ignored) {
            // some modded renderers need more context; the pieces then glow instead
        }
        return null;
    }
}
