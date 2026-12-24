import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Random;

/**
 * Generates the revolver's 256x256 material atlas and the hand-drawn effect textures.
 * Run from the project root: java tools/GenAssets.java
 * The material rectangles must match GunModel (texels):
 * STEEL 0,0-128,128  PEARL 128,0-256,128  BRASS 0,128-64,192  POLISH 64,128-128,192
 * GOLD 128,128-192,192  DARK 192,128-256,192  GEM 0,192-64,256  GLOW 64,192-128,256
 * CHECKER 128,192-192,256  BLUED 192,192-256,256
 * The bullet item icons were drawn earlier and are left untouched.
 */
public class GenAssets {
    static final Path ROOT = Path.of("common/src/main/resources/assets/rainbowgun/textures");

    // ------------------------------------------------------------------ noise

    static final int[] PERM = new int[512];

    static {
        int[] p = new int[256];
        for (int i = 0; i < 256; i++) p[i] = i;
        Random r = new Random(42);
        for (int i = 255; i > 0; i--) {
            int j = r.nextInt(i + 1), t = p[i];
            p[i] = p[j];
            p[j] = t;
        }
        for (int i = 0; i < 512; i++) PERM[i] = p[i & 255];
    }

    static double fade(double t) { return t * t * t * (t * (t * 6 - 15) + 10); }

    static double grad(int h, double x, double y) {
        switch (h & 7) {
            case 0: return x + y;
            case 1: return -x + y;
            case 2: return x - y;
            case 3: return -x - y;
            case 4: return x;
            case 5: return -x;
            case 6: return y;
            default: return -y;
        }
    }

    /** Periodic Perlin noise (period p) so textures tile. Range about -1..1. */
    static double noise(double x, double y, int p) {
        int xi = (int) Math.floor(x), yi = (int) Math.floor(y);
        double xf = x - xi, yf = y - yi;
        int x0 = Math.floorMod(xi, p), x1 = Math.floorMod(xi + 1, p), y0 = Math.floorMod(yi, p), y1 = Math.floorMod(yi + 1, p);
        double u = fade(xf), v = fade(yf);
        double a = grad(PERM[PERM[x0] + y0], xf, yf), b = grad(PERM[PERM[x1] + y0], xf - 1, yf);
        double c = grad(PERM[PERM[x0] + y1], xf, yf - 1), d = grad(PERM[PERM[x1] + y1], xf - 1, yf - 1);
        return lerp(lerp(a, b, u), lerp(c, d, u), v);
    }

    static double fbm(double x, double y, int p, int oct) {
        double s = 0, amp = 0.5;
        for (int o = 0; o < oct; o++) {
            s += amp * noise(x, y, p);
            x *= 2;
            y *= 2;
            p *= 2;
            amp *= 0.5;
        }
        return s;
    }

    static double lerp(double a, double b, double k) { return a + (b - a) * k; }

    static double clamp(double x) { return x < 0 ? 0 : x > 1 ? 1 : x; }

    static int rgb(double r, double g, double b) {
        return 0xFF000000 | (int) (clamp(r) * 255) << 16 | (int) (clamp(g) * 255) << 8 | (int) (clamp(b) * 255);
    }

    static int argb(double a, double r, double g, double b) {
        return (int) (clamp(a) * 255) << 24 | (int) (clamp(r) * 255) << 16 | (int) (clamp(g) * 255) << 8 | (int) (clamp(b) * 255);
    }

    static double[] hsv(double h, double s, double v) {
        h = ((h % 1) + 1) % 1 * 6;
        int i = (int) h;
        double f = h - i, p = v * (1 - s), q = v * (1 - s * f), t = v * (1 - s * (1 - f));
        return switch (i) {
            case 0 -> new double[]{v, t, p};
            case 1 -> new double[]{q, v, p};
            case 2 -> new double[]{p, v, t};
            case 3 -> new double[]{p, q, v};
            case 4 -> new double[]{t, p, v};
            default -> new double[]{v, p, q};
        };
    }

