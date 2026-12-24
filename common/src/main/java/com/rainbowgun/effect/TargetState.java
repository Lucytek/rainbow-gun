package com.rainbowgun.effect;

import net.minecraft.world.entity.LivingEntity;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** What the effects are doing to a living target right now (server side). */
final class TargetState {
    private static final Map<UUID, TargetState> STATES = new HashMap<>();

    boolean floating, finale;
    long rootedUntil, icedUntil;

    private TargetState() {}

    static TargetState state(LivingEntity e) {
        return STATES.computeIfAbsent(e.getUUID(), k -> new TargetState());
    }

    static void forget(LivingEntity e) {
        STATES.remove(e.getUUID());
    }
}
