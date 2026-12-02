#!/usr/bin/env bash
set -euo pipefail

# Easy one-command GitHub APK build + update.json sync + git push helper.
# Usage:
#   bash scripts/push_github_release.sh <versionName> <versionCode> ["Release notes"]
# Example:
#   bash scripts/push_github_release.sh 1.0.1 2 "Faster browsing & bug fixes"

VERSION_NAME="${1:-}"
VERSION_CODE="${2:-}"
RELEASE_NOTES="${3:-Bug fixes, speed improvements, and stability updates.}"

if [[ -z "$VERSION_NAME" || -z "$VERSION_CODE" ]]; then
  echo "Usage: bash scripts/push_github_release.sh <versionName> <versionCode> [\"Release notes\"]"
  echo "Example: bash scripts/push_github_release.sh 1.0.1 2 \"New UI and bug fixes\""
  exit 1
fi

TAG="v${VERSION_NAME#v}"
ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT_DIR"

# Detect GitHub owner/repo from git remote origin
REMOTE_URL="$(git config --get remote.origin.url || true)"
REPO_SLUG=""
if [[ "$REMOTE_URL" =~ github\.com[:/]([^/]+/[^/.]+)(\.git)?$ ]]; then
  REPO_SLUG="${BASH_REMATCH[1]}"
fi
if [[ -z "$REPO_SLUG" ]]; then
  REPO_SLUG="yeasinxyz/black-browser"
  echo "Warning: No GitHub remote detected. Using default slug: $REPO_SLUG"
fi

echo "1/5 Updating app/build.gradle.kts -> versionName=$VERSION_NAME, versionCode=$VERSION_CODE"
python3 - "$VERSION_NAME" "$VERSION_CODE" <<'PY'
import pathlib, re, sys

version_name = sys.argv[1]
version_code = sys.argv[2]
gradle_file = pathlib.Path("app/build.gradle.kts")
content = gradle_file.read_text(encoding="utf-8")
content = re.sub(r'versionCode\s*=\s*\d+', f'versionCode = {version_code}', content, count=1)
content = re.sub(r'versionName\s*=\s*"[^"]+"', f'versionName = "{version_name}"', content, count=1)
gradle_file.write_text(content, encoding="utf-8")
PY

echo "2/5 Building APK with Gradle..."
if [[ -f ./gradlew ]]; then
  chmod +x ./gradlew
  ./gradlew assembleDebug --no-daemon
else
  gradle assembleDebug --no-daemon
fi

APK_PATH="$(find app/build/outputs/apk/debug -name '*.apk' | head -n 1)"
if [[ -z "$APK_PATH" || ! -f "$APK_PATH" ]]; then
  echo "Error: Built APK not found under app/build/outputs/apk/debug/"
  exit 1
fi

mkdir -p APK_DOWNLOAD
VERSIONED_APK="APK_DOWNLOAD/BlackBrowser-${TAG}.apk"
cp "$APK_PATH" "$VERSIONED_APK"
cp "$APK_PATH" "APK_DOWNLOAD/app-debug.apk"
APK_SIZE=$(wc -c < "$VERSIONED_APK" | tr -d ' ')

echo "3/5 Updating update.json (APK size: $APK_SIZE bytes)..."
python3 - "$VERSION_NAME" "$VERSION_CODE" "$TAG" "$RELEASE_NOTES" "$REPO_SLUG" "$APK_SIZE" <<'PY'
import json, pathlib, sys
from datetime import datetime, timezone

version_name, version_code, tag, notes, repo_slug, apk_size = sys.argv[1:7]
manifest = {
    "versionCode": int(version_code),
    "versionName": version_name,
    "tag": tag,
    "title": f"Black Browser {version_name}",
    "releaseNotes": notes,
    "apkUrl": f"https://github.com/{repo_slug}/releases/latest/download/BlackBrowser-{tag}.apk",
    "fallbackApkUrl": f"https://raw.githubusercontent.com/{repo_slug}/main/APK_DOWNLOAD/BlackBrowser-{tag}.apk",
    "apkFileName": f"BlackBrowser-{tag}.apk",
    "apkSizeBytes": int(apk_size),
    "publishedAt": datetime.now(timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ"),
    "releasePageUrl": f"https://github.com/{repo_slug}/releases/latest",
}
pathlib.Path("update.json").write_text(json.dumps(manifest, indent=2) + "\n", encoding="utf-8")
PY

echo "4/5 Staging code, update.json, and APK for GitHub..."
git add app/build.gradle.kts update.json "$VERSIONED_APK" APK_DOWNLOAD/app-debug.apk
git commit -m "Release $TAG (versionCode $VERSION_CODE)" || echo "No staged diff to commit."
git tag -f "$TAG"

echo "5/5 Ready! Pushing branch & tag to GitHub..."
if git remote get-url origin >/dev/null 2>&1; then
  git push origin HEAD --tags
  echo "Pushed $TAG + APK to $REPO_SLUG! GitHub Actions will also attach the APK to GitHub Releases."
else
  echo "No 'origin' remote configured yet. Add your remote and push:"
  echo "  git remote add origin https://github.com/<your-user>/<your-repo>.git"
  echo "  git push -u origin main --tags"
fi
