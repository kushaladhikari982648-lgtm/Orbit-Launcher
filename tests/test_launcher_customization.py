"""Regression checks for immersive launcher customization and update downloads."""
import json
from pathlib import Path
import unittest
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
MAIN = ROOT / 'app_mojo/src/main'
ANDROID_ID = '{http://schemas.android.com/apk/res/android}id'


class LauncherCustomizationTest(unittest.TestCase):
    def test_launcher_activity_is_immersive(self):
        source = (MAIN / 'java/git/artdeell/mojo/LauncherActivity.java').read_text()
        self.assertIn('public boolean setFullscreen()', source)
        self.assertIn('return true;', source[source.index('public boolean setFullscreen()'):])
        ids = [node.get(ANDROID_ID) for node in ET.parse(MAIN / 'res' / 'layout-land/activity_mojo_ui.xml').iter()]
        self.assertIn('@+id/custom_launcher_buttons', ids)

    def test_launcher_tab_opens_a_real_editor(self):
        settings = (MAIN / 'java/git/artdeell/mojo/prefs/screens/SettingsWorkspaceFragment.java').read_text()
        self.assertIn('LauncherPreferenceLauncherFragment.class', settings)
        self.assertIn('R.id.settings_launcher', settings)
        workspace = ET.parse(MAIN / 'res/layout/fragment_settings_workspace.xml')
        ids = [node.get(ANDROID_ID) for node in workspace.iter()]
        self.assertIn('@+id/settings_launcher', ids)
        editor = (MAIN / 'java/git/artdeell/mojo/launcher/LauncherEditorFragment.java').read_text()
        for token in ('LauncherLayout.save', 'Tools.backToMainMenu', 'launcher_save_layout',
                      'launcher_editor_canvas', 'launcher_button_palette'):
            self.assertIn(token, editor)
        container = (MAIN / 'java/git/artdeell/mojo/launcher/LauncherCustomButtonContainer.java').read_text()
        self.assertIn('DragTouchListener', container)
        self.assertIn('performCustomAction', (MAIN / 'java/git/artdeell/mojo/fragments/MainMenuFragment.java').read_text())

    def test_launcher_colour_and_black_bento_palette(self):
        theme = (MAIN / 'java/git/artdeell/mojo/orbit/ui/BentoTheme.java').read_text()
        self.assertIn('"launcher_background_color"', theme)
        self.assertIn('"launcher_outline_color"', theme)
        self.assertIn('DEFAULT_BACKGROUND = 0xCC141519', theme)
        self.assertIn('bento_squircle_select', theme)
        prefs = ET.parse(MAIN / 'res/xml/pref_launcher.xml')
        keys = [n.get('{http://schemas.android.com/apk/res/android}key') for n in prefs.iter()]
        self.assertIn('launcher_colour', keys)
        screen = (MAIN / 'java/git/artdeell/mojo/prefs/screens/LauncherPreferenceLauncherFragment.java').read_text()
        self.assertIn('requirePreference("launcher_colour")', screen)
        self.assertIn('showLauncherColourDialog', screen)
        self.assertIn('BentoTheme.saveColors(color', screen)
        self.assertIn('BentoTheme.resetColors()', screen)
        self.assertIn('getActivity().recreate()', screen)
        general = (MAIN / 'java/git/artdeell/mojo/prefs/screens/LauncherPreferenceFragment.java').read_text()
        self.assertNotIn('launcher_colour', general)
        shell = ET.parse(MAIN / 'res/layout-land/activity_mojo_ui.xml')
        shell_tags = [n.get('{http://schemas.android.com/apk/res/android}tag') for n in shell.iter()]
        self.assertIn('bento_squircle_select', shell_tags)
        self.assertIn('bento_chip', shell_tags)
        dashboard = ET.parse(MAIN / 'res/layout-land/fragment_launcher.xml')
        dash_tags = [n.get('{http://schemas.android.com/apk/res/android}tag') for n in dashboard.iter()]
        self.assertIn('bento_tile_press', dash_tags)
        self.assertIn('bento_dock', dash_tags)
        downloads = ET.parse(MAIN / 'res/layout/fragment_mods_download.xml')
        grid = next(n for n in downloads.iter()
                    if n.get('{http://schemas.android.com/apk/res/android}id') == '@+id/mods_results')
        self.assertEqual(grid.tag, 'GridView')
        self.assertEqual(grid.get('{http://schemas.android.com/apk/res/android}numColumns'), '2')
        colors = (MAIN / 'res/values/colors.xml').read_text()
        self.assertIn('<color name="background_app">#000000</color>', colors)
        self.assertFalse((MAIN / 'res' / 'layout/fragment_launcher.xml').exists())

    def test_transparency_is_configurable(self):
        preferences = ET.parse(MAIN / 'res/xml/pref_launcher.xml')
        keys = [node.get('{http://schemas.android.com/apk/res/android}key') for node in preferences.iter()]
        self.assertIn('launcher_transparency_enabled', keys)
        self.assertIn('launcher_panel_opacity', keys)
        for source_path in ('java/git/artdeell/mojo/fragments/MainMenuFragment.java',
                            'java/git/artdeell/mojo/prefs/screens/SettingsWorkspaceFragment.java'):
            self.assertIn('launcher_transparency_enabled',
                          (MAIN / source_path).read_text())

    def test_application_id_and_orbit_logo_assets(self):
        gradle = (ROOT / 'app_mojo/build.gradle').read_text()
        self.assertIn('applicationId "net.ol.orbitlauncher"', gradle)
        self.assertIn('net.ol.orbitlauncher.scoped.gamefolder', gradle)
        self.assertIn('R.drawable.ic_orbit_logo',
                      (MAIN / 'java/git/artdeell/mojo/instances/InstanceIconProvider.java').read_text())
        self.assertFalse((MAIN / 'res/drawable/ic_grass_block.xml').is_file())
        self.assertTrue((MAIN / 'res/drawable-nodpi/ic_orbit_logo.png').read_bytes().startswith(b'\x89PNG'))
        self.assertTrue((ROOT / 'branding/orbit-icon.png').read_bytes().startswith(b'\x89PNG'))
        # The classic mark keeps its transparency so the intro and cards can overlay it.
        # IHDR byte 25 is the PNG color type; 6 means 8-bit RGBA with an alpha channel.
        header = (MAIN / 'res/drawable-nodpi/ic_orbit_logo.png').read_bytes()[:26]
        self.assertEqual(header[25], 6)
        for layout in ('layout/fragment_select_auth_method.xml', 'layout-land/fragment_select_auth_method.xml'):
            self.assertIn('@drawable/ic_orbit_logo', (MAIN / 'res' / layout).read_text())

    def test_update_notice_and_same_origin_download_are_wired(self):
        source = (MAIN / 'java/git/artdeell/mojo/updates/AppUpdateChecker.java').read_text()
        for token in ('releases/latest', 'PREF_NOTICED_RELEASE', 'APK_DOWNLOAD_URL',
                      'DOWNLOAD_SITE_URL', 'checkForUpdate'):
            self.assertIn(token, source)
        self.assertIn('download/latest.apk', source)
        page = (ROOT / 'docs/app.js').read_text()
        self.assertIn("fetch('release.json'", page)
        self.assertNotIn('api.github.com', page)
        workflow = (ROOT / '.github/workflows/download-site.yml').read_text()
        for token in ('types: [published]', 'latest.apk', 'release.json', 'deploy-pages'):
            self.assertIn(token, workflow)

    def test_editor_save_defers_opacity_until_save(self):
        source = (MAIN / 'java/git/artdeell/mojo/launcher/LauncherEditorFragment.java').read_text()
        start = source.index('public void onStopTrackingTouch')
        end = source.index('\n            }', start)
        self.assertNotIn('LauncherLayout.setOpacity', source[start:end])
        save = source[source.index('private void saveLayout()'):]
        self.assertIn('LauncherLayout.setOpacity', save)
        self.assertLess(save.index('if (!saved)'), save.index('LauncherLayout.setOpacity'))

    def test_notification_vector_has_alpha_facets(self):
        android = '{http://schemas.android.com/apk/res/android}'
        icon = ET.parse(MAIN / 'res/drawable/ic_orbit_notification.xml')
        colors = [node.get(android + 'fillColor') for node in icon.iter('path')]
        self.assertEqual(colors, ['#FFFFFFFF', '#FFFFFFFF', '#D9FFFFFF', '#A6FFFFFF'])
        for source_path in ('java/git/artdeell/mojo/services/GameService.java',
                            'java/git/artdeell/mojo/services/ProgressService.java',
                            'java/git/artdeell/mojo/utils/NotificationUtils.java'):
            self.assertIn('R.drawable.ic_orbit_notification', (MAIN / source_path).read_text())

    def test_spinner_and_chip_text_stays_within_bounds(self):
        android = '{http://schemas.android.com/apk/res/android}'
        account_row = ET.parse(MAIN / 'res/layout/item_account.xml').getroot()
        username = next(node for node in account_row.iter()
                        if node.get(android + 'id') == '@+id/account_item')
        self.assertEqual(username.get(android + 'maxLines'), '1')
        self.assertEqual(username.get(android + 'ellipsize'), 'end')
        version_row = ET.parse(MAIN / 'res/layout/item_version_profile_layout.xml').getroot()
        self.assertEqual(version_row.get(android + 'maxLines'), '1')
        self.assertEqual(version_row.get(android + 'ellipsize'), 'end')
        dashboard = ET.parse(MAIN / 'res/layout-land/fragment_launcher.xml')
        spinner = next(node for node in dashboard.iter()
                       if node.get(android + 'id') == '@+id/mc_version_spinner')
        self.assertEqual(spinner.get(android + 'maxLines'), '1')
        ids = [node.get(android + 'id') for node in dashboard.iter()]
        self.assertIn('@+id/orbit_loader_summary', ids)

    def test_download_page_has_safe_unpublished_state(self):
        metadata = json.loads((ROOT / 'docs/release.json').read_text())
        self.assertIsNone(metadata['download_url'])
        page = (ROOT / 'docs/app.js').read_text()
        self.assertIn('setDownloadAvailable(false)', page)
        self.assertIn('first APK release', page)

    def test_legacy_migration_does_not_trust_the_whole_namespace(self):
        source = (MAIN / 'java/git/artdeell/mojo/tasks/DataMigrator.java').read_text()
        self.assertIn('git.artdeell.mjlaunch.scoped.gamefolder', source)
        self.assertIn('git.artdeell.mojo.scoped.gamefolder', source)
        self.assertNotIn('authority.contains("git.artdeell")', source)
        activity = (MAIN / 'java/git/artdeell/mojo/LauncherActivity.java').read_text()
        self.assertIn('"git.artdeell.mjlaunch"', activity)


if __name__ == '__main__':
    unittest.main()
