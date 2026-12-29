#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" >/dev/null && pwd -P)"
DEFAULT_OPENSSL_VERSION="openssl-3.5.9"
DEFAULT_OPENSSL_SHA256="796831ec533bf41998eaaee9d632d921b8a69f57394fa4086ff01a941113d26d"

ANDROID_SDK_ROOT="${1:-SDK}"
ANDROID_NDK_VERSION="${2:-27.2.12479018}"
OPENSSL_INSTALL_DIR="${3:-third-party/openssl}"
OPENSSL_VERSION="${4:-$DEFAULT_OPENSSL_VERSION}"
BUILD_SHARED_LIBS="${5:-}"
OPENSSL_SHA256="${6:-$([ "$OPENSSL_VERSION" = "$DEFAULT_OPENSSL_VERSION" ] && echo "$DEFAULT_OPENSSL_SHA256" || echo "")}"

if [ ! -d "$ANDROID_SDK_ROOT" ] ; then
  echo "Error: directory \"$ANDROID_SDK_ROOT\" doesn't exist. Run ./fetch-sdk.sh first, or provide a valid path to Android SDK." >&2
  exit 1
fi

if [ -e "$OPENSSL_INSTALL_DIR" ] ; then
  echo "Error: file or directory \"$OPENSSL_INSTALL_DIR\" already exists. Delete it manually to proceed." >&2
  exit 1
fi

# shellcheck source=check-environment.sh
source "$SCRIPT_DIR/check-environment.sh"

if [[ "$OS_NAME" == "win" ]] && [[ -n "$BUILD_SHARED_LIBS" ]] ; then
  echo "Error: OpenSSL shared libraries can't be built on Windows because of 'The command line is too long.' error during build. You can run the script in WSL instead." >&2
  exit 1
fi

mkdir -p "$OPENSSL_INSTALL_DIR"

ANDROID_SDK_ROOT="$(cd -- "$(dirname -- "$ANDROID_SDK_ROOT")" >/dev/null && pwd -P)/$(basename -- "$ANDROID_SDK_ROOT")"
OPENSSL_INSTALL_DIR="$(cd -- "$(dirname -- "$OPENSSL_INSTALL_DIR")" >/dev/null && pwd -P)/$(basename -- "$OPENSSL_INSTALL_DIR")"

cd "$SCRIPT_DIR"

echo "Downloading OpenSSL sources..."
rm -f "${OPENSSL_VERSION}.tar.gz"
# shellcheck disable=SC2086
$WGET "https://github.com/openssl/openssl/archive/refs/tags/${OPENSSL_VERSION}.tar.gz"
if [ -z "$OPENSSL_SHA256" ] ; then
  echo "Error: OPENSSL_SHA256 must be provided for custom OPENSSL_VERSION=$OPENSSL_VERSION" >&2
  exit 1
fi
echo "${OPENSSL_SHA256}  ${OPENSSL_VERSION}.tar.gz" | sha256sum -c -
rm -rf "./openssl-${OPENSSL_VERSION}"
tar xzf "${OPENSSL_VERSION}.tar.gz"
rm -f "${OPENSSL_VERSION}.tar.gz"
cd "./openssl-${OPENSSL_VERSION}"

export ANDROID_NDK_ROOT="${ANDROID_SDK_ROOT}/ndk/${ANDROID_NDK_VERSION}"  # for OpenSSL 3.*.*
export ANDROID_NDK_HOME="$ANDROID_NDK_ROOT"                                # for OpenSSL 1.1.1
export PATH="${ANDROID_NDK_ROOT}/toolchains/llvm/prebuilt/${HOST_ARCH}/bin:${PATH}"

if ! clang --help >/dev/null 2>&1 ; then
  echo "Error: failed to run clang from Android NDK." >&2
  if [[ "$OS_NAME" == "linux" ]] ; then
    echo "Prebuilt Android NDK binaries are linked against glibc, so glibc must be installed." >&2
  fi
  exit 1
fi

ANDROID_API32=16
ANDROID_API64=21
if [[ "${ANDROID_NDK_VERSION%%.*}" -ge 24 ]] ; then
  ANDROID_API32=19
fi
if [[ "${ANDROID_NDK_VERSION%%.*}" -ge 26 ]] ; then
  ANDROID_API32="${ANDROID_API:-26}"
  ANDROID_API64="${ANDROID_API:-26}"
fi

SHARED_BUILD_OPTION="no-shared"
if [ -n "$BUILD_SHARED_LIBS" ] ; then
  SHARED_BUILD_OPTION="shared"
fi

# If TDLIB_ABI is specified, build only that one, otherwise build all
read -ra ABIS_TO_BUILD <<< "${TDLIB_ABI:-arm64-v8a armeabi-v7a x86_64 x86}"
for ABI in "${ABIS_TO_BUILD[@]}" ; do
  case "$ABI" in
    x86)
      ./Configure android-x86 "$SHARED_BUILD_OPTION" -U__ANDROID_API__ "-D__ANDROID_API__=${ANDROID_API32}"
      ;;
    x86_64)
      LDFLAGS=-Wl,-z,max-page-size=16384 ./Configure android-x86_64 "$SHARED_BUILD_OPTION" -U__ANDROID_API__ "-D__ANDROID_API__=${ANDROID_API64}"
      ;;
    armeabi-v7a)
      ./Configure android-arm "$SHARED_BUILD_OPTION" -U__ANDROID_API__ "-D__ANDROID_API__=${ANDROID_API32}" -D__ARM_MAX_ARCH__=8
      ;;
    arm64-v8a)
      LDFLAGS=-Wl,-z,max-page-size=16384 ./Configure android-arm64 "$SHARED_BUILD_OPTION" -U__ANDROID_API__ "-D__ANDROID_API__=${ANDROID_API64}"
      ;;
    *)
      echo "Error: unsupported ABI '$ABI'." >&2
      exit 1
      ;;
  esac

  sed -i.bak 's/-O3/-O3 -ffunction-sections -fdata-sections/g' Makefile

  make depend -s
  make -j"$(nproc)" -s

  mkdir -p "${OPENSSL_INSTALL_DIR}/${ABI}/lib/"
  if [ -n "$BUILD_SHARED_LIBS" ] ; then
    cp libcrypto.so libssl.so "${OPENSSL_INSTALL_DIR}/${ABI}/lib/"
  else
    cp libcrypto.a libssl.a "${OPENSSL_INSTALL_DIR}/${ABI}/lib/"
  fi
  cp -r include "${OPENSSL_INSTALL_DIR}/${ABI}/"

  make distclean
done

cd ..

rm -rf "./openssl-${OPENSSL_VERSION}"
