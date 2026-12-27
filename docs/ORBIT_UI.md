# Orbit UI — mockup twin layout

The launcher screens now follow the mockups in `design-mockups/` exactly:
scenic sunset floating-island wallpaper, ORBIT wordmark top-left, vertical
glass icon rail top-right, dark violet glassmorphism Material panels with
pale borders, cyan-to-violet gradient pill buttons, cyan sliders/switches,
and the bottom-centre pill dock (account chip, circular glowing Play button,
settings chip, search chip) with Vulkan / RAM / loader chips above it.

## Mockups

| File | Screen |
| --- | --- |
| `01-dashboard-home.jpg` | Dashboard / home |
| `02-versions-profiles.jpg` | Versions → Profiles |
| `03-mods.jpg` | Mods browse (Modrinth) + installed panel |
| `04-modpacks.jpg` | Modpacks (featured + grid + import) |
| `05-settings.jpg` | Settings (Launcher / Video / Controls / Java cards) |
| `06-tools.jpg` | Tools grid |
| `07-account-login.jpg` | Account sign-in |
| `08-installed-mods-manager.jpg` | Installed mods manager |
| `09-profile-editor.jpg` | Profile editor |
| `10-mod-version-picker.jpg` | Mod version picker (groups, compatibility, dependencies) |
| `11-signin-details.jpg` | Sign-in details (Microsoft / Local offline / Ely.by forms) |
| `12-loader-installer.jpg` | Loader installer (Fabric / Quilt / Forge / NeoForge / OptiFine) |
| `13-runtime-java-manager.jpg` | Runtime manager + Java installer list |
| `14-launcher-editor.jpg` | Launcher editor (dashboard preview + button palette) |
| `15-files-downloads-logs.jpg` | Game files, downloads progress and logs |
| `16-custom-controls.jpg` | Custom controls editor over the game scene |

## Where each screen lives

Runtime (Views, used by the current build):

| Screen | Layout | Mockup |
| --- | --- | --- |
| Shell (wallpaper, wordmark, rail, account chip) | `layout-land/activity_mojo_ui.xml`, `layout/activity_mojo_ui.xml` | all |
| Dashboard + tools overlay | `layout-land/fragment_launcher.xml`, `layout/fragment_launcher.xml` | 01, 06 |
| Profiles popup | `layout/spinner_mc_version.xml`, `item_version_profile_layout.xml` | 02 |
| Mods browse | `fragment_mods_download.xml`, `item_download_project.xml` | 03 |
| Modpacks | `fragment_mod_search.xml`, `view_mod.xml` | 04 |
| Settings | `fragment_settings_workspace.xml` + `LauncherPreference*Fragment` | 05 |
| Sign-in | `fragment_select_auth_method.xml` (+land), `fragment_local_login.xml` | 07, 11 |
| Installed mods | `fragment_installed_mods.xml`, `item_installed_content.xml` | 08 |
| Profile editor | `fragment_instance_editor.xml`, `fragment_profile_type.xml` | 09 |
| Version picker / loader installer | `fragment_mod_version_list.xml`, `fragment_fabric_install.xml` | 10, 12 |
| Runtime manager | `MultiRTConfigDialog` (Tools tiles + Java settings) | 13 |
| Launcher editor | `fragment_launcher_editor.xml` | 14 |
| Game files | `fragment_file_selector.xml`; downloads `ProgressLayout`; logs `view_logger.xml` | 15 |
| Custom controls / gamepad | `activity_custom_controls.xml`, `fragment_controller_remapper.xml` | 16 |

Shared tokens live in `res/drawable/orbit_*.xml` and
`launcher_workspace_card.xml` (glass panel), so every screen above updates
from the same gradients, radii and borders. Default wallpaper art is
`res/drawable-nodpi/orbit_wallpaper.jpg`; a custom Tools wallpaper
(video/image) replaces it on all launcher screens.

Jetpack Compose Material 3 twin (same tokens, parameter-driven):

| File | Contents |
| --- | --- |
| `git/artdeell/mojo/orbit/ui/OrbitTheme.kt` | Theme, wallpaper, glass panel, gradient button, wordmark, chips, Play FAB, rail, dock |
| `git/artdeell/mojo/orbit/ui/OrbitDashboard.kt` | Dashboard, tools, profiles, mods, modpacks, account |
| `git/artdeell/mojo/orbit/ui/OrbitScreens.kt` | Settings, installed mods, profile editor, version picker, sign-in details, loader installer, runtime manager, launcher editor, files/logs, custom controls |

## Why the shipped build still uses Views

The app targets API 21 and deliberately avoids the Compose runtime (large
method count, newer baseline) in the release build. The dashboard, rail,
dock and sign-in were rebuilt in the existing Fragment/View stack to the
same pixel tokens, and the full Compose twin sits in the `orbit/ui`
package ready to enable:

```groovy
// app_mojo/build.gradle — opt-in only
plugins {
    id 'org.jetbrains.kotlin.android' version '2.0.21'
    id 'org.jetbrains.kotlin.plugin.compose' version '2.0.21'
}
android {
    kotlinOptions { jvmTarget = '17' }
    buildFeatures { compose true }
    compileOptions { sourceCompatibility JavaVersion.VERSION_17; targetCompatibility JavaVersion.VERSION_17 }
}
dependencies {
    implementation platform('androidx.compose:compose-bom:2024.10.01')
    implementation 'androidx.compose.ui:ui'
    implementation 'androidx.compose.material3:material3'
    debugImplementation 'androidx.compose.ui:ui-tooling'
}
// then host screens with a ComposeView inside the existing fragments,
// e.g. MainMenuFragment -> OrbitDashboardScreen(...existing callbacks...)
```

Until that opt-in is flipped, the `.kt` files are ignored by `javac` and
have no effect on builds, APK size, or behaviour.