    interface Px { int at(double u, double v); }

    /** Fills a rectangle; u,v go 0..1 across it. */
    static void fill(BufferedImage img, int x0, int y0, int x1, int y1, Px px) {
        for (int y = y0; y < y1; y++)
            for (int x = x0; x < x1; x++)
                img.setRGB(x, y, px.at((x - x0 + 0.5) / (x1 - x0), (y - y0 + 0.5) / (y1 - y0)));
    }

    // ------------------------------------------------------------------ the gun atlas

    /** Engraving mask: a flowing vine scroll with spiral curls. 0 = none, 1 = groove centre. */
    static double engraving(double u, double v) {
        double best = 0;
        for (int k = 0; k < 3; k++) {
            double yc = 0.2 + k * 0.3;
            double y = yc + 0.07 * Math.sin(u * Math.PI * 4 + k * 1.7);
            best = Math.max(best, clamp((0.0085 - Math.abs(v - y)) / 0.003));
            for (int c = 0; c < 4; c++) {
                double cu = ((c + 0.25 + k * 0.33) / 4.0) % 1.0, cv = yc + 0.08 * (c % 2 == 0 ? 1 : -1);
                double du = u - cu, dv = v - cv;
                double r = Math.sqrt(du * du + dv * dv), a = Math.atan2(dv, du);
                if (r < 0.004 || r > 0.055) continue;
                // Archimedean spiral: distance to the nearest arm
                double arm = r - (a + Math.PI) / (2 * Math.PI) * 0.016;
                double ring = Math.abs(Math.floorMod((long) Math.round(arm * 1e6), 16000L) / 1e6 - 0.008);
                best = Math.max(best, clamp((0.0026 - ring) / 0.0012) * clamp((0.055 - r) / 0.01));
            }
        }
        return best;
    }

    static int steel(double u, double v) {
        double n = fbm(u * 8, v * 8, 8, 4);
        double brushed = fbm(u * 64, v * 3, 64, 2) * 0.5;
        double base = 0.30 + 0.06 * n + 0.04 * brushed;
        double e = engraving(u, v);
        double r = base * 0.92, g = base * 0.98, b = base * 1.12;
        if (e > 0) { // gold-inlaid engraving
            r = lerp(r, 0.85, e * 0.75);
            g = lerp(g, 0.66, e * 0.75);
            b = lerp(b, 0.30, e * 0.75);
        }
        return rgb(r, g, b);
    }

    static int blued(double u, double v) {
        double n = fbm(u * 6, v * 6, 6, 4);
        double sheen = 0.5 + 0.5 * Math.sin((u + v) * Math.PI * 2 + n * 2);
        double base = 0.12 + 0.05 * n;
        return rgb(base * 0.8 + sheen * 0.03, base + sheen * 0.05, base * 1.7 + sheen * 0.12);
    }

    static int pearl(double u, double v) {
        double n = fbm(u * 3, v * 3, 3, 3);
        double bands = Math.sin((u * 2 + v + n * 1.2) * Math.PI * 2);
        double[] c = hsv(0.58 + 0.18 * bands + 0.1 * n, 0.08 + 0.07 * Math.abs(bands), 0.88 + 0.08 * n + 0.04 * bands);
        double sparkle = Math.pow(clamp(fbm(u * 32, v * 32, 32, 2) + 0.3), 8) * 0.8;
        return rgb(c[0] + sparkle, c[1] + sparkle, c[2] + sparkle);
    }

    static int metal(double u, double v, double r, double g, double b, double var, double streak) {
        double n = fbm(u * 6, v * 6, 6, 4);
        double s = fbm(u * 48, v * 2, 48, 2) * streak;
        double k = 1 + n * var + s;
        return rgb(r * k, g * k, b * k);
    }

