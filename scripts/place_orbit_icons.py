#!/usr/bin/env python3
"""Place the committed Orbit logo artwork into the asset locations shipped in the APK.

The launcher, notification and website marks come from branding/. The per-density
mipmap icons and the intro PNG are committed directly; this script refreshes the
remaining single-file copies so a logo update only needs one edit plus this run.
"""
from pathlib import Path
import shutil

ROOT = Path(__file__).resolve().parents[1]
LOGO = ROOT / 'branding/orbit-icon.png'
MARK = ROOT / 'branding/orbit-icon.svg'

PNG_TARGETS = [
    ROOT / 'app_mojo/src/main/assets/mojo.png',
    ROOT / 'app_mojo/src/main/ic_launcher-playstore.png',
    ROOT / 'app_mojo/src/nightlyIntro/assets/orbit_intro/orbit-icon.png',
    ROOT / 'app_mojo/src/main/res/drawable-nodpi/ic_orbit_logo.png',
]

SVG_TARGETS = [
    ROOT / 'docs/icon.svg',
]


def main():
    for target in PNG_TARGETS:
        target.parent.mkdir(parents=True, exist_ok=True)
        shutil.copyfile(LOGO, target)
    for target in SVG_TARGETS:
        target.parent.mkdir(parents=True, exist_ok=True)
        target.write_text(MARK.read_text())
    print('Orbit logo placed at:', ', '.join(str(t.relative_to(ROOT)) for t in PNG_TARGETS + SVG_TARGETS))


if __name__ == '__main__':
    main()
