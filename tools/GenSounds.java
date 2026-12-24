import java.io.ByteArrayOutputStream;
import java.lang.foreign.Arena;
import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.SymbolLookup;
import java.lang.foreign.ValueLayout;
import java.lang.invoke.MethodHandle;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Random;

import static java.lang.foreign.ValueLayout.ADDRESS;
import static java.lang.foreign.ValueLayout.JAVA_FLOAT;
import static java.lang.foreign.ValueLayout.JAVA_INT;
import static java.lang.foreign.ValueLayout.JAVA_LONG;

/**
 * Synthesises every sound of the mod and encodes it to Ogg Vorbis (mono, 44.1 kHz) through the
 * libvorbis DLLs that ship with Audacity, called with the Foreign Function API.
 * Run from the project root with JDK 22+: java --enable-native-access=ALL-UNNAMED tools/GenSounds.java ["dll folder"]
 */
public class GenSounds {
    static final int RATE = 44100;
    static final Path OUT = Path.of("common/src/main/resources/assets/rainbowgun/sounds");
    static Random rnd = new Random(1);

    // ================================================================== DSP helpers

    static float[] buf(double seconds) { return new float[(int) (seconds * RATE)]; }

    static double env(double t, double attack, double decay) {
        if (t < 0) return 0;
        return t < attack ? t / attack : Math.exp(-(t - attack) / decay);
    }

    static float[] lowpass(float[] x, double cutoff) {
        float[] y = new float[x.length];
        double a = 1 - Math.exp(-2 * Math.PI * cutoff / RATE), s = 0;
        for (int i = 0; i < x.length; i++) y[i] = (float) (s += a * (x[i] - s));
        return y;
    }

    static float[] highpass(float[] x, double cutoff) {
        float[] lp = lowpass(x, cutoff), y = new float[x.length];
        for (int i = 0; i < x.length; i++) y[i] = x[i] - lp[i];
        return y;
    }

    static float[] noise(int n) {
        float[] y = new float[n];
        for (int i = 0; i < n; i++) y[i] = (float) (rnd.nextDouble() * 2 - 1);
        return y;
    }

    static void mix(float[] dst, float[] src, double gain, double atSeconds) {
        int off = (int) (atSeconds * RATE);
        for (int i = 0; i < src.length && i + off < dst.length; i++) if (i + off >= 0) dst[i + off] += (float) (src[i] * gain);
    }

    /** Small Schroeder reverb, wet only. */
    static float[] reverb(float[] x, double decay, double seconds) {
        float[] y = new float[x.length + (int) (seconds * RATE)];
        int[] combs = {1557, 1617, 1491, 1422, 1277, 1356};
        for (int d : combs) {
            float[] c = new float[y.length];
            double fb = Math.pow(0.001, d / (decay * RATE));
            for (int i = 0; i < y.length; i++) {
                double in = i < x.length ? x[i] : 0;
                c[i] = (float) (in + (i >= d ? c[i - d] * fb : 0));
            }
            for (int i = 0; i < y.length; i++) y[i] += c[i] / combs.length;
        }
        int[] aps = {225, 556, 441};
        for (int d : aps) {
            float[] o = new float[y.length];
            for (int i = 0; i < y.length; i++) // all-pass: -g*x[n] + x[n-d] + g*y[n-d]
                o[i] = (float) (-y[i] * 0.5 + (i >= d ? y[i - d] + o[i - d] * 0.5 : 0));
            y = o;
        }
        return lowpass(y, 5000);
    }

    static float[] concat(float[] a, int len) {
        float[] y = new float[len];
        System.arraycopy(a, 0, y, 0, Math.min(a.length, len));
        return y;
    }

    static float[] finish(float[] x, double peak) {
        double m = 1e-9;
        for (float v : x) m = Math.max(m, Math.abs(v));
        float[] y = new float[x.length];
        for (int i = 0; i < x.length; i++) {
            double v = x[i] / m * 1.25;
            y[i] = (float) (Math.tanh(v) / Math.tanh(1.25) * peak);
        }
        // tiny fades so nothing clicks
        int f = Math.min(64, y.length / 4);
        for (int i = 0; i < f; i++) {
            y[i] *= i / (float) f;
            y[y.length - 1 - i] *= i / (float) f;
        }
        return y;
    }

