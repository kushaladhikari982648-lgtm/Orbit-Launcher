"""Frame-time stability: buffer-queue geometry, shader-cache persistence, frame limiter, and the per-frame work
the launcher itself added (GLFW stub, joystick background, gamepad choreographer loop).

None of this can be measured without a phone, so these tests pin the decisions that caused the reported
"180 FPS idle, 60-80 while moving" stalls: a full-resolution buffer queue while the game renders scaled, a shader
cache wiped on every launch, a frame limiter that busy-spun, and per-frame drawable work on the UI thread.
"""
from pathlib import Path
import shutil
import subprocess
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[1]
SRC = ROOT / 'ZalithLauncher/src/main/java'
JNI = ROOT / 'ZalithLauncher/src/main/jni'
GLFW = ROOT / 'jre_lwjgl3glfw/src/main/java'


def read(path):
    return (ROOT / path).read_text(encoding='utf-8')


class BufferGeometryTests(unittest.TestCase):
    def test_every_gl_bridge_uses_one_geometry_source(self):
        """No bridge may size the buffer queue from the game's render size."""
        for bridge in ('ctxbridges/gl_bridge.c', 'ctxbridges/osm_bridge.c', 'egl_bridge.c'):
            source = (JNI / bridge).read_text()
            self.assertNotIn('savedWidth, pojav_environ->savedHeight, WINDOW_FORMAT', source, bridge)
            self.assertNotIn('setBuffersGeometry(next, bufW, bufH', source, bridge)
        self.assertIn('bridge_configure_window', (JNI / 'ctxbridges/gl_bridge.c').read_text())
        self.assertIn('bridge_configure_window', (JNI / 'ctxbridges/osm_bridge.c').read_text())
        self.assertIn('bridge_configure_window', (JNI / 'egl_bridge.c').read_text())

    def test_the_shared_helper_reads_the_size_back_from_the_window(self):
        helper = (JNI / 'ctxbridges/window_present.c').read_text()
        self.assertIn('ANativeWindow_getWidth(window)', helper)
        self.assertIn('ANativeWindow_getHeight(window)', helper)
        self.assertIn('ANativeWindow_setBuffersGeometry(window, width, height, format)', helper)
        self.assertNotIn('#include "../environ', helper)
        self.assertIn('int bridge_configure_window', helper)
        # A window that refuses the geometry must fail closed, not be used for an EGL surface.
        self.assertIn('return -1;', helper)
        self.assertIn('ctxbridges/window_present.c', (JNI / 'Android.mk').read_text())

    def test_no_thread_priority_promise_the_platform_refuses(self):
        # Android gives app threads RLIMIT_NICE=0, so a negative nice would silently fail; the native side must
        # not pretend to raise the render thread's priority.
        helper = (JNI / 'ctxbridges/window_present.c').read_text()
        self.assertNotIn('setpriority', helper)
        self.assertNotIn('POJAV_RENDER_THREAD_BOOST', helper)


class ShaderCacheTests(unittest.TestCase):
    def test_shader_cache_is_outside_the_directory_clean_up_cache_wipes(self):
        jre = (SRC / 'net/kdt/pojavlaunch/utils/JREUtils.java').read_text()
        self.assertNotIn('MESA_GLSL_CACHE_DIR", PathManager.DIR_CACHE', jre)
        self.assertIn('ShaderCache.directory()', jre)
        self.assertIn('MESA_SHADER_CACHE_DIR', jre)
        self.assertIn('MESA_GLSL_CACHE_DISABLE", "false"', jre)
        # Mesa's thread offloading is not supported on top of zink; it would add, not remove, stalls.
        self.assertNotIn('MESA_GLTHREAD', jre)
        policy = (SRC / 'com/movtery/zalithlauncher/launch/ShaderCache.java').read_text()
        self.assertIn('new File(PathManager.DIR_GAME_HOME, DIRECTORY_NAME)', policy)
        self.assertNotIn('new File(PathManager.DIR_CACHE', policy)

    def test_clean_up_cache_still_allows_a_deliberate_purge(self):
        clean = (SRC / 'com/movtery/zalithlauncher/utils/CleanUpCache.kt').read_text()
        self.assertIn('ShaderCache.cacheDirectories()', clean)


