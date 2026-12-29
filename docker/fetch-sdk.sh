#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" >/dev/null && pwd -P)"
ANDROID_SDK_ROOT="${1:-SDK}"
ANDROID_NDK_VERSION="${2:-27.2.12479018}"

if [ -e "$ANDROID_SDK_ROOT" ] ; then
  echo "Error: file or directory \"$ANDROID_SDK_ROOT\" already exists. Delete it manually to proceed." >&2
  exit 1
fi

# shellcheck source=check-environment.sh
source "$SCRIPT_DIR/check-environment.sh"

SDKMANAGER="./sdkmanager"
if [[ "$OS_NAME" == "win" ]] ; then
  SDKMANAGER="./sdkmanager.bat"
fi

echo "Downloading SDK Manager..."
mkdir -p "$ANDROID_SDK_ROOT"
cd "$ANDROID_SDK_ROOT"
# shellcheck disable=SC2086
$WGET "https://dl.google.com/android/repository/commandlinetools-${OS_NAME}-13114758_latest.zip"
mkdir -p cmdline-tools
unzip -qq "commandlinetools-${OS_NAME}-13114758_latest.zip" -d cmdline-tools
rm -f "commandlinetools-${OS_NAME}-13114758_latest.zip"
mv cmdline-tools/cmdline-tools cmdline-tools/latest

echo "Installing required SDK tools..."
cd cmdline-tools/latest/bin/
{ yes || true; } | "$SDKMANAGER" --licenses >/dev/null
"$SDKMANAGER" --install "ndk;${ANDROID_NDK_VERSION}" "cmake;3.22.1" "build-tools;34.0.0" "platforms;android-34" >/dev/null
