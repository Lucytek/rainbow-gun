package com.rainbowgun.client;

import com.rainbowgun.PrismEffects;
import com.rainbowgun.Round;
import com.rainbowgun.client.fx.Fx;
import com.rainbowgun.client.fx.FxDraw;
import com.rainbowgun.client.fx.FxManager;
import com.rainbowgun.net.FinaleImpactPayload;
import com.rainbowgun.net.FinalePayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3x2fStack;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;

/**
 * Client side of "Prisma completo". Timeline in ticks (impact at {@link PrismEffects#FINALE_IMPACT}):
 * <ul>
 * <li>0-12: storm clouds roll in over the whole sky, it goes dark, lightning flickers inside them</li>
 * <li>12-28: right above the target the clouds tear open; golden light pours through, a choir sings</li>
 * <li>16-30: a solid seven-band rainbow beam comes down out of the hole</li>
 * <li>30-54: it slows almost to a stop while the title shows</li>
 * <li>54-76: it dives onto the target</li>
 * <li>76: impact - flash, shards, the target shatters; a wave runs out over the ground: it shakes, clods of
 * earth jump, and real flowers grow behind it in a rainbow wheel; petals rain down; the clouds clear away</li>
 * </ul>
 * The camera stays low by the target, looking up.
 */
public final class FinaleCinematic {
    private static final int IMPACT = PrismEffects.FINALE_IMPACT, END = PrismEffects.FINALE_END;
    private static final int SKY_BACK = IMPACT + 25, SKY_END = SKY_BACK + 50;
    private static final int STORM_SKY = 0xFF1C1E27, STORM_FOG = 0xFF25272F, STORM_CLOUD = 0xFF30323A;
    private static final int GOLD = 0xFFD9A0, WARM = 0xFFF4DC;
    /** Height of the storm cloud layer above the ground, and the beam's band width. */
    private static final double CLOUD_Y = 30;
    private static final float BW = 0.85f;

    private static boolean active, director;
    private static int age, targetId, impactAge = -1;
    private static Vec3 center = Vec3.ZERO, ground = Vec3.ZERO, side = new Vec3(1, 0, 0);
    private static double groundY;
    private static float shake;
    private static @Nullable EntityType<?> hiddenType;
    private static Vec3 hiddenAt = Vec3.ZERO;
    private static final List<Puff> PUFFS = new ArrayList<>();
    private static final List<Ray> RAYS = new ArrayList<>();
    private static final List<Shard> SHARDS = new ArrayList<>();
    private static final List<Shard> GLITTER = new ArrayList<>();
    private static final List<Petal> PETALS = new ArrayList<>();
    private static final List<Piece> PIECES = new ArrayList<>();
    private static final List<Sprout> SPROUTS = new ArrayList<>();
    private static final List<Shard> DUST = new ArrayList<>();
    private static final Map<Identifier, RenderType> PIECE_TYPES = new HashMap<>();
    private static RenderType pieceType = FxDraw.SOFT;
    private static final Random RNG = new Random();
    private static long flashSeed;

    private FinaleCinematic() {}

    private static final class Puff {
        double x, y, z, d0, ang;
        float hx, hy, hz, shade, delay;
    }

    private static final class Ray {
        double angle, groundR, phase;
        float width, alpha;
    }

    private static final class Shard {
        Vec3 pos, vel;
        int life, max, color;
        float width;
    }

    private static final class Petal {
        Vec3 pos, vel;
        int life, max, color;
        float size, rot, spin;
        boolean landed;
    }

    private static final class Piece {
        Vec3 from, to;
        int land, color;
        float size, u0, v0, du, dv, spinX, spinY;
    }


    private static final class Sprout {
        Vec3 pos;
        int tick, color;
    }

    // ---------------------------------------------------------------- lifecycle

    public static void start(FinalePayload p) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        active = true;
        age = 0;
        impactAge = -1;
        targetId = p.entityId();
        director = p.shooterId() == mc.player.getId();
        center = p.center();
        groundY = center.y - p.height() / 2;
        ground = new Vec3(center.x, groundY, center.z);
        Vec3 toPlayer = mc.player.position().subtract(ground).multiply(1, 0, 1);
        if (toPlayer.lengthSqr() < 1e-4) toPlayer = mc.player.getViewVector(1).scale(-1).multiply(1, 0, 1);
        side = toPlayer.normalize();
        Random r = new Random();
        flashSeed = r.nextLong();