    static int gem(double u, double v) {
        double du = u - 0.5, dv = v - 0.5;
        double a = Math.atan2(dv, du), r = Math.sqrt(du * du + dv * dv);
        double f = (a + Math.PI) / (Math.PI * 2) * 8;
        int facet = (int) Math.floor(f);
        double shade = 0.72 + 0.28 * ((facet * 37 % 8) / 7.0);
        if (r < 0.18 || Math.abs(f % 1 - 0.5) > 0.46) shade = 1.0;
        return rgb(shade, shade, shade);
    }

    static int checker(double u, double v) {
        double a = (u + v) * 12, b = (u - v) * 12;
        double fa = Math.abs(a - Math.floor(a) - 0.5), fb = Math.abs(b - Math.floor(b) - 0.5);
        double h = clamp(Math.min(fa, fb) / 0.18);
        double base = 0.14 + 0.18 * h;
        return rgb(base * 0.95, base * 0.97, base * 1.15);
    }

    /** The atlas keeps the 256-texel layout of GunModel (UVs are normalised) but is drawn 4x finer. */
    static final int S = 4;

    static void fillS(BufferedImage img, int x0, int y0, int x1, int y1, Px px) {
        fill(img, x0 * S, y0 * S, x1 * S, y1 * S, px);
    }

    static void atlas() throws Exception {
        BufferedImage img = new BufferedImage(256 * S, 256 * S, BufferedImage.TYPE_INT_ARGB);
        fillS(img, 0, 0, 128, 128, GenAssets::steel);
        fillS(img, 128, 0, 256, 128, GenAssets::pearl);
        fillS(img, 0, 128, 64, 192, (u, v) -> metal(u, v, 0.78, 0.58, 0.26, 0.18, 0.06));
        fillS(img, 64, 128, 128, 192, (u, v) -> metal(u, v, 0.78, 0.81, 0.86, 0.08, 0.1));
        fillS(img, 128, 128, 192, 192, (u, v) -> metal(u, v, 0.96, 0.74, 0.30, 0.14, 0.05));
        fillS(img, 192, 128, 256, 192, (u, v) -> metal(u, v, 0.09, 0.1, 0.12, 0.3, 0.05));
        fillS(img, 0, 192, 64, 256, GenAssets::gem);
        fillS(img, 64, 192, 128, 256, (u, v) -> 0xFFFFFFFF);
        fillS(img, 128, 192, 192, 256, GenAssets::checker);
        fillS(img, 192, 192, 256, 256, GenAssets::blued);
        write(img, "item/rainbow_gun.png");
    }

    // ------------------------------------------------------------------ bullet icons

    static final int[] ROUND_RGB = {0xFF3B30, 0xFF8A1F, 0xFFD60A, 0x34C759, 0x30B0FF, 0x5856D6, 0xBF5AF2};
    static final String[] ROUND_ID = {"red", "orange", "yellow", "green", "blue", "indigo", "violet"};

    static double[] rgbOf(int c) {
        return new double[]{(c >> 16 & 255) / 255.0, (c >> 8 & 255) / 255.0, (c & 255) / 255.0};
    }

    static double[] mix(double[] a, double[] b, double k) {
        return new double[]{lerp(a[0], b[0], k), lerp(a[1], b[1], k), lerp(a[2], b[2], k)};
    }

