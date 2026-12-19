#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
toolchain=1.85.1
rustup target add --toolchain "$toolchain" aarch64-linux-android
host=$(rustc +"$toolchain" -vV | sed -n 's/^host: //p')
root=$(rustc +"$toolchain" --print sysroot)
linker="$root/lib/rustlib/$host/bin/rust-lld"
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
rustc +"$toolchain" --test privacy/src/lib.rs -o "$tmp/tests"
"$tmp/tests"
rustc +"$toolchain" --crate-type lib --target aarch64-linux-android -C opt-level=s -C panic=abort --emit=obj privacy/src/lib.rs -o "$tmp/policy.o"
out=app/vendor/jniLibs/arm64-v8a
mkdir -p "$out"
"$linker" -flavor gnu -shared --no-undefined -z noexecstack -z max-page-size=16384 -soname libdurpolicy.so "$tmp/policy.o" -o "$out/libdurpolicy.so"