    /** Metallic ping: a few inharmonic partials. */
    static float[] ping(double freq, double decay, double len) {
        float[] y = buf(len);
        double[] ratios = {1, 2.76, 5.4, 8.93};
        for (int i = 0; i < y.length; i++) {
            double t = (double) i / RATE, s = 0;
            for (int k = 0; k < ratios.length; k++) s += Math.sin(2 * Math.PI * freq * ratios[k] * t) * Math.exp(-t / (decay / (1 + k))) / (1 + k);
            y[i] = (float) s;
        }
        return y;
    }

    /** Short mechanical click: filtered noise burst plus a ping. */
    static float[] click(double bright, double body, double len) {
        float[] y = buf(len);
        float[] n = highpass(noise(y.length), bright);
        for (int i = 0; i < y.length; i++) {
            double t = (double) i / RATE;
            y[i] = (float) (n[i] * env(t, 0.0003, 0.006) + Math.sin(2 * Math.PI * body * t) * env(t, 0.0005, 0.02) * 0.6);
        }
        mix(y, ping(body * 4.1, 0.05, len), 0.15, 0);
        return y;
    }

    // ================================================================== the sounds

    /** A heavy magnum: supersonic crack, chest-thumping boom, mechanical snap, rolling tail. */
    static float[] shot() {
        float[] out = buf(2.6);
        int n = out.length;
        // crack
        float[] crack = highpass(noise(n), 2500);
        for (int i = 0; i < n; i++) crack[i] *= (float) env((double) i / RATE, 0.0002, 0.004);
        mix(out, crack, 1.4, 0);
        // blast body: noise through a falling low-pass
        float[] blast = noise(n);
        float[] lp = new float[n];
        double s = 0;
        for (int i = 0; i < n; i++) {
            double t = (double) i / RATE;
            double cut = 300 + 3200 * Math.exp(-t / 0.03);
            double a = 1 - Math.exp(-2 * Math.PI * cut / RATE);
            s += a * (blast[i] - s);
            lp[i] = (float) (s * env(t, 0.0008, 0.09));
        }
        mix(out, lp, 2.2, 0);
        // sub boom: pitch drops 140 -> 38 Hz, driven
        float[] boom = new float[n];
        double ph = 0;
        for (int i = 0; i < n; i++) {
            double t = (double) i / RATE;
            double f = 38 + 102 * Math.exp(-t / 0.06);
            ph += 2 * Math.PI * f / RATE;
            boom[i] = (float) (Math.tanh(Math.sin(ph) * 2.5) * env(t, 0.002, 0.22));
        }
        mix(out, boom, 1.5, 0);
        // hammer / frame snap
        mix(out, click(3000, 900, 0.08), 0.5, 0.0);
        // a faint prismatic ring, the gun's signature
        float[] ring = buf(1.4);
        double[] chord = {1318.5, 1661.2, 1975.5, 2637.0};
        for (int i = 0; i < ring.length; i++) {
            double t = (double) i / RATE, v = 0;
            for (int k = 0; k < chord.length; k++) v += Math.sin(2 * Math.PI * chord[k] * t * (1 + 0.002 * Math.sin(t * 9 + k))) / chord.length;
            ring[i] = (float) (v * env(t, 0.01, 0.35));
        }
        mix(out, ring, 0.12, 0.02);
        // tail: reverb + two distant echoes
        float[] dry = concat(out, (int) (0.5 * RATE));
        float[] tail = reverb(dry, 1.8, 2.0);
        mix(out, tail, 0.55, 0.01);
        float[] echo = lowpass(concat(out, (int) (0.4 * RATE)), 900);
        mix(out, echo, 0.22, 0.31);
        mix(out, echo, 0.1, 0.74);
        return finish(out, 0.98);
    }

    static float[] dry() {
        float[] out = buf(0.25);
        mix(out, click(2500, 700, 0.1), 1, 0);
        mix(out, click(4000, 1200, 0.06), 0.5, 0.045);
        return finish(out, 0.7);
    }

