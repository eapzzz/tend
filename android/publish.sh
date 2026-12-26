#!/bin/bash
# Build the signed release APK and publish it to the home F-Droid repo (LAN only).
# The phone's F-Droid app then offers the update by itself.
set -euo pipefail
tools=${TEND_BUILD:-$HOME/.local/share/daybreak-build}  # JDK + Android SDK shared with Daybreak
export JAVA_HOME=$tools/jdk ANDROID_HOME=$tools/sdk
cd "$(dirname "$0")/.."
grep -q '^tend.storeFile=' local.properties || { echo "local.properties has no tend.storeFile: refusing to publish an APK with another key" >&2; exit 1; }
./gradlew -q --no-configuration-cache :android:assembleRelease  # the cache would keep an older versionCode
apk=android/build/outputs/apk/release/android-release.apk
/usr/bin/ssh -o BatchMode=yes apps /opt/stacks/fdroid/publish < "$apk"
