package com.rainbowgun;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntPredicate;

/** Minimal server-side timeline: run something after N ticks, or every tick until it says stop. */
public final class Scheduler {
    private record Task(long due, Runnable run) {}
    private record Repeating(long start, IntPredicate step) {}

    private static final List<Task> TASKS = new ArrayList<>();
    private static final List<Repeating> REPEATING = new ArrayList<>();
    private static long tick;

    private Scheduler() {}

    public static void later(int ticks, Runnable run) {
        TASKS.add(new Task(tick + Math.max(1, ticks), run));
    }

    /** Calls {@code step} with the elapsed tick count (0, 1, 2...) every tick while it returns true. */
    public static void every(IntPredicate step) {
        REPEATING.add(new Repeating(tick, step));
    }

    /** Once at the end of every server tick. */
    public static void tick() {
        tick++;
        List<Task> due = new ArrayList<>();
        TASKS.removeIf(t -> {
            if (t.due() <= tick) { due.add(t); return true; }
            return false;
        });
        for (Task t : due) safe(t.run());
        List<Repeating> snapshot = new ArrayList<>(REPEATING);
        for (Repeating r : snapshot) {
            boolean keep;
            try { keep = r.step().test((int) (tick - r.start())); }
            catch (Exception e) { RainbowGun.LOGGER.error("Rainbow Gun task failed", e); keep = false; }
            if (!keep) REPEATING.remove(r);
        }
    }

    /** The server has stopped: whatever was waiting belongs to a world that is gone. */
    public static void clear() {
        TASKS.clear();
        REPEATING.clear();
    }

    private static void safe(Runnable r) {
        try { r.run(); } catch (Exception e) { RainbowGun.LOGGER.error("Rainbow Gun task failed", e); }
    }
}
