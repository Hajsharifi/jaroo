#!/usr/bin/env bash
# Builds, verifies and publishes a Jaroo release in one go.
#
# Usage: scripts/release.sh 1.1.0-beta.37 38
#   $1 = tag (v-prefixed is added if missing)
#   $2 = versionCode
#
# Requires: JAVA_HOME, KEYSTORE_PASSWORD, KEY_PASSWORD, gh (authenticated).
set -euo pipefail

TAG="${1:?usage: release.sh <tag> <versionCode>}"
VERSION_CODE="${2:?usage: release.sh <tag> <versionCode>}"
TAG="v${TAG#v}"
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT"

: "${JAVA_HOME:?JAVA_HOME is required}"
: "${KEYSTORE_PASSWORD:?KEYSTORE_PASSWORD is required}"
: "${KEY_PASSWORD:?KEY_PASSWORD is required}"
export SSL_CERT_FILE="${SSL_CERT_FILE:-/etc/ssl/certs/ca-certificates.crt}"

NOTES="docs/releases/${TAG}.md"
if [[ ! -f "$NOTES" ]]; then
  echo "missing release notes: $NOTES" >&2
  exit 1
fi

echo "==> versionCode $VERSION_CODE"
sed -i -E "s/versionCode = [0-9]+/versionCode = ${VERSION_CODE}/" app/build.gradle.kts

echo "==> tests"
./gradlew testDebugUnitTest --no-daemon --max-workers=1 --console=plain

echo "==> release build"
./gradlew :app:compileReleaseKotlin --no-daemon --max-workers=1 --console=plain
./gradlew :app:assembleRelease --no-daemon --max-workers=1 --console=plain

APK="app/build/outputs/apk/release/app-release.apk"
BUILD_TOOLS="${ANDROID_BUILD_TOOLS:-/usr/lib/android-sdk/build-tools/36.0.0}"

echo "==> verify"
"$BUILD_TOOLS/aapt2" dump badging "$APK" | head -1
"$BUILD_TOOLS/apksigner" verify --print-certs "$APK" | grep "SHA-256"
sha256sum "$APK"

echo "==> commit, tag, push"
git add -A
git commit -m "chore(release): jaroo ${TAG#v}" || true
git push origin master
git tag -a "$TAG" -m "جارو ${TAG#v}"
git push origin "$TAG"

echo "==> publish (never --prerelease)"
gh release create "$TAG" \
  --title "جارو ${TAG#v}" \
  --notes-file "$NOTES" \
  "$APK"

echo "==> confirm latest"
gh api repos/Hajsharifi/jaroo/releases/latest \
  --jq '{tag: .tag_name, prerelease: .prerelease, sha: .assets[0].digest}'
