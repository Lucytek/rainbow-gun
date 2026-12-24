package com.rainbowgun.client.mini;

import com.rainbowgun.client.fx.FxDraw;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import org.joml.Matrix3x2fStack;

import java.util.Locale;

import static com.rainbowgun.client.fx.Easing.*;
import static com.rainbowgun.client.mini.MiniScene.*;

public final class MiniTitle {
    private MiniTitle() {}

    /** "&lt;COLOUR&gt; COMPLETO" in the round's colour, low in the frame, from just before the strike. */
    public static void draw(GuiGraphicsExtractor g, Font font) {
        if (!active) return;
        float t = time();
        float in0 = hit - 3, out0 = END - 12;
        if (t < in0 || t > out0 + 8) return;
        String text = Component.translatable("title.rainbowgun.mono." + round.name().toLowerCase(Locale.ROOT)).getString().toUpperCase(Locale.ROOT);
        int w = g.guiWidth(), h = g.guiHeight();
        float out = clamp01((t - out0) / 8f);
        float scale = Mth.clamp(w / 170f, 1.8f, 3.5f);
        int cy = (int) (h * 0.72f);
        float bandA = clamp01((t - in0) / 5f) * (1 - out);
        int bandH = (int) (font.lineHeight * scale * 2.2f);
        for (int s = 0; s < 48; s++) {
            int x0 = w * s / 48, x1 = w * (s + 1) / 48;
            float e = 1 - Math.abs((s + 0.5f) / 24f - 1);
            int a = (int) (bandA * 140 * Math.pow(e, 0.7));
            if (a > 0) g.fillGradient(x0, cy - bandH / 2, x1, cy + bandH / 2, a / 3 << 24, a << 24);
        }
        int rgb = round.color;
        float spacing = 1.4f, total = -spacing;
        for (int i = 0; i < text.length(); i++) total += font.width(String.valueOf(text.charAt(i))) + spacing;
        float x = w / 2f - total * scale / 2f;
        for (int i = 0; i < text.length(); i++) {
            String cs = String.valueOf(text.charAt(i));
            float k = clamp01((t - in0 - i * 0.6f) / 5f);
            if (k > 0 && !cs.isBlank()) {
                float alpha = Math.min(1, k * 2) * (1 - out);
                float y = cy - font.lineHeight * scale / 2f - (1 - backOut(k)) * 18 - out * 10;
                Matrix3x2fStack pose = g.pose();
                pose.pushMatrix();
                pose.translate(x, y);
                pose.scale(scale, scale);
                int glow = ARGB.color((int) (alpha * 90), FxDraw.lerpRgb(rgb, 0xFFFFFF, 0.3f));
                g.text(font, cs, -1, 0, glow, false);
                g.text(font, cs, 1, 0, glow, false);
                g.text(font, cs, 0, -1, glow, false);
                g.text(font, cs, 0, 1, glow, false);
                g.text(font, cs, 0, 0, ARGB.color((int) (alpha * 255), FxDraw.lerpRgb(rgb, 0xFFFFFF, 0.15f + 0.3f * (1 - k))), true);
                pose.popMatrix();
            }
            x += (font.width(cs) + spacing) * scale;
        }
        float lk = ease(clamp01((t - in0 - 4) / 10f)) * (1 - out);
        int half = (int) (total * scale * 0.5f * lk);
        int ly = cy + (int) (font.lineHeight * scale * 0.72f);
        if (half > 2) g.fill(w / 2 - half, ly, w / 2 + half, ly + 2, ARGB.color((int) (230 * (1 - out)), rgb));
    }
}
