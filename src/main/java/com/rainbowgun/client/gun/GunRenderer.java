package com.rainbowgun.client.gun;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.rainbowgun.Round;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.world.item.ItemStack;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

import java.util.function.Consumer;

import static com.rainbowgun.client.gun.GunModel.*;

/** Draws the code-built revolver with its procedural animation pose. */
public final class GunRenderer implements SpecialModelRenderer<GunState> {
    private static final int FULL_BRIGHT = 15728880;
    private static final RenderType SOLID = RenderTypes.entityCutout(TEXTURE);
    private static final RenderType GLOW = RenderTypes.entityTranslucentEmissive(TEXTURE);
    private static final RenderType ADDITIVE = RenderTypes.lightning();
    private static final Vector3f TRIGGER_PIVOT = com.rainbowgun.client.render.Geo.P(-2.0f, -1.6f, 0);

    @Override
    public void submit(@Nullable GunState state, PoseStack ps, SubmitNodeCollector snc, int light, int overlay, boolean foil, int outline) {
        GunState s = state != null ? state : GunState.STATIC;
        GunAnimator.Pose p = GunAnimator.pose(s);
        ps.pushPose();
        ps.scale(1 / 16f, 1 / 16f, 1 / 16f);
        ps.translate(8, 8.5f, 9);

        ps.translate(p.tx, p.ty, p.tz);
        rotateAbout(ps, GRIP_PIVOT, p.ry, p.rx, p.rz);
        if (p.twirl != 0) rotateAbout(ps, TRIGGER_PIVOT, 0, -p.twirl, 0);

        snc.submitCustomGeometry(ps, SOLID, (pose, vc) -> FRAME.emit(pose, vc, light, overlay));
        int rainbow = rainbow(s.clock());
        snc.submitCustomGeometry(ps, GLOW, (pose, vc) -> {
            INLAY.emit(pose, vc, FULL_BRIGHT, overlay, 0xE6FFFFFF);
            MEDALLION_GEM.emit(pose, vc, FULL_BRIGHT, overlay, rainbow);
        });

        ps.pushPose();
        rotateAbout(ps, HAMMER_PIVOT, 0, p.hammer, 0);
        snc.submitCustomGeometry(ps, SOLID, (pose, vc) -> HAMMER.emit(pose, vc, light, overlay));
        ps.popPose();

        // crane: swings the cylinder out to the left
        ps.pushPose();
        ps.translate(CRANE_X, CRANE_Y, 0);
        ps.mulPose(Axis.ZP.rotationDegrees(p.swing));
        ps.translate(-CRANE_X, -CRANE_Y, 0);
        snc.submitCustomGeometry(ps, SOLID, (pose, vc) -> CRANE.emit(pose, vc, light, overlay));

        // ejected casings, in the crane frame so the spin does not drag them
        for (float[] c : p.casings) {
            int j = (int) c[0];
            double a = Math.toRadians(chamberAngle(j) + c[6]);
            ps.pushPose();
            ps.translate((float) Math.cos(a) * CHAMBER_R + c[2], CYL_Y + (float) Math.sin(a) * CHAMBER_R + c[3], -CYL_REAR_U + c[1]);
            ps.mulPose(Axis.XP.rotationDegrees(c[4]));
            ps.scale(c[5], c[5], c[5]);
            snc.submitCustomGeometry(ps, SOLID, (pose, vc) -> CASING.emit(pose, vc, light, overlay));
            ps.popPose();
        }

        ps.translate(0, CYL_Y, 0);
        ps.mulPose(Axis.ZP.rotationDegrees(p.spin));
        int[] chamber = p.chamber.clone();
        float[] glow = p.glow.clone();
        int[] colour = p.colour.clone();
        snc.submitCustomGeometry(ps, SOLID, (pose, vc) -> {
            CYLINDER.emit(pose, vc, light, overlay);
            for (int j = 0; j < 7; j++) {
                int color = 0xFF000000 | Round.of(colour[j]).color;
                if (chamber[j] == GunAnimator.LOADED) {
                    FRONT_TIP[j].emit(pose, vc, light, overlay, color);
                    REAR_LOADED[j].emit(pose, vc, light, overlay);
                } else if (chamber[j] == GunAnimator.SPENT) {
                    CASE_MOUTH[j].emit(pose, vc, light, overlay);
                    REAR_SPENT[j].emit(pose, vc, light, overlay);
                }
                // an empty chamber draws nothing: its bore is open, you see through it
            }
        });
        snc.submitCustomGeometry(ps, GLOW, (pose, vc) -> {
            for (int j = 0; j < 7; j++) {
                if (chamber[j] != GunAnimator.LOADED) continue;
                int c = glowColor(Round.of(colour[j]).color, glow[j]);
                FLUTE_GLOW[j].emit(pose, vc, FULL_BRIGHT, overlay, c);
                FRONT_TIP[j].emit(pose, vc, FULL_BRIGHT, overlay, glowColor(Round.of(colour[j]).color, glow[j] * 0.6f));
                REAR_PRIMER[j].emit(pose, vc, FULL_BRIGHT, overlay, c);
            }
        });

        // rounds sliding into their chambers
        for (float[] m : p.moving) {
            int r = (int) m[0], j = (int) m[1];
            double a = Math.toRadians(chamberAngle(j));
            float cx = (float) Math.cos(a), cy = (float) Math.sin(a);
            ps.pushPose();
            ps.translate(cx * (CHAMBER_R + m[3]), cy * (CHAMBER_R + m[3]), -CYL_REAR_U + m[2]);
            ps.mulPose(Axis.of(new Vector3f(-cy, cx, 0)).rotationDegrees(m[4]));
            int color = 0xFF000000 | Round.of(r).color;
            snc.submitCustomGeometry(ps, SOLID, (pose, vc) -> BULLET[r].emit(pose, vc, light, overlay));
            snc.submitCustomGeometry(ps, GLOW, (pose, vc) -> BULLET_GLOW[r].emit(pose, vc, FULL_BRIGHT, overlay, color));
            ps.popPose();
        }
        ps.popPose();

        if (p.flash > 0) {
            float f = p.flash;
            int color = p.flashColor;
            snc.submitCustomGeometry(ps, ADDITIVE, (pose, vc) -> muzzleFlash(pose, vc, f, color, s.clock()));
        }
        ps.popPose();
    }