    /** Radius of the projectile head at h (0 = case mouth, 1 = nominal tip); negative = outside. */
    static double headRadius(int type, double h, double R) {
        switch (type) {
            case 0: return h > 1 ? -1 : R * Math.sqrt(Math.max(0, 1 - Math.pow(h, 1.7)));              // ogive, ember tip
            case 1: return h > 0.72 ? -1 : R * (h < 0.5 ? 1.05 : 1.05 - (h - 0.5) / 0.22 * 0.3);         // fat shell, flat nose
            case 2: return h > 1.25 ? -1 : R * 0.85 * Math.pow(Math.max(0, 1 - h / 1.25), 0.6);         // long thin needle
            case 3: return h > 0.8 ? -1 : R * Math.sqrt(Math.max(0, 1 - Math.pow(h / 0.8, 2.4)));       // round nose + sprout
            case 4: return h > 1.15 ? -1 : R * Math.max(0.35, 1 - h / 1.15) * (h > 0.55 && h < 0.7 ? 1.25 : 1); // crystal with a collar of shards
            case 5: return h > 0.95 ? -1 : h < 0.2 ? R * 1.1 : R * 1.15 * Math.sqrt(Math.max(0, 1 - Math.pow((h - 0.2) / 0.75, 2))); // orb nose
            default: return h > 0.78 ? -1 : R * 1.05 * Math.sqrt(Math.max(0, 1 - Math.pow(h / 0.9, 4)));  // wide hollow point
        }
    }

    /** Colour of a sample: case or head, shaded as a cylinder lit from the upper left. null = empty. */
    static double[] bulletSample(int type, double x, double y) {
        // axis from the base (lower left) to the tip (upper right), smaller than a full-slot icon
        double bx = 3.2, by = 12.8, len = 11.2;
        double dx = Math.sqrt(0.5), dy = -Math.sqrt(0.5);
        double px = x - bx, py = y - by;
        double a = px * dx + py * dy, c = px * -dy + py * dx; // c > 0 = lower right side
        double s = a / len;
        double R = 1.7;
        double caseEnd = 0.44;
        if (s < 0) return null;
        double r;
        boolean head = s >= caseEnd;
        double h = (s - caseEnd) / (1 - caseEnd);
        if (!head) r = s < 0.07 ? R * 1.12 : R;
        else r = headRadius(type, h, R * 0.92);
        if (r <= 0 || Math.abs(c) > r) {
            // green: a little sprout leaf off the tip
            if (type == 3 && head && h > 0.7 && h < 1.25 && Math.abs(c + (h - 0.7) * 1.6) < 0.55 * Math.sin(Math.PI * (h - 0.7) / 0.55))
                return mix(new double[]{0.2, 0.62, 0.22}, new double[]{0.55, 0.95, 0.4}, (h - 0.7) / 0.55);
            return null;
        }
        double n = c / r;                       // -1 upper-left edge .. 1 lower-right edge
        double light = 0.78 - 0.32 * n;
        double spec = Math.exp(-Math.pow((n + 0.45) / 0.22, 2)) * 0.45;
        double[] col;
        if (!head) {
            double[] brass = {0.86, 0.64, 0.30};
            if (s < 0.07 || (s > 0.09 && s < 0.12)) brass = new double[]{0.62, 0.44, 0.2}; // rim + extractor groove
            if (s > 0.44) brass = new double[]{0.7, 0.5, 0.22};                              // crimp
            col = brass;
        } else {
            double[] base = rgbOf(ROUND_RGB[type]);
            col = base;
            switch (type) {
                case 0 -> { if (h > 0.62) col = mix(base, new double[]{1, 0.85, 0.35}, (h - 0.62) / 0.38); }       // glowing ember tip
                case 1 -> { if (h > 0.25 && h < 0.38) col = new double[]{0.35, 0.18, 0.08};                       // fuse band
                            if (h > 0.68) col = new double[]{1, 0.93, 0.6}; }                                       // hot flat nose
                case 2 -> { if (h > 0.7) col = mix(base, new double[]{1, 1, 0.85}, (h - 0.7) / 0.48); }            // white-hot needle
                case 3 -> { if (h < 0.12) col = new double[]{0.45, 0.3, 0.15}; }                                    // bark collar
                case 4 -> { col = ((int) Math.floor(h * 5 + (n > 0 ? 0.5 : 0)) % 2 == 0)                            // ice facets
                            ? mix(base, new double[]{0.85, 0.97, 1}, 0.55) : base;
                            spec *= 1.6; }
                case 5 -> { if (h < 0.2) col = new double[]{0.85, 0.85, 1}; }                                       // glowing ring
                default -> { if (h > 0.45 && Math.abs(n) < 0.55) { col = new double[]{0.12, 0.03, 0.18}; spec = 0; light = 1; } } // void core
            }
        }
        return new double[]{col[0] * light + spec, col[1] * light + spec, col[2] * light + spec};
    }

