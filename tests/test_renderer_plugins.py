"""Built-in renderer packaging and Zalith-compatible plugin discovery."""
from pathlib import Path
import unittest
ROOT = Path(__file__).resolve().parents[1]
MAIN = ROOT / 'app_mojo/src/main'
class BuiltinRendererTests(unittest.TestCase):
    def test_bundled_selection_and_plugin_discovery(self):
        cache = (MAIN/'java/git/artdeell/mojo/game/renderer/RendererCache.java').read_text()
        renderer = (MAIN/'java/git/artdeell/mojo/game/renderer/GameRenderer.java').read_text()
        builtin = (MAIN/'java/git/artdeell/mojo/game/renderer/impl/BundledRenderSpec.java').read_text()
        self.assertNotIn('"orbit_proton"', cache)
        self.assertIn('"orbit_mobileglues"', cache)
        self.assertIn('"orbit_proton".equals(currentRenderer)', renderer)
        self.assertIn('new BundledRenderSpec.MobileGlues()', renderer)
        self.assertIn('currentRenderer instanceof BundledRenderSpec || currentRenderer instanceof FclRendererPlugin) return false', renderer)
        self.assertIn('FclRendererPlugin.find(context, currentRenderer)', renderer)
        self.assertIn('FclRendererPlugin.discover(context)', cache)
        self.assertNotIn('libpowervr.so', builtin)
        self.assertIn('libmobileglues.so', builtin)
        self.assertIn('QUERY_ALL_PACKAGES', (MAIN/'AndroidManifest.xml').read_text())
        plugin = (MAIN/'java/git/artdeell/mojo/game/renderer/plugins/FclRendererPlugin.java').read_text()
        for key in ('fclPlugin_V2', 'fclPlugin', 'zalithRendererPlugin', 'rendererGLPath', 'rendererEGLPath', 'dlopenLibPaths', 'SelectableEnv'):
            self.assertIn(key, plugin)
        self.assertIn('RendererNative.loadDependencyInNamespace', plugin)
        self.assertIn('RendererNative.setGlLibraryInNamespace', plugin)
        self.assertIn('RendererNative.usePreparedEglForGl()', plugin)
        self.assertIn('defaultGlesVersion(rendererId)', plugin)
        self.assertNotIn('RendererNative.setGlLibrary(library())', plugin)
    def test_v2_config_ui_overrides_and_version_bounds(self):
        plugin = (MAIN/'java/git/artdeell/mojo/game/renderer/plugins/FclRendererPlugin.java').read_text()
        config = (MAIN/'java/git/artdeell/mojo/game/renderer/plugins/RendererPluginConfig.java').read_text()
        video = (MAIN/'java/git/artdeell/mojo/prefs/screens/LauncherPreferenceVideoFragment.java').read_text()
        runner = (MAIN/'java/git/artdeell/mojo/utils/jre/GameRunner.java').read_text()
        manifest_xml = (MAIN/'res/xml/pref_video.xml').read_text()
        strings = (MAIN/'res/values/launcher_workspace_strings.xml').read_text()
        # The full V2 descriptor: option lists, switch semantics, titles, version bounds.
        for token in ('ConfigEntry', 'configTitle', 'minMCVer', 'maxMCVer', 'supportsVersion',
                      'getAsJsonArray("values")', 'showToggle', 'RendererPluginConfig.overrides'):
            self.assertIn(token, plugin)
        # Overrides are re-validated on read and on write, per entry kind.
        for token in ('fcl_plugin_env_', 'MAX_KEYS = 128', 'value.indexOf', 'options.contains', 'clearAll'):
            self.assertIn(token, config)
        # The video settings expose per-plugin configuration and local APK install.
        for token in ('configure_plugins', 'install_plugin_apk', 'ACTION_INSTALL_PACKAGE',
                      'FLAG_GRANT_READ_URI_PERMISSION', 'FclRendererPlugin.discover(requireContext())',
                      'plugin_config_reset', 'CustomizableEnv'):
            self.assertIn(token, video)
        self.assertIn('android:key="configure_plugins"', manifest_xml)
        self.assertIn('android:key="install_plugin_apk"', manifest_xml)
        for token in ('plugin_config_title', 'plugin_install_title', 'plugin_version_unsupported'):
            self.assertIn(token, strings)
        # Constraint enforcement happens at launch, before the renderer loads.
        self.assertIn('supportsVersion(versionInfo.id)', runner)
        self.assertIn('plugin_version_unsupported', runner)
    def test_pinned_artifacts_and_packaging(self):
        script = (ROOT/'scripts/fetch-builtin-renderers.py').read_text()
        workflow = (ROOT/'.github/workflows/android.yml').read_text()
        self.assertIn("'libpowervr.so').unlink(missing_ok=True)", script)
        self.assertIn('63dce6e928b4089f3efcac972bd930efe508fa7ea9ca8ead5d6900bcbd6f76a0', script)
        self.assertIn('hashlib.sha256(data).hexdigest()', script)
        self.assertIn('scripts/fetch-builtin-renderers.py', workflow)
        self.assertNotIn('lib/arm64-v8a/libpowervr.so', workflow)
        self.assertIn('lib/arm64-v8a/libmobileglues.so', workflow)