    private static void rotateAbout(PoseStack ps, Vector3fc pivot, float yaw, float pitch, float roll) {
        if (yaw == 0 && pitch == 0 && roll == 0) return;
        ps.translate(pivot.x(), pivot.y(), pivot.z());
        if (yaw != 0) ps.mulPose(Axis.YP.rotationDegrees(yaw));
        if (pitch != 0) ps.mulPose(Axis.XP.rotationDegrees(pitch));
        if (roll != 0) ps.mulPose(Axis.ZP.rotationDegrees(roll));
        ps.translate(-pivot.x(), -pivot.y(), -pivot.z());
    }

    /** Round colour, brighter and more opaque as {@code g} grows (a seated round flashes). */
    private static int glowColor(int rgb, float g) {
        float a = Math.max(0, Math.min(1, 0.3f + 0.55f * g));
        float white = Math.max(0, Math.min(0.7f, (g - 1) * 0.35f));
        int r = (int) (((rgb >> 16) & 255) * (1 - white) + 255 * white);
        int gr = (int) (((rgb >> 8) & 255) * (1 - white) + 255 * white);
        int b = (int) ((rgb & 255) * (1 - white) + 255 * white);
        return (int) (a * 255) << 24 | r << 16 | gr << 8 | b;
    }

    private static int rainbow(float clock) {
        float h = (clock * 0.01f) % 1f;
        int rgb = java.awt.Color.HSBtoRGB(h, 0.75f, 1f) & 0xFFFFFF;
        return 0xF0000000 | rgb;
    }

    /** Star-shaped flash at the muzzle: white core fading into the round's colour. */
    private static void muzzleFlash(PoseStack.Pose pose, VertexConsumer vc, float f, int rgb, float clock) {
        Vector3f m = MUZZLE;
        int core = argb(f, 255, 255, 240), edge = argb(0, (rgb >> 16) & 255, (rgb >> 8) & 255, rgb & 255);
        int mid = argb(f * 0.85f, (rgb >> 16) & 255, (rgb >> 8) & 255, rgb & 255);
        float len = 3f + 5f * f;
        // forward spike, two crossed planes
        for (int k = 0; k < 2; k++) {
            Vector3f side = k == 0 ? new Vector3f(1, 0, 0) : new Vector3f(0, 1, 0);
            float w = 1.1f * f + 0.3f;
            quad2(vc, pose, add(m, side, -w, 0), add(m, side, w, 0), add(m, side, 0, -len * 1.3f), add(m, side, 0, -len * 1.3f), mid, mid, edge, edge);
            quad2(vc, pose, add(m, side, -w * 0.5f, 0), add(m, side, w * 0.5f, 0), add(m, side, 0, -len * 0.7f), add(m, side, 0, -len * 0.7f), core, core, mid, mid);
        }
        // petals around the muzzle
        int petals = 6;
        float rot = (clock * 37) % 360;
        for (int i = 0; i < petals; i++) {
            double a = Math.toRadians(rot + i * 360.0 / petals);
            Vector3f dir = new Vector3f((float) Math.cos(a), (float) Math.sin(a), 0);
            Vector3f tan = new Vector3f(-dir.y, dir.x, 0);
            Vector3f tip = new Vector3f(m).add(new Vector3f(dir).mul(len * 0.55f)).add(0, 0, -len * 0.35f);
            quad2(vc, pose, new Vector3f(m).add(new Vector3f(tan).mul(0.45f)), new Vector3f(m).sub(new Vector3f(tan).mul(0.45f)), tip, tip, mid, mid, edge, edge);
        }
    }

    private static Vector3f add(Vector3f m, Vector3f side, float s, float z) {
        return new Vector3f(m).add(new Vector3f(side).mul(s)).add(0, 0, z);
    }

    private static int argb(float a, int r, int g, int b) {
        return (int) (Math.max(0, Math.min(1, a)) * 255) << 24 | r << 16 | g << 8 | b;
    }

    /** One quad, emitted with both windings because the additive pipeline culls back faces. */
    static void quad2(VertexConsumer vc, PoseStack.Pose pose, Vector3f a, Vector3f b, Vector3f c, Vector3f d, int ca, int cb, int cc, int cd) {
        vc.addVertex(pose, a.x, a.y, a.z).setColor(ca);
        vc.addVertex(pose, b.x, b.y, b.z).setColor(cb);
        vc.addVertex(pose, c.x, c.y, c.z).setColor(cc);
        vc.addVertex(pose, d.x, d.y, d.z).setColor(cd);
        vc.addVertex(pose, d.x, d.y, d.z).setColor(cd);
        vc.addVertex(pose, c.x, c.y, c.z).setColor(cc);
        vc.addVertex(pose, b.x, b.y, b.z).setColor(cb);
        vc.addVertex(pose, a.x, a.y, a.z).setColor(ca);
    }

    @Override
    public void getExtents(Consumer<Vector3fc> output) {
        output.accept(new Vector3f(-0.1f, -0.1f, -0.4f));
        output.accept(new Vector3f(1.1f, 1.0f, 1.2f));
    }

    @Override
    public @Nullable GunState extractArgument(ItemStack stack) {
        return null;
    }
}
