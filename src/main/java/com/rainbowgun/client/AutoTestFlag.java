package com.rainbowgun.client;

/** Development only: set by the dev run config (env RG_AUTOTEST). Never on in a normal game. */
public final class AutoTestFlag {
    public static final String SCENARIO = System.getProperty("rainbowgun.autotest", "");
    public static final boolean ENABLED = !SCENARIO.isEmpty();

    private AutoTestFlag() {}
}
