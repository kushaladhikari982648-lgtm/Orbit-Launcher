#include "window_present.h"

#include <android/native_window.h>
#include <stddef.h>
#include <stdbool.h>

/* The WINDOW_FORMAT_* value for an opaque 32-bit surface; passed by the GL bridges, kept here so this file
 * needs no <system/window.h> (and compiles in the host tests, where only ANativeWindow is stubbed). */
#define BRIDGE_WINDOW_FORMAT_RGBX_8888 1

int bridge_configure_window(struct ANativeWindow *window, int format) {
    if (window == NULL) return -1;
    if (format <= 0) format = BRIDGE_WINDOW_FORMAT_RGBX_8888;
    /* The buffer must match the size the game renders at, which is the size the launcher gave the surface
     * (SurfaceHolder.setFixedSize on the SurfaceView path, setDefaultBufferSize on the TextureView one).
     * Reading it back from the window, instead of from the size the game asked for (a plain int written by the
     * UI thread and read here on the render thread), removes a class of "surface and viewport disagree" frames
     * after a resume or a rotation. When the window reports no size yet its own geometry is kept. */
    int width = ANativeWindow_getWidth(window);
    int height = ANativeWindow_getHeight(window);
    if (width <= 0 || height <= 0) return 0; /* the surface reports no size yet: keep its geometry */
    if (ANativeWindow_setBuffersGeometry(window, width, height, format) != 0) {
        return -1;
    }
    return 0;
}
