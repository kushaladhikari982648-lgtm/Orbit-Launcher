"""VulkanMod support: the LWJGL generation it ships, and the launch that must match it.

The reported crash is

    java.lang.NoSuchFieldError: Class org.lwjgl.vulkan.VkApplicationInfo does not have member field
        'sun.misc.Unsafe UNSAFE'
      at org.lwjgl.vulkan.VkApplicationInfo.nsType(VkApplicationInfo.java:382)

VulkanMod nests lwjgl-vulkan 3.3.3, whose generated structs read the "protected static final
sun.misc.Unsafe UNSAFE" field of Pointer.Default. LWJGL 3.3.5 removed that field (the structs call
MemoryUtil.memGetInt instead), and the launcher runs 3.3.6/3.4.1 - so the version the launcher used to
substitute for VulkanMod is exactly what made the field disappear. The launcher now ships a real 3.3.3
component (as Amethyst does) and runs VulkanMod profiles on it.

These tests check the shipped component, its natives and the launch plumbing. They cannot run the game.
"""
import io
import json
import struct
import unittest
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / 'ZalithLauncher/src/main/assets/components'
COMPONENT_333 = ASSETS / 'lwjgl3-333'
SDL_COMPONENT = ASSETS / 'lwjgl3-sdl'
NATIVES_333_AAR = ROOT / 'ZalithLauncher/libs/lwjgl-3.3.3-natives-release.aar'
SRC = ROOT / 'ZalithLauncher/src/main/java'
ABIS = {'armeabi-v7a': (1, 40), 'arm64-v8a': (2, 183), 'x86': (1, 3), 'x86_64': (2, 62)}


def read(path):
    return (ROOT / path).read_text()


def class_bytes(jar, name):
    with zipfile.ZipFile(jar) as archive:
        return archive.read(name)


class VulkanModComponentTests(unittest.TestCase):
    def test_component_ships_the_generation_vulkanmod_is_built_against(self):
        # The field is only present in 3.3.0 - 3.3.4; the component must carry it or the bug is not fixed.
        self.assertIn(b'UNSAFE', class_bytes(COMPONENT_333 / 'lwjgl.jar', 'org/lwjgl/system/Pointer$Default.class'))
        self.assertIn(b'UNSAFE', class_bytes(COMPONENT_333 / 'lwjgl-vulkan.jar',
                                             'org/lwjgl/vulkan/VkApplicationInfo.class'))
        # And the bundled 3.4.1 set must NOT carry it, otherwise the test above proves nothing.
        self.assertNotIn(b'UNSAFE', class_bytes(SDL_COMPONENT / 'lwjgl.jar', 'org/lwjgl/system/Pointer.class'))
        vulkan_341 = class_bytes(SDL_COMPONENT / 'lwjgl-vulkan.jar', 'org/lwjgl/vulkan/VkApplicationInfo.class')
        self.assertNotIn(b'UNSAFE', vulkan_341)

    def test_component_has_every_jar_the_classpath_helper_lists(self):
        names = {p.name for p in COMPONENT_333.glob('*.jar')}
        for required in ('lwjgl.jar', 'lwjgl-3.3.3-merged-modules.jar', 'lwjgl-vulkan.jar',
                         'lwjgl-vma.jar', 'lwjgl-shaderc.jar', 'lwjgl-spvc.jar', 'lwjgl-lwjglx.jar'):
            self.assertIn(required, names)
        # The SDL-only jars must not sneak into the VulkanMod launch (it is a GLFW profile).
        self.assertNotIn('lwjgl-sdl.jar', names)

    def test_natives_are_real_android_binaries_for_every_abi(self):
        with zipfile.ZipFile(NATIVES_333_AAR) as archive:
            for abi, (bits, machine) in ABIS.items():
                for lib in ('liblwjgl.so', 'liblwjgl_vma.so', 'libshaderc.so', 'libfreetype.so'):
                    path = f'assets/components/lwjgl-3.3.3-natives/{abi}/{lib}'
                    header = archive.read(path)[:20]
                    self.assertEqual(header[:4], b'\x7fELF', path)
                    self.assertEqual(header[4], bits, path)
                    self.assertEqual(struct.unpack_from('<H', header, 18)[0], machine, path)

    def test_manifest_matches_the_shipped_natives(self):
        import hashlib
        manifest = json.loads((COMPONENT_333 / 'native-manifest.json').read_text())
        with zipfile.ZipFile(NATIVES_333_AAR) as archive:
            aar_sha = hashlib.sha256(NATIVES_333_AAR.read_bytes()).hexdigest()
            self.assertEqual(manifest['aar_sha256'], aar_sha)
            self.assertIn(aar_sha[:16], manifest['bundle'])
            for abi in ABIS:
                prefix = f'assets/components/lwjgl-3.3.3-natives/{abi}/'
                shipped = {n.split('/')[-1]: n for n in archive.namelist()
                           if n.startswith(prefix) and n.endswith('.so')}
                self.assertEqual(set(manifest['natives'][abi]), set(shipped))
                for name, digest in manifest['natives'][abi].items():
                    self.assertEqual(digest, hashlib.sha256(archive.read(shipped[name])).hexdigest(), name)

    def test_version_file_and_unpack_registration(self):
        self.assertTrue((COMPONENT_333 / 'version').is_file())
        self.assertEqual((COMPONENT_333 / 'version').read_text().strip(),
                         (ASSETS / 'lwjgl3-333/version').read_text().strip())
        components = read('ZalithLauncher/src/main/java/com/movtery/zalithlauncher/feature/unpack/Components.kt')
        self.assertIn('LWJGL3_333(SdlSupport.COMPONENT_333', components)
        task = read('ZalithLauncher/src/main/java/com/movtery/zalithlauncher/feature/unpack/UnpackComponentsTask.kt')
        self.assertIn('if (component == Components.LWJGL3_333) unpackVulkanModNatives()', task)
        self.assertIn('if (component == Components.LWJGL3_333 && !vulkanModNativesComplete())', task)
        self.assertIn('SdlSupport.getNativesDir333()', task)

    def test_build_keeps_only_this_abis_3_3_3_natives(self):
        gradle = read('ZalithLauncher/build.gradle.kts')
        self.assertIn('lwjgl-3.3.3-natives', gradle)
        self.assertIn('for (component in listOf("lwjgl-3.4.1-natives", "lwjgl-3.3.3-natives"))', gradle)

    def test_apk_check_expects_the_new_component(self):
        checker = read('tools/check_modern_apk.py')
        self.assertIn('assets/components/lwjgl-3.3.3-natives/', checker)
        self.assertIn("('lwjgl3-333', 'lwjgl-vulkan.jar', 'org/lwjgl/vulkan/VkApplicationInfo.class')", checker)


