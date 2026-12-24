package com.rainbowgun;

/**
 * The seven rounds of the drum, in firing order. Colours, names and notes match the web preview.
 * The note pitch is a note-block pitch: C D E F G A B rising through the drum.
 */
public enum Round {
    RED("red", 0xFF3B30, 0.7071f),
    ORANGE("orange", 0xFF8A1F, 0.7937f),
    YELLOW("yellow", 0xFFD60A, 0.8909f),
    GREEN("green", 0x34C759, 0.9439f),
    BLUE("blue", 0x30B0FF, 1.0595f),
    INDIGO("indigo", 0x5856D6, 1.1892f),
    VIOLET("violet", 0xBF5AF2, 1.3348f);

    public static final int COUNT = 7;
    public static final int ALL_MARKS = (1 << COUNT) - 1;

    public final String id;
    public final int color;
    public final float pitch;

    Round(String id, int color, float pitch) {
        this.id = id;
        this.color = color;
        this.pitch = pitch;
    }

    public static Round of(int index) {
        return values()[index];
    }

    public String translationKey() {
        return "round.rainbowgun." + id;
    }
}
