import unittest
from pathlib import Path
ROOT = Path(__file__).resolve().parents[1]
MAIN = ROOT/'app_mojo/src/main'
class AutoPerformanceTests(unittest.TestCase):
    def test_confirmed_preset_and_no_automatic_stable_publication(self):
        xml = (MAIN/'res/xml/pref_main.xml').read_text()
        screen = (MAIN/'java/git/artdeell/mojo/prefs/screens/LauncherPreferenceFragment.java').read_text()
        workflow = (ROOT/'.github/workflows/android.yml').read_text()
        self.assertIn('android:key="auto_performance"', xml)
        self.assertIn('setPositiveButton(android.R.string.ok', screen)
        self.assertIn('recommendedAllocationMb(total, available', screen)
        self.assertIn('instance.renderer = renderer', screen)
        self.assertIn('instance.jvmArgs = null', screen)
        self.assertIn('instance.write()', screen)
        self.assertNotIn('gh release create orbit-v1.0.0', workflow)
        self.assertIn('--prerelease', workflow)
    def test_heap_grows_from_smaller_initial_size(self):
        runner = (MAIN/'java/git/artdeell/mojo/utils/jre/JavaRunner.java').read_text()
        self.assertIn('HeapAllocationPolicy.initialAllocationMb(LauncherPreferences.PREF_RAM_ALLOCATION)', runner)
        self.assertIn('"-Xmx"+LauncherPreferences.PREF_RAM_ALLOCATION', runner)
    def test_performance_preset_boosts_fps_without_jvm_flags(self):
        screen = (MAIN/'java/git/artdeell/mojo/prefs/screens/LauncherPreferenceFragment.java').read_text()
        runner = (MAIN/'java/git/artdeell/mojo/utils/jre/JavaRunner.java').read_text()
        # The preset may enable the wired big-core scheduler and the high-refresh
        # request, but the JVM argument list must stay byte-for-byte untouched.
        self.assertIn('putBoolean("bigCoreAffinity", true)', screen)
        self.assertIn('putBoolean("high_refresh_rate", true)', screen)
        self.assertIn('putString("javaArgs", "")', screen)
        self.assertIn('instance.jvmArgs = null', screen)
        # The runtime's own JVM argument list stays exactly as shipped.
        self.assertIn('-Dorg.lwjgl.system.allocator=system', runner)
        self.assertIn('-Dfml.earlyprogresswindow=false', runner)
        self.assertIn('"-XX:ActiveProcessorCount=" + java.lang.Runtime.getRuntime().availableProcessors()', runner)