    /** Hand-placed pixel art, one row per line, centred on the cartridge; '.' = empty. */
    static final String[][] TIPS = {
            // red: ogive with a glowing ember tip
            {"", "", "xx", "lxxk", "lmmk", "lmmmmk", "lmmmmk", "lmmmmk", "lmmmmk"},
            // orange: fat shell, hot flat nose, dark fuse band
            {"", "", "", "zzzzzz", "lmmmmmmk", "lmmmmmmk", "xxxxxxxx", "lmmmmmmk", "lmmmmmmk"},
            // yellow: long thin white-hot needle
            {"ww", "lm", "lm", "lm", "lmmk", "lmmk", "lmmmmk", "lmmmmk", "kkkkkk"},
            // green: round nose, a sprouting leaf, bark collar
            {"....xx", "...xz.", "..zz..", "lmmk", "lmmmmk", "lmmmmk", "lmmmmk", "nnnnnn", "nnnnnn"},
            // blue: faceted ice crystal with a collar of shards
            {"", "wk", "lwmk", "lmwk", "lwmk", "lmmwmk", "w.lmmk.k", "lwmmwk", "kkkkkk"},
            // indigo: orb nose over a glowing ring
            {"", "", "lmmk", "lwmmmk", "lmmmmk", "lmmk", "xxxxxxxx", "lmmmmk", "kkkkkk"},
            // violet: wide hollow point with a dark void core
            {"", "", "", "lmxxxxmk", "lmxxxxmk", "lmmxxmmk", "lmmmmk", "lmmmmk", "kkkkkk"},
    };
    static final int[] ACCENT = {0xFFD060, 0x5A2A10, 0xFFFFFF, 0x6EE05A, 0xD8F4FF, 0xE6DEFF, 0x1C0A2A};
    static final int[] ACCENT2 = {0, 0xFFE9A0, 0, 0x2E8B3A, 0, 0, 0};
    static final String[] CASE = {"dddddd", "bybbbd", "bybbbd", "bybbbd", "bybbbd", "oddddo", "dbybbbbd"};

    static int shadeRgb(int c, double k) {
        double[] v = rgbOf(c);
        double[] t = k >= 0 ? mix(v, new double[]{1, 1, 1}, k) : mix(v, new double[]{0, 0, 0}, -k);
        return rgb(t[0], t[1], t[2]);
    }

    static int pixel(int type, char ch) {
        int main = ROUND_RGB[type];
        return switch (ch) {
            case 'y' -> 0xFFF5D88A;
            case 'b' -> 0xFFD2A24A;
            case 'd' -> 0xFF9C7430;
            case 'o' -> 0xFF6E4E1E;
            case 'm' -> 0xFF000000 | main;
            case 'l' -> shadeRgb(main, 0.38);
            case 'k' -> shadeRgb(main, -0.35);
            case 'w' -> shadeRgb(main, 0.8);
            case 'x' -> 0xFF000000 | ACCENT[type];
            case 'z' -> 0xFF000000 | ACCENT2[type];
            case 'n' -> 0xFF6B4423;
            default -> 0;
        };
    }

    static int mul(int rgb, double k) {
        int r = (int) Math.min(255, (rgb >> 16 & 255) * k), g = (int) Math.min(255, (rgb >> 8 & 255) * k), b = (int) Math.min(255, (rgb & 255) * k);
        return 0xFF000000 | r << 16 | g << 8 | b;
    }

