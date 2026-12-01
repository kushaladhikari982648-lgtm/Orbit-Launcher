import com.movtery.zalithlauncher.launch.FpsLimitStore;
import com.movtery.zalithlauncher.launch.PerformanceProfile;
import com.movtery.zalithlauncher.utils.platform.DisplayRefreshPolicy;

import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** Runs without Android: the refresh-mode choice, the FPS limit rule and the JVM policy for both ends. */
public final class PerformanceProfileTest {
    private static void check(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }

    private static DisplayRefreshPolicy.Mode mode(int id, float hz, int w, int h) {
        return new DisplayRefreshPolicy.Mode(id, hz, w, h);
    }

    private static boolean has(List<String> args, String flag) {
        return args.contains(flag);
    }

    private static boolean noPrefix(List<String> args, String prefix) {
        for (String arg : args) if (arg.startsWith(prefix)) return false;
        return true;
    }

    public static void main(String[] args) throws Exception {
        refreshModes();
        fpsLimit();
        jvmPolicy();
        renderThreadArgs();
        fpsLimitStore();
        System.out.println("PASS: refresh modes, FPS limit, JVM profile for entry-level and high-end devices");
    }

    private static void refreshModes() {
        List<DisplayRefreshPolicy.Mode> modes = Arrays.asList(
                mode(0, 60f, 1080, 2400),
                mode(1, 90f, 1080, 2400),
                mode(2, 120f, 1080, 2400));
        DisplayRefreshPolicy.Mode best = DisplayRefreshPolicy.highestRefreshMode(modes, 1080, 2400);
        check(best != null && best.modeId == 2 && best.refreshRate == 120f, "120 Hz panel");

        List<DisplayRefreshPolicy.Mode> highEnd = Arrays.asList(
                mode(0, 60f, 1440, 3200), mode(1, 120f, 1440, 3200), mode(2, 165f, 1440, 3200));
        check(DisplayRefreshPolicy.highestRefreshMode(highEnd, 1440, 3200).refreshRate == 165f, "165 Hz panel");

        List<DisplayRefreshPolicy.Mode> entry = Collections.singletonList(mode(0, 90f, 720, 1600));
        check(DisplayRefreshPolicy.highestRefreshMode(entry, 720, 1600).refreshRate == 90f, "90 Hz entry panel");

        // A bogus 0 Hz report while the display sleeps must never win.
        List<DisplayRefreshPolicy.Mode> dirty = Arrays.asList(mode(0, 0f, 1080, 2400), mode(1, 60f, 1080, 2400));
        check(DisplayRefreshPolicy.highestRefreshMode(dirty, 1080, 2400).refreshRate == 60f, "ignore 0 Hz");

        // A mode for another geometry (a scaled or presentation mode) is ignored when a matching one exists.
        List<DisplayRefreshPolicy.Mode> mixed = Arrays.asList(
                mode(0, 60f, 1080, 2400),
                mode(1, 3840, 2160, 3840),
                mode(2, 120f, 1080, 2400));
        DisplayRefreshPolicy.Mode chosen = DisplayRefreshPolicy.highestRefreshMode(mixed, 1080, 2400);
        check(chosen.modeId == 2, "geometry-specific mode wins over a 4K out-of-process one");

        // Rotation: the panel reports the other orientation.
        check(DisplayRefreshPolicy.highestRefreshMode(highEnd, 3200, 1440).refreshRate == 165f, "rotated window");

        check(DisplayRefreshPolicy.highestRefreshMode(new ArrayList<>(), 1080, 2400) == null, "no modes");
        check(DisplayRefreshPolicy.highestRefreshMode(null, 1080, 2400) == null, "null modes");
        check(DisplayRefreshPolicy.matchingMode(new ArrayList<>(), 1080, 2400) == null, "matching none");

        // What the game is told: the measured 60 Hz stays 60 Hz unless a faster mode was requested.
        check(DisplayRefreshPolicy.reportedRefreshRate(60f, 0f, false) == 60f, "measured rate without the setting");
        check(DisplayRefreshPolicy.reportedRefreshRate(60f, 144f, true) == 144f, "requested mode wins");
        check(DisplayRefreshPolicy.reportedRefreshRate(120f, 120f, true) == 120f, "already at max");
        check(DisplayRefreshPolicy.reportedRefreshRate(0f, 0f, false) == 60f, "unknown rate falls back to 60");
        check(DisplayRefreshPolicy.unlocksFasterMode(highEnd, 60f), "faster mode available");
        check(!DisplayRefreshPolicy.unlocksFasterMode(highEnd, 165f), "already at the panel maximum");
    }

