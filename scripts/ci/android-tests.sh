#!/usr/bin/env bash
set -euo pipefail
: "${ANDROID_HOME:?ANDROID_HOME is required}"
result_dir="${RUNNER_TEMP:-/tmp}/figurr-tests"
mkdir -p "$result_dir"
export PATH="$ANDROID_HOME/platform-tools:$ANDROID_HOME/emulator:$PATH"
export ANDROID_AVD_HOME="${RUNNER_TEMP:-/tmp}/figurr-avd"
mkdir -p "$ANDROID_AVD_HOME/figurr-ci.avd"
printf 'avd.ini.encoding=UTF-8\npath=%s/figurr-ci.avd\ntarget=android-36\n' "$ANDROID_AVD_HOME" > "$ANDROID_AVD_HOME/figurr-ci.ini"
cat > "$ANDROID_AVD_HOME/figurr-ci.avd/config.ini" <<EOF
AvdId=figurr-ci
avd.ini.displayname=Figurr Android 16 CI
abi.type=x86_64
tag.id=google_apis
tag.display=Google APIs
image.sysdir.1=$ANDROID_HOME/system-images/android-36/google_apis/x86_64/
hw.cpu.arch=x86_64
hw.cpu.ncore=2
hw.ramSize=2048
hw.gpu.enabled=yes
hw.gpu.mode=swiftshader_indirect
hw.lcd.width=480
hw.lcd.height=960
hw.lcd.density=240
hw.keyboard=yes
hw.audioInput=no
hw.audioOutput=no
disk.dataPartition.size=2G
showDeviceFrame=no
fastboot.forceColdBoot=yes
EOF
if [[ -e /dev/kvm ]]; then sudo chmod a+rw /dev/kvm; fi
adb start-server
emulator -avd figurr-ci -port 5554 -no-window -no-audio -no-snapshot -no-boot-anim -gpu swiftshader_indirect -no-metrics > "$result_dir/emulator.log" 2>&1 &
emulator_pid=$!
cleanup() {
  result=$?
  if [[ "$result" != 0 ]]; then tail -100 "$result_dir/emulator.log" >&2; fi
  adb -s emulator-5554 emu kill >/dev/null 2>&1 || true
  kill "$emulator_pid" 2>/dev/null || true
  exit "$result"
}
trap cleanup EXIT
booted=false
for ((attempt=0; attempt<120; attempt++)); do
  if ! kill -0 "$emulator_pid" 2>/dev/null; then echo '::error::Android emulator exited during startup.'; exit 1; fi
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
