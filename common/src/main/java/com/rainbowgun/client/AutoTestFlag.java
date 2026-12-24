package com.rainbowgun.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;

/** Development only: set by the dev run config (env RG_AUTOTEST). Never on in a normal game. */
public final class AutoTestFlag {
    public static final String SCENARIO = System.getProperty("rainbowgun.autotest", "");
    public static final boolean ENABLED = !SCENARIO.isEmpty();

    private AutoTestFlag() {}

    /** Presses a key as if the player had done it. */
    static void press(KeyMapping key) {
        KeyMapping.click(InputConstants.getKey(key.saveString()));
    }
}
