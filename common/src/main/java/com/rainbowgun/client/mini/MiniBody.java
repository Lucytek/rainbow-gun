package com.rainbowgun.client.mini;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import static com.rainbowgun.client.fx.Easing.*;
import static com.rainbowgun.client.mini.MiniScene.*;

/** Deforms the target's own model while its mini finale plays: charred, crushed, toppled, stretched... */
public final class MiniBody {
    private static @Nullable LivingEntityRenderState pushed;

    private MiniBody() {}

    static void reset() {
        pushed = null;
    }

    static boolean isTarget(LivingEntityRenderState st) {
        if (!active || age >= gone || hiddenType == null || st.entityType != hiddenType) return false;
        ClientLevel level = Minecraft.getInstance().level;
        Entity e = level != null ? target(level) : null;
        if (e == null) return false;
        float partial = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(!level.tickRateManager().isEntityFrozen(e));
        Vec3 p = e.getPosition(partial);
        return Math.abs(st.x - p.x) < 0.3 && Math.abs(st.z - p.z) < 0.3 && Math.abs(st.y - p.y) < 0.5;
    }

    /** Before the target is drawn: blacken it, squash it, stretch it, topple it... (pops in {@link #postRender}). */
    public static void preRender(LivingEntityRenderState st, PoseStack ps) {
        if (!isTarget(st)) return;
        float t = time();
        st.hasRedOverlay = false;
        float h = st.boundingBoxHeight, w = st.boundingBoxWidth;
        ps.pushPose();
        pushed = st;
        switch (round) {
            case RED -> {
                if (t >= hit) {
                    st.lightCoords = LightCoordsUtil.pack(0, 0);
                    float c = PhoenixScene.crumble(t);
                    ps.scale(1 + 0.25f * (1 - c), c, 1 + 0.25f * (1 - c));
                }
            }
            case YELLOW -> {
                if (SphereScene.xray(t)) st.lightCoords = LightCoordsUtil.pack(0, 0);
                if (t > 22) ps.translate((RNG.nextFloat() - 0.5f) * 0.06f, 0, (RNG.nextFloat() - 0.5f) * 0.06f);
            }
            case GREEN -> {
                float sq = ease((t - 12) / 10f);
                float crunch = (float) Math.sin(t * 2.3) * 0.06f * sq;
                ps.scale(1 + 0.15f * sq + crunch, 1 - 0.42f * sq - crunch, 1 + 0.15f * sq + crunch);
                ps.mulPose(com.mojang.math.Axis.ZP.rotationDegrees((float) Math.sin(t * 1.7) * 7 * sq));
                ps.mulPose(com.mojang.math.Axis.XP.rotationDegrees((float) Math.cos(t * 1.3) * 5 * sq));
            }
            case BLUE -> {
                if (t >= hit) {
                    Vec3 pivot = perp.scale(w / 2);
                    ps.translate(pivot.x, 0, pivot.z);
                    ps.mulPose(CrystalScene.toppleRot(t));
                    ps.translate(-pivot.x, 0, -pivot.z);
                }
            }
            case INDIGO -> {
                float k = ease((t - 18) / (hit - 18f));
                if (k > 0) {
                    Vec3 to = OrbitScene.orbitPoint().subtract(st.x, st.y + h / 2, st.z);
                    org.joml.Quaternionf q = new org.joml.Quaternionf().rotationTo(0, 1, 0, (float) to.x, (float) to.y, (float) to.z);
                    org.joml.Quaternionf turn = new org.joml.Quaternionf().slerp(q, Math.min(1, k * 2));
                    // the tail stays put, the head is pulled into the point: a long thin thread
                    float reach = (float) to.length() + h * 0.2f;
                    float stretch = Mth.clamp(1 + k * (reach + h / 2 - h) / h, 1, 3.2f);
                    ps.translate(0, h / 2, 0);
                    ps.mulPose(turn);
                    ps.translate(0, -h / 2, 0);
                    ps.scale(1 - 0.8f * k, stretch, 1 - 0.8f * k);
                }
            }
            default -> {}
        }
    }

    public static void postRender(LivingEntityRenderState st, PoseStack ps) {
        if (pushed == st) {
            ps.popPose();
            pushed = null;
        }
    }
}
