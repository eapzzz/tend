#!/bin/bash
# Release Tend: count its number (see "Versions" in CONTRIBUTING.md), build one signed APK and put that file everywhere.
#   android/publish.sh        GitHub Releases, the public F-Droid repo and the owner's F-Droid repo at home
#   android/publish.sh --pre  a trial such as 1.2.0-rc.1: only the two public places
set -euo pipefail
tools=${TEND_BUILD:-$HOME/.local/share/daybreak-build}  # JDK + Android SDK shared with Daybreak
public=${FDROID_REPO:-$HOME/Documents/cookie/projects/fdroid}  # a clone of github.com/eapzzz/fdroid
export JAVA_HOME=$tools/jdk ANDROID_HOME=$tools/sdk
cd "$(dirname "$0")/.."
grep -q '^tend.storeFile=' local.properties || { echo "local.properties has no tend.storeFile: refusing to publish an APK with another key" >&2; exit 1; }
[ -x "$public/publish" ] || { echo "$public is not the public F-Droid repo" >&2; exit 1; }
git fetch -q --tags origin
[ -z "$(git status --porcelain)" ] && [ "$(git rev-parse HEAD)" = "$(git rev-parse origin/main)" ] || { echo "Only what is on origin/main gets a number: commit and push first" >&2; exit 1; }

version=$(python3 scripts/version.py "$@")
./gradlew -q --no-configuration-cache "-Prelease=$version" :android:assembleRelease  # the cache would keep an older versionCode
apk=android/build/tend-$version.apk
cp android/build/outputs/apk/release/android-release.apk "$apk"

# From here on the number is taken. Should a later step fail, run that step alone with the same file.
gh release create "v$version" "$apk" --target "$(git rev-parse HEAD)" --title "Tend $version" --notes "$(python3 scripts/version.py --notes)" ${1:+--prerelease}
"$public/publish" "$apk"
[ -n "${1:-}" ] || /usr/bin/ssh -o BatchMode=yes apps /opt/stacks/fdroid/publish < "$apk"
echo "Tend $version is out"
