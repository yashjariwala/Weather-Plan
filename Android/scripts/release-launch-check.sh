#!/usr/bin/env bash
# Builds the R8 release APK, installs it on a running emulator and checks the app opens
# without crashing. A release build can compile fine and still crash at launch (R8 once
# did exactly that here), so CI runs this on every push.
#
#   scripts/release-launch-check.sh
#
# Needs a running emulator. The APK is signed with the local debug key, only for this check.
set -euo pipefail

cd "$(dirname "$0")/.."
SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/Library/Android/sdk}}"
ADB="$SDK/platform-tools/adb"
APKSIGNER="$(ls -d "$SDK"/build-tools/*/ | sort -V | tail -1)apksigner"
PACKAGE=com.weatherplan.app

# Only emulators: never reinstall the app on a real phone.
serial=$("$ADB" devices | awk '/^emulator-[0-9]+\tdevice$/ {print $1; exit}')
[ -n "$serial" ] || { echo "No running emulator. Start one first." >&2; exit 1; }
adb() { "$ADB" -s "$serial" "$@"; }

./gradlew assembleRelease

keystore="$HOME/.android/debug.keystore"
if [ ! -f "$keystore" ]; then
  mkdir -p "$HOME/.android"
  keytool -genkeypair -keystore "$keystore" -storepass android -alias androiddebugkey -keypass android \
    -keyalg RSA -validity 10000 -dname "CN=Android Debug,O=Android,C=US" >/dev/null
fi
signed=app/build/outputs/apk/release/app-release-launch-check.apk
"$APKSIGNER" sign --ks "$keystore" --ks-pass pass:android --out "$signed" \
  app/build/outputs/apk/release/app-release-unsigned.apk

adb uninstall "$PACKAGE" >/dev/null 2>&1 || true   # a debug install has a different signature
adb install "$signed" >/dev/null
adb logcat -c
adb shell am start -W -n "$PACKAGE/.MainActivity" >/dev/null
sleep 8   # long enough for the first screen and the first network calls

crash=$(adb logcat -d -b crash 2>/dev/null | grep -A20 "Process: $PACKAGE" || true)
if [ -n "$crash" ] || [ -z "$(adb shell pidof "$PACKAGE" | tr -d '\r')" ]; then
  echo "Release build crashed or closed at launch:" >&2
  echo "${crash:-"(no crash log, but the process is gone)"}" >&2
  exit 1
fi
echo "Release build launched and is still running."
