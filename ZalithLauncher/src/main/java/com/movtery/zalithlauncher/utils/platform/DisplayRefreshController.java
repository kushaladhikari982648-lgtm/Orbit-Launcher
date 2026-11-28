package com.movtery.zalithlauncher.utils.platform;

import android.app.Activity;
import android.content.Context;
import android.hardware.display.DisplayManager;
import android.os.Build;
import android.util.DisplayMetrics;
import android.view.Display;
import android.view.Window;
import android.view.WindowManager;

import com.movtery.zalithlauncher.feature.log.Logging;
import com.movtery.zalithlauncher.setting.AllSettings;

import java.util.ArrayList;
import java.util.List;

/**
 * Asks Android for the panel's fastest refresh rate for the game window (the "Highest Refresh Rate" video
 * setting). See {@link DisplayRefreshPolicy} for the choice of mode.
 * <p>
 * Phones that keep ordinary apps at 60 Hz only switch the panel when the app requests a faster mode through
 * the window, or opts the window out of the system frame-rate override. Both are attempted here, and every
 * step is optional and guarded: an unsupported device just keeps its default mode, nothing fails.
 */
public final class DisplayRefreshController {
    private static final String TAG = "DisplayRefresh";

    /** The rate the launcher asked for, or 0. Read by the GLFW stub so Minecraft sees the panel's rate. */
    private static volatile float requestedHz = 0f;
    /** Display the mode was requested on, so a resumed activity can re-apply it. */
    private static volatile int requestedDisplayId = Display.DEFAULT_DISPLAY;

    private DisplayRefreshController() {}

    public static boolean isEnabled() {
        return AllSettings.getForceHighestRefreshRate().getValue();
    }

    /** The panel rate requested by the launcher (0 when nothing was requested). */
    public static float getRequestedHz() {
        return requestedHz;
    }

    /** Measured rate of the display in its current mode, or 0 when unavailable. */
    public static float getCurrentHz(Context context) {
        Display display = getDisplay(context);
        return display == null ? 0f : display.getRefreshRate();
    }

    /**
     * Applies the setting to an activity's window. Safe to call repeatedly (onCreate, onResume, ...).
     *
     * @return the requested mode's rate, or 0 when the setting is off or no usable mode was found
     */
    public static float requestHighestMode(Activity activity) {
        if (activity == null) return 0f;
        Window window = activity.getWindow();
        if (window == null) return 0f;
        return requestHighestMode(window, activity);
    }

    /** Window-only variant, for code that has no activity (e.g. an SDL surface's host window). */
    public static float requestHighestMode(Window window, Context context) {
        if (window == null) return 0f;
        if (!isEnabled()) {
            clearMode(window);
            requestedHz = 0f;
            return 0f;
        }
        Display display = getDisplay(context);
        if (display == null) return 0f;

        Display.Mode best = null;
        List<DisplayRefreshPolicy.Mode> modes = readModes(display);
        DisplayRefreshPolicy.Mode chosen = DisplayRefreshPolicy.highestRefreshMode(
                modes, window.getAttributes().width, window.getAttributes().height);
        if (chosen != null && chosen.modeId >= 0) {
            for (Display.Mode mode : display.getSupportedModes()) {
                if (mode.getModeId() == chosen.modeId) {
                    best = mode;
                    break;
                }
            }
        }
        if (best == null) {
            // No mode list (SDK < 23 or a virtual display): still report the measured rate to the game.
            requestedHz = display.getRefreshRate();
            requestedDisplayId = display.getDisplayId();
            return requestedHz;
        }

        try {
            WindowManager.LayoutParams layoutParams = window.getAttributes();
            layoutParams.preferredDisplayModeId = best.getModeId();
            window.setAttributes(layoutParams);
        } catch (Throwable t) {
            Logging.w(TAG, "Could not request the display mode " + best.getModeId() + ": " + t);
        }
        requestedHz = best.getRefreshRate();
        requestedDisplayId = display.getDisplayId();
        Logging.i(TAG, "Refresh rate request: " + best.getRefreshRate() + " Hz (mode " + best.getModeId()
                + "), measured " + display.getRefreshRate() + " Hz");
        return requestedHz;
    }

