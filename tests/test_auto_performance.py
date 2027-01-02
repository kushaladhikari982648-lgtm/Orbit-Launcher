import unittest
from pathlib import Path
ROOT = Path(__file__).resolve().parents[1]
MAIN = ROOT/'app_mojo/src/main'
class AutoPerformanceTests(unittest.TestCase):
    def test_automatic_tune_option_is_removed(self):
        xml = (MAIN/'res/xml/pref_main.xml').read_text()
        screen = (MAIN/'java/git/artdeell/mojo/prefs/screens/LauncherPreferenceFragment.java').read_text()
        strings = (MAIN/'res/values/launcher_workspace_strings.xml').read_text()
        self.assertNotIn('auto_performance', xml)
        self.assertNotIn('auto_performance', screen)
        self.assertNotIn('auto_performance', strings)
    def test_no_automatic_stable_publication(self):
        workflow = (ROOT/'.github/workflows/android.yml').read_text()
        self.assertNotIn('gh release create orbit-v1.0.0', workflow)
        self.assertIn('--prerelease', workflow)
    def test_heap_grows_from_smaller_initial_size(self):
        runner = (MAIN/'java/git/artdeell/mojo/utils/jre/JavaRunner.java').read_text()
        self.assertIn('HeapAllocationPolicy.initialAllocationMb(LauncherPreferences.PREF_RAM_ALLOCATION)', runner)
        self.assertIn('"-Xmx"+LauncherPreferences.PREF_RAM_ALLOCATION', runner)
    def test_runtime_jvm_arguments_stay_as_shipped(self):
        runner = (MAIN/'java/git/artdeell/mojo/utils/jre/JavaRunner.java').read_text()
        self.assertIn('-Dorg.lwjgl.system.allocator=system', runner)
        self.assertIn('-Dfml.earlyprogresswindow=false', runner)
        self.assertIn('"-XX:ActiveProcessorCount=" + java.lang.Runtime.getRuntime().availableProcessors()', runner)
