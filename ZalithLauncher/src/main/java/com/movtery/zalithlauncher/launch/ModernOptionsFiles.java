package com.movtery.zalithlauncher.launch;

import com.movtery.zalithlauncher.feature.MCOptions;
import com.movtery.zalithlauncher.feature.log.Logging;
import net.kdt.pojavlaunch.Tools;

import java.io.File;

/**
 * File and launcher-state side of {@link ModernOptionsRepair}, kept apart so the repair rules themselves compile
 * and run on a plain JVM (they are unit tested that way in CompatibilityChecks).
 */
public final class ModernOptionsFiles {
    private ModernOptionsFiles() {}

    /**
     * Applies {@link ModernOptionsRepair#repair} to a game directory's options.txt.
     *
     * @param gameDir    the version's game directory (may be null)
     * @param forceVsync the launcher's Force V-Sync setting; when on, the game's own limit is kept
     * @return the repaired content, or null when the file does not exist or cannot be read
     */
    public static String repairGameDir(File gameDir, boolean forceVsync) {
        if (gameDir == null) return null;
        File options = new File(gameDir, "options.txt");
        if (!options.isFile()) return null;
        try {
            String content = Tools.read(options.getAbsolutePath());
            String repaired = ModernOptionsRepair.repair(content, !forceVsync);
            if (!repaired.equals(content)) {
                Tools.write(options.getAbsolutePath(), repaired);
                // The running launcher keeps its own copy of options.txt; without this the game would start
                // with the limit it was about to be given, not the repaired one.
                try {
                    if (MCOptions.INSTANCE.isInitialized()) {
                        MCOptions.INSTANCE.set(ModernOptionsRepair.MAX_FPS_KEY,
                                String.valueOf(ModernOptionsRepair.parseLimit(repaired)));
                    }
                } catch (Throwable ignored) {
                }
                Logging.i("ModernOptions", "Frame limit in " + options.getName() + " set to " +
                        ModernOptionsRepair.parseLimit(repaired) + " (was " +
                        ModernOptionsRepair.parseLimit(content) + ")");
            }
            return repaired;
        } catch (Throwable t) {
            return null;
        }
    }
}