class VulkanModLaunchTests(unittest.TestCase):
    def test_launch_args_route_vulkanmod_to_the_333_component(self):
        args = read('ZalithLauncher/src/main/java/com/movtery/zalithlauncher/launch/LaunchArgs.kt')
        self.assertIn('SdlSupport.vulkanModLwjgl -> SdlSupport.getVulkanModClassPath()', args)
        # The 3.4.1 GLFW path must stay the fallback for everything else.
        self.assertIn('SdlSupport.lwjgl341Glfw -> SdlSupport.getGlfwClassPath()', args)

    def test_natives_and_env_follow_the_component(self):
        jre = read('ZalithLauncher/src/main/java/net/kdt/pojavlaunch/utils/JREUtils.java')
        self.assertIn('SdlSupport.getVulkanModJvmArgs(DIR_NATIVE_LIB)', jre)
        self.assertIn('SdlSupport.getNativesDir333().getAbsolutePath()', jre)
        support = read('ZalithLauncher/src/main/java/com/movtery/zalithlauncher/launch/SdlSupport.kt')
        # LWJGL must never pick the 3.4.1 natives for a 3.3.3 launch: same names, different generation.
        for prop in ('org.lwjgl.librarypath', 'org.lwjgl.libname', 'org.lwjgl.vma.libname',
                     'org.lwjgl.shaderc.libname'):
            self.assertIn(prop, support)

    def test_the_plan_is_computed_before_the_game_starts(self):
        activity = read('ZalithLauncher/src/main/java/net/kdt/pojavlaunch/MainActivity.java')
        self.assertIn('SdlSupport.prepareVulkanMod(mVersionInfo, minecraftVersion.getGameDir())', activity)
        # onCreate must not throw: the actionable message is a dialog from LaunchGame instead of a crash.
        self.assertIn('} catch (IllegalStateException e) {', activity)
        game = read('ZalithLauncher/src/main/java/com/movtery/zalithlauncher/launch/LaunchGame.kt')
        self.assertIn('if (!prepareVulkanMod(activity, version, minecraftVersion)) return', game)
        self.assertIn('LifecycleAwareTipDialog.haltOnDialog(activity.lifecycle, builder)', game)
        # ... and before the JVM is launched from LaunchGame.runGame.
        self.assertLess(game.index('if (!prepareVulkanMod(activity, version, minecraftVersion)) return'),
                        game.index('launch(activity, account, minecraftVersion, javaRuntime, customArgs)'))

    def test_nested_jar_names_are_the_ones_fabric_stores(self):
        # VulkanMod 0.6.6 ships exactly these (its build.gradle includes org.lwjgl:lwjgl-vulkan:3.3.3 and
        # org.lwjgl:lwjgl-vma / lwjgl-shaderc natives per platform). A prefix bug here would silently make
        # every VulkanMod launch look like "no nested binding" and refuse it.
        support = read('ZalithLauncher/src/main/java/com/movtery/zalithlauncher/launch/VulkanModSupport.java')
        self.assertIn('if (!bareName.startsWith("lwjgl-") || !bareName.endsWith(".jar")) return null;', support)
        self.assertNotIn('bareName.startsWith(LWJGL_GROUP + "-")', support)

    def test_scan_finds_nested_lwjgl_jars(self):
        support = read('ZalithLauncher/src/main/java/com/movtery/zalithlauncher/launch/VulkanModSupport.java')
        self.assertIn('public static final String NESTED_JAR_PREFIX = "META-INF/jars/"', support)
        self.assertIn('VulkanMod is built against LWJGL <b>3.3.3</b>', support)
        helper = read('ZalithLauncher/src/main/java/com/movtery/zalithlauncher/launch/SdlSupport.kt')
        self.assertIn('fun scanVulkanMod(gameDir: File?)', helper)
        self.assertIn('VulkanModSupport.scanMod(it, jar.name)', helper)


if __name__ == '__main__':
    unittest.main()
