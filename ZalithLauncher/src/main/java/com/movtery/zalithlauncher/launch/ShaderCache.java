package com.movtery.zalithlauncher.launch;

import com.movtery.zalithlauncher.utils.path.PathManager;

import java.io.File;

/**
 * Location of the on-disk shader caches (Mesa/zink GLSL + shader cache).
 * <p>
 * They deliberately do not live in {@link PathManager#DIR_CACHE}: that directory is emptied by
 * {@code CleanUpCache}, and a wiped shader cache means recompiling every pipeline on the next launch — the
 * multi-second stutter on the first movement or chunk load. This directory is only removed by the player, via
 * the same cleanup action, through {@code CleanUpCache}'s explicit entry (see {@link #cacheDirectories()}).
 * <p>
 * Pure path policy so it can be unit tested without an Android device.
 */
public final class ShaderCache {
    /** Directory name inside the launcher's game home, next to {@code controlmap} and {@code launcher_log}. */
    public static final String DIRECTORY_NAME = "shader_cache";

    private ShaderCache() {}

    /** The directory the renderer should use. Created on demand by the caller. */
    public static File directory() {
        return new File(PathManager.DIR_GAME_HOME, DIRECTORY_NAME);
    }

    /** The directories a manual "clean up cache" action may delete, newest first. */
    public static File[] cacheDirectories() {
        return new File[]{directory()};
    }
}
