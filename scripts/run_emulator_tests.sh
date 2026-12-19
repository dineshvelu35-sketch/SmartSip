#!/usr/bin/env bash
# Runs the instrumentation suite on the running emulator and always collects logcat + failure screenshots.
set -u
mkdir -p build-artifacts
adb logcat -c
# Emulator system apps (Pixel Launcher) can raise ANR dialogs that cover our screenshots; they are not app errors.
adb shell settings put global hide_error_dialogs 1 || true
adb shell am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS >/dev/null 2>&1 || true
# Hard cap so a hung test still leaves time to collect and print logcat below.
timeout 20m ./gradlew --no-daemon connectedDebugAndroidTest
status=$?

# Second pass: Android's own forced dark mode on, phone in dark mode. The Light theme must stay
# light (ThemeInversionTest.lightThemeSurvivesForcedDark). The setting is read at app start,
# which is why this is a separate run.
adb shell setprop debug.hwui.force_dark true
adb shell cmd uimode night yes
timeout 8m ./gradlew --no-daemon connectedDebugAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.class=com.smartsip.dailygk.ThemeInversionTest
forced=$?
adb shell setprop debug.hwui.force_dark false
adb shell cmd uimode night no
[ $status -eq 0 ] && status=$forced
adb logcat -d -v time > build-artifacts/logcat.txt 2>&1
grep -n "FATAL EXCEPTION" -A25 build-artifacts/logcat.txt > build-artifacts/crashes.txt 2>&1 || true
adb pull /data/local/tmp/smartsip_screens build-artifacts/screenshots >/dev/null 2>&1 || true
adb exec-out screencap -p > build-artifacts/final_screen.png 2>/dev/null || true
echo "=== CRASHES (FATAL EXCEPTION) ==="; head -120 build-artifacts/crashes.txt
echo "=== APP LOG (our process only, warnings and errors) ==="
for pid in $(grep -o "Start proc [0-9]*:com.smartsip.dailygk.debug" build-artifacts/logcat.txt | grep -o "[0-9]*:" | tr -d ':' | sort -u); do
  grep -E "\( *$pid\)" build-artifacts/logcat.txt | grep -E " [EWF]/| I/(System.err|AndroidRuntime|DatabaseSeeder)" | grep -vE "ziparchive|AndroidXTracer|ClassLoaderContext|OpenGLRenderer|WindowOnBackDispatcher|CPU variant" | cut -c1-300 | head -150
done
echo "=== PROCESS/ACTIVITY STARTS ==="
grep -E "Start proc .*smartsip|START u0.*smartsip|Displayed com.smartsip|ActivityTaskManager.*smartsip|Force stopping com.smartsip|Killing .*smartsip|Process .*smartsip.* has died" build-artifacts/logcat.txt | cut -c1-320 | head -40
exit $status
