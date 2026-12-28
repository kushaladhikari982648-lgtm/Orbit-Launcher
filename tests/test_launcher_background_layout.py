"""Wallpaper views must be optional at startup and present in all launcher layouts."""
from pathlib import Path
import unittest
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
RES = ROOT / 'app_mojo/src/main/res'
ANDROID_ID = '{http://schemas.android.com/apk/res/android}id'

class LauncherBackgroundLayoutTest(unittest.TestCase):
    def test_all_layout_variants_have_wallpaper_views(self):
        layouts = sorted(RES.glob('layout*/activity_mojo_ui.xml'))
        self.assertGreaterEqual(len(layouts), 2)
        for layout in layouts:
            with self.subTest(layout=layout):
                views = {view.get(ANDROID_ID): view.tag for view in ET.parse(layout).iter()}
                self.assertEqual('git.artdeell.mojo.views.LauncherBackgroundVideo', views.get('@+id/launcher_background_video'))
                self.assertEqual('git.artdeell.mojo.views.LauncherBackgroundImage', views.get('@+id/launcher_background_image'))

    def test_missing_background_views_do_not_crash_binding(self):
        activity = (ROOT / 'app_mojo/src/main/java/git/artdeell/mojo/LauncherActivity.java').read_text()
        self.assertIn('if (mBackgroundVideo != null) mBackgroundVideo.setErrorListener', activity)
        self.assertIn('if (mBackgroundImage != null) mBackgroundImage.setErrorListener', activity)
        self.assertIn('if (mBackgroundVideo == null || mBackgroundImage == null || mFragmentView == null) return;', activity)

    def test_wallpaper_continues_in_translucent_settings(self):
        activity = (ROOT / 'app_mojo/src/main/java/git/artdeell/mojo/LauncherActivity.java').read_text()
        # The default Orbit wallpaper shows on every launcher screen when no
        # custom Tools wallpaper is set, and yields to it when one is.
        self.assertIn('if (!mForeground || uri.isEmpty())', activity)
        self.assertIn('mOrbitWallpaper.setVisibility(mForeground ? View.VISIBLE : View.GONE)', activity)
        self.assertIn('R.id.orbit_wallpaper', activity)
        for layout in sorted(RES.glob('layout*/activity_mojo_ui.xml')):
            views = {view.get(ANDROID_ID): view.tag for view in ET.parse(layout).iter()}
            self.assertEqual('ImageView', views.get('@+id/orbit_wallpaper'), str(layout))
        self.assertIn('if (mBackgroundVideo != null) mBackgroundVideo.stop()', activity)
        layout = ET.parse(RES / 'layout/fragment_settings_workspace.xml').getroot()
        background = '{http://schemas.android.com/apk/res/android}background'
        self.assertEqual(layout.get(background), '@android:color/transparent')
        self.assertGreaterEqual(sum(e.get('{http://schemas.android.com/apk/res/android}tag') == 'orbit_panel' for e in layout.iter()), 2)
        fragment = (ROOT / 'app_mojo/src/main/java/git/artdeell/mojo/prefs/screens/SettingsWorkspaceFragment.java').read_text()
        self.assertIn('launcher_panel_opacity', fragment)
        video = (ROOT / 'app_mojo/src/main/java/git/artdeell/mojo/views/LauncherBackgroundVideo.java').read_text()
        self.assertIn('uri.equals(source) && player != null', video)

if __name__ == '__main__':
    unittest.main()
