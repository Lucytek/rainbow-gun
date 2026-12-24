package com.rainbowgun;

import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * What is in each of the 7 chambers: a round colour (0-6), a spent casing, or nothing.
 * Chambers fire in order 0..6 starting from {@link RainbowGun#SHOTS} (the cylinder position);
 * empty chambers are skipped.
 */
public final class Drum {
    public static final int EMPTY = -1, SPENT = 7;
    public static final List<Integer> RAINBOW = List.of(0, 1, 2, 3, 4, 5, 6);
    /** Ammo mode: -1 = rainbow (each chamber its own colour), 0-6 = that colour only. */
    public static final int MODE_RAINBOW = -1;

    private Drum() {}

    public static boolean loaded(int v) {
        return v >= 0 && v < Round.COUNT;
    }

    public static int[] get(ItemStack stack) {
        List<Integer> list = stack.get(RainbowGun.DRUM.get());
        int[] d = new int[Round.COUNT];
        if (list == null || list.size() != Round.COUNT) {
            // a gun from before the drum was stored: derive it from the shots counter
            int shots = RainbowGunItem.shots(stack);
            for (int j = 0; j < Round.COUNT; j++) d[j] = j < shots ? SPENT : j;
            return d;
        }
        for (int j = 0; j < Round.COUNT; j++) d[j] = list.get(j);
        return d;
    }

    public static void set(ItemStack stack, int[] d) {
        List<Integer> list = new ArrayList<>(Round.COUNT);
        for (int v : d) list.add(v);
        stack.set(RainbowGun.DRUM.get(), List.copyOf(list));
    }

    /** The next chamber to fire, from the cylinder position on; -1 if none is loaded. */
    public static int next(int[] d, int from) {
        for (int j = Math.max(0, from); j < Round.COUNT; j++) if (loaded(d[j])) return j;
        return -1;
    }

    public static int mode(ItemStack stack) {
        return stack.getOrDefault(RainbowGun.MODE.get(), MODE_RAINBOW);
    }

    /** All 7 chambers loaded with the same colour (or -1). */
    public static int mono(int[] d) {
        int c = d[0];
        if (!loaded(c)) return -1;
        for (int v : d) if (v != c) return -1;
        return c;
    }
}
