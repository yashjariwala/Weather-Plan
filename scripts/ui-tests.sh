#!/usr/bin/env bash
# Boots an Android emulator (if none is running), runs every Compose UI test, then the
# Maestro tap-through flows in .maestro/ (offers to install Maestro if it is missing).
#
#   scripts/ui-tests.sh            # first AVD found
#   scripts/ui-tests.sh Pixel_8    # a specific AVD
#   KEEP_EMULATOR=1 scripts/ui-tests.sh   # leave the emulator running afterwards
#
# Exit code is Gradle's, so this works in CI too. Report: app/build/reports/androidTests/connected/
set -euo pipefail

cd "$(dirname "$0")/.."
SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/Library/Android/sdk}}"
ADB="$SDK/platform-tools/adb"
EMULATOR="$SDK/emulator/emulator"
[ -x "$ADB" ] || { echo "adb not found under $SDK. Set ANDROID_HOME." >&2; exit 1; }

# Only emulators: a phone on Wireless debugging would also pick up the tests (and get the app reinstalled).
serial=$("$ADB" devices | awk '/^emulator-[0-9]+\tdevice$/ {print $1; exit}')
started=""

if [ -z "$serial" ]; then
  avd="${1:-$("$EMULATOR" -list-avds | head -1)}"
  [ -n "$avd" ] || { echo "No AVD found. Create one in Android Studio > Device Manager." >&2; exit 1; }
  echo "Booting emulator '$avd'..."
  "$EMULATOR" -avd "$avd" -no-snapshot-save -no-boot-anim >/dev/null 2>&1 &
  started=1
  # The new emulator appears as emulator-NNNN once adb sees it.
  for _ in $(seq 1 60); do
    serial=$("$ADB" devices | awk '/^emulator-[0-9]+\t/ {print $1; exit}')
    [ -n "$serial" ] && break
    sleep 2
  done
  [ -n "$serial" ] || { echo "Emulator didn't appear in adb." >&2; exit 1; }
fi

echo "Waiting for $serial to finish booting..."
"$ADB" -s "$serial" wait-for-device
for _ in $(seq 1 120); do
  [ "$("$ADB" -s "$serial" shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = "1" ] && break
  sleep 2
done

cleanup() {
  if [ -n "$started" ] && [ -z "${KEEP_EMULATOR:-}" ]; then
    "$ADB" -s "$serial" emu kill >/dev/null 2>&1 || true
  fi
}
trap cleanup EXIT

echo "Running UI tests on $serial..."
status=0
ANDROID_SERIAL="$serial" ./gradlew connectedDebugAndroidTest || status=$?

# One line per test class: "WeatherPlanScreenTest: 15 tests, 0 failures"
for f in app/build/outputs/androidTest-results/connected/debug/TEST-*.xml; do
  [ -e "$f" ] || continue
  sed -n 's/.*<testsuite name="\([^"]*\)" tests="\([0-9]*\)" failures="\([0-9]*\)".*/\1: \2 tests, \3 failures/p' "$f" | sed 's/.*\.//'
done
echo "Full report: app/build/reports/androidTests/connected/debug/index.html"

# ---- Tap-through flows (.maestro/): the real app with live data, driven like a user ----
MAESTRO="$HOME/.maestro/bin/maestro"
export MAESTRO_CLI_NO_ANALYTICS=1 MAESTRO_CLI_ANALYSIS_NOTIFICATION_DISABLED=true

install_maestro() {
  # The official release zip, unpacked to ~/.maestro. Unlike Maestro's own installer this
  # doesn't edit ~/.zshrc or ~/.bash_profile; we call it by full path instead.
  local tmp; tmp=$(mktemp -d)
  curl -fL --progress-bar -o "$tmp/maestro.zip" https://github.com/mobile-dev-inc/maestro/releases/latest/download/maestro.zip
  unzip -qt "$tmp/maestro.zip" >/dev/null
  unzip -qo "$tmp/maestro.zip" -d "$tmp"
  mkdir -p "$HOME/.maestro" && cp -R "$tmp/maestro/." "$HOME/.maestro/"
  rm -rf "$tmp"
}

if [ ! -x "$MAESTRO" ] && command -v maestro >/dev/null; then MAESTRO=$(command -v maestro); fi
if [ ! -x "$MAESTRO" ]; then
  if [ -n "${INSTALL_MAESTRO:-}" ]; then
    answer=y
  elif [ -t 0 ]; then
    read -r -p "Maestro isn't installed. It runs the tap-through flows (~350 MB, from github.com/mobile-dev-inc/maestro). Install it now? [y/N] " answer
  else
    answer=n
  fi
  case "$answer" in
    [yY]*) install_maestro ;;
    *) echo "Skipping tap-through flows (set INSTALL_MAESTRO=1 to install without asking)."; exit $status ;;
  esac
fi

# Maestro needs Java 17+; fall back to the one bundled with Android Studio.
if ! java -version >/dev/null 2>&1; then
  export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
fi

echo "Installing the debug app and running tap-through flows..."
ANDROID_SERIAL="$serial" ./gradlew installDebug -q   # the instrumented run above uninstalls it
"$MAESTRO" --device "$serial" test .maestro || status=$?
exit $status
