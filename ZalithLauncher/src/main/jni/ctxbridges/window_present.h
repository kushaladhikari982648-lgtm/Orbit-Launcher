#ifndef GURKHA_WINDOW_PRESENT_H
#define GURKHA_WINDOW_PRESENT_H

struct ANativeWindow;

/*
 * Native window geometry, shared by every GL bridge.
 *
 * The game renders at the size the launcher gave the surface (resolution ratio included); EGL then presents
 * that buffer, and the compositor scales it to the view. Setting the geometry from the size the *game* asked
 * for kept two sources of truth for the same value, so a resume or rotation could briefly create a surface
 * whose size disagreed with the viewport Minecraft was drawing with - a visibly stalled frame each time.
 * Reading the size back from the window keeps a single source of truth.
 *
 * Returns 0 when the geometry was accepted; -1 when the window is unusable, in which case the caller must not
 * create an EGL surface on it.
 */
int bridge_configure_window(struct ANativeWindow *window, int format);

#endif
