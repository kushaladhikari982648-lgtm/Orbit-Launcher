<div align="center">
  <img src="branding/orbit-icon.png" width="128" alt="Orbit Launcher icon">
  <h1>Orbit Launcher</h1>
  <p>A Minecraft: Java Edition launcher for Android.</p>
  <p><a href="https://github.com/kushaladhikari982648-lgtm/Orbit-Launcher/actions/workflows/android.yml">Test builds</a> · <a href="https://github.com/kushaladhikari982648-lgtm/Orbit-Launcher/issues">Report an issue</a> · <a href="https://github.com/kushaladhikari982648-lgtm/Orbit-Launcher/releases">Releases</a></p>
</div>

## About

Orbit Launcher is an Android launcher for Minecraft: Java Edition, built on MojoLauncher and its PojavLauncher heritage. You need your own Minecraft account and a compatible device. Game, renderer, and mod compatibility varies by device and version.

## Features

- Landscape launcher with profiles, settings, and tools.
- Minecraft profile management and support for popular mod loaders.
- Search Modrinth for mods, resource packs, and shaders and install a version into the selected profile. Check the Minecraft version, loader, and required dependencies before installing; dependencies are not installed automatically.
- Browse and import modpacks using the launcher's existing modpack tools.
- View, enable, disable, and delete installed mod files in the selected profile; view and delete downloaded resource and shader packs.
- Custom controls, Java installer, game-directory access, and log sharing.

These changes are under development and need testing on Android devices. Downloads require an internet connection; CurseForge support requires an API key at build time.

On supported Android file managers, the launcher’s document-provider entry is named **Orbit Launcher**. Existing files stay in their current storage location; Android may still show the application ID in the physical `Android/data` path.

## Test builds

Test APKs are GitHub Actions artifacts, not releases. Open [Android CI](https://github.com/kushaladhikari982648-lgtm/Orbit-Launcher/actions/workflows/android.yml), select a successful run for the branch you want to test, and download **app-debug** for the full build or **app-debug-noruntime** for the build without a bundled runtime. GitHub may require you to sign in to download artifacts. Debug builds use a debug signing key and may not update an app signed with a different key. Back up your game data before testing.

## Building

Install JDK 17, Android SDK 36 and the Android NDK required by the Gradle configuration. Clone with submodules, then run:

```sh
git submodule update --init --recursive
./gradlew :app_mojo:assembleFullDebug
```

The APK is generated under `app_mojo/build/outputs/apk/full/debug/`. On Windows use `gradlew.bat`; native sources also require the platform-specific setup described by the project build configuration.

## Credits and license

This codebase is based on [MojoLauncher](https://github.com/MojoLauncher/MojoLauncher), which builds on [PojavLauncher](https://github.com/PojavLauncherTeam/PojavLauncher). The launcher icon comes from the linked [reference repository](https://github.com/kushaladhikari982648-lgtm/issues). Thank you to all upstream contributors and the authors of the included components. See [LICENSE](LICENSE) and the notices in `app_mojo/src/main/assets/licenses` for license information.
