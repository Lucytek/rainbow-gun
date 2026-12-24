package com.rainbowgun.client.mini;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.rainbowgun.client.fx.Fx;
import com.rainbowgun.client.fx.FxDraw;
import com.rainbowgun.client.mini.ModelCapture.Quad;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static com.rainbowgun.client.fx.Easing.*;

/**
 * The target's own body, cut into chunks that keep their place until each one is torn off and pulled away.
 * The surface comes from {@link ModelCapture}, so markings, armour and saddles break together with the skin.
 */
final class BodyChunks {
    /** Ticks a chunk takes from the body to the crack. */
    private static final float FLIGHT = 11;
    /** Ticks a chunk shakes before it comes off. */
    private static final float LOOSEN = 5;

    /** A small tile of the surface; opaque ones get some thickness, so a chunk does not look like paper. */
    private record Tile(Vector3f[] corners, float[] u, float[] v, Vector3f normal, int color, boolean solid) {}

    private static final class Chunk {
        final Map<RenderType, List<Tile>> tiles = new LinkedHashMap<>();
        final Vector3f center = new Vector3f();
        int count;
        double order;
        float leaves;
        Vec3 target = Vec3.ZERO, swing = Vec3.ZERO;
        Vector3f axis = new Vector3f(0, 1, 0);
        float turn;
    }

    private static final List<Chunk> CHUNKS = new ArrayList<>();
    private static Vec3 origin = Vec3.ZERO;
    private static float thickness;

    private BodyChunks() {}

    static void clear() {
        CHUNKS.clear();
    }

    /** The body has been replaced by its chunks: the real one must not be drawn. */
    static boolean broken() {
        return MiniScene.active && !CHUNKS.isEmpty();
    }

    /**
     * Cuts the body up. The chunks nearest to {@code hole} leave first, from tick {@code from}; the last one
     * arrives at {@code to}. {@code into} points through the hole, {@code spread} is its half height.
     */
    static void shatter(Entity e, Vec3 hole, Vec3 into, double spread, int from, int to) {
        clear();
        origin = e.position();
        float tile = Mth.clamp((e.getBbHeight() + e.getBbWidth()) * 0.045f, 0.06f, 0.4f);
        thickness = tile * 0.6f;
        Map<Long, Chunk> grid = new LinkedHashMap<>();
        for (Quad q : ModelCapture.capture(e)) cut(q, tile, grid);
        CHUNKS.addAll(grid.values());
        Vec3 mouth = hole.subtract(origin);
        for (Chunk c : CHUNKS) {
            c.center.div(c.count);
            // nearest first, a little shuffled
            c.order = mouth.distanceTo(new Vec3(c.center)) + MiniScene.RNG.nextDouble() * tile * 4;
        }
        CHUNKS.sort(Comparator.comparingDouble(c -> c.order));
        float last = to - FLIGHT;
        for (int i = 0; i < CHUNKS.size(); i++) {
            Chunk c = CHUNKS.get(i);
            c.leaves = Mth.lerp(i / (float) Math.max(1, CHUNKS.size() - 1), from + 1, last);
            double y = Mth.clamp(c.center.y - mouth.y, -spread, spread);
            c.target = mouth.add(0, y, 0).add(into.scale(0.6));
            c.swing = MiniScene.randomDir().scale(0.25 + MiniScene.RNG.nextDouble() * 0.35);
            c.axis = MiniScene.randomDir().toVector3f();
            c.turn = 2 + MiniScene.RNG.nextFloat() * 4;
        }
    }

    /** Splits a quad into tiles of about {@code size} blocks and files them by grid cell. */
    private static void cut(Quad q, float size, Map<Long, Chunk> grid) {
        Vector3f[] p = q.corners();
        int nu = Mth.clamp(Math.round(p[0].distance(p[1]) / size), 1, 48);
        int nv = Mth.clamp(Math.round(p[0].distance(p[3]) / size), 1, 48);
        boolean solid = !q.type().hasBlending();
        float cell = size * 2;
        for (int i = 0; i < nu; i++) {
            for (int j = 0; j < nv; j++) {
                float[][] at = {{i, j}, {i + 1, j}, {i + 1, j + 1}, {i, j + 1}};
                Vector3f[] corners = new Vector3f[4];
                float[] u = new float[4], v = new float[4];
                Vector3f mid = new Vector3f();
                for (int k = 0; k < 4; k++) {
                    float s = at[k][0] / nu, t = at[k][1] / nv;
                    corners[k] = new Vector3f(p[0]).lerp(p[1], s).lerp(new Vector3f(p[3]).lerp(p[2], s), t);
                    u[k] = Mth.lerp(t, Mth.lerp(s, q.u()[0], q.u()[1]), Mth.lerp(s, q.u()[3], q.u()[2]));
                    v[k] = Mth.lerp(t, Mth.lerp(s, q.v()[0], q.v()[1]), Mth.lerp(s, q.v()[3], q.v()[2]));
                    mid.add(corners[k]);
                }
                mid.div(4);
                Chunk c = grid.computeIfAbsent(cellKey(mid, cell), key -> new Chunk());
                c.tiles.computeIfAbsent(q.type(), key -> new ArrayList<>()).add(new Tile(corners, u, v, q.normal(), q.color(), solid));
                c.center.add(mid);
                c.count++;
            }
        }
    }

