#!/usr/bin/env bash
set -euo pipefail
sdk="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-/usr/local/lib/android/sdk}}"
export ANDROID_HOME="$sdk"
echo "Android SDK: $sdk"
echo "ANDROID_HOME=$sdk" >> "$GITHUB_ENV"
echo "ANDROID_SDK_ROOT=$sdk" >> "$GITHUB_ENV"
missing=()
[[ -f "$sdk/platforms/android-35/android.jar" ]] || missing+=('platforms;android-35')
[[ -x "$sdk/build-tools/35.0.0/apksigner" && -x "$sdk/build-tools/35.0.0/zipalign" && -x "$sdk/build-tools/35.0.0/aapt" ]] || missing+=('build-tools;35.0.0')
if (( ${#missing[@]} )); then
  manager="$sdk/cmdline-tools/latest/bin/sdkmanager"
  if [[ ! -x "$manager" ]]; then
    manager="$(find "$sdk/cmdline-tools" -type f -name sdkmanager -print -quit)"
  fi
  [[ -n "$manager" && -x "$manager" ]] || { echo "::error::sdkmanager não encontrado em $sdk"; exit 1; }
  echo "Instalando apenas componentes ausentes: ${missing[*]}"
  # Use the absolute path instead of relying on PATH. Hosted runners already accept SDK licenses.
  "$manager" --sdk_root="$sdk" --install "${missing[@]}"
else
  echo 'SDK 35 e Build Tools 35.0.0 já instalados; download desnecessário.'
fi
test -f "$sdk/platforms/android-35/android.jar"
for tool in apksigner zipalign aapt; do test -x "$sdk/build-tools/35.0.0/$tool"; done
echo 'SDK verificado com sucesso.'
