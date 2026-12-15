#!/usr/bin/env bash
set -euo pipefail
: "${ANDROID_HOME:?ANDROID_HOME is required}"
result_dir="${RUNNER_TEMP:-/tmp}/figurr-tests"
mkdir -p "$result_dir"
export PATH="$ANDROID_HOME/platform-tools:$ANDROID_HOME/emulator:$PATH"
avdmanager="$ANDROID_HOME/cmdline-tools/latest/bin/avdmanager"
printf 'no\n' | "$avdmanager" create avd --force --name figurr-ci --package 'system-images;android-36;google_apis;x86_64'
if [[ -e /dev/kvm ]]; then sudo chmod a+rw /dev/kvm; fi
emulator -avd figurr-ci -port 5554 -no-window -no-audio -no-snapshot -no-boot-anim -gpu swiftshader_indirect -no-metrics > "$result_dir/emulator.log" 2>&1 &
emulator_pid=$!
trap 'adb -s emulator-5554 emu kill >/dev/null 2>&1 || true; kill "$emulator_pid" 2>/dev/null || true' EXIT
timeout 180s adb -s emulator-5554 wait-for-device
booted=false
for ((attempt=0; attempt<120; attempt++)); do
  if [[ "$(adb -s emulator-5554 shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" == 1 ]]; then booted=true; break; fi
  sleep 2
done
if [[ "$booted" != true ]]; then echo '::error::Android emulator did not boot.'; exit 1; fi
adb -s emulator-5554 shell input keyevent 82
adb -s emulator-5554 shell settings put global window_animation_scale 0
adb -s emulator-5554 shell settings put global transition_animation_scale 0
adb -s emulator-5554 shell settings put global animator_duration_scale 0
adb -s emulator-5554 install -r app/build/outputs/apk/debug/app-debug.apk
adb -s emulator-5554 install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
timeout 240s adb -s emulator-5554 shell am instrument -w com.danifaust.figurr.test/android.test.InstrumentationTestRunner | tee "$result_dir/instrumented.log"
grep -Eq '^OK \([0-9]+ tests\)' "$result_dir/instrumented.log"
if grep -Eq 'FAILURES!!!|INSTRUMENTATION_FAILED|Process crashed' "$result_dir/instrumented.log"; then exit 1; fi
