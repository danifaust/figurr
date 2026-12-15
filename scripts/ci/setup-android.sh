#!/usr/bin/env bash
set -euo pipefail
: "${ANDROID_HOME:?ANDROID_HOME is required}"
tools="$ANDROID_HOME/cmdline-tools/latest/bin"
install_package() {
  if [[ -x "$tools/android" ]]; then
    "$tools/android" --sdk="$ANDROID_HOME" sdk install "$1"
  else
    "$tools/sdkmanager" --sdk_root="$ANDROID_HOME" "$2"
  fi
}
[[ -f "$ANDROID_HOME/platforms/android-36/android.jar" ]] || install_package platforms/android-36 'platforms;android-36'
[[ -x "$ANDROID_HOME/build-tools/35.0.0/aapt2" ]] || install_package build-tools/35.0.0 'build-tools;35.0.0'
[[ -f "$ANDROID_HOME/ndk/27.0.12077973/build/cmake/android.toolchain.cmake" ]] || install_package ndk/27.0.12077973 'ndk;27.0.12077973'
[[ -x "$ANDROID_HOME/cmake/3.22.1/bin/cmake" ]] || install_package cmake/3.22.1 'cmake;3.22.1'
if [[ "${1:-}" == --emulator ]]; then
  [[ -x "$ANDROID_HOME/emulator/emulator" ]] || install_package emulator emulator
  [[ -f "$ANDROID_HOME/system-images/android-36/google_apis/x86_64/system.img" ]] || install_package system-images/android-36/google_apis/x86_64 'system-images;android-36;google_apis;x86_64'
fi
