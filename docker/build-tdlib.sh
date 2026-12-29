#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" >/dev/null && pwd -P)"
ANDROID_SDK_ROOT="${1:-SDK}"
ANDROID_NDK_VERSION="${2:-27.2.12479018}"
OPENSSL_INSTALL_DIR="${3:-third-party/openssl}"
ANDROID_STL="${4:-c++_static}"
ANDROID_INTERFACE="${5:-Java}"
ANDROID_API="${ANDROID_API:-26}"

if [ "$ANDROID_STL" != "c++_static" ] && [ "$ANDROID_STL" != "c++_shared" ] ; then
  echo 'Error: ANDROID_STL must be either "c++_static" or "c++_shared".' >&2
  exit 1
fi

if [ "$ANDROID_INTERFACE" != "Java" ] && [ "$ANDROID_INTERFACE" != "JSON" ] && [ "$ANDROID_INTERFACE" != "JSONJava" ] ; then
  echo 'Error: ANDROID_INTERFACE must be either "Java", "JSON", or "JSONJava".' >&2
  exit 1
fi

# shellcheck source=check-environment.sh
source "$SCRIPT_DIR/check-environment.sh"

if ! command -v ninja >/dev/null 2>&1 ; then
  echo "Error: this script requires ninja tool installed." >&2
  exit 1
fi

if [ ! -d "$ANDROID_SDK_ROOT" ] ; then
  echo "Error: directory \"$ANDROID_SDK_ROOT\" doesn't exist. Run ./fetch-sdk.sh first, or provide a valid path to Android SDK." >&2
  exit 1
fi

if [ ! -d "$OPENSSL_INSTALL_DIR" ] ; then
  echo "Error: directory \"$OPENSSL_INSTALL_DIR\" doesn't exist. Run ./build-openssl.sh first." >&2
  exit 1
fi

ANDROID_SDK_ROOT="$(cd -- "$(dirname -- "$ANDROID_SDK_ROOT")" >/dev/null && pwd -P)/$(basename -- "$ANDROID_SDK_ROOT")"
ANDROID_NDK_ROOT="${ANDROID_SDK_ROOT}/ndk/${ANDROID_NDK_VERSION}"
OPENSSL_INSTALL_DIR="$(cd -- "$(dirname -- "$OPENSSL_INSTALL_DIR")" >/dev/null && pwd -P)/$(basename -- "$OPENSSL_INSTALL_DIR")"
export PATH="${ANDROID_SDK_ROOT}/cmake/3.22.1/bin:${PATH}"

TDLIB_INTERFACE_ARGS=()
if [ "$ANDROID_INTERFACE" = "JSON" ] ; then
  TDLIB_INTERFACE_ARGS=(-DTD_ANDROID_JSON=ON)
elif [ "$ANDROID_INTERFACE" = "JSONJava" ] ; then
  TDLIB_INTERFACE_ARGS=(-DTD_ANDROID_JSON_JAVA=ON)
fi

cd "$SCRIPT_DIR"

echo "Generating TDLib source files..."
mkdir -p "build-native-${ANDROID_INTERFACE}"
cd "build-native-${ANDROID_INTERFACE}"
cmake -GNinja "${TDLIB_INTERFACE_ARGS[@]}" -DTD_GENERATE_SOURCE_FILES=ON ..
cmake --build . --parallel "$(nproc)"
cd ..

rm -rf tdlib

if [ "$ANDROID_INTERFACE" = "Java" ] ; then
  echo "Generating Java source files..."
  cmake --build "build-native-${ANDROID_INTERFACE}" --target tl_generate_java --parallel "$(nproc)"
  php AddIntDef.php org/drinkless/tdlib/TdApi.java
  mkdir -p tdlib/java/org/drinkless/tdlib
  cp -p ../java/org/drinkless/tdlib/Client.java tdlib/java/org/drinkless/tdlib/Client.java
  mv org/drinkless/tdlib/TdApi.java tdlib/java/org/drinkless/tdlib/TdApi.java
  rm -rf org
