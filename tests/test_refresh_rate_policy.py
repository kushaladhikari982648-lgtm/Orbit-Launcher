"""Run the platform-independent refresh mode policy tests when a JDK is available."""
import shutil
import subprocess
import tempfile
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]


class RefreshRatePolicyTest(unittest.TestCase):
    @unittest.skipUnless(shutil.which('javac') and shutil.which('java'), 'JDK not installed')
    def test_mode_selection(self):
        with tempfile.TemporaryDirectory() as output:
            subprocess.run(['javac', '-d', output,
                            str(ROOT / 'app_mojo/src/main/java/git/artdeell/mojo/game/RefreshRatePolicy.java'),
                            str(ROOT / 'tests/java/RefreshRatePolicyTest.java')], check=True)
            subprocess.run(['java', '-cp', output, 'RefreshRatePolicyTest'], check=True)
