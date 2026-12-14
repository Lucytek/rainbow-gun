package com.rainbowgun.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import org.joml.Vector3f;

/**
 * A static list of quads (position, normal, uv, colour) built once and replayed every frame
 * through {@code submitCustomGeometry}. Triangles are stored as quads with a repeated vertex.
 */
public final class Mesh {
    private static final int STRIDE = 8;
    private float[] f = new float[STRIDE * 512];
    private int[] c = new int[512];
    private int n;

    public void vertex(float x, float y, float z, float nx, float ny, float nz, float u, float v, int argb) {
        if (n == c.length) {
            f = java.util.Arrays.copyOf(f, f.length * 2);
            c = java.util.Arrays.copyOf(c, c.length * 2);
        }
        int o = n * STRIDE;
        f[o] = x; f[o + 1] = y; f[o + 2] = z;
        f[o + 3] = nx; f[o + 4] = ny; f[o + 5] = nz;
        f[o + 6] = u; f[o + 7] = v;
        c[n++] = argb;
    }

    public void vertex(Vector3f p, Vector3f nrm, float u, float v, int argb) {
        vertex(p.x, p.y, p.z, nrm.x, nrm.y, nrm.z, u, v, argb);
    }

    public int size() {
        return n;
    }

    /** Appends every quad of {@code other}, moved by (dx, dy, dz). */
    public void add(Mesh other, float dx, float dy, float dz) {
        for (int i = 0; i < other.n; i++) {
            int o = i * STRIDE;
            float[] g = other.f;
            vertex(g[o] + dx, g[o + 1] + dy, g[o + 2] + dz, g[o + 3], g[o + 4], g[o + 5], g[o + 6], g[o + 7], other.c[i]);
        }
    }

    public void emit(PoseStack.Pose pose, VertexConsumer vc, int light, int overlay) {
        emit(pose, vc, light, overlay, 0xFFFFFFFF);
    }

    /** Sends the quads with every vertex colour multiplied by {@code tint} (ARGB). */
    public void emit(PoseStack.Pose pose, VertexConsumer vc, int light, int overlay, int tint) {
        for (int i = 0; i < n; i++) {
            int o = i * STRIDE;
            vc.addVertex(pose, f[o], f[o + 1], f[o + 2])
                    .setColor(tint == 0xFFFFFFFF ? c[i] : mul(c[i], tint))
                    .setUv(f[o + 6], f[o + 7])
                    .setOverlay(overlay)
                    .setLight(light)
                    .setNormal(pose, f[o + 3], f[o + 4], f[o + 5]);
        }
    }

    public static int mul(int a, int b) {
        int aa = ((a >>> 24) * (b >>> 24)) / 255;
        int r = (((a >> 16) & 255) * ((b >> 16) & 255)) / 255;
        int g = (((a >> 8) & 255) * ((b >> 8) & 255)) / 255;
        int bl = ((a & 255) * (b & 255)) / 255;
        return aa << 24 | r << 16 | g << 8 | bl;
    }
}
