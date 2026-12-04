package com.blauncher.core;

/** Migration stage 1. No fallback: the APK must package and run the real Rust core. */
public final class RustLauncherCore {
    public static final int ABI_VERSION = 1;
    static {
        System.loadLibrary("blauncher_core");
        if (abiVersion() != ABI_VERSION) {
            throw new UnsatisfiedLinkError("Incompatible BLauncher Rust core ABI");
        }
    }
    private RustLauncherCore() {}
    public static native int abiVersion();
    /** Returns null if the owned option is absent. */
    public static native String readFpsOption(String text, String key);
    public static native String transformFpsOptions(String text, String originalMaxFps,
        String originalVsync, boolean enabled, int target, boolean disableVsync);
    /** Returns [initialHeapMiB, maximumHeapMiB]; never increases the selected maximum. */
    public static native int[] planHeavyHeap(int requestedMiB, int totalMiB, int availableMiB, boolean is64Bit);
    public static native String transformHeavyOptions(String text, String baseline, boolean enabled);
    public static native int[] appendMeasuredFps(int[] history, int sample, int capacity);
}
