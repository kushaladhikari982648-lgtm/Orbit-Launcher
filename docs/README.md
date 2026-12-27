# Orbit download site

The site is designed for GitHub Pages and uses the free project URL:

`https://kushaladhikari982648-lgtm.github.io/Orbit-Launcher/`

After this workflow is on the default branch, enable **Settings → Pages → Build and deployment → GitHub Actions** in the repository. The `download-site.yml` workflow deploys the site on a published release, on relevant default-branch documentation changes, or manually with **Run workflow**. A deployment that tries to download an APK requires at least one published release containing an APK.

The workflow downloads the newest full APK from the latest published release, stores it as `download/latest.apk`, and writes `release.json`. If only a no-runtime APK is available, the page says that a separate runtime is required. The page reads local metadata, so its download button does not redirect to GitHub. No APK binary is committed to this repository; before the first deployment, the button remains disabled.