fi
if [ "$ANDROID_INTERFACE" = "JSONJava" ] ; then
  mkdir -p tdlib/java/org/drinkless/tdlib
  cp -p ../java/org/drinkless/tdlib/JsonClient.java tdlib/java/org/drinkless/tdlib/JsonClient.java
fi

echo "Building TDLib..."
# If TDLIB_ABI is specified, build only that one, otherwise build all
read -ra ABIS_TO_BUILD <<< "${TDLIB_ABI:-arm64-v8a armeabi-v7a x86_64 x86}"
STRIP_BIN="${ANDROID_NDK_ROOT}/toolchains/llvm/prebuilt/${HOST_ARCH}/bin/llvm-strip"

for ABI in "${ABIS_TO_BUILD[@]}" ; do
  mkdir -p "tdlib/libs/${ABI}/"

  mkdir -p "build-${ABI}-${ANDROID_INTERFACE}"
  cd "build-${ABI}-${ANDROID_INTERFACE}"
  cmake \
    -DCMAKE_TOOLCHAIN_FILE="${ANDROID_NDK_ROOT}/build/cmake/android.toolchain.cmake" \
    -DOPENSSL_ROOT_DIR="${OPENSSL_INSTALL_DIR}/${ABI}" \
    -DCMAKE_BUILD_TYPE=RelWithDebInfo \
    -GNinja \
    "-DANDROID_ABI=${ABI}" \
    "-DANDROID_STL=${ANDROID_STL}" \
    "-DANDROID_PLATFORM=android-${ANDROID_API}" \
    -DCMAKE_SHARED_LINKER_FLAGS="-Wl,-z,max-page-size=16384" \
    "${TDLIB_INTERFACE_ARGS[@]}" \
    ..
  if [ "$ANDROID_INTERFACE" = "Java" ] || [ "$ANDROID_INTERFACE" = "JSONJava" ] ; then
    cmake --build . --target tdjni --parallel "$(nproc)"
    "$STRIP_BIN" --strip-debug --strip-unneeded libtdjni.so -o "../tdlib/libs/${ABI}/libtdjni.so"
  fi
  if [ "$ANDROID_INTERFACE" = "JSON" ] ; then
    cmake --build . --target tdjson --parallel "$(nproc)"
    "$STRIP_BIN" --strip-debug --strip-unneeded td/libtdjson.so -o "../tdlib/libs/${ABI}/libtdjson.so"
  fi
  cd ..

  if [[ "$ANDROID_STL" == "c++_shared" ]] ; then
    case "$ABI" in
      arm64-v8a) FULL_ABI="aarch64-linux-android" ;;
      armeabi-v7a) FULL_ABI="arm-linux-androideabi" ;;
      x86_64) FULL_ABI="x86_64-linux-android" ;;
      x86) FULL_ABI="i686-linux-android" ;;
      *)
        echo "Error: unsupported ABI '$ABI'." >&2
        exit 1
        ;;
    esac
    cp "${ANDROID_NDK_ROOT}/toolchains/llvm/prebuilt/${HOST_ARCH}/sysroot/usr/lib/${FULL_ABI}/libc++_shared.so" "tdlib/libs/${ABI}/"
    "$STRIP_BIN" "tdlib/libs/${ABI}/libc++_shared.so"
  fi
  if [ -e "${OPENSSL_INSTALL_DIR}/${ABI}/lib/libcrypto.so" ] ; then
    cp "${OPENSSL_INSTALL_DIR}/${ABI}/lib/libcrypto.so" "${OPENSSL_INSTALL_DIR}/${ABI}/lib/libssl.so" "tdlib/libs/${ABI}/"
    "$STRIP_BIN" "tdlib/libs/${ABI}/libcrypto.so"
    "$STRIP_BIN" "tdlib/libs/${ABI}/libssl.so"
  fi
done

echo "Done."