    static float[] open() {
        float[] out = buf(0.45);
        mix(out, click(1800, 420, 0.12), 1, 0);
        float[] slide = lowpass(highpass(noise((int) (0.18 * RATE)), 1200), 5000);
        for (int i = 0; i < slide.length; i++) slide[i] *= (float) Math.sin(Math.PI * i / slide.length) * 0.4;
        mix(out, slide, 1, 0.03);
        mix(out, click(2200, 520, 0.15), 0.9, 0.2);
        mix(out, ping(1900, 0.12, 0.25), 0.12, 0.2);
        return finish(out, 0.75);
    }

    static float[] close() {
        float[] out = buf(0.5);
        mix(out, click(1500, 300, 0.15), 1.2, 0);
        mix(out, click(3000, 650, 0.1), 0.7, 0.012);
        mix(out, ping(1500, 0.18, 0.4), 0.18, 0);
        mix(out, reverb(concat(out, 6000), 0.5, 0.3), 0.3, 0);
        return finish(out, 0.85);
    }

    static float[] eject() {
        float[] out = buf(1.1);
        double t = 0.0;
        // rod push then casings tumbling out and hitting each other
        float[] rod = lowpass(noise((int) (0.12 * RATE)), 2500);
        for (int i = 0; i < rod.length; i++) rod[i] *= (float) Math.sin(Math.PI * i / rod.length) * 0.5;
        mix(out, rod, 1, 0);
        for (int k = 0; k < 9; k++) {
            t += 0.04 + rnd.nextDouble() * 0.08;
            mix(out, ping(2600 + rnd.nextDouble() * 1800, 0.05 + rnd.nextDouble() * 0.06, 0.3), 0.5 / (1 + k * 0.15), t);
        }
        return finish(out, 0.7);
    }

    static float[] insert() {
        float[] out = buf(0.3);
        float[] slide = lowpass(highpass(noise((int) (0.07 * RATE)), 2000), 7000);
        for (int i = 0; i < slide.length; i++) slide[i] *= (float) i / slide.length * 0.5;
        mix(out, slide, 1, 0);
        mix(out, click(2500, 800, 0.08), 0.9, 0.07);
        mix(out, ping(3100, 0.08, 0.2), 0.2, 0.07);
        return finish(out, 0.7);
    }

    static float[] spin() {
        float[] out = buf(1.0);
        double t = 0, gap = 0.02;
        while (t < 0.85) {
            mix(out, click(4500, 1400, 0.03), 0.6 * (1 - t), t);
            t += gap;
            gap *= 1.09;
        }
        float[] whirr = lowpass(highpass(noise(out.length), 800), 3000);
        for (int i = 0; i < whirr.length; i++) whirr[i] *= (float) Math.exp(-i / (0.3 * RATE)) * 0.15;
        mix(out, whirr, 1, 0);
        return finish(out, 0.6);
    }

    static float[] smallClick() {
        float[] out = buf(0.12);
        mix(out, click(3500, 1000, 0.08), 1, 0);
        return finish(out, 0.6);
    }

    static float[] zap() {
        float[] out = buf(0.9);
        for (int k = 0; k < 26; k++) {
            double at = rnd.nextDouble() * 0.6;
            float[] burst = highpass(noise((int) ((0.004 + rnd.nextDouble() * 0.02) * RATE)), 1500 + rnd.nextDouble() * 3000);
            mix(out, burst, 0.5 + rnd.nextDouble(), at * at * 1.2);
        }
        float[] hum = buf(0.8);
        for (int i = 0; i < hum.length; i++) {
            double t = (double) i / RATE;
            hum[i] = (float) (Math.signum(Math.sin(2 * Math.PI * 120 * t)) * 0.25 * env(t, 0.005, 0.25));
        }
        mix(out, lowpass(hum, 2000), 1, 0);
        mix(out, reverb(concat(out, out.length / 2), 0.6, 0.3), 0.3, 0);
        return finish(out, 0.8);
    }