class FrameLimiterTests(unittest.TestCase):
    def test_glfw_wait_events_timeout_actually_sleeps(self):
        glfw = (GLFW / 'org/lwjgl/glfw/GLFW.java').read_text()
        start = glfw.index('public static void glfwWaitEventsTimeout(double timeout)')
        body = glfw[start:glfw.index('public static void glfwPostEmptyEvent', start)]
        self.assertIn('Thread.sleep', body)
        self.assertIn('Thread.yield', body)
        self.assertNotIn('// System.out.println("Frame limiter")', body)
        # The frame limiter must still deliver queued input events first, as GLFW documents.
        self.assertIn('glfwPollEvents();', body)

    def test_timer_value_and_frequency_agree(self):
        glfw = (GLFW / 'org/lwjgl/glfw/GLFW.java').read_text()
        self.assertIn('return System.nanoTime();', glfw)
        self.assertIn('return 1_000_000_000L;', glfw)
        self.assertNotIn('return 60;\n    }', glfw)

    def test_glfw_34_entry_points_minecraft_261_uses_are_present(self):
        glfw = (GLFW / 'org/lwjgl/glfw/GLFW.java').read_text()
        for name in ('glfwGetWindowUserPointer', 'glfwSetWindowUserPointer', 'glfwGetMonitorUserPointer',
                     'glfwSetMonitorUserPointer', 'glfwIconifyWindow', 'glfwGetWindowOpacity',
                     'glfwSetWindowOpacity', 'glfwSetWindowAspectRatio', 'glfwSetGamma', 'glfwGetProcAddress',
                     'glfwInitAllocator', 'glfwGetJoystickHats', 'glfwGetPreeditCandidate',
                     'glfwResetPreeditText', 'glfwGetPreeditCursorRectangle', 'glfwSetPreeditCursorRectangle',
                     'GLFW_ANGLE_PLATFORM_TYPE', 'GLFW_PLATFORM', 'GLFW_MANAGE_PREEDIT_CANDIDATE'):
            self.assertIn(name, glfw)
        self.assertIn('nativeGetGLProcAddress',
                      (GLFW / 'org/lwjgl/glfw/CallbackBridge.java').read_text())
        self.assertIn('Java_org_lwjgl_glfw_CallbackBridge_nativeGetGLProcAddress',
                      (JNI / 'input_bridge_v3.c').read_text())

    def test_glfw_get_proc_address_fails_closed(self):
        bridge = (JNI / 'input_bridge_v3.c').read_text()
        start = bridge.index('Java_org_lwjgl_glfw_CallbackBridge_nativeGetGLProcAddress')
        body = bridge[start:start + 2000]
        self.assertIn('if (procname == NULL) return 0;', body)
        self.assertIn('GetStringUTFChars', body)
        self.assertIn('ReleaseStringUTFChars', body)


class LauncherPerFrameWorkTests(unittest.TestCase):
    def test_moving_a_control_does_not_rebuild_its_background(self):
        interface = (SRC / 'net/kdt/pojavlaunch/customcontrols/buttons/ControlInterface.java').read_text()
        start = interface.index('default void injectLayoutParamBehavior()')
        body = interface[start:interface.index('default boolean onLongClick', start)]
        self.assertIn('boolean sizeChanged', body)
        self.assertIn('if (!sizeChanged) return;', body)

    def test_gamepad_frame_callback_stops_when_the_stick_does(self):
        gamepad = (SRC / 'net/kdt/pojavlaunch/customcontrols/gamepad/Gamepad.java').read_text()
        self.assertIn('removeFrameCallback', gamepad)
        self.assertIn('mMouseSteeringActive', gamepad)
        # The constructor must no longer start an unbounded frame loop.
        constructor = gamepad[gamepad.index('public Gamepad('):gamepad.index('public void reloadGamepadMaps')]
        self.assertNotIn('postFrameCallback(frameCallback)', constructor)


