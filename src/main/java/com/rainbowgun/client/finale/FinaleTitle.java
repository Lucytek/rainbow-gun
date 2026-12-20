package com.rainbowgun.client.finale;

import com.rainbowgun.Round;
import com.rainbowgun.client.fx.FxDraw;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import org.joml.Matrix3x2fStack;

import java.util.Locale;

import static com.rainbowgun.client.fx.Easing.*;
import static com.rainbowgun.client.finale.FinaleScene.*;

public final class FinaleTitle {
    private FinaleTitle() {}

    /** The title cards: drawn by hand over the cinema bars, while the beam hovers. */
    public static void draw(GuiGraphicsExtractor g, Font font) {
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
}