    /** Three-second rising choir of the seven colours. */
    static float[] rise() {
        float[] out = buf(3.4);
        double[] base = {261.6, 329.6, 392.0, 493.9, 587.3, 659.3, 784.0};
        for (int k = 0; k < base.length; k++) {
            double ph = 0;
            for (int i = 0; i < out.length; i++) {
                double t = (double) i / RATE;
                double f = base[k] * Math.pow(2, t / 3.0) * (1 + 0.004 * Math.sin(t * 5 + k));
                ph += 2 * Math.PI * f / RATE;
                double e = clamp((t - k * 0.25) / 0.6) * clamp((3.4 - t) / 0.3);
                out[i] += (float) ((Math.sin(ph) + 0.3 * Math.sin(ph * 2) + 0.12 * Math.sin(ph * 3)) * e * 0.18);
            }
        }
        float[] air = noise(out.length);
        float[] sw = new float[out.length];
        double s = 0;
        for (int i = 0; i < out.length; i++) {
            double t = (double) i / RATE;
            double a = 1 - Math.exp(-2 * Math.PI * (400 + 3000 * t / 3.4) / RATE);
            s += a * (air[i] - s);
            sw[i] = (float) (s * (t / 3.4) * 0.6);
        }
        mix(out, sw, 1, 0);
        mix(out, reverb(out, 2.2, 0.01), 0.5, 0);
        return finish(out, 0.75);
    }

    /** The rainbow comes down: an accelerating, falling whoosh. */
    static float[] fall() {
        float[] out = buf(0.9);
        float[] air = noise(out.length);
        double s = 0, ph = 0;
        for (int i = 0; i < out.length; i++) {
            double t = (double) i / RATE, k = t / 0.7;
            double cut = 600 + 6000 * k * k;
            double a = 1 - Math.exp(-2 * Math.PI * Math.min(cut, 15000) / RATE);
            s += a * (air[i] - s);
            double f = 900 - 650 * k;
            ph += 2 * Math.PI * Math.max(f, 120) / RATE;
            double e = Math.min(1, k * k * 1.3) * (t < 0.7 ? 1 : Math.exp(-(t - 0.7) / 0.05));
            out[i] = (float) ((s * 1.2 + Math.sin(ph) * 0.3) * e);
        }
        return finish(out, 0.85);
    }

    /** The impact: a blast, a deep boom, shattering glass and a shimmering bloom. */
    static float[] impact() {
        float[] out = buf(4.5);
        mix(out, shot(), 1.0, 0);
        float[] boom = new float[out.length];
        double ph = 0;
        for (int i = 0; i < boom.length; i++) {
            double t = (double) i / RATE;
            double f = 28 + 70 * Math.exp(-t / 0.15);
            ph += 2 * Math.PI * f / RATE;
            boom[i] = (float) (Math.tanh(Math.sin(ph) * 3) * env(t, 0.005, 0.7));
        }
        mix(out, boom, 1.3, 0);
        for (int k = 0; k < 60; k++) {
            double at = 0.02 + Math.pow(rnd.nextDouble(), 2) * 1.6;
            mix(out, ping(2200 + rnd.nextDouble() * 5000, 0.08 + rnd.nextDouble() * 0.2, 0.5), 0.12, at);
        }
        float[] bloom = buf(4.0);
        double[] chord = {523.3, 659.3, 784.0, 1046.5, 1318.5, 1568.0, 2093.0};
        for (int i = 0; i < bloom.length; i++) {
            double t = (double) i / RATE, v = 0;
            for (int k = 0; k < chord.length; k++) v += Math.sin(2 * Math.PI * chord[k] * t + Math.sin(t * 3 + k)) * env(t - k * 0.06, 0.05, 1.3);
            bloom[i] = (float) (v / chord.length);
        }
        mix(out, bloom, 0.5, 0.15);
        mix(out, reverb(concat(out, (int) (1.5 * RATE)), 3.0, 2.0), 0.45, 0);
        return finish(out, 0.98);
    }