class CustomControlBackgroundImageTests(unittest.TestCase):
    def test_control_data_persists_the_image_path(self):
        data = (SRC / 'net/kdt/pojavlaunch/customcontrols/ControlData.java').read_text()
        self.assertIn('public String bgImage;', data)
        self.assertIn('this.bgImage = controlData.bgImage;', data)
        self.assertIn('hasBackgroundImage()', data)

    def test_editor_offers_an_image_picker_and_a_way_back_to_the_colour(self):
        popup = (SRC / 'net/kdt/pojavlaunch/customcontrols/handleview/EditControlPopup.java').read_text()
        self.assertIn('editBackgroundImage_textView', popup)
        self.assertIn('ACTION_OPEN_DOCUMENT', popup)
        self.assertIn('setOnLongClickListener', popup)
        self.assertIn('REQUEST_BACKGROUND_IMAGE', popup)
        layout = read('ZalithLauncher/src/main/res/layout/dialog_control_button_setting.xml')
        self.assertIn('@+id/editBackgroundImage_textView', layout)

    def test_picked_image_is_copied_next_to_the_layouts_and_validated(self):
        popup = (SRC / 'net/kdt/pojavlaunch/customcontrols/handleview/EditControlPopup.java').read_text()
        self.assertIn('ControlBackgrounds.directory()', popup)
        self.assertIn('BitmapFactory.decodeFile', popup)
        # The copy must not run on the UI thread.
        self.assertIn('new Thread(', popup)
        layout = (SRC / 'net/kdt/pojavlaunch/customcontrols/ControlLayout.java').read_text()
        self.assertIn('onBackgroundImagePicked', layout)
        main = (SRC / 'net/kdt/pojavlaunch/MainActivity.java').read_text()
        self.assertIn('mainControlLayout.onBackgroundImagePicked(requestCode, resultCode, data)', main)

    def test_drawable_reuses_paint_and_cached_bitmap(self):
        drawable = (SRC / 'net/kdt/pojavlaunch/customcontrols/ControlBackgroundDrawable.java').read_text()
        self.assertIn('BITMAP_CACHE', drawable)
        self.assertIn('BitmapShader', drawable)
        self.assertIn('setCornerRadius', drawable)
        # One drawable class shared by buttons, joysticks and drawers.
        for name in ('buttons/ControlInterface.java', 'buttons/ControlJoystick.java'):
            self.assertIn('ControlBackgroundDrawable', (SRC / 'net/kdt/pojavlaunch/customcontrols' / name).read_text())


class ModernVersionSweepTests(unittest.TestCase):
    def test_26_1_and_26_2_still_take_the_lwjgl_341_glfw_path(self):
        support = read('ZalithLauncher/src/main/java/com/movtery/zalithlauncher/launch/SdlSupport.kt')
        self.assertIn('fun usesLwjgl341WithGlfw', support)
        policy = read('ZalithLauncher/src/main/java/com/movtery/zalithlauncher/launch/RendererPolicy.kt')
        # 26.3+ is SDL, so its renderer switch must stay before the release-date rules.
        self.assertLess(policy.index('if (MinecraftGLSurface.sdlVersion) {'),
                        policy.index('originalReleaseDate(version)'))

    def test_vulkan_is_never_selected_silently_for_opengl_renderers(self):
        backend = read('ZalithLauncher/src/main/java/com/movtery/zalithlauncher/launch/GraphicsBackend.kt')
        self.assertIn('if (!isVulkanHardwareSupported()) return OPENGL', backend)


if __name__ == '__main__':
    unittest.main()
