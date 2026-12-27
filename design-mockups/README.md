# Orbit Launcher design mockups

16:9 landscape mockups that define the launcher UI. The app is built to
match these images token for token (wallpaper, ORBIT wordmark, right icon
rail, glass panels, cyan→violet gradient buttons, bottom pill dock).

Generated so far:

- `01-dashboard-home.jpg` — dashboard / home
- `02-versions-profiles.jpg` — versions → profiles
- `03-mods.jpg` — mods browse + installed panel
- `04-modpacks.jpg` — modpacks
- `05-settings.jpg` — settings cards
- `06-tools.jpg` — tools grid
- `07-account-login.jpg` — account sign-in
- `08-installed-mods-manager.jpg` — installed mods manager
- `09-profile-editor.jpg` — profile editor

Remaining screens (`10-mod-version-picker`, `11-signin-details`,
`12-loader-installer`, `13-runtime-java-manager`, `14-launcher-editor`,
`15-files-downloads-logs`, `16-custom-controls`) hit the image
generation limit for that turn and are generated in the following
session using the same prompts/style; their layouts already exist as
Compose screens in `app_mojo/src/main/java/git/artdeell/mojo/orbit/ui/OrbitScreens.kt`.

See `docs/ORBIT_UI.md` for the screen-by-screen mapping between
mockups, layouts and Compose screens.
