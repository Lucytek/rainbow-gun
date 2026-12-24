package com.rainbowgun.client.mini;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.rainbowgun.RainbowGun;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.OrderedSubmitNodeCollector;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.MovingBlockRenderState;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.gizmos.DrawableGizmoPrimitives;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Reads the exact surface an entity is drawn with: its renderer runs once into a collector that keeps the
 * quads (every layer, each with its own texture) instead of drawing them.
 */
final class ModelCapture {
    /** Corners relative to the entity's position. */
    record Quad(RenderType type, Vector3f[] corners, float[] u, float[] v, Vector3f normal, int color) {}

    private ModelCapture() {}

    /** Empty when the renderer cannot be read (some modded ones need more context). */
    static List<Quad> capture(Entity e) {
        Collector out = new Collector();
        try {
            submit(Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(e), e, out);
        } catch (RuntimeException ex) {
            RainbowGun.LOGGER.debug("Cannot read the model of {}", e, ex);
            return List.of();
        }
        return out.quads;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void submit(EntityRenderer renderer, Entity e, Collector out) {
        EntityRenderState state = renderer.createRenderState(e, 1f);
        renderer.submit(state, new PoseStack(), out, new CameraRenderState());
    }

    /** Groups the vertices four by four. */
    private static final class QuadReader implements VertexConsumer {
        private final RenderType type;
        private final List<Quad> out;
        private final Vector3f[] pos = new Vector3f[4];
        private final float[] u = new float[4], v = new float[4];
        private int n = -1, color = -1;

        QuadReader(RenderType type, List<Quad> out) {
            this.type = type;
            this.out = out;
        }

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            n = (n + 1) % 4;
            pos[n] = new Vector3f(x, y, z);
            return this;
        }

        @Override
        public VertexConsumer setColor(int r, int g, int b, int a) {
            return setColor(a << 24 | r << 16 | g << 8 | b);
        }

        @Override
        public VertexConsumer setColor(int argb) {
            color = argb;
            return this;
        }

        @Override
        public VertexConsumer setUv(float x, float y) {
            u[n] = x;
            v[n] = y;
            return this;
        }

        @Override
        public VertexConsumer setUv1(int x, int y) {
            return this;
        }

        @Override
        public VertexConsumer setUv2(int x, int y) {
            return this;
        }

        /** The last attribute of a vertex: after the fourth one the quad is complete. */
        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            if (n == 3) out.add(new Quad(type, pos.clone(), u.clone(), v.clone(), new Vector3f(x, y, z).normalize(), color));
            return this;
        }

        @Override
        public VertexConsumer setLineWidth(float width) {
            return this;
        }
    }

    /** Keeps the models; everything else an entity may submit (shadow, name, held items...) is left out. */
    private static final class Collector implements SubmitNodeCollector {
        final List<Quad> quads = new ArrayList<>();

        @Override
        public OrderedSubmitNodeCollector order(int order) {
            return this;
        }

        @Override
        public <S> void submitModel(Model<? super S> model, S state, PoseStack ps, RenderType type, int light, int overlay, int tint,
                                    @Nullable TextureAtlasSprite sprite, int outline, ModelFeatureRenderer.@Nullable CrumblingOverlay crumbling) {
            if (type.isOutline()) return;
            VertexConsumer reader = new QuadReader(type, quads);
            model.setupAnim(state);
            model.renderToBuffer(ps, sprite != null ? sprite.wrap(reader) : reader, light, overlay, tint);
        }

        @Override
        public void submitShadow(PoseStack ps, float radius, List<EntityRenderState.ShadowPiece> pieces) {}

        @Override
        public void submitNameTag(PoseStack ps, @Nullable Vec3 at, int offset, Component name, boolean seeThrough, int light, CameraRenderState camera) {}

        @Override
        public void submitText(PoseStack ps, float x, float y, FormattedCharSequence text, boolean shadow, Font.DisplayMode mode,
                               int light, int color, int background, int outline) {}

        @Override
        public void submitFlame(PoseStack ps, EntityRenderState state, Quaternionf rotation) {}

        @Override
        public void submitLeash(PoseStack ps, EntityRenderState.LeashState leash) {}

        @Override
        public void submitMovingBlock(PoseStack ps, MovingBlockRenderState state, int outline) {}

        @Override
        public void submitBlockModel(PoseStack ps, RenderType type, List<BlockStateModelPart> parts, int[] tints, int light, int overlay, int outline) {}

        @Override
        public void submitBreakingBlockModel(PoseStack ps, List<BlockStateModelPart> parts, int progress) {}

        @Override
        public void submitShapeOutline(PoseStack ps, VoxelShape shape, RenderType type, int color, float width, boolean afterTerrain) {}

        @Override
        public void submitItem(PoseStack ps, ItemDisplayContext context, int light, int overlay, int outline, int[] tints,
                               List<BakedQuad> quads, ItemStackRenderState.FoilType foil) {}

        @Override
        public void submitCustomGeometry(PoseStack ps, RenderType type, CustomGeometryRenderer renderer) {}

        @Override
        public void submitQuadParticleGroup(QuadParticleRenderState particles) {}

        @Override
        public void submitGizmoPrimitives(DrawableGizmoPrimitives.Group group, CameraRenderState camera, boolean onTop) {}
    }
}
