package com.rainbowgun.client.render;

import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * Procedural modelling helpers: lathe (turned parts), bevelled extrusion of a side profile,
 * torus arcs, discs and rings. Units are model pixels (1/16 block). Profiles are given as
 * (u, v) pairs where u runs toward the muzzle and v up; {@link #P} maps them into 3D.
 */
public final class Geo {
    private Geo() {}

    /** A rectangle of the texture atlas plus how many texels one model pixel spans. */
    public record Mat(float u0, float v0, float u1, float v1, float density, float texSize) {
        /** Mirrored repeat inside the region, so long faces never wrap with a seam. */
        public float u(float px) {
            return (u0 + fold(px * density, u1 - u0)) / texSize;
        }

        public float v(float px) {
            return (v0 + fold(px * density, v1 - v0)) / texSize;
        }

        private static float fold(float x, float w) {
            float m = Math.abs(x) % (2 * w);
            return m > w ? 2 * w - m : m;
        }
    }

    /** Profile (u forward, v up) at lateral offset x -> model space (x, y = v, z = -u). */
    public static Vector3f P(float u, float v, float x) {
        return new Vector3f(x, v, -u);
    }

    // ------------------------------------------------------------------ lathe

    /**
     * Revolves a profile of (t, r) pairs around {@code axis} starting at {@code origin}.
     * Start/end with r = 0 to close the ends. {@code flat} gives faceted (gem-like) shading.
     */
    public static void lathe(Mesh m, Vector3f origin, Vector3f axis, Vector3f ref, float[] prof, int segs,
                             Mat mat, int color, boolean flat, float angle0) {
        Vector3f ax = new Vector3f(axis).normalize();
        Vector3f e1 = new Vector3f(ref).normalize();
        Vector3f e2 = new Vector3f(ax).cross(e1).normalize();
        float rMax = 0, tMin = Float.MAX_VALUE;
        for (int i = 0; i < prof.length; i += 2) {
            rMax = Math.max(rMax, prof[i + 1]);
            tMin = Math.min(tMin, prof[i]);
        }
        float circ = (float) (Math.PI * 2 * rMax);
        for (int i = 0; i + 3 < prof.length; i += 2) {
            float t0 = prof[i], r0 = prof[i + 1], t1 = prof[i + 2], r1 = prof[i + 3];
            float dt = t1 - t0, dr = r1 - r0;
            float len = (float) Math.sqrt(dt * dt + dr * dr);
            if (len < 1e-5f) continue;
            float nt = -dr / len, nr = dt / len;
            for (int s = 0; s < segs; s++) {
                float a = angle0 + (float) (Math.PI * 2 * s / segs), b = angle0 + (float) (Math.PI * 2 * (s + 1) / segs);
                Vector3f p00 = ring(origin, ax, e1, e2, t0, r0, a), p01 = ring(origin, ax, e1, e2, t0, r0, b);
                Vector3f p10 = ring(origin, ax, e1, e2, t1, r1, a), p11 = ring(origin, ax, e1, e2, t1, r1, b);
                Vector3f na = radial(e1, e2, a).mul(nr).add(new Vector3f(ax).mul(nt));
                Vector3f nb = radial(e1, e2, b).mul(nr).add(new Vector3f(ax).mul(nt));
                if (flat) {
                    Vector3f mid = radial(e1, e2, (a + b) / 2).mul(nr).add(new Vector3f(ax).mul(nt)).normalize();
                    na = mid;
                    nb = mid;
                }
                float va = (a - angle0) / (float) (Math.PI * 2) * circ, vb = (b - angle0) / (float) (Math.PI * 2) * circ;
                float ua = t0 - tMin + (rMax - r0) * 0.5f, ub = t1 - tMin + (rMax - r1) * 0.5f;
                m.vertex(p00, na, mat.u(ua), mat.v(va), color);
                m.vertex(p10, na, mat.u(ub), mat.v(va), color);
                m.vertex(p11, nb, mat.u(ub), mat.v(vb), color);
                m.vertex(p01, nb, mat.u(ua), mat.v(vb), color);
            }
        }
    }

    private static Vector3f radial(Vector3f e1, Vector3f e2, float a) {
        return new Vector3f(e1).mul((float) Math.cos(a)).add(new Vector3f(e2).mul((float) Math.sin(a)));
    }

    private static Vector3f ring(Vector3f o, Vector3f ax, Vector3f e1, Vector3f e2, float t, float r, float a) {
        return new Vector3f(o).add(new Vector3f(ax).mul(t)).add(radial(e1, e2, a).mul(r));
    }

    // ------------------------------------------------------------------ extrusion

    /**
     * Extrudes a side profile (u, v pairs, any winding, may be concave) between lateral
     * offsets {@code x0..x1}, with a chamfer of {@code bevel} on both side faces.
     */
    public static void extrude(Mesh m, float[] poly, float x0, float x1, float bevel, Mat mat, int color) {
        float[] p = ccw(poly);
        int n = p.length / 2;
        float[][] en = new float[n][];
        for (int i = 0; i < n; i++) {
            int j = (i + 1) % n;
            float du = p[j * 2] - p[i * 2], dv = p[j * 2 + 1] - p[i * 2 + 1];
            float l = (float) Math.sqrt(du * du + dv * dv);
            en[i] = new float[]{dv / l, -du / l}; // outward for CCW
        }
        // vertex normals: smooth when the corner is gentle, so curved profiles look round
        float[][] vnPrev = new float[n][], vnNext = new float[n][];
        float[] inset = new float[n * 2];
        for (int i = 0; i < n; i++) {
            float[] a = en[(i - 1 + n) % n], b = en[i];
            float dot = a[0] * b[0] + a[1] * b[1];
            if (dot > 0.82f) {
                float[] avg = norm2(a[0] + b[0], a[1] + b[1]);
                vnPrev[i] = avg;
                vnNext[i] = avg;
            } else {
                vnPrev[i] = a;
                vnNext[i] = b;
            }
            float k = Math.min(3f, 1f / Math.max(0.2f, 1 + dot));
            inset[i * 2] = p[i * 2] - (a[0] + b[0]) * bevel * k;
            inset[i * 2 + 1] = p[i * 2 + 1] - (a[1] + b[1]) * bevel * k;
        }
        float xa = x0 + bevel, xb = x1 - bevel;
        float per = 0;
        float uMin = Float.MAX_VALUE, vMax = -Float.MAX_VALUE;
        for (int i = 0; i < n; i++) {
            uMin = Math.min(uMin, p[i * 2]);
            vMax = Math.max(vMax, p[i * 2 + 1]);
        }
        for (int i = 0; i < n; i++) {
            int j = (i + 1) % n;
            float ui = p[i * 2], vi = p[i * 2 + 1], uj = p[j * 2], vj = p[j * 2 + 1];
            float l = (float) Math.sqrt((uj - ui) * (uj - ui) + (vj - vi) * (vj - vi));
            Vector3f ni = n3(vnNext[i], 0), nj = n3(vnPrev[j], 0);
            // side wall
            m.vertex(P(ui, vi, xa), ni, mat.u(per), mat.v(xa - x0), color);
            m.vertex(P(uj, vj, xa), nj, mat.u(per + l), mat.v(xa - x0), color);
            m.vertex(P(uj, vj, xb), nj, mat.u(per + l), mat.v(xb - x0), color);
            m.vertex(P(ui, vi, xb), ni, mat.u(per), mat.v(xb - x0), color);
            if (bevel > 0) {
                float qi_u = inset[i * 2], qi_v = inset[i * 2 + 1], qj_u = inset[j * 2], qj_v = inset[j * 2 + 1];
                for (int side = -1; side <= 1; side += 2) {
                    float xEdge = side > 0 ? xb : xa, xFace = side > 0 ? x1 : x0;
                    Vector3f ci = n3(vnNext[i], side * 0.9f), cj = n3(vnPrev[j], side * 0.9f);
                    m.vertex(P(ui, vi, xEdge), ci, mat.u(ui - uMin), mat.v(vMax - vi), color);
                    m.vertex(P(uj, vj, xEdge), cj, mat.u(uj - uMin), mat.v(vMax - vj), color);
                    m.vertex(P(qj_u, qj_v, xFace), cj, mat.u(qj_u - uMin), mat.v(vMax - qj_v), color);
                    m.vertex(P(qi_u, qi_v, xFace), ci, mat.u(qi_u - uMin), mat.v(vMax - qi_v), color);
                }
            }
            per += l;
        }
        float[] face = bevel > 0 ? inset : p;
        int[] tris = triangulate(face);
        for (int side = -1; side <= 1; side += 2) {
            float x = side > 0 ? x1 : x0;
            Vector3f nrm = new Vector3f(side, 0, 0);
            for (int t = 0; t < tris.length; t += 3) {
                int a = tris[t], b = tris[t + 1], c = tris[t + 2];
                float[] uvs = {face[a * 2], face[a * 2 + 1], face[b * 2], face[b * 2 + 1], face[c * 2], face[c * 2 + 1]};
                for (int k = 0; k < 4; k++) {
                    int q = Math.min(k, 2);
                    m.vertex(P(uvs[q * 2], uvs[q * 2 + 1], x), nrm, mat.u(uvs[q * 2] - uMin), mat.v(vMax - uvs[q * 2 + 1]), color);
                }
            }
        }
    }

    private static Vector3f n3(float[] uv, float x) {
        return new Vector3f(x, uv[1], -uv[0]).normalize();
    }

    private static float[] norm2(float a, float b) {
        float l = (float) Math.sqrt(a * a + b * b);
        return new float[]{a / l, b / l};
    }

    /** Returns the polygon in counter-clockwise order. */
    public static float[] ccw(float[] poly) {
        double area = 0;
        int n = poly.length / 2;
        for (int i = 0; i < n; i++) {
            int j = (i + 1) % n;
            area += poly[i * 2] * poly[j * 2 + 1] - poly[j * 2] * poly[i * 2 + 1];
        }
        if (area >= 0) return poly.clone();
        float[] r = new float[poly.length];
        for (int i = 0; i < n; i++) {
            r[i * 2] = poly[(n - 1 - i) * 2];
            r[i * 2 + 1] = poly[(n - 1 - i) * 2 + 1];
        }
        return r;
    }

    /** Ear clipping for a simple CCW polygon; returns index triples. */
    public static int[] triangulate(float[] p) {
        int n = p.length / 2;
        List<Integer> idx = new ArrayList<>();
        for (int i = 0; i < n; i++) idx.add(i);
        List<Integer> out = new ArrayList<>();
        int guard = 0;
        while (idx.size() > 3 && guard++ < 1000) {
            boolean clipped = false;
            for (int k = 0; k < idx.size(); k++) {
                int a = idx.get((k - 1 + idx.size()) % idx.size()), b = idx.get(k), c = idx.get((k + 1) % idx.size());
                if (cross(p, a, b, c) <= 1e-6) continue;
                boolean inside = false;
                for (int o : idx) {
                    if (o == a || o == b || o == c) continue;
                    if (inTri(p, o, a, b, c)) { inside = true; break; }
                }
                if (inside) continue;
                out.add(a); out.add(b); out.add(c);
                idx.remove(k);
                clipped = true;
                break;
            }
            if (!clipped) break;
        }
        if (idx.size() >= 3) for (int k = 1; k + 1 < idx.size(); k++) {
            out.add(idx.get(0)); out.add(idx.get(k)); out.add(idx.get(k + 1));
        }
        return out.stream().mapToInt(Integer::intValue).toArray();
    }

    private static float cross(float[] p, int a, int b, int c) {
        return (p[b * 2] - p[a * 2]) * (p[c * 2 + 1] - p[a * 2 + 1]) - (p[b * 2 + 1] - p[a * 2 + 1]) * (p[c * 2] - p[a * 2]);
    }

    private static boolean inTri(float[] p, int o, int a, int b, int c) {
        return cross(p, a, b, o) >= 0 && cross(p, b, c, o) >= 0 && cross(p, c, a, o) >= 0;
    }

    // ------------------------------------------------------------------ torus, discs

    public static void torus(Mesh m, Vector3f c, Vector3f e1, Vector3f e2, float bigR, float r, float a0, float a1,
                             int sa, int sb, Mat mat, int color) {
        Vector3f nrm = new Vector3f(e1).cross(e2).normalize();
        for (int i = 0; i < sa; i++) {
            float t0 = a0 + (a1 - a0) * i / sa, t1 = a0 + (a1 - a0) * (i + 1) / sa;
            for (int j = 0; j < sb; j++) {
                float f0 = (float) (Math.PI * 2 * j / sb), f1 = (float) (Math.PI * 2 * (j + 1) / sb);
                float[][] tf = {{t0, f0}, {t1, f0}, {t1, f1}, {t0, f1}};
                for (float[] q : tf) {
                    Vector3f dir = radial(e1, e2, q[0]);
                    Vector3f n = new Vector3f(dir).mul((float) Math.cos(q[1])).add(new Vector3f(nrm).mul((float) Math.sin(q[1])));
                    Vector3f pos = new Vector3f(c).add(new Vector3f(dir).mul(bigR)).add(new Vector3f(n).mul(r));
                    m.vertex(pos, n, mat.u((q[0] - a0) * bigR), mat.v(q[1] * r), color);
                }
            }
        }
    }

    public static void disc(Mesh m, Vector3f c, Vector3f nrm, Vector3f ref, float r, int segs, Mat mat, int color) {
        annulus(m, c, nrm, ref, 0, r, segs, mat, color);
    }

    public static void annulus(Mesh m, Vector3f c, Vector3f nrm, Vector3f ref, float rIn, float rOut, int segs, Mat mat, int color) {
        Vector3f n = new Vector3f(nrm).normalize();
        Vector3f e1 = new Vector3f(ref).normalize();
        Vector3f e2 = new Vector3f(n).cross(e1).normalize();
        for (int s = 0; s < segs; s++) {
            float a = (float) (Math.PI * 2 * s / segs), b = (float) (Math.PI * 2 * (s + 1) / segs);
            Vector3f ia = new Vector3f(c).add(radial(e1, e2, a).mul(rIn)), ib = new Vector3f(c).add(radial(e1, e2, b).mul(rIn));
            Vector3f oa = new Vector3f(c).add(radial(e1, e2, a).mul(rOut)), ob = new Vector3f(c).add(radial(e1, e2, b).mul(rOut));
            float ca = (float) Math.cos(a), sa = (float) Math.sin(a), cb = (float) Math.cos(b), sb = (float) Math.sin(b);
            m.vertex(ia, n, mat.u(rOut + ca * rIn), mat.v(rOut + sa * rIn), color);
            m.vertex(oa, n, mat.u(rOut + ca * rOut), mat.v(rOut + sa * rOut), color);
            m.vertex(ob, n, mat.u(rOut + cb * rOut), mat.v(rOut + sb * rOut), color);
            m.vertex(ib, n, mat.u(rOut + cb * rIn), mat.v(rOut + sb * rIn), color);
        }
    }
}