    private static void fpsLimit() {
        int unlimited = PerformanceProfile.MINECRAFT_UNLIMITED_FPS;
        check(PerformanceProfile.frameRateLimit(120, false, 165f, true) == unlimited, "120 cap on a 165 Hz panel");
        check(PerformanceProfile.frameRateLimit(60, false, 90f, true) == unlimited, "60 cap on a 90 Hz panel");
        check(PerformanceProfile.frameRateLimit(260, false, 165f, true) == 0, "already unlimited");
        check(PerformanceProfile.frameRateLimit(144, false, 144f, true) == 0, "limit equals the panel rate");
        check(PerformanceProfile.frameRateLimit(120, true, 165f, true) == 0, "V-Sync keeps the game's own value");
        check(PerformanceProfile.frameRateLimit(120, false, 165f, false) == 0, "setting off changes nothing");
        check(PerformanceProfile.frameRateLimit(120, false, 60f, true) == 0, "60 Hz panel needs no change");
        check(PerformanceProfile.frameRateLimit(120, false, 0f, true) == 0, "unknown panel rate");

        check(PerformanceProfile.restoredLimit(unlimited, 120, false, false) == 120, "restore the player's limit");
        check(PerformanceProfile.restoredLimit(unlimited, 0, false, false) == 0, "nothing recorded");
        check(PerformanceProfile.restoredLimit(200, 120, false, false) == 0, "player changed it afterwards");
        check(PerformanceProfile.restoredLimit(unlimited, 120, false, true) == 0, "setting still on");
        check(PerformanceProfile.restoredLimit(unlimited, 120, true, false) == 0, "V-Sync on: leave it alone");
    }

    private static void renderThreadArgs() {
        // The shared memory perf file is what the two flags below avoid; a user's own value always wins.
        check(has(PerformanceProfile.getRenderThreadJvmArgs(new ArrayList<String>()), "-XX:+PerfDisableSharedMem"),
                "perf shared memory disabled by default");
        check(!has(PerformanceProfile.getRenderThreadJvmArgs(Arrays.asList("-XX:-PerfDisableSharedMem")),
                "-XX:+PerfDisableSharedMem"), "user argument wins");
    }

