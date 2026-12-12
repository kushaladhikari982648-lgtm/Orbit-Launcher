#!/usr/bin/env bash
# Runs against a fresh CI emulator, not a user's device: the uninstall clears emulator-only data.
set -euo pipefail
pkg=git.artdeell.mjlaunch.debug
full=app_mojo/build/outputs/apk/full/debug/app_mojo-full-debug.apk
noruntime=app_mojo/build/outputs/apk/noruntime/debug/app_mojo-noruntime-debug.apk

failure_logs() {
  echo '--- activity state ---'
  adb shell dumpsys activity activities || true
  echo '--- launcher crash logs ---'
  adb logcat -d -v threadtime | grep -E -A 35 'FATAL EXCEPTION|AndroidRuntime|MojoCrashReport|FatalErrorActivity' || true
}
trap 'failure_logs' ERR

launch_and_check() {
  adb logcat -c
  adb shell am start -W -n "$pkg/git.artdeell.mojo.TestStorageActivity"
  # Allow asynchronous startup and fragment inflation to complete.
  local i
  for i in $(seq 1 30); do
    if adb shell dumpsys activity activities | grep -qE 'mResumedActivity.*git.artdeell.mojo.LauncherActivity|topResumedActivity.*git.artdeell.mojo.LauncherActivity'; then
      break
    fi
    sleep 1
  done
  adb shell dumpsys activity activities | grep -E 'mResumedActivity.*git.artdeell.mojo.LauncherActivity|topResumedActivity.*git.artdeell.mojo.LauncherActivity'
  sleep 5
  adb shell pidof "$pkg:launcher"
  if adb logcat -d -v brief | grep -E 'FATAL EXCEPTION|MojoCrashReport|START.*git.artdeell.mojo.FatalErrorActivity'; then
    echo 'Fatal startup error detected' >&2
    return 1
  fi
}

adb uninstall "$pkg" >/dev/null 2>&1 || true
adb install "$full"
adb shell pm grant "$pkg" android.permission.POST_NOTIFICATIONS
launch_and_check
adb shell am force-stop "$pkg"
# Verify both nightly flavours can update each other without a signature/version error.
adb install -r "$noruntime"
launch_and_check
