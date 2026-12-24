package com.rainbowgun.client.gun;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.item.ModelRenderProperties;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ResolvableModel;
import net.minecraft.client.resources.model.ResolvedModel;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

import java.util.function.Supplier;

/**
 * Item model type {@code rainbowgun:gun}. Unlike a plain special model it knows who holds the gun
 * and where it is drawn, so the renderer can play that holder's fire/reload/inspect animation.
 * Display transforms come from the {@code base} block model (models/item/rainbow_gun.json).
 */
public final class GunItemModel implements ItemModel {
    private static final GunRenderer RENDERER = new GunRenderer();
    private static final Supplier<Vector3fc[]> EXTENTS = () -> new Vector3fc[]{new Vector3f(-0.1f, -0.1f, -0.4f), new Vector3f(1.1f, 1.0f, 1.2f)};

    private final ModelRenderProperties properties;
    private final Matrix4fc transformation;

    private GunItemModel(ModelRenderProperties properties, Matrix4fc transformation) {
        this.properties = properties;
        this.transformation = transformation;
    }

    @Override
    public void update(ItemStackRenderState output, ItemStack item, ItemModelResolver resolver, ItemDisplayContext displayContext,
                       @Nullable ClientLevel level, @Nullable ItemOwner owner, int seed) {
        output.appendModelIdentityElement(this);
        output.setAnimated();
        ItemStackRenderState.LayerRenderState layer = output.newLayer();
        GunState state = GunState.capture(item, displayContext, owner);
        layer.setExtents(EXTENTS);
        layer.setLocalTransform(transformation);
        layer.setupSpecialModel(RENDERER, state);
        output.appendModelIdentityElement(state);
        properties.applyToLayer(layer, displayContext);
    }

    public record Unbaked(Identifier base) implements ItemModel.Unbaked {
        public static final MapCodec<Unbaked> MAP_CODEC = RecordCodecBuilder.mapCodec(
                i -> i.group(Identifier.CODEC.fieldOf("base").forGetter(Unbaked::base)).apply(i, Unbaked::new));

        @Override
        public void resolveDependencies(ResolvableModel.Resolver resolver) {
            resolver.markDependency(base);
        }

        @Override
        public ItemModel bake(ItemModel.BakingContext context, Matrix4fc transformation) {
            ModelBaker baker = context.blockModelBaker();
            ResolvedModel model = baker.getModel(base);
            ModelRenderProperties properties = ModelRenderProperties.fromResolvedModel(baker, model, model.getTopTextureSlots());
            return new GunItemModel(properties, transformation);
        }

        @Override
        public MapCodec<Unbaked> type() {
            return MAP_CODEC;
        }
    }
}
