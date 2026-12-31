#!/usr/bin/env bash
# Builds TDLib with its official Android scripts and puts the result into tdlib/src/main.
set -euo pipefail

TD_COMMIT=61f2c63ee8aa0020f00d1d937b3eefb47a466767   # TDLib 1.8.73
OPENSSL_VERSION=openssl-3.5.10
NDK=23.2.8568313
ABIS="arm64-v8a armeabi-v7a x86_64"

ROOT=$(cd "$(dirname "$0")/.." && pwd)
SDK=${ANDROID_HOME:?}
WORK=$(mktemp -d)

git init -q "$WORK/td"
git -C "$WORK/td" fetch -q --depth 1 https://github.com/tdlib/td "$TD_COMMIT"
git -C "$WORK/td" checkout -q FETCH_HEAD
cd "$WORK/td/example/android"

./build-openssl.sh "$SDK" "$NDK" "$WORK/openssl" "$OPENSSL_VERSION"
# 16 KB page alignment, required by newer Android devices.
LDFLAGS=-Wl,-z,max-page-size=16384 ./build-tdlib.sh "$SDK" "$NDK" "$WORK/openssl" c++_static Java 26 "$ABIS"

OUT="$ROOT/tdlib/src/main"
rm -rf "$OUT/java" "$OUT/jniLibs"
mkdir -p "$OUT/jniLibs"
cp -r tdlib/java "$OUT/java"
for abi in $ABIS; do
  mkdir -p "$OUT/jniLibs/$abi"
  "$SDK/ndk/$NDK/toolchains/llvm/prebuilt/linux-x86_64/bin/llvm-strip" --strip-unneeded \
    -o "$OUT/jniLibs/$abi/libtdjni.so" "tdlib/libs/$abi/libtdjni.so"
done
