package com.movtery.zalithlauncher.launch;

import java.util.ArrayList;
import java.util.List;

/**
 * JVM options that help frame times, chosen for the hardware instead of one fixed set: the same launcher
 * ships to a 2-3 GB Helio A22 phone and to a 12 GB flagship, and an option that helps one can hurt the other.
 * Pure policy, independently tested without a device or a particular JVM.
 * <p>
 * Rules (all optional; a user argument with the same option name always wins):
 * - <b>Collector</b>: G1 (the default since Java 9) sizes its regions from the heap, so on a 2 GB allocation
 *   its remembered sets are a large part of the heap and its write barriers cost frames on the small cores of
 *   entry-level chips. Small allocations therefore use Parallel GC, and the thinnest low-end devices Serial GC
 *   (which is also what the client-VM emulation on arm32 selects). 4 GB allocations keep G1.
 * - <b>Pause target</b>: only for G1, which reads it; Parallel/Serial ignore it (so the launcher does not add a
 *   flag that would do nothing, and LowMemoryProfile no longer adds one either).
 * - <b>GC thread count</b>: on 8+ core phones with a moderate heap, half the cores collect while the rest
 *   render, instead of every core stopping for the collector.
 * - <b>Class unloading</b>: the game loads its classes at startup; unloading them again on every concurrent
 *   cycle is work for nothing (Java 9+).
 * - <b>No pre-touch / huge pages</b>: both are left alone. Pre-touching every page turns a slow start into a
 *   long one on small devices, and huge pages are purged for Android by JREUtils.
 * <p>
 * Nothing here changes the saved heap size.
 */
public final class PerformanceProfile {
    private PerformanceProfile() {}

    /** Up to this allocation the game heap is small enough that G1 mostly adds bookkeeping. */
    public static final int SMALL_ALLOCATION_MB = 2048;
    /** Up to this allocation, on 8+ cores, reserving collector cores leaves the game cores alone. */
    public static final int MODERATE_ALLOCATION_MB = 4096;

    /**
     * @param javaVersion  the selected runtime's major version
     * @param allocationMb the user's heap allocation (Xmx)
     * @param processors   available cores
     * @param lowEndMode   the launcher's low-end mode (entry-level detection)
     * @param userArgs     the user's Java arguments, which keep precedence
     * @return extra arguments, in the order they should be appended
     */
    public static List<String> getJvmArgs(int javaVersion, int allocationMb, int processors, boolean lowEndMode,
                                          List<String> userArgs) {
        List<String> args = new ArrayList<>();
        if (allocationMb <= 0) return args;
        List<String> user = userArgs == null ? new ArrayList<String>() : userArgs;

        boolean userPickedCollector = userSet(user, "UseG1GC") || userSet(user, "UseParallelGC")
                || userSet(user, "UseSerialGC") || userSet(user, "UseShenandoahGC") || userSet(user, "UseZGC");
        boolean parallelOrSerial = false;
        if (!userPickedCollector) {
            if (javaVersion < 9 || allocationMb <= SMALL_ALLOCATION_MB) {
                if (lowEndMode && processors <= 4) {
                    args.add("-XX:+UseSerialGC");
                } else {
                    args.add("-XX:+UseParallelGC");
                }
                parallelOrSerial = true;
            }
            // Small allocation on any Java, or any allocation on Java 8, gets a modest pause goal.
        } else {
            parallelOrSerial = userSet(user, "UseParallelGC") || userSet(user, "UseSerialGC");
        }

        if (!userSet(user, "MaxGCPauseMillis") && !parallelOrSerial) {
            // G1 only (and Java 8's CMS, which is not selected here): 40 ms keeps single frames short without
            // forcing collections as often as the 50 ms the launcher used to set for every device.
            args.add("-XX:MaxGCPauseMillis=40");
        }
        if (!userSet(user, "GCTimeRatio") && parallelOrSerial) {
            // Give the collector more time before growing the heap: fewer, larger young pauses than a long
            // series of short ones while the integrated server generates chunks.
            args.add("-XX:GCTimeRatio=12");
        }
        if (!userSet(user, "ParallelGCThreads") && javaVersion >= 9 && processors >= 8
                && allocationMb > SMALL_ALLOCATION_MB && allocationMb <= MODERATE_ALLOCATION_MB) {
            args.add("-XX:ParallelGCThreads=" + Math.max(2, processors / 2));
        }
        if (!userSet(user, "ConcGCThreads") && javaVersion >= 9 && processors >= 8 && !parallelOrSerial
                && allocationMb > MODERATE_ALLOCATION_MB) {
            // Large heaps on many-core phones: keep one core free for the render thread.
            args.add("-XX:ConcGCThreads=" + Math.max(1, processors / 4));
        }
        if (javaVersion >= 9 && !userSet(user, "ClassUnloading")) {
            args.add("-XX:-ClassUnloadingWithConcurrentMark");
        }
        return args;
    }

