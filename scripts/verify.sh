#!/usr/bin/env bash
set -euo pipefail
cargo fmt --all -- --check
cargo clippy --workspace --all-targets -- -D warnings
cargo test --workspace
if [[ -n "${ANDROID_HOME:-}" ]]; then gradle --no-daemon assembleDebug
fi