        // the storm: two layers of big blocky cloud puffs covering the sky all around
        PUFFS.clear();
        for (int layer = 0; layer < 2; layer++) {
            double step = layer == 0 ? 6.5 : 8.5, reach = layer == 0 ? 80 : 70;
            for (double gx = -reach; gx <= reach; gx += step)
                for (double gz = -reach; gz <= reach; gz += step) {
                    double x = gx + (r.nextDouble() - 0.5) * step * 0.8, z = gz + (r.nextDouble() - 0.5) * step * 0.8;
                    double d = Math.sqrt(x * x + z * z);
                    if (d > reach) continue;
                    Puff pf = new Puff();
                    pf.x = x;
                    pf.z = z;
                    pf.y = CLOUD_Y + (layer == 0 ? 0 : 3.2) + r.nextDouble() * 2;
                    pf.d0 = d;
                    pf.ang = Math.atan2(z, x);
                    pf.hx = (float) (step * (0.55 + r.nextDouble() * 0.35));
                    pf.hz = (float) (step * (0.55 + r.nextDouble() * 0.35));
                    pf.hy = 1.2f + r.nextFloat() * 1.6f;
                    pf.shade = 0.82f + r.nextFloat() * 0.3f;
                    pf.delay = (float) ((reach - d) / reach * 9 + r.nextDouble() * 2);
                    PUFFS.add(pf);
                }
        }
        RAYS.clear();
        for (int i = 0; i < 18; i++) {
            Ray ray = new Ray();
            ray.angle = Math.PI * 2 * i / 18 + r.nextDouble() * 0.3;
            ray.groundR = 3 + r.nextDouble() * 9;
            ray.phase = r.nextDouble() * 10;
            ray.width = 1.6f + r.nextFloat() * 2.6f;
            ray.alpha = 0.07f + r.nextFloat() * 0.07f;
            RAYS.add(ray);
        }
        SHARDS.clear();
        GLITTER.clear();
        PETALS.clear();
        PIECES.clear();
        SPROUTS.clear();
        DUST.clear();
        hiddenType = null;
        shake = 0;
    }

    public static void impact(FinaleImpactPayload p) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) return;
        if (!active) {
            active = true;
            age = IMPACT;
            center = p.center();
            groundY = center.y - 1;
            ground = new Vec3(center.x, groundY, center.z);
        }
        impactAge = age;
        shake = 1.2f;
        Vec3 c = p.center();
        Random r = new Random();
        Entity e = level.getEntity(p.entityId());
        float w = 0.6f, h = 1.8f;
        pieceType = FxDraw.SOFT;
        if (e != null) {
            w = e.getBbWidth();
            h = e.getBbHeight();
            hiddenType = e.getType();
            hiddenAt = e.position();
            Identifier tex = textureOf(e);
            if (tex != null) pieceType = PIECE_TYPES.computeIfAbsent(tex, RenderTypes::entityCutout);
        } else {
            hiddenAt = ground;
        }
        FxManager.endAll(p.entityId());

        // coloured shards bursting out of the body like a star
        for (int i = 0; i < 900; i++) {
            Shard s = new Shard();
            Vec3 d = new Vec3(r.nextGaussian(), r.nextGaussian() * 0.8 + 0.35, r.nextGaussian()).normalize();
            s.pos = c.add(d.scale(0.2));
            s.vel = d.scale(0.35 + r.nextDouble() * r.nextDouble() * 1.6);
            s.max = s.life = 22 + r.nextInt(40);
            s.color = i % 9 == 0 ? 0xFFFFFF : Round.of(r.nextInt(7)).color;
            s.width = 0.05f + r.nextFloat() * 0.08f;
            SHARDS.add(s);
        }
        for (int i = 0; i < 160; i++) {
            Petal pt = new Petal();
            Vec3 d = new Vec3(r.nextGaussian(), Math.abs(r.nextGaussian()) + 0.6, r.nextGaussian()).normalize();
            pt.pos = c.add(d.scale(0.3));
            pt.vel = d.scale(0.25 + r.nextDouble() * 0.55);
            // they dissolve in flight in about a second
            pt.max = pt.life = 16 + r.nextInt(10);
            pt.color = Round.of(i % 7).color;
            pt.size = 0.08f + r.nextFloat() * 0.07f;
            pt.rot = r.nextFloat() * 6;
            pt.spin = (r.nextFloat() - 0.5f) * 0.4f;
            PETALS.add(pt);
        }
        // where the real flowers will grow (the server plants them as the wave passes)
        List<BlockPos> flowers = p.flowers();
        for (BlockPos b : flowers) {
            Sprout sp = new Sprout();
            sp.pos = new Vec3(b.getX() + 0.5, b.getY() + 0.05, b.getZ() + 0.5);
            double dx = sp.pos.x - hiddenAt.x, dz = sp.pos.z - hiddenAt.z;
            sp.tick = PrismEffects.flowerTick(Math.sqrt(dx * dx + dz * dz));
            int slice = Math.floorMod((int) Math.floor((Math.atan2(dz, dx) + Math.PI) / (Math.PI * 2) * 7), 7);
            sp.color = Round.of(slice).color;
            SPROUTS.add(sp);
        }
        // the target shatters; its pieces fly out to where flowers will grow
        int n = Math.min(32, Math.max(flowers.size(), 20));
        for (int i = 0; i < n; i++) {
            Piece pc = new Piece();
            pc.from = new Vec3(hiddenAt.x + (r.nextDouble() - 0.5) * w * 0.8, hiddenAt.y + r.nextDouble() * h, hiddenAt.z + (r.nextDouble() - 0.5) * w * 0.8);
            if (!SPROUTS.isEmpty()) {
                Sprout sp = SPROUTS.get(i * SPROUTS.size() / n);
                pc.to = sp.pos.add(0, 0.07, 0);
                pc.land = sp.tick;
                pc.color = sp.color;
            } else {
                double a = r.nextDouble() * Math.PI * 2, d = 2 + r.nextDouble() * 5;
                pc.to = new Vec3(hiddenAt.x + Math.cos(a) * d, groundY + 0.1, hiddenAt.z + Math.sin(a) * d);
                pc.land = PrismEffects.flowerTick(d);
                pc.color = Round.of(i % 7).color;
            }
            pc.land = Math.max(pc.land, 8);
            pc.size = (float) Math.max(0.08, Math.min(0.24, (w + h) * 0.07)) * (0.7f + r.nextFloat() * 0.6f);
            pc.du = 0.12f + r.nextFloat() * 0.1f;
            pc.dv = pc.du;
            pc.u0 = r.nextFloat() * (1 - pc.du);
            pc.v0 = r.nextFloat() * (1 - pc.dv) * 0.6f;
            pc.spinX = (r.nextFloat() - 0.5f) * 0.9f;
            pc.spinY = (r.nextFloat() - 0.5f) * 0.9f;
            PIECES.add(pc);
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    static @Nullable Identifier textureOf(Entity e) {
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

    public static void tick() {
        if (!active) return;
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) {
            active = false;
            return;
        }
        age++;
        shake *= 0.9f;
        if (age > 56 && impactAge < 0) shake = Math.max(shake, Math.min(1, (age - 56) / (float) (IMPACT - 56)) * 0.35f);
        if (impactAge >= 0 && age - impactAge < 26) shake = Math.max(shake, 0.35f * (1 - (age - impactAge) / 26f));
        if (lightning(age) > 0.5f) shake = Math.max(shake, 0.12f);

        // a few sparkles shed by the descending beam
        if (age >= 16 && impactAge < 0) {
            Vec3 head = head(age);
            for (int i = 0; i < 3; i++) {
                Shard m = new Shard();
                m.pos = head.add(RNG.nextGaussian() * 2, RNG.nextDouble() * 3, RNG.nextGaussian() * 2);
                m.vel = new Vec3(RNG.nextGaussian() * 0.03, -0.03 - RNG.nextDouble() * 0.03, RNG.nextGaussian() * 0.03);
                m.max = m.life = 30 + RNG.nextInt(20);
                m.width = 0.08f + RNG.nextFloat() * 0.08f;
                m.color = RNG.nextInt(3) == 0 ? 0xFFFFFF : Round.of(RNG.nextInt(7)).color;
                GLITTER.add(m);
            }
        }
        for (Shard m : GLITTER) {
            m.vel = m.vel.scale(0.96);
            m.pos = m.pos.add(m.vel);
            m.life--;
        }
        GLITTER.removeIf(m -> m.life <= 0);
        for (Shard d : DUST) {
            d.vel = d.vel.scale(0.92);
            d.pos = d.pos.add(d.vel);
            d.width += 0.04f;
            d.life--;
        }
        DUST.removeIf(d -> d.life <= 0);
        for (Shard s : SHARDS) {
            s.vel = s.vel.scale(0.9).add(0, -0.01, 0);
            s.pos = s.pos.add(s.vel);
            double floor = surface(level, s.pos) + 0.02;
            if (s.pos.y < floor) {
                s.pos = new Vec3(s.pos.x, floor, s.pos.z);
                s.vel = s.vel.multiply(0.6, 0, 0.6);
            }
            s.life--;
        }
        SHARDS.removeIf(s -> s.life <= 0);
        for (Petal p : PETALS) {
            if (!p.landed) {
                p.vel = p.vel.scale(0.94).add(Math.sin(p.life * 0.2 + p.rot) * 0.004, -0.012, Math.cos(p.life * 0.17 + p.rot) * 0.004);
                p.pos = p.pos.add(p.vel);
                p.rot += p.spin;
                double floor = surface(level, p.pos) + 0.04;
                if (p.pos.y < floor) {
                    p.pos = new Vec3(p.pos.x, floor, p.pos.z);
                    p.vel = Vec3.ZERO;
                    p.landed = true;
                }
            }
            p.life--;
        }
        PETALS.removeIf(p -> p.life <= 0);
        if (age > Math.max(END, SKY_END) && SHARDS.isEmpty() && PETALS.isEmpty()) active = false;
    }

    /** Top of the ground under a point (blocks, not flowers or grass). */
    private static double surface(ClientLevel level, Vec3 p) {
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(p.x), Mth.floor(p.z));
        return Math.abs(y - groundY) < 6 ? y : groundY;
    }

    public static boolean active() {
        return active;
    }

    public static int age() {
        return age;
    }

    // ---------------------------------------------------------------- timeline helpers

    private static float time() {
        Minecraft mc = Minecraft.getInstance();
        return age + (mc.isPaused() ? 0 : mc.getDeltaTracker().getGameTimeDeltaPartialTick(false));
    }

    private static float ease(float k) {
        k = Mth.clamp(k, 0, 1);
        return k < 0.5f ? 4 * k * k * k : 1 - (float) Math.pow(-2 * k + 2, 3) / 2;
    }

    private static float easeOut(float k) {
        k = Mth.clamp(k, 0, 1);
        return 1 - (1 - k) * (1 - k) * (1 - k);
    }

    private static float backOut(float k) {
        k = Mth.clamp(k, 0, 1) - 1;
        return 1 + k * k * (2.7f * k + 1.7f);
    }

    private static float clamp01(float k) {
        return Mth.clamp(k, 0, 1);
    }

    /** Height above the ground of the beam's tip: comes out of the clouds, nearly stops under the title, dives. */
    private static double headHeight(float t) {
        if (t < 16) return CLOUD_Y;
        if (t < 30) return Mth.lerp(easeOut((t - 16) / 14f), CLOUD_Y, 15);
        if (t < 54) return Mth.lerp((t - 30) / 24f, 15, 13);
        float k = clamp01((t - 54) / (IMPACT - 54f));
        return 13 * (1 - Math.pow(k, 2.3));
    }

    private static Vec3 head(float t) {
        return ground.add(0, headHeight(t), 0);
    }

    /** Radius of the tear in the clouds. */
    private static double holeRadius(float t) {
        double r = 22 * easeOut((t - 12) / 16f) + 3 * clamp01((t - 28) / 30f);
        if (impactAge >= 0) r += 60 * ease((t - impactAge - 20) / 50f);   // the storm clears away
        return r;
    }

    /** Lightning inside the clouds while the storm gathers: 0..1. */
    private static float lightning(float t) {
        if (t > 14 || !active) return 0;
        int tick = (int) t;
        Random r = new Random(flashSeed + tick);
        return (tick == 3 || tick == 4 || tick == 9 || (tick > 0 && r.nextFloat() < 0.12f)) ? 0.7f + r.nextFloat() * 0.3f : 0;
    }

    // ---------------------------------------------------------------- sky (mixin)

    private static float stormK() {
        return active ? ease(time() / 10f) : 0;
    }

    private static float backK() {
        return active ? ease((time() - SKY_BACK) / 50f) : 1;
    }

    private static int sky(int value, int storm) {
        if (!active) return value;
        int c = ARGB.srgbLerp(stormK(), value, storm);
        float fl = lightning(time());
        if (fl > 0) c = ARGB.srgbLerp(fl * 0.35f, c, 0xFF8890A8);
        return ARGB.srgbLerp(backK(), c, value);
    }

    public static int skyColor(int value) {
        return sky(value, STORM_SKY);
    }

    public static int fogColor(int value) {
        return sky(value, STORM_FOG);
    }

    public static int cloudColor(int value) {
        return sky(value, STORM_CLOUD);
    }

    public static float starBrightness(float value) {
        if (!active) return value;
        return Mth.lerp(backK(), value * (1 - stormK()), value);
    }

    public static float skyLight(float value) {
        if (!active) return value;
        float s = Mth.lerp(stormK(), value, value * 0.45f);
        return Mth.lerp(backK(), s, value);
    }

    // ---------------------------------------------------------------- screen

    /** White flash right at the impact. */
    public static float flashAlpha() {
        if (!active || impactAge < 0) return 0;
        float t = time() - impactAge;
        return t < 0 || t > 14 ? 0 : (float) Math.pow(1 - t / 14f, 1.8) * 0.75f;
    }

    /** Cinema bars, 0 = hidden, 1 = fully in. Only for the shooter, whose camera is taken over. */
    public static float letterbox() {
        if (!active || !director) return 0;
        float t = time();
        return Math.min(ease(t / 14f), 1 - ease((t - (END - 16)) / 16f));
    }

    public static boolean directing() {
        return active && director && age < END;
    }

    public static float shake() {
        return shake;
    }

    /** The dying target is hidden: it shattered into pieces. */
    public static boolean hides(EntityRenderState state) {
        if (impactAge < 0 || hiddenType == null || age - impactAge > 200) return false;
        if (state.entityType != hiddenType) return false;
        double dx = state.x - hiddenAt.x, dz = state.z - hiddenAt.z, dy = state.y - hiddenAt.y;
        return dx * dx + dz * dz < 2.5 && Math.abs(dy) < 3;
    }

    /** The title cards: drawn by hand over the cinema bars, while the beam hovers. */
    public static void drawTitle(GuiGraphicsExtractor g, Font font) {
        if (!active) return;
        float t = time();
        int w = g.guiWidth(), h = g.guiHeight();
        float in0 = 18, out0 = 47;
        if (t > in0 && t < out0 + 10) {
            String text = Component.translatable("title.rainbowgun.prism").getString().toUpperCase(Locale.ROOT);
            float out = clamp01((t - out0) / 8f);
            float scale = Mth.clamp(w / 150f, 2f, 4f);
            // low in the frame: the sky above belongs to the light coming down
            int cy = (int) (h * 0.7f);
            float bandA = clamp01((t - in0) / 6f) * (1 - out);
            int bandH = (int) (font.lineHeight * scale * 2.4f);
            for (int s = 0; s < 48; s++) {
                int x0 = w * s / 48, x1 = w * (s + 1) / 48;
                float e = 1 - Math.abs((s + 0.5f) / 24f - 1);
                int a = (int) (bandA * 150 * Math.pow(e, 0.7));
                if (a > 0) g.fillGradient(x0, cy - bandH / 2, x1, cy + bandH / 2, a / 3 << 24, a << 24);
            }
            float spacing = 1.6f;
            float total = -spacing;
            for (int i = 0; i < text.length(); i++) total += font.width(String.valueOf(text.charAt(i))) + spacing;
            float x = w / 2f - total * scale / 2f;
            int n = text.length();
            for (int i = 0; i < n; i++) {
                String cs = String.valueOf(text.charAt(i));
                float k = clamp01((t - in0 - i * 1.1f) / 7f);
                if (k > 0 && !cs.isBlank()) {
                    int rgb = rainbowAt(n <= 1 ? 0 : i / (float) (n - 1));
                    float alpha = Math.min(1, k * 2) * (1 - out);
                    float y = cy - font.lineHeight * scale / 2f - (1 - backOut(k)) * 22 - out * 12;
                    Matrix3x2fStack pose = g.pose();
                    pose.pushMatrix();
                    pose.translate(x, y);
                    pose.scale(scale, scale);
                    int glow = ARGB.color((int) (alpha * 80), FxDraw.lerpRgb(rgb, 0xFFFFFF, 0.35f));
                    g.text(font, cs, -1, 0, glow, false);
                    g.text(font, cs, 1, 0, glow, false);
                    g.text(font, cs, 0, -1, glow, false);
                    g.text(font, cs, 0, 1, glow, false);
                    g.text(font, cs, 0, 0, ARGB.color((int) (alpha * 255), FxDraw.lerpRgb(rgb, 0xFFFFFF, 0.12f * (1 - k))), true);
                    pose.popMatrix();
                }
                x += (font.width(cs) + spacing) * scale;
            }
            float lk = ease(clamp01((t - in0 - 6) / 12f)) * (1 - out);
            int half = (int) (total * scale * 0.5f * lk);
            int ly = cy + (int) (font.lineHeight * scale * 0.72f);
            if (half > 2) {
                for (int j = 0; j < 7; j++) {
                    int x0 = w / 2 - half + 2 * half * j / 7, x1 = w / 2 - half + 2 * half * (j + 1) / 7;
                    g.fill(x0, ly, x1, ly + 2, ARGB.color((int) (230 * (1 - out)), Round.of(j).color));
                }
            }
            float sk = clamp01((t - in0 - 14) / 8f) * (1 - out);
            if (sk > 0.02f) {
                String sub = spaced(Component.translatable("title.rainbowgun.chain").getString().toUpperCase(Locale.ROOT));
                g.centeredText(font, sub, w / 2, ly + 7, ARGB.color((int) (sk * 235), 0xFFFFFF));
            }
        }
    }

    private static String spaced(String s) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            if (i > 0) b.append(' ');
            b.append(s.charAt(i));
        }
        return b.toString();
    }

    private static int rainbowAt(float k) {
        float f = Mth.clamp(k, 0, 1) * 6;
        int i = Math.min(5, (int) f);
        return FxDraw.lerpRgb(Round.of(i).color, Round.of(i + 1).color, f - i);
    }

    // ---------------------------------------------------------------- camera director

    public record Shot(Vec3 pos, float yaw, float pitch, float roll) {}

    private static Vec3 lerp(Vec3 a, Vec3 b, double k) {
        return a.add(b.subtract(a).scale(k));
    }

    private static Vec3 rotY(Vec3 v, double a) {
        double c = Math.cos(a), s = Math.sin(a);
        return new Vec3(v.x * c - v.z * s, v.y, v.x * s + v.z * c);
    }

    /**
     * Where the shooter's camera is this frame, or null when the player has it. Low, close to the target,
     * looking up at the sky and the beam coming down; then down onto the target; then back to show the flowers.
     */
    public static @Nullable Shot camera(Vec3 playerEye, float playerYaw, float playerPitch) {
        if (!directing()) return null;
        float t = time();
        float w = Math.min(ease(t / 18f), 1 - ease((t - (END - 28)) / 28f));
        if (w <= 0) return null;

        Vec3 dir = rotY(side, Math.toRadians(40 + 30 * ease(t / (float) END)));
        Vec3 want, focus;
        if (impactAge < 0) {
            want = ground.add(dir.scale(Mth.lerp(ease((t - 50) / 24f), 15, 9))).add(0, 1.3, 0);
            float dive = ease((t - 52) / 22f);
            double fy;
            if (t < 16) fy = Mth.lerp(ease(t / 12f), 2, CLOUD_Y * 0.7);
            else fy = Mth.lerp(ease((t - 16) / 8f), CLOUD_Y * 0.7, headHeight(t) * Mth.lerp(dive, 1.05, 0.45) + 1.5);
            focus = ground.add(0, fy, 0);
        } else {
            float tau = t - impactAge;
            float k = easeOut(tau / 50f);
            want = ground.add(dir.scale(Mth.lerp(k, 7.5, 15))).add(0, Mth.lerp(k, 1.1, 8), 0);
            focus = ground.add(0, Mth.lerp(k, 1.0, 0.2), 0);
        }
        // never put the camera inside a wall
        ClientLevel level = Minecraft.getInstance().level;
        Entity viewer = Minecraft.getInstance().player;
        if (level != null && viewer != null) {
            Vec3 from = ground.add(0, 1.5, 0);
            HitResult hit = level.clip(new ClipContext(from, want, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, viewer));
            if (hit.getType() != HitResult.Type.MISS) want = hit.getLocation().add(from.subtract(want).normalize().scale(0.4));
        }

        Random r = new Random((long) (t * 3));
        float s = shake * 0.45f;
        want = want.add((r.nextFloat() - 0.5) * s, (r.nextFloat() - 0.5) * s, (r.nextFloat() - 0.5) * s);
        Vec3 d = focus.subtract(want);
        float yaw = (float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90;
        float pitch = (float) -(Mth.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)) * Mth.RAD_TO_DEG);
        pitch = Math.max(pitch, -80);
        float roll = impactAge < 0 && t > 56 ? 3 * (float) Math.sin((t - 56) / 20f * Math.PI) : 0;
        yaw += (r.nextFloat() - 0.5f) * shake * 3;
        pitch += (r.nextFloat() - 0.5f) * shake * 3;

        // blend around the target (polar), never straight through it
        double pa = Math.atan2(playerEye.z - center.z, playerEye.x - center.x);
        double pr = Math.max(Math.hypot(playerEye.x - center.x, playerEye.z - center.z), 2.5);
        double wa = Math.atan2(want.z - center.z, want.x - center.x);
        double wr = Math.hypot(want.x - center.x, want.z - center.z);
        double da = Mth.wrapDegrees(Math.toDegrees(wa - pa));
        double ba = pa + Math.toRadians(da) * w;
        double br = Mth.lerp(w, pr, wr);
        Vec3 pos = w >= 1 ? want : new Vec3(center.x + Math.cos(ba) * br, Mth.lerp(w, playerEye.y, want.y), center.z + Math.sin(ba) * br);
        return new Shot(pos, playerYaw + Mth.wrapDegrees(yaw - playerYaw) * w, Mth.lerp(w, playerPitch, pitch), roll * w);
    }

    // ---------------------------------------------------------------- drawing

    public static void submit(Fx.Ctx ctx) {
        if (!active) return;
        float t = time();
        drawStorm(ctx, t);
        if (t >= 16 && (impactAge < 0 || t - impactAge < 20)) drawBeam(ctx, t);
        drawDrift(ctx);
        if (impactAge >= 0) drawImpact(ctx, t - impactAge);
    }

    /** The storm clouds, the tear above the target, the golden light behind it and the soft shafts below. */
    private static void drawStorm(Fx.Ctx ctx, float t) {
        float fade = impactAge < 0 ? 1 : 1 - ease((t - impactAge - 18) / 30f);
        if (fade <= 0 || PUFFS.isEmpty()) return;
        Vec3 cam = ctx.cam();
        double hole = holeRadius(t);
        float open = clamp01((t - 12) / 10f);
        float flash = lightning(t);
        ctx.draw(FxDraw.OPAQUE, (pose, vc) -> {
            for (Puff pf : PUFFS) {
                float in = clamp01((t - pf.delay) / 5f);
                if (in <= 0) continue;
                // puffs inside the tear are pushed out to its edge, as if the clouds part
                double half = Math.max(pf.hx, pf.hz);
                double d = Math.max(pf.d0, hole + half * 0.7);
                if (d > 95) continue;
                double x = Math.cos(pf.ang) * d, z = Math.sin(pf.ang) * d;
                Vec3 c = ground.add(x, pf.y + (1 - in) * 6, z);
                float edge = (float) clamp01(1 - (float) ((d - half * 0.5 - hole) / 4)) * open * 0.8f;
                int base = FxDraw.lerpRgb(0x3C3E48, 0x9AA2BC, flash * (0.6f + 0.4f * (float) Math.sin(pf.ang * 3 + pf.d0)));
                base = FxDraw.lerpRgb(base, 0xFFD88C, edge * 0.85f);
                // opaque: they roll in by growing and clear away by shrinking
                float s = (0.15f + 0.85f * easeOut(in)) * fade;
                if (s < 0.03f) continue;
                int a = 255;
                int top = a << 24 | FxDraw.lerpRgb(base, 0xFFFFFF, 0.08f) & 0xFFFFFF;
                int sideC = a << 24 | scale(base, pf.shade * 0.9f);
                int bottom = a << 24 | scale(base, pf.shade * 0.72f);
                FxDraw.shadedBox(vc, pose, cam, c, pf.hx * s, pf.hy * s, pf.hz * s, top, sideC, bottom, FxDraw.FULL_BRIGHT);
            }
        });
        if (open <= 0) return;
        float k = open * fade;
        Vec3 sky = ground.add(0, CLOUD_Y + 14, 0);
        ctx.draw(FxDraw.ADD, (pose, vc) -> {
            // no visible source: only a faint warm haze behind the tear, wider than it, so it has no edge
            FxDraw.disc(vc, pose, cam, sky, new Vector3f(0, 1, 0), (float) hole + 16, FxDraw.argb(0.3f * k, WARM), FxDraw.argb(0, GOLD), 48);
            // soft shafts of light falling from the tear onto the ground
            for (Ray ray : RAYS) {
                double a = ray.angle + t * 0.004 + Math.sin(t * 0.03 + ray.phase) * 0.06;
                Vec3 top = ground.add(Math.cos(a) * hole * 0.6, CLOUD_Y, Math.sin(a) * hole * 0.6);
                Vec3 bot = ground.add(Math.cos(a) * ray.groundR, 0.3, Math.sin(a) * ray.groundR);
                float grow = easeOut((t - 14 - (float) ray.phase * 0.4f) / 16f);
                if (grow <= 0) continue;
                Vec3 b = lerp(top, bot, grow);
                float flick = 0.8f + 0.2f * (float) Math.sin(t * 0.09 + ray.phase * 2);
                FxDraw.path(vc, pose, cam, List.of(top, lerp(top, b, 0.5), b), new float[]{ray.width, ray.width * 1.3f, ray.width * 1.7f},
                        new int[]{FxDraw.argb(ray.alpha * k * flick, WARM), FxDraw.argb(ray.alpha * 0.7f * k * flick, GOLD), FxDraw.argb(0, GOLD)});
            }
            // the light gathering on the ground round the target
            float ck = ease((t - 20) / 16f) * k;
            if (ck > 0 && impactAge < 0) {
                FxDraw.disc(vc, pose, cam, ground.add(0, 0.12, 0), new Vector3f(0, 1, 0), 4.5f, FxDraw.argb(0.35f * ck, WARM), FxDraw.argb(0, GOLD), 40);
                FxDraw.ring(vc, pose, cam, ground.add(0, 0.18, 0), new Vector3f(0, 1, 0), 3.6f + 0.15f * (float) Math.sin(t * 0.25), 0.25f, FxDraw.argb(0.8f * ck, WARM), 64);
            }
        });
    }

    private static int scale(int rgb, float k) {
        int r = Math.min(255, (int) ((rgb >> 16 & 255) * k)), g = Math.min(255, (int) ((rgb >> 8 & 255) * k)), b = Math.min(255, (int) ((rgb & 255) * k));
        return r << 16 | g << 8 | b;
    }

    /**
     * The rainbow: seven straight columns of light, one per colour, ~4 blocks wide each and side by side,
     * coming down together out of the big tear in the clouds. Each has full colour, a whiter core and a
     * bright star at its tip. They slow down under the title, then dive: bending in, they close together
     * onto the target. After the impact they dissolve into light from the bottom up.
     */
    private static void drawBeam(Fx.Ctx ctx, float t) {
        Vec3 cam = ctx.cam();
        boolean after = impactAge >= 0;
        float tau = after ? t - impactAge : 0;
        double topY = ground.y + CLOUD_Y + 3;
        double tipY = after ? ground.y + 0.3 : head(t).y;
        double bottomY = after ? Mth.lerp(ease(tau / 16f), tipY, topY) : tipY;
        if (topY - bottomY < 0.15) return;
        Vec3 toCam = cam.subtract(ground).multiply(1, 0, 1);
        if (toCam.lengthSqr() < 1e-6) toCam = new Vec3(1, 0, 0);
        Vec3 n = toCam.normalize();
        Vec3 right = new Vec3(0, 1, 0).cross(n).normalize();
        // how far they have closed in: 0 = parallel, 1 = one bundle on the target
        float close = after ? 1 : ease(clamp01((t - 54) / (IMPACT - 54f)));
        double len = topY - bottomY;
        int segs = 40;
        double[] y = new double[segs + 1], squeeze = new double[segs + 1], cap = new double[segs + 1];
        float[] flow = new float[segs + 1];
        for (int j = 0; j <= segs; j++) {
            double s = j / (double) segs;
            y[j] = topY - len * s;
            // the bend: the top stays wide, the lower part closes onto the target
            double k = Mth.clamp((s - 0.25) / 0.75, 0, 1);
            k = k * k * (3 - 2 * k);
            squeeze[j] = 1 - close * 0.86 * k;
            // a short rounded end
            cap[j] = after ? 1 : Math.sqrt(clamp01((float) ((y[j] - bottomY) / 1.6)));
            // light running down the columns
            float wave = (float) Math.pow(Math.max(0, Math.sin((topY - y[j]) * 0.35 - t * 0.6)), 10) * 0.3f;
            flow[j] = wave + clamp01((float) (1 - (y[j] - bottomY) / 3)) * 0.35f;
        }
        final double W = 4.0;
        // centre of column i at row j, and its half width
        ctx.draw(FxDraw.OPAQUE, (pose, vc) -> {
            for (Round r : Round.values()) {
                int i = r.ordinal();
                for (int j = 0; j < segs; j++) {
                    if (cap[j] < 0.01 && cap[j + 1] < 0.01) continue;
                    // three strips per column: edge, white core, edge
                    double[] us = {-1, -0.22, 0.22, 1};
                    for (int q = 0; q < 3; q++) {
                        Vec3 a = colPoint(i, us[q], j, y, squeeze, cap, W, right);
                        Vec3 d = colPoint(i, us[q + 1], j, y, squeeze, cap, W, right);
                        Vec3 b = colPoint(i, us[q], j + 1, y, squeeze, cap, W, right);
                        Vec3 c = colPoint(i, us[q + 1], j + 1, y, squeeze, cap, W, right);
                        float core0 = q == 1 ? 0.5f : 0.08f, core1 = q == 1 ? 0.5f : 0.08f;
                        int ct0 = colTone(r.color, q == 0 ? 0.02f : core0, flow[j]), ct1 = colTone(r.color, q == 2 ? 0.02f : core1, flow[j]);
                        int cb0 = colTone(r.color, q == 0 ? 0.02f : core0, flow[j + 1]), cb1 = colTone(r.color, q == 2 ? 0.02f : core1, flow[j + 1]);
                        FxDraw.colorQuad(vc, pose, cam, a, b, c, d, ct0, cb0, cb1, ct1, FxDraw.FULL_BRIGHT, n);
                    }
                }
            }
        });
        ctx.draw(FxDraw.ADD, (pose, vc) -> {
            // a coloured halo outside the outer columns
            for (int j = 0; j < segs; j++) {
                for (int sgn = -1; sgn <= 1; sgn += 2) {
                    int i = sgn < 0 ? 0 : 6;
                    int col = Round.of(i).color;
                    Vec3 a = colPoint(i, sgn, j, y, squeeze, cap, W, right), b = colPoint(i, sgn, j + 1, y, squeeze, cap, W, right);
                    Vec3 out = right.scale(sgn * 2.4);
                    FxDraw.glowQuad(vc, pose, cam, a, b, b.add(out.scale(squeeze[j + 1])), a.add(out.scale(squeeze[j])),
                            FxDraw.argb(0.4f, col), FxDraw.argb(0.4f, col), FxDraw.argb(0, col), FxDraw.argb(0, col));
                }
            }
            // a bright star at the tip of each column
            float gk = after ? 1 - clamp01(tau / 14f) : 1;
            if (gk > 0) {
                for (Round r : Round.values()) {
                    Vec3 tip = colPoint(r.ordinal(), 0, segs, y, squeeze, cap, W, right).add(n.scale(0.3)).add(0, 0.4, 0);
                    FxDraw.dot(vc, pose, cam, tip, 2.2f, FxDraw.argb(0.35f * gk, r.color), ctx.basis());
                    FxDraw.dot(vc, pose, cam, tip, 0.9f, FxDraw.argb(0.95f * gk, 0xFFFFFF), ctx.basis());
                    FxDraw.star(vc, pose, cam, tip, 2.4f, t * 0.05f, FxDraw.argb(0.9f * gk, 0xFFFFFF), ctx.basis());
                }
            }
            if (!after && t > 54) {
                Random sr = new Random((long) (t * 2));
                for (int k = 0; k < 30; k++) {
                    double a = sr.nextDouble() * Math.PI * 2, rr = 3 + sr.nextDouble() * 5;
                    double yy = tipY + sr.nextDouble() * 12;
                    Vec3 p = new Vec3(ground.x + Math.cos(a) * rr, yy, ground.z + Math.sin(a) * rr);
                    FxDraw.line(vc, pose, cam, p, p.add(0, 3, 0), 0.07f, FxDraw.argb(0.3f + 0.6f * close, Round.of(k % 7).color), FxDraw.argb(0, 0xFFFFFF));
                }
            }
        });
    }

    /** A point of column {@code i} at row {@code j}; {@code u} runs -1..1 across the column. */
    private static Vec3 colPoint(int i, double u, int j, double[] y, double[] squeeze, double[] cap, double w, Vec3 right) {
        double centre = (i - 3) * w * squeeze[j];
        double half = w * 0.5 * squeeze[j] * cap[j];
        return new Vec3(ground.x, y[j], ground.z).add(right.scale(centre + u * half));
    }

    private static int colTone(int rgb, float white, float flow) {
        return 0xFF000000 | FxDraw.lerpRgb(FxDraw.lerpRgb(rgb, 0xFFFFFF, 0.12f), 0xFFFFFF, Math.min(0.9f, white + flow));
    }

    /** Sparkles and dust. */
    private static void drawDrift(Fx.Ctx ctx) {
        if (!GLITTER.isEmpty()) ctx.draw(FxDraw.ADD, (pose, vc) -> {
            for (Shard m : GLITTER) {
                float a = Math.min(1, m.life / 12f);
                FxDraw.star(vc, pose, ctx.cam(), m.pos, m.width * 2.2f, m.life * 0.2f, FxDraw.argb(a, m.color), ctx.basis());
            }
        });
        if (!DUST.isEmpty()) ctx.draw(FxDraw.SMOKE, (pose, vc) -> {
            for (Shard d : DUST) {
                float a = 0.3f * Math.min(1, d.life / 14f) * Math.min(1, (d.max - d.life) / 4f);
                FxDraw.sprite(vc, pose, ctx.cam(), d.pos, d.width, d.life * 0.04f, FxDraw.argb(a, d.color), FxDraw.FULL_BRIGHT, ctx.basis());
            }
        });
    }

    private static void drawImpact(Fx.Ctx ctx, float tau) {
        Vec3 base = ground.add(0, 0.06, 0);
        Vec3 cam = ctx.cam();
        ctx.draw(FxDraw.ADD, (pose, vc) -> {
            // the wave: seven rainbow rings racing out along the ground, flowers grow behind them
            double front = PrismEffects.WAVE_SPEED * tau;
            float wk = clamp01((float) (1 - (front - PrismEffects.FLOWER_RADIUS) / 4));
            if (wk > 0) {
                // side by side (no overlap), each a hair higher, lifted off the grass: no flicker
                for (Round r : Round.values()) {
                    int i = r.ordinal();
                    float sr = (float) (front - i * 0.34);
                    if (sr < 0.2f) continue;
                    FxDraw.ring(vc, pose, cam, base.add(0, 0.14 + i * 0.012, 0), new Vector3f(0, 1, 0), sr, 0.17f, FxDraw.argb(0.95f * wk, r.color), 128);
                }
                FxDraw.ring(vc, pose, cam, base.add(0, 0.24, 0), new Vector3f(0, 1, 0), (float) front + 0.34f, 0.17f, FxDraw.argb(0.8f * wk, 0xFFFFFF), 128);
            }
            if (tau < 16) {
                float k = tau / 16f;
                FxDraw.dot(vc, pose, cam, center, 3 + 7 * easeOut(k), FxDraw.argb(1 - k, 0xFFFFFF), ctx.basis());
                FxDraw.disc(vc, pose, cam, base.add(0, 0.1, 0), new Vector3f(0, 1, 0), 2 + 6 * easeOut(k), FxDraw.argb(0.9f * (1 - k), WARM), FxDraw.argb(0, GOLD), 40);
            }
            for (Shard s : SHARDS) {
                float a = (float) s.life / s.max;
                FxDraw.line(vc, pose, cam, s.pos.subtract(s.vel.scale(2.5)), s.pos, s.width, FxDraw.argb(0, s.color), FxDraw.argb(a, s.color));
            }
            // each flower springs up with a little burst of its colour
            for (Sprout sp : SPROUTS) {
                float since = tau - sp.tick;
                if (since < 0 || since > 14) continue;
                float k = since / 14f;
                FxDraw.ring(vc, pose, cam, sp.pos.add(0, 0.03, 0), new Vector3f(0, 1, 0), 0.1f + 0.6f * easeOut(k), 0.1f, FxDraw.argb(1 - k, sp.color), 16);
                FxDraw.dot(vc, pose, cam, sp.pos.add(0, 0.35 + 0.4 * k, 0), 0.55f * (1 - k), FxDraw.argb(1 - k, sp.color), ctx.basis());
                FxDraw.star(vc, pose, cam, sp.pos.add(0, 0.6 + 0.5 * k, 0), 0.5f * (1 - k), since * 0.25f, FxDraw.argb(1 - k, 0xFFFFFF), ctx.basis());
            }
        });
        if (!PETALS.isEmpty()) {
            ctx.draw(FxDraw.PETAL, (pose, vc) -> {
                for (Petal p : PETALS) {
                    float a = Math.min(1, p.life / 10f);
                    FxDraw.sprite(vc, pose, cam, p.pos, p.size, p.rot, FxDraw.argb(a, p.color), FxDraw.FULL_BRIGHT, ctx.basis());
                }
            });
        }
        // lit by the divine light itself, not by the night around it
        int light = FxDraw.FULL_BRIGHT;
        if (!PIECES.isEmpty() && tau < 60) {
            ctx.draw(pieceType, (pose, vc) -> {
                for (Piece pc : PIECES) {
                    if (tau > pc.land + 3) continue;
                    float k = Math.min(1, tau / pc.land);
                    double arcH = 1.8 + pc.from.distanceTo(pc.to) * 0.3;
                    Vec3 pos = lerp(pc.from, pc.to, k).add(0, 4 * arcH * k * (1 - k), 0);
                    float s = pc.size * (tau > pc.land ? Math.max(0, 1 - (tau - pc.land) / 3f) : 1);
                    Quaternionf rot = new Quaternionf().rotateX(pc.spinX * tau).rotateY(pc.spinY * tau);
                    FxDraw.box(vc, pose, cam, pos, rot, s, s, s, pc.u0, pc.v0, pc.u0 + pc.du, pc.v0 + pc.dv, 0xFFFFFFFF, light);
                }
            });
        }
    }
}
