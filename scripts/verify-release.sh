#!/usr/bin/env bash
set -euo pipefail

usage() { echo "Usage: $0 TAG SIGNED_APK EXPECTED_CERT_SHA256"; }
fail() { echo "Error: $*" >&2; exit 1; }

if [[ ${1:-} == --help || ${1:-} == -h ]]; then
    usage
    exit 0
fi
[[ $# == 3 ]] || { usage >&2; exit 1; }

tag=$1
apk=$2
expected_cert=$3
[[ $tag =~ ^[0-9]+\.[0-9]+\.[0-9]+$ ]] || fail "Expected an X.Y.Z release tag"
[[ -f "$apk" && -r "$apk" && -s "$apk" ]] || fail "Expected a readable signed APK at $apk"
[[ $expected_cert =~ ^[[:xdigit:]]{64}$ ]] || fail "Expected a SHA-256 certificate fingerprint with 64 hex digits"
expected_cert=$(printf '%s' "$expected_cert" | tr '[:upper:]' '[:lower:]')
command -v apksigcopier >/dev/null || fail "Install apksigcopier and add it to PATH"
command -v sha256sum >/dev/null || fail "Install sha256sum and add it to PATH"

# Git hooks can export repository paths that would redirect Git in the temporary checkout.
git_local_variables=$(git rev-parse --local-env-vars)
while IFS= read -r name; do
    unset "$name"
done <<< "$git_local_variables"

root=$(cd -- "$(dirname -- "$0")/.." && pwd)
commit=$(git -C "$root" rev-parse --verify --quiet "refs/tags/$tag^{commit}") || fail "Expected a local tag named $tag"
temp=$(mktemp -d "${TMPDIR:-/tmp}/nemi-verify.XXXXXXXX")
trap 'rm -rf -- "$temp"' EXIT
trap 'exit 1' HUP INT TERM

checkout="$temp/source"
signed="$temp/signed.apk"
unsigned="$checkout/app/build/outputs/apk/release/app-release-unsigned.apk"
# Verify a snapshot so every check and the reported hash refer to the same bytes.
cp -- "$apk" "$signed"
git clone --quiet --no-checkout --no-hardlinks "$root" "$checkout"
git -C "$checkout" checkout --quiet --detach "$commit"

tools=$("$checkout/gradlew" -p "$checkout" --quiet :app:printBuildToolsDir)
[[ -x "$tools/aapt" && -x "$tools/apksigner" ]] || fail "Expected aapt and apksigner in $tools"
signature=$("$tools/apksigner" verify --print-certs "$signed") || fail "APK signature verification failed"
signer_cert=$(printf '%s\n' "$signature" | awk -F ': ' '
    /^(Signer #[0-9]+|V[0-9.]+ Signer):? certificate SHA-256 digest:/ { print tolower($NF) }
' | sort -u)
[[ $signer_cert == "$expected_cert" ]] || fail "APK signing certificate does not match the expected fingerprint"

signed_package=$("$tools/aapt" dump badging "$signed" | sed -n '/^package: /p')
[[ $signed_package == "package: name='dev.sjaramillo.nemi' versionCode='"*"' versionName='$tag'"* ]] ||
    fail "Expected Nemi package dev.sjaramillo.nemi with version name $tag"

"$checkout/gradlew" -p "$checkout" :app:assembleRelease --no-build-cache
unsigned_package=$("$tools/aapt" dump badging "$unsigned" | sed -n '/^package: /p')
[[ $signed_package == "$unsigned_package" ]] || fail "APK package or version metadata differs from the tagged build"
PATH="$tools:$PATH" apksigcopier compare --unsigned "$signed" "$unsigned"

digest=$(sha256sum "$signed")
printf 'Verified release %s at %s\n%s\nSigner certificate SHA-256: %s\nAPK SHA-256: %s\n' \
    "$tag" "$commit" "$signed_package" "$signer_cert" "${digest%% *}"
