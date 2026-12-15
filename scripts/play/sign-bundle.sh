#!/usr/bin/env bash
set -euo pipefail
: "${RUNNER_TEMP:?RUNNER_TEMP is required}"
: "${PLAY_UPLOAD_KEYSTORE_B64:?Configure PLAY_UPLOAD_KEYSTORE_B64 in this repository.}"
: "${PLAY_UPLOAD_KEYSTORE_PASSWORD:?Configure PLAY_UPLOAD_KEYSTORE_PASSWORD in this repository.}"
alias="${PLAY_UPLOAD_KEY_ALIAS:-cadimia-upload}"
umask 077
store="$(mktemp "$RUNNER_TEMP/figurr-upload-XXXXXX.p12")"
trap 'rm -f "$store"' EXIT
printf '%s' "$PLAY_UPLOAD_KEYSTORE_B64" | base64 --decode > "$store"
bundle_dir="$RUNNER_TEMP/figurr"
mkdir -p "$bundle_dir"
input="$bundle_dir/app-release.aab"
signed="$bundle_dir/figurr-signed.aab"
if [[ "${1:-}" == --verify ]]; then
  printf '%s\n' 'Figurr upload-key verification' > "$bundle_dir/check.txt"
  input="$bundle_dir/check.jar"
  signed="$bundle_dir/check-signed.jar"
  jar --create --file "$input" -C "$bundle_dir" check.txt
fi
[[ -f "$input" ]] || { echo '::error::The unsigned bundle was not found.'; exit 1; }
jarsigner -storetype PKCS12 -keystore "$store" -storepass:env PLAY_UPLOAD_KEYSTORE_PASSWORD \
  -signedjar "$signed" "$input" "$alias"
jarsigner -J-Duser.language=en -J-Duser.country=US -verify "$signed" > "$bundle_dir/signature.txt"
grep -Fx 'jar verified.' "$bundle_dir/signature.txt"
