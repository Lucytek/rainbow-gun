package com.rainbowgun.client.fx;

import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.List;

/** The skin of a round bar through a list of points: rings of vertices that never twist from one to the next. */
final class Tube {
    /** Camera-relative vertices and their outward directions, by ring and side (the first side is repeated at the end). */
    final Vector3f[][] skin, out;
    /** Direction of the bar at each ring. */
    final Vector3f[] axis;

    private Tube(int rings, int sides) {
        skin = new Vector3f[rings][sides + 1];
        out = new Vector3f[rings][sides + 1];
        axis = new Vector3f[rings];
    }

    static Tube through(List<Vec3> points, float[] radius, Vec3 cam, int sides) {
        int n = points.size();
        Tube tube = new Tube(n, sides);
        Vector3f e1 = null;
        for (int i = 0; i < n; i++) {
            Vector3f t = points.get(Math.min(n - 1, i + 1)).subtract(points.get(Math.max(0, i - 1))).toVector3f();
            if (t.lengthSquared() < 1e-10f) t.set(0, 1, 0);
            t.normalize();
            // carry the previous ring along, minus what is no longer square to the bar
            e1 = e1 == null ? Solid.frame(t)[0] : new Vector3f(e1).sub(new Vector3f(t).mul(t.dot(e1)));
            if (e1.lengthSquared() < 1e-6f) e1 = Solid.frame(t)[0];
            e1.normalize();
            Vector3f[] frame = {e1, new Vector3f(t).cross(e1).normalize()};
            Vector3f center = FxDraw.rel(points.get(i), cam);
            tube.axis[i] = t;
            for (int s = 0; s <= sides; s++) {
                tube.out[i][s] = Solid.around(frame, Math.PI * 2 * s / sides);
                tube.skin[i][s] = new Vector3f(center).add(new Vector3f(tube.out[i][s]).mul(radius[i]));
            }
        }
        return tube;
    }
}
