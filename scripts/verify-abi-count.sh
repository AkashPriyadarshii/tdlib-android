#!/bin/bash
# Verify all 4 required ABIs are present and have correct ELF class, type, architecture, and alignment
# Usage: ./scripts/verify-abi-count.sh <artifacts_dir>
set -euo pipefail

ARTIFACTS_DIR="${1:?Usage: verify-abi-count.sh <artifacts_dir>}"
FAILED=0

declare -A EXPECTED_ARCHS=(
    ["arm64-v8a"]="AArch64"
    ["armeabi-v7a"]="ARM"
    ["x86_64"]="X86-64"
    ["x86"]="80386"
)

declare -A EXPECTED_CLASSES=(
    ["arm64-v8a"]="ELF64"
    ["armeabi-v7a"]="ELF32"
    ["x86_64"]="ELF64"
    ["x86"]="ELF32"
)

for ABI in arm64-v8a armeabi-v7a x86_64 x86; do
    SO_PATH="$ARTIFACTS_DIR/$ABI/libtdjni.so"
    if [ ! -f "$SO_PATH" ]; then
        echo "ERROR: Missing libtdjni.so for ABI: $ABI (expected at $SO_PATH)"
        FAILED=1
        continue
    fi

    HEADER=$(readelf -h "$SO_PATH" 2>/dev/null || echo "")
    if [[ -z "$HEADER" ]]; then
        echo "ERROR: Could not read ELF headers for $SO_PATH"
        FAILED=1
        continue
    fi

    CLASS_VAL=$(awk -F: '/^[[:space:]]*Class:/ { gsub(/^[[:space:]]+|[[:space:]]+$/, "", $2); print $2; exit }' <<< "$HEADER")
    TYPE_VAL=$(awk -F: '/^[[:space:]]*Type:/ { gsub(/^[[:space:]]+|[[:space:]]+$/, "", $2); print $2; exit }' <<< "$HEADER")
    ARCH_VAL=$(awk -F: '/^[[:space:]]*Machine:/ { gsub(/^[[:space:]]+|[[:space:]]+$/, "", $2); print $2; exit }' <<< "$HEADER")

    EXPECTED_CLASS="${EXPECTED_CLASSES[$ABI]}"
    EXPECTED_ARCH="${EXPECTED_ARCHS[$ABI]}"
    ABI_OK=1

    if [[ "$CLASS_VAL" != "$EXPECTED_CLASS" ]]; then
        echo "ERROR: ELF class mismatch for $ABI (expected $EXPECTED_CLASS, found '${CLASS_VAL:-none}')"
        ABI_OK=0
        FAILED=1
    fi

    if [[ "$TYPE_VAL" != "DYN" && "$TYPE_VAL" != DYN\ * ]]; then
        echo "ERROR: ELF type mismatch for $ABI (expected DYN, found '${TYPE_VAL:-none}')"
        ABI_OK=0
        FAILED=1
    fi

    if [[ "$ARCH_VAL" != *"$EXPECTED_ARCH"* ]]; then
        echo "ERROR: Architecture mismatch for $ABI (expected $EXPECTED_ARCH, found '${ARCH_VAL:-none}')"
        ABI_OK=0
        FAILED=1
    fi

    if [ "$ABI_OK" -eq 1 ]; then
        echo "OK: $ABI verified ($EXPECTED_CLASS, DYN, $EXPECTED_ARCH)"
    fi

    # Verify 16KB (0x4000) LOAD segment alignment for 64-bit ABIs
    if [[ "$ABI" == "arm64-v8a" || "$ABI" == "x86_64" ]]; then
        LOAD_ALIGNS=$(readelf -lW "$SO_PATH" 2>/dev/null | awk '$1 == "LOAD" { print $NF }' || echo "")
        if [[ -z "$LOAD_ALIGNS" ]]; then
            echo "ERROR: Could not read LOAD segments for $SO_PATH"
            FAILED=1
        else
            ALIGN_OK=1
            for ALIGN in $LOAD_ALIGNS; do
                if ! [[ "$ALIGN" =~ ^0x[0-9a-fA-F]+$ ]]; then
                    echo "ERROR: $ABI LOAD segment alignment '$ALIGN' is not a valid hex value!"
                    ALIGN_OK=0
                    FAILED=1
                elif (( ALIGN < 0x4000 || ALIGN % 0x4000 != 0 )); then
                    echo "ERROR: $ABI LOAD segment alignment $ALIGN is not 16KB (0x4000) aligned!"
                    ALIGN_OK=0
                    FAILED=1
                fi
            done
            if [ "$ALIGN_OK" -eq 1 ]; then
                echo "OK: $ABI verified 16KB (0x4000) LOAD segment alignment"
            fi
        fi
    fi
done

if [ "$FAILED" -eq 1 ]; then
    echo "FATAL: ABI validation failed. Aborting build."
    exit 1
fi

echo "ABI successfully verified with readelf."
