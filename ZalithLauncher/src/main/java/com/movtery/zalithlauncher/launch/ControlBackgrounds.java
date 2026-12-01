package com.movtery.zalithlauncher.launch;

import com.movtery.zalithlauncher.utils.path.PathManager;
import com.movtery.zalithlauncher.utils.file.FileTools;

import java.io.File;

/**
 * Keeps the background images players pick for custom controls together with the layouts, so a control keeps its
 * image when a layout is copied, exported or moved between launches.
 * <p>
 * Images live in {@code controlmap/images/} (sibling of the {@code .json} layouts), are copied from the picked
 * document into a file named after the layout file so two layouts cannot overwrite each other's picture, and the
 * controls store that absolute path in their {@code bgImage} field.
 */
public final class ControlBackgrounds {
    /** Directory name inside {@link PathManager#DIR_CTRLMAP_PATH}. */
    public static final String DIRECTORY_NAME = "images";

    private ControlBackgrounds() {}

    /** The image directory, next to the layouts. Not created here; callers create it before writing. */
    public static File directory() {
        return new File(PathManager.DIR_CTRLMAP_PATH, DIRECTORY_NAME);
    }

    /**
     * The file a picked image is copied to.
     *
     * @param layoutName the layout file name without its extension ("default", "my layout"); null-safe
     * @param index      a number unique within the layout, so replacing one image never overwrites another
     * @param extension  file extension without the dot, or null for {@code .img}
     */
    public static File targetFile(String layoutName, int index, String extension) {
        String base = layoutName == null || layoutName.isEmpty() ? "control" : layoutName;
        // The layout name is used as a file name: keep it stable with the same sanitizer the file manager uses.
        base = FileTools.ensureValidFilename(base);
        String ext = extension == null || extension.isEmpty() ? "img" : extension.toLowerCase(java.util.Locale.ROOT);
        return new File(directory(), base + "-bg" + Math.max(0, index) + "." + ext);
    }
}
