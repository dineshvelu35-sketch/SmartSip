#!/usr/bin/env bash
# Runs the instrumentation suite on the running emulator and always collects logcat + failure screenshots.
set -u
mkdir -p build-artifacts
adb logcat -c
./gradlew --no-daemon connectedDebugAndroidTest
status=$?
adb logcat -d -v time > build-artifacts/logcat.txt 2>&1
grep -n "FATAL EXCEPTION" -A25 build-artifacts/logcat.txt > build-artifacts/crashes.txt 2>&1 || true
mkdir -p build-artifacts/screenshots
for f in $(adb shell run-as com.smartsip.dailygk.debug ls files/screenshots 2>/dev/null | tr -d '\r'); do
  adb exec-out run-as com.smartsip.dailygk.debug cat "files/screenshots/$f" > "build-artifacts/screenshots/$f" || true
done
adb exec-out screencap -p > build-artifacts/final_screen.png 2>/dev/null || true
echo "=== CRASHES (FATAL EXCEPTION) ==="; head -120 build-artifacts/crashes.txt
echo "=== APP LOG (our process only, warnings and errors) ==="
for pid in $(grep -o "Start proc [0-9]*:com.smartsip.dailygk.debug" build-artifacts/logcat.txt | grep -o "[0-9]*:" | tr -d ':' | sort -u); do
  grep -E "\( *$pid\)" build-artifacts/logcat.txt | grep -E " [EWF]/| I/(System.err|AndroidRuntime|DatabaseSeeder)" | grep -v "ziparchive" | cut -c1-300 | head -60
done
echo "=== PROCESS/ACTIVITY STARTS ==="
grep -E "Start proc .*smartsip|START u0.*smartsip|Displayed com.smartsip|ActivityTaskManager.*smartsip|Force stopping com.smartsip|Killing .*smartsip|Process .*smartsip.* has died" build-artifacts/logcat.txt | cut -c1-320 | head -40
exit $status