    private static long cellKey(Vector3f p, float cell) {
        long x = Mth.floor(p.x / cell) & 0xFFFFF, y = Mth.floor(p.y / cell) & 0xFFFFF, z = Mth.floor(p.z / cell) & 0xFFFFF;
        return x << 40 | y << 20 | z;
    }

    static void draw(Fx.Ctx ctx, float t) {
        if (CHUNKS.isEmpty()) return;
        int light = FxDraw.light(ctx.level(), MiniScene.center, 10);
        Map<RenderType, List<Chunk>> byType = new LinkedHashMap<>();
        for (Chunk c : CHUNKS) {
            if (t >= c.leaves + FLIGHT) continue;
            for (RenderType type : c.tiles.keySet()) byType.computeIfAbsent(type, key -> new ArrayList<>()).add(c);
        }
        byType.forEach((type, chunks) -> ctx.draw(type, (pose, vc) -> {
            for (Chunk c : chunks) drawChunk(vc, pose, ctx.cam(), c, c.tiles.get(type), t, light);
        }));
    }

    private static void drawChunk(VertexConsumer vc, PoseStack.Pose pose, Vec3 cam, Chunk c, List<Tile> tiles, float t, int light) {
        float k = clamp01((t - c.leaves) / FLIGHT);
        Vec3 home = new Vec3(c.center);
        // pulled slowly out of the body first, then ever faster into the crack
        Vec3 at = home.lerp(c.target, k * k).add(c.swing.scale(Math.sin(k * Math.PI)));
        float loose = k > 0 ? 0 : clamp01((t - c.leaves + LOOSEN) / LOOSEN);
        if (loose > 0) at = at.add(c.swing.scale(0.06 * loose * Math.sin(t * 5 + c.turn * 9)));
        Vector3f base = FxDraw.rel(origin.add(at), cam);
        Quaternionf rot = new Quaternionf().rotateAxis(c.turn * k, c.axis);
        // whole all the way: only squeezed at the very end, as it slips through the crack
        float size = 1 - 0.55f * clamp01((k - 0.75f) / 0.25f);
        for (Tile tile : tiles) drawTile(vc, pose, tile, c.center, base, rot, size, light);
    }

    private static void drawTile(VertexConsumer vc, PoseStack.Pose pose, Tile tile, Vector3f center, Vector3f base, Quaternionf rot, float size, int light) {
        Vector3f[] out = new Vector3f[4], in = new Vector3f[4];
        for (int i = 0; i < 4; i++) {
            Vector3f local = new Vector3f(tile.corners[i]).sub(center).mul(size);
            Vector3f inner = new Vector3f(tile.normal).mul(-thickness * size).add(local);
            out[i] = rot.transform(local).add(base);
            in[i] = rot.transform(inner).add(base);
        }
        Vector3f n = rot.transform(new Vector3f(tile.normal));
        quad(vc, pose, tile, out[0], out[1], out[2], out[3], 0, 1, 2, 3, n, light);
        if (!tile.solid) return;
        quad(vc, pose, tile, in[0], in[1], in[2], in[3], 0, 1, 2, 3, new Vector3f(n).negate(), light);
        for (int i = 0; i < 4; i++) {
            int j = (i + 1) % 4;
            Vector3f side = new Vector3f(out[j]).sub(out[i]).cross(n);
            if (side.lengthSquared() < 1e-12f) continue;
            // the broken edge takes the colour of the skin next to it
            quad(vc, pose, tile, out[i], out[j], in[j], in[i], i, j, j, i, side.normalize(), light);
        }
    }

    private static void quad(VertexConsumer vc, PoseStack.Pose pose, Tile tile, Vector3f a, Vector3f b, Vector3f c, Vector3f d,
                             int ia, int ib, int ic, int id, Vector3f n, int light) {
        put(vc, pose, tile, a, ia, n, light);
        put(vc, pose, tile, b, ib, n, light);
        put(vc, pose, tile, c, ic, n, light);
        put(vc, pose, tile, d, id, n, light);
    }

    private static void put(VertexConsumer vc, PoseStack.Pose pose, Tile tile, Vector3f p, int i, Vector3f n, int light) {
        // just inside the tile: on its very edge the neighbouring texel could show
        float mu = (tile.u[0] + tile.u[2]) / 2, mv = (tile.v[0] + tile.v[2]) / 2;
        vc.addVertex(pose, p.x, p.y, p.z).setColor(tile.color)
                .setUv(Mth.lerp(0.02f, tile.u[i], mu), Mth.lerp(0.02f, tile.v[i], mv))
                .setOverlay(FxDraw.NO_OVERLAY).setLight(light).setNormal(pose, n.x, n.y, n.z);
    }
}
