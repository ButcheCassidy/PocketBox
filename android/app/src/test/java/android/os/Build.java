// Copyright (c) 2026 ButcheCassidy - The Nomadic Rebel. Licensed under PolyForm Noncommercial 1.0.0. See LICENSE.
package android.os;

/**
 * Unit tests only (never in the app): stands in for Android's Build class, whose JVM stub leaves
 * every field null. Media3's extractors read these fields; with nulls they fail before parsing.
 */
public class Build {
    public static final String UNKNOWN = "unknown";
    public static final String FINGERPRINT = "robolectric";
    public static final String DEVICE = "jvm";
    public static final String MANUFACTURER = "jvm";
    public static final String MODEL = "jvm";
    public static final String PRODUCT = "jvm";
    public static final String BRAND = "jvm";
    public static final String HARDWARE = "jvm";
    public static final String BOARD = "jvm";
    public static final String ID = "jvm";
    public static final String TYPE = "user";
    public static final String SOC_MANUFACTURER = "jvm";
    public static final String SOC_MODEL = "jvm";

    public static class VERSION {
        public static final int SDK_INT = 36;
        public static final String RELEASE = "16";
        public static final String CODENAME = "REL";
        public static final String INCREMENTAL = "0";
    }

    public static class VERSION_CODES {
        public static final int UPSIDE_DOWN_CAKE = 34;
        public static final int VANILLA_ICE_CREAM = 35;
        public static final int BAKLAVA = 36;
    }
}