    /** Two-pole resonant band-pass (RBJ biquad, constant peak gain). */
    static float[] bandpass(float[] x, double f, double q) {
        double w = 2 * Math.PI * f / RATE, alpha = Math.sin(w) / (2 * q), a0 = 1 + alpha;
        double b0 = alpha / a0, b2 = -alpha / a0, a1 = -2 * Math.cos(w) / a0, a2 = (1 - alpha) / a0;
        float[] y = new float[x.length];
        double x1 = 0, x2 = 0, y1 = 0, y2 = 0;
        for (int i = 0; i < x.length; i++) {
            double v = b0 * x[i] + b2 * x2 - a1 * y1 - a2 * y2;
            x2 = x1; x1 = x[i]; y2 = y1; y1 = v;
            y[i] = (float) v;
        }
        return y;
    }

    /** One sung "aah": a few detuned, vibrating glottal voices through the formants of A. */
    static float[] voice(double freq, double seconds, double attack, double release, int singers) {
        float[] src = buf(seconds);
        for (int s = 0; s < singers; s++) {
            double det = 1 + (rnd.nextDouble() - 0.5) * 0.012, vibR = 4.6 + rnd.nextDouble() * 1.2, vibP = rnd.nextDouble() * 6, ph = rnd.nextDouble();
            for (int i = 0; i < src.length; i++) {
                double t = (double) i / RATE;
                double vib = 1 + 0.006 * Math.sin(2 * Math.PI * vibR * t + vibP) * clamp(t / 0.8);
                ph += freq * det * vib / RATE;
                ph -= Math.floor(ph);
                // soft glottal pulse: a rounded saw
                double g = (ph < 0.6 ? Math.sin(Math.PI * ph / 0.6) : 0) - 0.38;
                src[i] += (float) g;
            }
        }
        float[] out = new float[src.length];
        double[][] formants = {{800, 1.0, 6}, {1150, 0.55, 8}, {2900, 0.22, 12}, {3900, 0.1, 14}};
        for (double[] fm : formants) {
            float[] b = bandpass(src, fm[0], fm[2]);
            for (int i = 0; i < out.length; i++) out[i] += (float) (b[i] * fm[1]);
        }
        for (int i = 0; i < out.length; i++) {
            double t = (double) i / RATE;
            double e = clamp(t / attack) * clamp((seconds - t) / release);
            out[i] *= (float) (e * e * (3 - 2 * e));
        }
        return out;
    }

    /** Heavenly choir: a soft major chord swelling up, high voices rising over it, in a cathedral. */
    static float[] choir() {
        float[] out = buf(5.2);
        // C major, men and women
        double[] low = {130.8, 196.0, 261.6, 329.6, 392.0};
        for (double f : low) mix(out, voice(f, 4.4, 1.6, 1.2, 3), 1.0, 0);
        // angels: the high voices enter one by one as the light comes down
        double[] high = {523.3, 659.3, 784.0, 1046.5};
        for (int k = 0; k < high.length; k++) mix(out, voice(high[k], 3.6 - k * 0.3, 0.9, 1.0, 3), 0.55, 0.5 + k * 0.32);
        // shimmer: a soft bell-like halo
        float[] halo = buf(4.6);
        for (int i = 0; i < halo.length; i++) {
            double t = (double) i / RATE, v = 0;
            for (int k = 0; k < 6; k++) v += Math.sin(2 * Math.PI * 2093.0 * (1 + k * 0.5) * t) * Math.exp(-k * 0.6);
            halo[i] = (float) (v * clamp(t / 2.5) * clamp((4.6 - t) / 1.2) * (0.6 + 0.4 * Math.sin(t * 9)));
        }
        mix(out, halo, 0.05, 0.6);
        float[] wet = reverb(out, 4.0, 0.1);
        float[] all = buf(5.2);
        mix(all, out, 0.55, 0);
        mix(all, wet, 1.4, 0);
        return finish(highpass(all, 90), 0.8);
    }

    static double clamp(double x) { return x < 0 ? 0 : x > 1 ? 1 : x; }

    // ================================================================== Ogg Vorbis via libvorbis

