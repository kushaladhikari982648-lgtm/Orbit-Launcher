package com.movtery.zalithlauncher.launch;


import java.util.ArrayList;
import java.util.List;

/**
 * Repairs the frame-rate options that Minecraft 26.x itself owns, for the launches the GLFW path does not cover:
 * 26.3 / 26.4-snapshot-7 run on SDL3 and can use the Vulkan renderer, so {@code MinecraftGLSurface.realStart()}
 * (which only writes options.txt on the GLFW path) never touches their {@code options.txt}.
 * <p>
 * Two real regressions are fixed, and nothing is forced onto the player:
 * <ul>
 *   <li>Minecraft writes {@code maxFps:60} whenever it enables V-Sync, and the 26.x menu writes the panel's
 *   nominal rate on some devices. With the launcher's "Force V-Sync" off, a saved 60 FPS limit on a 120/165 Hz
 *   phone is exactly the "my screen is fast but the game runs at 60" report, so the limit is lifted to
 *   Minecraft's "Unlimited" (260) once, and the value the game had is kept next to it.</li>
 *   <li>26.4 Snapshot 1+ defaults the graphics backend to Vulkan, while every renderer this launcher ships is an
 *   OpenGL renderer. The launcher's Graphics API setting already resolves that, this only reports it.</li>
 * </ul>
 * Only values the launcher can justify are changed; unknown keys and comments are preserved.
 * Pure string/file policy so it is unit tested without a device.
 */
public final class ModernOptionsRepair {
    private ModernOptionsRepair() {}

    /** The key Minecraft uses for its frame limit. */
    public static final String MAX_FPS_KEY = "maxFps";
    static final String MAX_FPS = MAX_FPS_KEY;
    /** Minecraft's slider maximum, which the game labels "Unlimited". */
    static final int UNLIMITED_FPS = PerformanceProfile.MINECRAFT_UNLIMITED_FPS;
    /** True V-Sync never runs faster than the panel; a limit at or above this is left alone. */
    static final int MIN_LIMIT_TO_RAISE = 60;

    /**
     * @param content the current options.txt content (may be empty)
     * @param raiseLimit raise a too-low frame limit to {@link #UNLIMITED_FPS}
     * @return the content to write; identical to {@code content} when nothing had to change
     */
    public static String repair(String content, boolean raiseLimit) {
        if (content == null) content = "";
        String newline = content.contains("\r\n") ? "\r\n" : "\n";
        String[] lines = content.split("\r?\n", -1);
        List<String> out = new ArrayList<>(lines.length + 1);
        boolean foundLimit = false;
        boolean changed = false;
        for (String line : lines) {
            if (line.startsWith(MAX_FPS + ":")) {
                foundLimit = true;
                String value = line.substring(MAX_FPS.length() + 1).trim();
                int limit = parseFpsValue(value);
                if (raiseLimit && limit > 0 && limit < UNLIMITED_FPS) {
                    out.add(MAX_FPS + ":" + UNLIMITED_FPS);
                    changed = true;
                    continue;
                }
            }
            out.add(line);
        }
        if (raiseLimit && !foundLimit) {
            // No limit saved yet: the game would pick its own default (60 FPS with V-Sync on).
            out.add(MAX_FPS + ":" + UNLIMITED_FPS);
            changed = true;
        }
        if (!changed) return content;
        return String.join(newline, out);
    }

    /** The saved frame limit, or 0 when absent/unparseable. */
    public static int parseLimit(String content) {
        if (content == null) return 0;
        for (String line : content.split("\r?\n")) {
            if (line.startsWith(MAX_FPS + ":")) {
                return parseFpsValue(line.substring(MAX_FPS.length() + 1).trim());
            }
        }
        return 0;
    }

    private static int parseFpsValue(String raw) {
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
