package com.movtery.zalithlauncher.launch;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

/**
 * Remembers the FPS limit a game directory had before the launcher raised it for the "Highest Refresh Rate"
 * setting, so that turning the setting off restores the player's own value. Plain files, no Android APIs, so it
 * is testable and usable from the launch path.
 */
public final class FpsLimitStore {
    /** Lives in the game directory, so every version keeps its own original value. */
    public static final String FILE_NAME = ".orbit-fps-limit";

    private FpsLimitStore() {}

    /** The remembered limit, or 0 when the launcher never raised it here. */
    public static int load(File gameDir) {
        if (gameDir == null) return 0;
        File file = new File(gameDir, FILE_NAME);
        if (!file.isFile()) return 0;
        try {
            String text = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8).trim();
            int value = Integer.parseInt(text);
            return value > 0 ? value : 0;
        } catch (IOException | NumberFormatException e) {
            return 0;
        }
    }

    /** Stores the value the game had before it was raised. Never overwrites an existing record. */
    public static void save(File gameDir, int originalLimit) {
        if (gameDir == null || originalLimit <= 0 || load(gameDir) > 0) return;
        try {
            if (gameDir.isDirectory()) {
                Files.write(new File(gameDir, FILE_NAME).toPath(),
                        String.valueOf(originalLimit).getBytes(StandardCharsets.UTF_8));
            }
        } catch (IOException ignored) {
            // Losing the record only means the raised value stays; the game's own slider still works.
        }
    }

    /** Forgets the record after the original value was restored. */
    public static void clear(File gameDir) {
        if (gameDir == null) return;
        File file = new File(gameDir, FILE_NAME);
        if (file.isFile() && !file.delete()) {
            // Not fatal: the next launch retries the restore.
        }
    }
}
