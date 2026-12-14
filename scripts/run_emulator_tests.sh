#!/usr/bin/env bash
# Runs the instrumentation suite on the running emulator and always collects logcat + failure screenshots.
set -u
mkdir -p build-artifacts
adb logcat -c
./gradlew --no-daemon connectedDebugAndroidTest
status=$?
adb logcat -d -v time > build-artifacts/logcat.txt 2>&1
grep -n "FATAL EXCEPTION" -A25 build-artifacts/logcat.txt > build-artifacts/crashes.txt 2>&1 || true
adb pull /sdcard/Android/data/com.smartsip.dailygk.debug/files/screenshots build-artifacts/screenshots >/dev/null 2>&1 || true
adb exec-out screencap -p > build-artifacts/final_screen.png 2>/dev/null || true
echo "=== CRASHES (FATAL EXCEPTION) ==="; head -120 build-artifacts/crashes.txt
echo "=== APP LOG (smartsip / AndroidRuntime / ActivityTaskManager) ==="; grep -E "smartsip|AndroidRuntime|DatabaseSeeder|ActivityTaskManager.*START|Process .* died" build-artifacts/logcat.txt | head -80
exit $status
