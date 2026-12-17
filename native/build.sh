#!/bin/bash
# Build MDAuto's own native path redirector (arm64-v8a only).
# Freestanding against bionic libc/libdl symbol names; stub
# libraries only provide DT_NEEDED entries at link time.
set -euo pipefail
cd "$(dirname "$0")"
# Build only with Android clang 21.0.0 r574158, the toolchain
# family of the verified healthy snapshot binary. Refuse any
# other toolchain: a different compiler is an unproven variable
# in the clone process.
if ! clang --version | grep -Eq "r574158.*clang version 21\.0\.0|Android clang version 21\.0\.0"; then
  echo "Refusing native rebuild: need Android clang 21.0.0 (NDK r574158), found:" >&2
  clang --version >&2 || true
  exit 1
fi
mkdir -p stubs
clang --target=aarch64-linux-android24 -nostdlib -shared \
  -Wl,-soname,libc.so -o stubs/libc.so -x c /dev/null
clang --target=aarch64-linux-android24 -nostdlib -shared \
  -Wl,-soname,libdl.so -o stubs/libdl.so -x c /dev/null
clang --target=aarch64-linux-android24 -nostdlib -shared -fPIC \
  -mno-outline-atomics \
  -O2 -s -Wall -o libmdauto_redirect.so mdauto_redirect.c \
  -Lstubs -lc -ldl
cp libmdauto_redirect.so ../lib/arm64-v8a/
echo "OK libmdauto_redirect.so $(stat -c%s libmdauto_redirect.so) bytes"
