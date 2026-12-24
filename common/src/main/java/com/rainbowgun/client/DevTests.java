package com.rainbowgun.client;

/** Development only: runs the scripted test chosen with RG_AUTOTEST. In a normal game none of them is even loaded. */
final class DevTests {
    private DevTests() {}

    static void tick() {
        if (!AutoTestFlag.ENABLED) return;
        DevAutoTest.tick();
        DevFixTest.tick();
        DevMonoTest.tick();
        DevTrailTest.tick();
        DevLogoShots.tick();
        DevRecipeTest.tick();
    }
}