    static MethodHandle h(SymbolLookup lib, String name, FunctionDescriptor fd) {
        return Linker.nativeLinker().downcallHandle(lib.find(name).orElseThrow(() -> new IllegalStateException(name)), fd);
    }

    static byte[] encode(float[] pcm, Path dllDir) throws Throwable {
        try (Arena arena = Arena.ofConfined()) {
            SymbolLookup ogg = SymbolLookup.libraryLookup(dllDir.resolve("ogg.dll"), arena);
            SymbolLookup vorbis = SymbolLookup.libraryLookup(dllDir.resolve("vorbis.dll"), arena);
            SymbolLookup enc = SymbolLookup.libraryLookup(dllDir.resolve("vorbisenc.dll"), arena);
            FunctionDescriptor iP = FunctionDescriptor.of(JAVA_INT, ADDRESS);
            FunctionDescriptor vP = FunctionDescriptor.ofVoid(ADDRESS);
            FunctionDescriptor iPP = FunctionDescriptor.of(JAVA_INT, ADDRESS, ADDRESS);
            MethodHandle infoInit = h(vorbis, "vorbis_info_init", vP);
            MethodHandle encodeVbr = h(enc, "vorbis_encode_init_vbr", FunctionDescriptor.of(JAVA_INT, ADDRESS, JAVA_INT, JAVA_INT, JAVA_FLOAT));
            MethodHandle commentInit = h(vorbis, "vorbis_comment_init", vP);
            MethodHandle analysisInit = h(vorbis, "vorbis_analysis_init", iPP);
            MethodHandle blockInit = h(vorbis, "vorbis_block_init", iPP);
            MethodHandle streamInit = h(ogg, "ogg_stream_init", FunctionDescriptor.of(JAVA_INT, ADDRESS, JAVA_INT));
            MethodHandle headerOut = h(vorbis, "vorbis_analysis_headerout", FunctionDescriptor.of(JAVA_INT, ADDRESS, ADDRESS, ADDRESS, ADDRESS, ADDRESS));
            MethodHandle packetIn = h(ogg, "ogg_stream_packetin", iPP);
            MethodHandle flush = h(ogg, "ogg_stream_flush", iPP);
            MethodHandle pageOut = h(ogg, "ogg_stream_pageout", iPP);
            MethodHandle pageEos = h(ogg, "ogg_page_eos", iP);
            MethodHandle analysisBuffer = h(vorbis, "vorbis_analysis_buffer", FunctionDescriptor.of(ADDRESS, ADDRESS, JAVA_INT));
            MethodHandle analysisWrote = h(vorbis, "vorbis_analysis_wrote", FunctionDescriptor.of(JAVA_INT, ADDRESS, JAVA_INT));
            MethodHandle blockOut = h(vorbis, "vorbis_analysis_blockout", iPP);
            MethodHandle analysis = h(vorbis, "vorbis_analysis", iPP);
            MethodHandle addBlock = h(vorbis, "vorbis_bitrate_addblock", iP);
            MethodHandle flushPacket = h(vorbis, "vorbis_bitrate_flushpacket", iPP);
            MethodHandle streamClear = h(ogg, "ogg_stream_clear", iP);
            MethodHandle blockClear = h(vorbis, "vorbis_block_clear", iP);
            MethodHandle dspClear = h(vorbis, "vorbis_dsp_clear", vP);
            MethodHandle commentClear = h(vorbis, "vorbis_comment_clear", vP);
            MethodHandle infoClear = h(vorbis, "vorbis_info_clear", vP);

            // generous zeroed storage for the opaque structs
            MemorySegment vi = arena.allocate(4096, 16), vc = arena.allocate(4096, 16), vd = arena.allocate(8192, 16),
                    vb = arena.allocate(8192, 16), os = arena.allocate(16384, 16), og = arena.allocate(256, 16), op = arena.allocate(256, 16),
                    h1 = arena.allocate(256, 16), h2 = arena.allocate(256, 16), h3 = arena.allocate(256, 16);
            infoInit.invoke(vi);
            int r = (int) encodeVbr.invoke(vi, 1, RATE, 0.6f);
            if (r != 0) throw new IllegalStateException("vorbis_encode_init_vbr " + r);
            commentInit.invoke(vc);
            analysisInit.invoke(vd, vi);
            blockInit.invoke(vd, vb);
            streamInit.invoke(os, 12345);
            headerOut.invoke(vd, vc, h1, h2, h3);
            packetIn.invoke(os, h1);
            packetIn.invoke(os, h2);
            packetIn.invoke(os, h3);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            while ((int) flush.invoke(os, og) != 0) writePage(og, out);

            int pos = 0;
            boolean eos = false;
            while (!eos) {
                int n = Math.min(1024, pcm.length - pos);
                if (n > 0) {
                    MemorySegment chans = ((MemorySegment) analysisBuffer.invoke(vd, n)).reinterpret(8);
                    MemorySegment ch0 = chans.get(ADDRESS, 0).reinterpret(4L * n);
                    for (int i = 0; i < n; i++) ch0.setAtIndex(JAVA_FLOAT, i, pcm[pos + i]);
                    analysisWrote.invoke(vd, n);
                    pos += n;
                } else {
                    analysisWrote.invoke(vd, 0);
                }
                while ((int) blockOut.invoke(vd, vb) == 1) {
                    analysis.invoke(vb, MemorySegment.NULL);
                    addBlock.invoke(vb);
                    while ((int) flushPacket.invoke(vd, op) != 0) {
                        packetIn.invoke(os, op);
                        while (!eos && (int) pageOut.invoke(os, og) != 0) {
                            writePage(og, out);
                            if ((int) pageEos.invoke(og) != 0) eos = true;
                        }
                    }
                }
                if (n <= 0 && !eos) {
                    // everything submitted: drain whatever is left
                    while ((int) flush.invoke(os, og) != 0) {
                        writePage(og, out);
                        if ((int) pageEos.invoke(og) != 0) eos = true;
                    }
                    eos = true;
                }
            }
            streamClear.invoke(os);
            blockClear.invoke(vb);
            dspClear.invoke(vd);
            commentClear.invoke(vc);
            infoClear.invoke(vi);
            return out.toByteArray();
        }
    }

