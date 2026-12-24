package com.rainbowgun.client.fx;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.DepthStencilState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.CompareOp;
import com.rainbowgun.RainbowGun;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;
import org.joml.Vector3f;

import java.util.List;

/**
 * Glows with a volume: full where the surface faces you, nothing at the outline, from every side.
 * Unlike {@link FxDraw#ADD} they do not write depth, so they add up instead of cutting each other.
 */
@EventBusSubscriber(modid = RainbowGun.MODID, value = Dist.CLIENT)
public final class Glow {
    private static final RenderPipeline PIPELINE = RenderPipelines.LIGHTNING.toBuilder()
            .withLocation(RainbowGun.id("pipeline/glow"))
            .withColorTargetState(new ColorTargetState(BlendFunction.LIGHTNING))
            .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false))
            .build();
    public static final RenderType TYPE = RenderType.create("rainbowgun_glow", RenderSetup.builder(PIPELINE).createRenderSetup());

    private Glow() {}

    @SubscribeEvent
    static void register(RegisterRenderPipelinesEvent event) {
        event.registerPipeline(PIPELINE);
    }

    /** Glowing bar; {@code colors} are ARGB, one per point. */
    public static void tube(Canvas c, List<Vec3> points, float[] radius, int[] colors, int sides) {
        Tube tube = Tube.through(points, radius, c.cam(), sides);
        for (int i = 0; i + 1 < points.size(); i++) {
            for (int s = 0; s < sides; s++) {
                float f00 = facing(tube, i, s), f01 = facing(tube, i, s + 1), f10 = facing(tube, i + 1, s), f11 = facing(tube, i + 1, s + 1);
                if (f00 + f01 + f10 + f11 <= 0) continue;
                vertex(c, tube.skin[i][s], colors[i], f00);
                vertex(c, tube.skin[i][s + 1], colors[i], f01);
                vertex(c, tube.skin[i + 1][s + 1], colors[i + 1], f11);
                vertex(c, tube.skin[i + 1][s], colors[i + 1], f10);
            }
        }
    }

    /** How much a side looks at the camera, measured across the bar: it stays bright when seen end-on. */
    private static float facing(Tube tube, int i, int s) {
        Vector3f view = new Vector3f(tube.skin[i][s]).negate();
        view.sub(new Vector3f(tube.axis[i]).mul(view.dot(tube.axis[i])));
        if (view.lengthSquared() < 1e-8f) return 0;
        float f = Math.max(0, view.normalize().dot(tube.out[i][s]));
        return f * f;
    }

    /** Round glow, dense in the middle. */
    public static void ball(Canvas c, Vec3 center, float radius, int color) {
        Vector3f origin = FxDraw.rel(center, c.cam());
        if (origin.lengthSquared() < 1e-6f) return;
        Vector3f[] frame = Solid.frame(new Vector3f(origin).negate().normalize());
        float[] ring = {0, 0.25f, 0.5f, 0.75f, 1};
        int segments = 18;
        for (int k = 0; k + 1 < ring.length; k++) {
            float in = (1 - ring[k]) * (1 - ring[k]), out = (1 - ring[k + 1]) * (1 - ring[k + 1]);
            for (int s = 0; s < segments; s++) {
                Vector3f d0 = Solid.around(frame, Math.PI * 2 * s / segments), d1 = Solid.around(frame, Math.PI * 2 * (s + 1) / segments);
                vertex(c, at(origin, d0, ring[k] * radius), color, in);
                vertex(c, at(origin, d0, ring[k + 1] * radius), color, out);
                vertex(c, at(origin, d1, ring[k + 1] * radius), color, out);
                vertex(c, at(origin, d1, ring[k] * radius), color, in);
            }
        }
    }

    private static Vector3f at(Vector3f origin, Vector3f out, float r) {
        return new Vector3f(origin).add(new Vector3f(out).mul(r));
    }

    private static void vertex(Canvas c, Vector3f p, int color, float strength) {
        c.vc().addVertex(c.pose(), p.x, p.y, p.z).setColor((int) ((color >>> 24) * strength) << 24 | color & 0xFFFFFF);
    }
}