    /**
     * Tells the platform which frame rate the game surface intends to run at (Android 11+). Vendor frame-rate
     * controllers use this hint (together with the display mode) to keep the panel out of its 60 Hz app cap.
     * Harmless when unsupported.
     */
    public static void applySurfaceFrameRate(android.view.Surface surface) {
        if (surface == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.R || !isEnabled()) return;
        float hz = requestedHz;
        if (hz < DisplayRefreshPolicy.MIN_REFRESH_HZ) return;
        try {
            surface.setFrameRate(hz, android.view.Surface.FRAME_RATE_COMPATIBILITY_DEFAULT);
        } catch (Throwable t) {
            Logging.w(TAG, "Could not hint the surface frame rate: " + t);
        }
    }

    /** Drops a previously requested mode (the setting was turned off). */
    public static void clearMode(Window window) {
        if (window == null) return;
        try {
            WindowManager.LayoutParams layoutParams = window.getAttributes();
            if (layoutParams.preferredDisplayModeId != 0) {
                layoutParams.preferredDisplayModeId = 0;
                window.setAttributes(layoutParams);
            }
        } catch (Throwable ignored) {
        }
    }

    /**
     * Re-applies the setting after the game window regained focus. Some devices reset the requested mode when
     * the activity is backgrounded, which is exactly when the panel drops back to 60 Hz.
     */
    public static void reapply(Activity activity) {
        if (activity == null) return;
        if (!isEnabled()) {
            clearMode(activity.getWindow());
            requestedHz = 0f;
            return;
        }
        try {
            requestHighestMode(activity);
        } catch (Throwable t) {
            Logging.w(TAG, "Could not re-apply the refresh rate: " + t);
        }
    }

    /** The rate Minecraft should see as the monitor's refresh rate, see DisplayRefreshPolicy. */
    public static float reportedHz(float measuredHz) {
        return DisplayRefreshPolicy.reportedRefreshRate(measuredHz, requestedHz, isEnabled());
    }

    /** The display currently used by the game, preferring the one a mode was requested on. */
    private static Display getDisplay(Context context) {
        if (context == null) return null;
        DisplayManager displayManager = (DisplayManager) context.getSystemService(Context.DISPLAY_SERVICE);
        if (displayManager == null) return null;
        Display display = null;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            for (Display candidate : displayManager.getDisplays()) {
                if (candidate.getDisplayId() == requestedDisplayId) {
                    display = candidate;
                    break;
                }
            }
        }
        if (display == null) display = displayManager.getDisplay(Display.DEFAULT_DISPLAY);
        return display;
    }

    /** Reads the supported modes in a form the pure policy understands. Empty on old platforms. */
    public static List<DisplayRefreshPolicy.Mode> readModes(Display display) {
        List<DisplayRefreshPolicy.Mode> modes = new ArrayList<>();
        if (display == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return modes;
        try {
            for (Display.Mode mode : display.getSupportedModes()) {
                modes.add(new DisplayRefreshPolicy.Mode(mode.getModeId(), mode.getRefreshRate(),
                        mode.getPhysicalWidth(), mode.getPhysicalHeight()));
            }
        } catch (Throwable t) {
            Logging.w(TAG, "Could not read the display modes: " + t);
        }
        return modes;
    }

    /** True when the panel offers a faster mode than the one it is currently running. */
    public static boolean panelHasFasterMode(Context context) {
        Display display = getDisplay(context);
        if (display == null) return false;
        return DisplayRefreshPolicy.unlocksFasterMode(readModes(display), display.getRefreshRate());
    }

    /** The fastest rate the panel reports, 0 when unknown. */
    public static float panelMaxHz(Context context) {
        Display display = getDisplay(context);
        if (display == null) return 0f;
        DisplayMetrics metrics = new DisplayMetrics();
        DisplayRefreshPolicy.Mode mode = DisplayRefreshPolicy.highestRefreshMode(
                readModes(display), metrics.widthPixels, metrics.heightPixels);
        if (mode != null) return mode.refreshRate;
        return display.getRefreshRate();
    }
}
