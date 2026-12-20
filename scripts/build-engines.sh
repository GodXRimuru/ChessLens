#!/usr/bin/env bash
# Builds the extra engines (Patricia, mcu-max) for 64-bit ARM phones with the Android NDK that GitHub's runners provide.
# Each engine ends up as lib<name>.so in jniLibs so Android unpacks it next to the app, where ChessLens can run it.
set -euo pipefail
NDK="${ANDROID_NDK_LATEST_HOME:-${ANDROID_NDK_HOME:-}}"
[ -d "$NDK" ] || { echo "::error::Android NDK not found"; exit 1; }
BIN="$NDK/toolchains/llvm/prebuilt/linux-x86_64/bin"
CC="$BIN/aarch64-linux-android26-clang"; CXX="$BIN/aarch64-linux-android26-clang++"
OUT="$PWD/app/src/main/jniLibs/arm64-v8a"; mkdir -p "$OUT"

echo "== mcu-max"
"$CC" -O2 -I engines/mcu-max/src engines/mcu-max/examples/mcu-max-uci/main.c engines/mcu-max/src/mcu-max.c -o "$OUT/libmcumax.so" -lm

echo "== Patricia (nets are embedded at compile time, so build from its own folder)"
( cd engines/patricia
  "$CC" -O2 -c src/fathom/src/tbprobe.c -o /tmp/tbprobe.o
  "$CXX" -O3 -std=c++20 -ffast-math -march=armv8-a -pthread -static-libstdc++ src/patricia.cpp /tmp/tbprobe.o -o "$OUT/libpatricia.so" -lm )

ls -la "$OUT"