    /**
     * Extra JVM arguments that shorten the pauses other threads cause on the render thread, rather than changing
     * the heap or the collector:
     * - <b>PerfDisableSharedMem</b>: the JVM otherwise memory-maps the hsperfdata file and faults it in on writes
     *   from every thread; on Android that file is on /data, so a fault can block a frame. The only cost is that
     *   attach-based profilers see no counters, which this launcher does not use.
     * Nothing here changes the heap size or the collector, and a user argument with the same option name wins.
     *
     * @param userArgs the user's Java arguments, which keep precedence
     * @return extra arguments, in the order they should be appended
     */
    public static List<String> getRenderThreadJvmArgs(List<String> userArgs) {
        List<String> args = new ArrayList<>();
        List<String> user = userArgs == null ? new ArrayList<String>() : userArgs;
        if (!userSet(user, "PerfDisableSharedMem")) {
            args.add("-XX:+PerfDisableSharedMem");
        }
        return args;
    }

    /** Minecraft's FPS slider maximum, which the game's video settings label "Unlimited". */
    public static final int MINECRAFT_UNLIMITED_FPS = 260;

    /**
     * Minecraft's own frame-rate limit for this launch. Minecraft writes 60 FPS whenever V-Sync is on, and its
     * slider caps at 260 ("Unlimited"). A saved limit below what the panel can show would leave the requested
     * refresh mode unused (a 120 limit on a 144/165 Hz screen), so with "Highest Refresh Rate" on and V-Sync off
     * the limit is raised to unlimited. Turning the setting off never changes what the game has saved.
     *
     * @param configuredLimit the value in options.txt (0/unknown is treated as the game default)
     * @param forceVsync      the launcher's Force V-Sync setting
     * @param panelHz         the refresh rate the launcher requested or measured, 0 when unknown
     * @param highestRefresh  the "Highest Refresh Rate" setting
     * @return the limit to write, or 0 when it should be left untouched
     */
    public static int frameRateLimit(int configuredLimit, boolean forceVsync, float panelHz, boolean highestRefresh) {
        if (forceVsync || !highestRefresh || panelHz < 60f) return 0;
        if (configuredLimit >= MINECRAFT_UNLIMITED_FPS) return 0;
        // Only raise when the panel can actually show more than the saved limit.
        return ((float) configuredLimit) < panelHz ? MINECRAFT_UNLIMITED_FPS : 0;
    }

    /**
     * The limit to restore when the setting that raised it is turned off again. The launcher only rewrites the
     * saved value when it raised it, and the original is remembered per game directory (see FpsLimitStore), so
     * turning the setting off gives the player's own limit back instead of leaving 260 behind.
     *
     * @param currentLimit   the value currently in options.txt
     * @param storedOriginal the value saved before the launcher raised it, or 0 when it never did
     * @return the limit to write, or 0 to leave the file alone
     */
    public static int restoredLimit(int currentLimit, int storedOriginal, boolean forceVsync, boolean highestRefresh) {
        if (highestRefresh || forceVsync || storedOriginal <= 0) return 0;
        if (currentLimit != MINECRAFT_UNLIMITED_FPS) return 0;
        return storedOriginal;
    }

    private static boolean userSet(List<String> args, String name) {
        for (String arg : args) {
            if (arg != null && arg.contains(name)) return true;
        }
        return false;
    }
}