    /** The first design: a brass casing on a diagonal with a coloured tip; all alike, only the colour changes, no outline. */
    static void bullets() throws Exception {
        BufferedImage sheet = new BufferedImage(7 * 16 * 8, 16 * 8, BufferedImage.TYPE_INT_ARGB);
        int brass = 0xffd1a94e, brassD = 0xff9c7a2c, brassL = 0xfff0d98a;
        int[][] tip = {{10, 5}, {11, 4}, {12, 3}, {11, 5}, {10, 4}, {12, 4}, {11, 3}, {13, 2}};
        for (int t = 0; t < 7; t++) {
            BufferedImage img = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
            int c = 0xff000000 | ROUND_RGB[t], cl = mul(ROUND_RGB[t], 1.35), cd = mul(ROUND_RGB[t], 0.7);
            // casing: diagonal band from (3,12) to (9,6)
            for (int k = 0; k < 7; k++) {
                int x = 3 + k, y = 12 - k;
                img.setRGB(x, y, brass);
                img.setRGB(x - 1, y, brassD);
                img.setRGB(x, y - 1, brassL);
            }
            img.setRGB(2, 13, c);
            img.setRGB(3, 13, cd);
            img.setRGB(2, 12, cd);                      // primer
            img.setRGB(5, 10, c);
            img.setRGB(6, 9, c);
            img.setRGB(4, 10, cd);                      // colour band
            for (int[] p : tip) img.setRGB(p[0], p[1], c);
            img.setRGB(tip[0][0], tip[0][1], cd);
            img.setRGB(tip[tip.length - 1][0], tip[tip.length - 1][1], cl);
            img.setRGB(12, 3, cl);
            write(img, "item/bullet_" + ROUND_ID[t] + ".png");
            for (int y = 0; y < 128; y++)
                for (int x = 0; x < 128; x++) {
                    int px = img.getRGB(x / 8, y / 8);
                    sheet.setRGB(t * 128 + x, y, (px >>> 24) == 0 ? 0xFF8B8B8B : px);
                }
        }
        ImageIO.write(sheet, "png", Path.of(System.getProperty("java.io.tmpdir"), "rg_bullets_preview.png").toFile());
    }

    // ------------------------------------------------------------------ effect textures