    /** ogg_page on Win64 (LLP64): unsigned char* header; long header_len; unsigned char* body; long body_len. */
    static void writePage(MemorySegment og, ByteArrayOutputStream out) {
        MemorySegment header = og.get(ADDRESS, 0);
        int headerLen = og.get(JAVA_INT, 8);
        MemorySegment body = og.get(ADDRESS, 16);
        int bodyLen = og.get(JAVA_INT, 24);
        out.writeBytes(header.reinterpret(headerLen).toArray(ValueLayout.JAVA_BYTE));
        out.writeBytes(body.reinterpret(bodyLen).toArray(ValueLayout.JAVA_BYTE));
    }

    static void save(String name, float[] pcm, Path dlls) throws Throwable {
        Path p = OUT.resolve(name + ".ogg");
        Files.createDirectories(p.getParent());
        byte[] data = encode(pcm, dlls);
        Files.write(p, data);
        System.out.printf("%-14s %6.2f s  %7d bytes%n", name, pcm.length / (double) RATE, data.length);
    }

    public static void main(String[] args) throws Throwable {
        Path dlls = Path.of(args.length > 0 ? args[0] : "C:/Program Files/Audacity 4/bin");
        // unused handle type kept explicit for readers: JAVA_LONG is not used because Win64 long is 32-bit
        if (JAVA_LONG.byteSize() != 8) throw new AssertionError();
        save("gun/shot", shot(), dlls);
        save("gun/dry", dry(), dlls);
        save("gun/open", open(), dlls);
        save("gun/close", close(), dlls);
        save("gun/eject", eject(), dlls);
        save("gun/insert", insert(), dlls);
        save("gun/spin", spin(), dlls);
        save("gun/click", smallClick(), dlls);
        save("fx/zap", zap(), dlls);
        save("fx/rise", rise(), dlls);
        save("fx/fall", fall(), dlls);
        save("fx/impact", impact(), dlls);
        save("fx/choir", choir(), dlls);
    }
}
