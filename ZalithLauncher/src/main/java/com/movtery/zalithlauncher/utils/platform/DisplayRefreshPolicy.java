package com.movtery.zalithlauncher.utils.platform;

import java.util.Collection;
import java.util.List;

/**
 * Pure policy for the "Highest Refresh Rate" video setting, independently testable without Android.
 * <p>
 * Some phones keep the panel at 60 Hz for ordinary apps and only switch to 90/120/144/165 Hz for games
 * that ask for it, so Minecraft runs at 60 FPS on a 120 Hz screen even though its FPS limit is uncapped and
 * V-Sync is off. The setting makes the launcher ask the window for the fastest mode the panel reports.
 * <p>
 * The mode is chosen from the values Android reports, never from a hard-coded "120": entry-level panels
 * (90 Hz) and high-end panels (165 Hz and above) both get their own maximum.
 */
public final class DisplayRefreshPolicy {
    private DisplayRefreshPolicy() {}

    /** Below this a mode is a bogus/duplicate report (e.g. 0 Hz while the display sleeps). */
    public static final int MIN_REFRESH_HZ = 30;

    /**
     * A display mode as reported by {@code Display.Mode}. {@code modeId} is -1 when the platform does not
     * expose modes (before Android 6.0, or on some virtual displays).
     */
    public static final class Mode {
        public final int modeId;
        public final float refreshRate;
        public final int physicalWidth;
        public final int physicalHeight;

        public Mode(int modeId, float refreshRate, int physicalWidth, int physicalHeight) {
            this.modeId = modeId;
            this.refreshRate = refreshRate;
            this.physicalWidth = physicalWidth;
            this.physicalHeight = physicalHeight;
        }

        @Override
        public String toString() {
            return "Mode{" + modeId + ", " + refreshRate + " Hz, " + physicalWidth + "x" + physicalHeight + "}";
        }
    }

    /**
     * Picks the fastest usable mode. Modes with the wrong physical geometry are ignored (some devices list a
     * 4K out-of-process "presentation" mode or a scaled virtual mode, which would cost a lot of fill rate
     * without any benefit). If every mode has a different geometry than the window, geometry is ignored rather
     * than failing: some drivers report the panel in the opposite orientation.
     *
     * @return the fastest mode, or null when the list holds no usable mode
     */
    public static Mode highestRefreshMode(List<Mode> modes, int windowWidth, int windowHeight) {
        // Prefer the modes that match the window: a faster mode with another geometry is a presentation or
        // scaled mode, which costs fill rate and often cannot be applied to this window at all.
        Mode best = fastest(modes, true, windowWidth, windowHeight);
        if (best != null) return best;
        // No mode matches (some drivers report the panel in the opposite orientation): use the fastest one.
        return fastest(modes, false, windowWidth, windowHeight);
    }

    /** The fastest usable mode, optionally restricted to the modes that match the window geometry. */
    private static Mode fastest(List<Mode> modes, boolean requireMatchingGeometry, int width, int height) {
        if (modes == null || modes.isEmpty()) return null;
        Mode best = null;
        for (Mode mode : modes) {
            if (mode == null || !(mode.refreshRate >= MIN_REFRESH_HZ)) continue;
            if (requireMatchingGeometry && !sameGeometry(mode, width, height)) continue;
            if (best == null || mode.refreshRate > best.refreshRate) best = mode;
        }
        return best;
    }

    /**
     * Same as {@link #highestRefreshMode(List, int, int)} but only considers modes whose geometry matches the
     * window (either orientation). Returns null when no matching mode exists.
     */
    public static Mode matchingMode(List<Mode> modes, int windowWidth, int windowHeight) {
        if (modes == null || windowWidth <= 0 || windowHeight <= 0) return null;
        Mode best = null;
        for (Mode mode : modes) {
            if (mode == null || !(mode.refreshRate >= MIN_REFRESH_HZ)) continue;
            if (!sameGeometry(mode, windowWidth, windowHeight)) continue;
            if (best == null || mode.refreshRate > best.refreshRate) best = mode;
        }
        return best;
    }

    /** Accepts both orientations, since the panel and the activity can disagree during a rotation. */
    public static boolean sameGeometry(Mode mode, int width, int height) {
        if (mode.physicalWidth <= 0 || mode.physicalHeight <= 0 || width <= 0 || height <= 0) return true;
        return (mode.physicalWidth == width && mode.physicalHeight == height)
                || (mode.physicalWidth == height && mode.physicalHeight == width);
    }

    /**
     * The rate to report to the game through the GLFW stub (what Minecraft sees as the monitor's refresh rate).
     * Returns the measured display rate when it is usable, so a 165 Hz panel is reported as 165 Hz and not 60.
     *
     * @param measuredHz {@code Display.getRefreshRate()} of the running mode
     * @param requestedHz the rate of the mode the launcher asked for, or 0 when it asked for nothing
     * @param forceHighest whether the setting is on
     */
    public static float reportedRefreshRate(float measuredHz, float requestedHz, boolean forceHighest) {
        float measured = measuredHz >= MIN_REFRESH_HZ ? measuredHz : 0f;
        float requested = requestedHz >= MIN_REFRESH_HZ ? requestedHz : 0f;
        if (forceHighest) return Math.max(measured, requested) > 0f ? Math.max(measured, requested) : 60f;
        return measured > 0f ? measured : (requested > 0f ? requested : 60f);
    }

    /**
     * True when the modes show a faster rate than the one currently measured, i.e. asking for the highest mode
     * is what unlocks more frames. Used to log an accurate, non-promising message.
     */
    public static boolean unlocksFasterMode(Collection<Mode> modes, float currentHz) {
        if (modes == null || modes.isEmpty()) return false;
        for (Mode mode : modes) {
            if (mode != null && mode.refreshRate >= MIN_REFRESH_HZ && mode.refreshRate > currentHz + 0.5f) return true;
        }
        return false;
    }
}