    static void fx() throws Exception {
        int n = 64;
        BufferedImage soft = new BufferedImage(n, n, BufferedImage.TYPE_INT_ARGB);
        fill(soft, 0, 0, n, n, (u, v) -> argb(Math.pow(clamp(1 - Math.hypot(u - 0.5, v - 0.5) * 2), 2.2), 1, 1, 1));
        write(soft, "fx/soft.png");

        BufferedImage smoke = new BufferedImage(n, n, BufferedImage.TYPE_INT_ARGB);
        fill(smoke, 0, 0, n, n, (u, v) -> {
            double d = Math.hypot(u - 0.5, v - 0.5) * 2;
            double nz = fbm(u * 4, v * 4, 4, 4);
            double a = Math.pow(clamp((1 - d) * 1.6 + nz * 0.9 - 0.25), 1.4);
            double shade = 0.75 + 0.25 * nz;
            return argb(a, shade, shade, shade);
        });
        write(smoke, "fx/smoke.png");

        // soft across u, constant along v: ribbons stay continuous whatever their length
        BufferedImage band = new BufferedImage(n, n, BufferedImage.TYPE_INT_ARGB);
        fill(band, 0, 0, n, n, (u, v) -> argb(Math.pow(clamp(1 - Math.abs(u - 0.5) * 2), 1.3), 1, 1, 1));
        write(band, "fx/band.png");

        // opaque, lightly rounded across u: each solid rainbow band reads as its own tube of colour
        BufferedImage solid = new BufferedImage(n, n, BufferedImage.TYPE_INT_ARGB);
        fill(solid, 0, 0, n, n, (u, v) -> {
            double k = 0.8 + 0.2 * Math.sin(u * Math.PI);
            double spec = Math.pow(Math.max(0, Math.sin(u * Math.PI)), 12) * 0.15;
            return argb(1, k + spec, k + spec, k + spec);
        });
        write(solid, "fx/solid.png");

        BufferedImage bark = new BufferedImage(n, n, BufferedImage.TYPE_INT_ARGB);
        fill(bark, 0, 0, n, n, (u, v) -> {
            double fib = fbm(u * 6, v * 2, 6, 4);
            double groove = Math.abs(Math.sin((u * 7 + fib * 0.8) * Math.PI));
            double k = 0.55 + 0.45 * Math.pow(groove, 0.6) + fib * 0.2;
            double moss = clamp(fbm(u * 3 + 10, v * 3, 3, 3) * 2 - 0.2);
            return rgb(lerp(0.36 * k, 0.30 * k, moss), lerp(0.24 * k, 0.42 * k, moss), lerp(0.14 * k, 0.16 * k, moss));
        });
        write(bark, "fx/bark.png");

        BufferedImage leaf = new BufferedImage(n, n, BufferedImage.TYPE_INT_ARGB);
        fill(leaf, 0, 0, n, n, (u, v) -> {
            double x = (u + v) / Math.sqrt(2) - 0.12, y = (u - v) / Math.sqrt(2);
            double t = x / 1.15;
            if (t < 0 || t > 1) return 0;
            double w = 0.24 * Math.sin(Math.PI * Math.pow(t, 0.8));
            if (Math.abs(y) > w) return 0;
            double vein = Math.abs(y) < 0.012 ? 0.25 : 0;
            double side = Math.abs(Math.sin((t * 9 - Math.abs(y) * 12) * Math.PI)) < 0.12 ? 0.12 : 0;
            double shade = 0.75 + 0.25 * (1 - Math.abs(y) / Math.max(w, 1e-3));
            return rgb((0.22 + vein + side) * shade, (0.62 + vein + side) * shade, (0.2 + vein * 0.5) * shade);
        });
        write(leaf, "fx/leaf.png");

        BufferedImage ice = new BufferedImage(n, n, BufferedImage.TYPE_INT_ARGB);
        fill(ice, 0, 0, n, n, (u, v) -> {
            double cloud = fbm(u * 3, v * 3, 3, 4);
            double crack = 0;
            for (int i = 0; i < 4; i++) crack = Math.max(crack, clamp(1 - Math.abs(fbm(u * 2 + i * 3.1, v * 2 - i, 2, 4)) / 0.025));
            double edge = Math.max(Math.abs(u - 0.5), Math.abs(v - 0.5)) * 2;
            double rim = Math.pow(clamp((edge - 0.82) / 0.18), 2);
            double a = 0.42 + 0.18 * cloud + 0.4 * crack + 0.45 * rim;
            return argb(a, 0.52 + 0.15 * cloud + crack * 0.4 + rim * 0.35, 0.82 + 0.1 * cloud + crack * 0.15 + rim * 0.15, 1);
        });
        write(ice, "fx/ice.png");

        BufferedImage petal = new BufferedImage(n, n, BufferedImage.TYPE_INT_ARGB);
        fill(petal, 0, 0, n, n, (u, v) -> {
            double x = u - 0.5, y = v - 0.5;
            double a = Math.atan2(y, x), r = Math.hypot(x, y) * 2;
            double shape = 0.55 + 0.42 * Math.abs(Math.cos(a * 2.5));
            if (r > shape) return 0;
            if (r < 0.18) return argb(1, 1, 0.92, 0.55);
            double shade = 0.75 + 0.25 * (1 - r / shape);
            return argb(1, shade, shade, shade);
        });
        write(petal, "fx/petal.png");
    }

    static void write(BufferedImage img, String rel) throws Exception {
        Path out = ROOT.resolve(rel);
        Files.createDirectories(out.getParent());
        ImageIO.write(img, "png", out.toFile());
        System.out.println("wrote " + out);
    }

    public static void main(String[] args) throws Exception {
        atlas();
        fx();
        bullets();
    }
}
