# Frame stability round (no release)

**No APK was released in this round.** versionCode stays 100107 / 1.0.3, `dist/` and the GitHub release were not
touched. Everything below is source + tests only.

## What was actually wrong (source-checked)

### 1. Two sources of truth for the native buffer size — every GL bridge
`ctxbridges/gl_bridge.c:replace_surface()`, `ctxbridges/osm_bridge.c:osm_swap_surfaces()` and
`egl_bridge.c:pojavInit()` sized the BufferQueue from `pojav_environ->savedWidth/savedHeight`. That field is a
plain `int` pair written by the **UI thread** (`input_bridge_v3.c:critical_send_screen_size`) and read on the
**render thread**, and it can lag the surface the launcher actually created (`SurfaceHolder.setFixedSize` /
`SurfaceTexture.setDefaultBufferSize` in `MinecraftGLSurface.refreshSize()`). A surface whose buffer geometry
disagrees with the viewport Minecraft draws with stalls `eglSwapBuffers` for a whole vsync - exactly the
"180 FPS idle, 60-80 the moment I move" shape, because a still frame issues no swap for long stretches.

Fixed by one helper, `ctxbridges/window_present.c:bridge_configure_window()`: read the size back from the
`ANativeWindow` itself and use that, fail closed when the window rejects the geometry, and keep the surface's
own geometry when it reports no size yet. All three bridges now go through it (155 lines of duplicate
`setBuffersGeometry` logic removed).

### 2. Shader cache wiped once per launch (zink / desktop-GL renderers)
`MESA_GLSL_CACHE_DIR` pointed at `PathManager.DIR_CACHE` (the app `cacheDir`) and `CleanUpCache.start()` deletes
every child of that directory. Every "clean cache" therefore cost a full shader recompile on the next launch:
multi-second hitches on the first movement, chunk load or dimension change.

- New `launch/ShaderCache.java` puts the cache in `<game home>/shader_cache`, next to `controlmap` and
  `launcher_log`, and exposes it so `CleanUpCache` can still purge it **on request**.
- `JREUtils.setRendererEnv()` now also sets `MESA_SHADER_CACHE_DIR`, `MESA_SHADER_CACHE_MAX_SIZE=256M`,
  `MESA_GLSL_CACHE_DISABLE=false`, `MESA_SHADER_CACHE_DISABLE=false`.
- `MESA_GLTHREAD` was deliberately **not** enabled: Mesa's thread offloading is not supported on top of zink and
  would add, not remove, stalls.

### 3. The launcher's own per-frame work
- `Gamepad` constructed a `Choreographer.FrameCallback` that re-posted itself forever, once any gamepad had been
  seen in the session. It now runs only while the right stick is actually steering the cursor
  (`setMouseSteeringActive`), removes the callback when the stick returns to its deadzone, and never starts from
  the constructor.
- `ControlInterface.injectLayoutParamBehavior()` rebuilt the control's `GradientDrawable` and re-applied X/Y on
  **every** layout pass, including the ones caused by dragging during editing. It now only does that when the
  size actually changed. `setBackground()` also reuses the existing drawable instead of allocating one per call.
- `ControlJoystick`'s `setBackground()` now uses the shared stroke-width conversion (`strokeWidthPx()`), so the
  joystick's border no longer ignores the layout scale that buttons honour.

### 4. GLFW stub (Minecraft 26.1 / 26.2, and any VulkanMod launch)
These versions run LWJGL 3.4.1 against the launcher's GLFW stub, and the stub disagreed with GLFW 3.4 in ways
that hurt frames and stability:

- `glfwWaitEventsTimeout()` - which 26.x uses as its frame limiter - was an empty method: the render thread spun
  at full speed instead of idling between frames, starving the integrated server and the input path. It now polls
  queued events (GLFW's contract), sleeps for the remaining slice and yields for the last ~2 ms, so a resize or
  input event is still noticed within a frame. `POJAV_DISABLE_FRAME_LIMITER=1` restores the old spin for
  measurements.
- `glfwGetTimerValue()` returned epoch **milliseconds** while `glfwGetTimerFrequency()` returned `60`; the pair
  was meaningless. Both are nanoseconds now.
- 15 GLFW 3.4 entry points the Java-25 client links against were missing entirely (`NoSuchMethodError` at the
  first call, not a graceful no-op): window/monitor user pointers, `glfwIconifyWindow`, window opacity,
  aspect ratio, `glfwSetGamma`, `glfwInitAllocator`, `glfwGetJoystickHats`, the three preedit methods and
  `glfwGetProcAddress`. All are implemented with real backing state where it exists; `glfwGetProcAddress` asks
  the driver / renderer library / process image through a new
  `CallbackBridge.nativeGetGLProcAddress` (`input_bridge_v3.c`) and returns 0 (LWJGL's "not available") when the
  symbol genuinely does not exist.
- Missing GLFW 3.4 hint constants added (`GLFW_ANGLE_PLATFORM_TYPE`, `GLFW_PLATFORM`, `GLFW_MANAGE_PREEDIT_CANDIDATE`).

### 5. 26.3 / 26.4-snapshot-7 (SDL3) option repair
The FPS-limit repair in `MinecraftGLSurface.realStart()` only ran on the GLFW path, so SDL3 launches (26.3,
26.4-snapshot-7) kept whatever the game had saved - including the `maxFps:60` Minecraft writes when it enables
V-Sync. New `launch/ModernOptionsRepair.java` (pure string policy, unit tested) and its file side
`launch/ModernOptionsFiles.java` lift a too-low limit to
Minecraft's "Unlimited" (260) in `options.txt` for SDL launches, preserves CRLF/unknown keys, is idempotent, and
leaves everything alone when Force V-Sync is on. `LaunchGame` runs it before the JVM starts.

## Bugs found during the 26.1+ sweep but **not** changed

- `sdl_hook.c` (26.3+) never calls `ANativeWindow_setBuffersGeometry`, so it inherits the surface's geometry -
  which is the behaviour item 1 now makes consistent for the GLFW bridges too. No change needed.
- `ltw_sdl_egl.c:eglMakeCurrent()` / `eglSwapInterval()` force the host swap interval on every make-current and
  ignore the game's requested value. This is intentional (some Adreno drivers clamp `eglSwapInterval(0)`), and
  `FORCE_VSYNC` pins it back to 1, but it does mean an in-game "V-Sync: on" is not honoured on 26.3+ through
  LTW. Changing it needs on-device testing of the drivers it was added for, so it is left as-is and recorded here.
- `RendererPolicy.originalReleaseDate()` is still the version rule for Krypton/GL4ES; 26.x all land on LTW either
  by the SDL branch or by the release-date rule, which is what `SdlSupport` reports.

## Custom control background images (requested feature)

- `ControlData.bgImage` (persisted like every other field; deep-copy constructor keeps it; new
  `hasBackgroundImage()` that also checks the file still exists).
- New `ControlBackgroundDrawable`: one `BitmapShader` fill (center-cropped), the control's `bgColor` painted over
  it as a tint (so the existing colour + alpha sliders keep working), and the stroke drawn on the same rounded
  outline. Decoded bitmaps are shared through a small LRU, the paint objects are reused and the shader matrix is
  only rebuilt when the bounds change. `ControlInterface.setBackground()` and `ControlJoystick.setBackground()`
  both use it; a control without an image gets the old `GradientDrawable`.
- Editor: new "Background Image" row in `dialog_control_button_setting.xml`; tapping opens the system document
  picker, long-pressing removes the image and falls back to the colour. The picked file is copied (off the UI
  thread) to `controlmap/images/<layout>-bg<index>.<ext>`, so layouts keep their pictures when copied around, and
  it is decoded once before the path is stored so a non-image file is rejected with a message.
  `MainActivity.onActivityResult` -> `ControlLayout.onBackgroundImagePicked()` -> `EditControlPopup`.

## Tests

- `tests/test_frame_stability.py` (new, 17 cases): bridge geometry, shader-cache location vs. the cleanup action,
  frame-limiter sleep/poll/timer units, GLFW 3.4 surface area, fail-closed proc address, no per-frame drawable
  rebuild, gamepad callback lifecycle, image feature plumbing.
- `tests/java/ModernOptionsRepairTest.java` (new, compiled and run by CompatibilityChecks): limit raise,
  idempotency, Force V-Sync, CRLF, hand-edited and unparseable values.
- `tests/java/PerformanceProfileTest.java`: adds the render-thread JVM argument (user arg precedence).
- `tests/native/egl_probe.c`: the fake window now reports a size, so the real `window_present.c` is compiled and
  asserted to size the buffer from the window, not from the game's request.
- Whole suite: `Ran 96 tests ... OK (skipped=7)` locally (the 7 are the JDK-dependent ones CI runs).

## Not claimed

No phone was used. The buffer-geometry change is the best-supported explanation for the reported collapse
(one stalled swap per surface/reconfigure, not per frame), but it is not a measured fix, and the FPS numbers in
the report were not reproduced. Nothing here proves 26.1/26.2/26.3/26.4-snapshot-7 are now bug-free; the 26.1+
sweep removed concrete `NoSuchMethodError` and frame-limiter defects and recorded the LTW vsync behaviour that
was deliberately left alone.