    private static void jvmPolicy() {
        List<String> none = Collections.emptyList();

        // Entry-level: 2 GB phone, 4 cores, 1 GB (or less) heap, low-end mode.
        List<String> entry = PerformanceProfile.getJvmArgs(25, 1024, 4, true, none);
        check(has(entry, "-XX:+UseSerialGC"), "4-core low-end device uses Serial GC");
        check(!has(entry, "-XX:+UseParallelGC"), "no competing collector");
        check(!entry.contains("-XX:MaxGCPauseMillis=40"), "Serial does not read the pause target");
        check(has(entry, "-XX:GCTimeRatio=12"), "Serial gets a growth ratio instead");
        check(has(entry, "-XX:-ClassUnloadingWithConcurrentMark"), "no pointless class unloading");
        check(has(entry, "-XX:+UseSerialGC") == true, "one collector only");

        // A 2 GB heap on 8 cores: Parallel, but no collector-thread cap (the heap is below the moderate band).
        List<String> small = PerformanceProfile.getJvmArgs(25, 2048, 8, false, none);
        check(has(small, "-XX:+UseParallelGC"), "2 GB heap uses Parallel GC");
        check(has(small, "-XX:GCTimeRatio=12"), "growth ratio for Parallel");
        check(!has(small, "-XX:+UseSerialGC"), "not Serial on 8 cores");
        check(!has(small, "-XX:MaxGCPauseMillis=40"), "Parallel ignores the pause target");
        check(noPrefix(small, "-XX:ParallelGCThreads="), "small heap needs no thread cap");

        // 3 GB on 8 cores: G1 with a pause target and half the cores collecting.
        List<String> moderate = PerformanceProfile.getJvmArgs(25, 3072, 8, false, none);
        check(!has(moderate, "-XX:+UseParallelGC") && !has(moderate, "-XX:+UseSerialGC"), "G1 above 2 GB");
        check(moderate.contains("-XX:MaxGCPauseMillis=40"), "G1 pause target");
        check(moderate.contains("-XX:ParallelGCThreads=4"), "half the cores collect");
        check(!has(moderate, "-XX:GCTimeRatio=12"), "G1 uses its own time ratio");
        check(!has(moderate, "-XX:+UseTransparentHugePages"), "no huge pages: JREUtils purges them");

        // High-end: 12 GB phone, 16 cores, 8 GB heap: G1 stays, concurrent collector threads are capped.
        List<String> highEnd = PerformanceProfile.getJvmArgs(25, 8192, 16, false, none);
        check(!has(highEnd, "-XX:+UseParallelGC") && !has(highEnd, "-XX:+UseSerialGC"), "G1 stays on flagships");
        check(highEnd.contains("-XX:MaxGCPauseMillis=40"), "G1 pause target");
        check(noPrefix(highEnd, "-XX:ParallelGCThreads="), "large heaps are not capped there");
        check(highEnd.contains("-XX:ConcGCThreads=4"), "a quarter of the cores collect concurrently");

        // Java 8: the pause target is not a G1 default there, so the collector is chosen explicitly.
        List<String> java8 = PerformanceProfile.getJvmArgs(8, 4096, 8, false, none);
        check(has(java8, "-XX:+UseParallelGC"), "Java 8 with a small heap stays off CMS");
        check(!has(java8, "-XX:-ClassUnloadingWithConcurrentMark"), "Java 9+ only option");

        // The user's own collector always wins.
        List<String> userG1 = PerformanceProfile.getJvmArgs(25, 1024, 4, true,
                Arrays.asList("-XX:+UseG1GC"));
        check(!has(userG1, "-XX:+UseSerialGC") && !has(userG1, "-XX:+UseParallelGC"), "user collector respected");
        List<String> userPause = PerformanceProfile.getJvmArgs(25, 8192, 16, false,
                Arrays.asList("-XX:MaxGCPauseMillis=90"));
        check(!userPause.contains("-XX:MaxGCPauseMillis=40"), "user pause target respected");
        List<String> userUnloading = PerformanceProfile.getJvmArgs(25, 1024, 4, true,
                Arrays.asList("-XX:+ClassUnloadingWithConcurrentMark"));
        check(!has(userUnloading, "-XX:-ClassUnloadingWithConcurrentMark"), "user unloading choice respected");

        // No flags at all when there is no heap to reason about.
        check(PerformanceProfile.getJvmArgs(25, 0, 8, false, none).isEmpty(), "no allocation, no policy");
        // A 3 GB flagship allocation is not treated as entry-level.
        List<String> three = PerformanceProfile.getJvmArgs(25, 3072, 8, false, none);
        check(!has(three, "-XX:+UseSerialGC"), "3 GB allocation is not entry-level");
    }

    private static void fpsLimitStore() throws Exception {
        File dir = Files.createTempDirectory("fps-limit").toFile();
        try {
            check(FpsLimitStore.load(dir) == 0, "nothing recorded yet");
            FpsLimitStore.save(dir, 120);
            check(FpsLimitStore.load(dir) == 120, "recorded the original");
            FpsLimitStore.save(dir, 90);
            check(FpsLimitStore.load(dir) == 120, "never overwrite the first record");
            FpsLimitStore.clear(dir);
            check(FpsLimitStore.load(dir) == 0, "cleared after restore");
            FpsLimitStore.save(new File(dir, "missing"), 120);
            check(FpsLimitStore.load(new File(dir, "missing")) == 0, "missing directory is not fatal");
            Files.write(new File(dir, FpsLimitStore.FILE_NAME).toPath(), "garbage".getBytes());
            check(FpsLimitStore.load(dir) == 0, "unreadable record is ignored");
        } finally {
            for (File file : dir.listFiles()) file.delete();
            dir.delete();
        }
    }
}
