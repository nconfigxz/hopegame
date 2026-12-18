# Hopegame

Hopegame is an Android-first, BYOK workbench for creating polished HTML games. The repository is at an early **foundation milestone**: a Kotlin Android shell with a native BYOK provider configuration screen (Keystore-encrypted API key and asynchronous OpenAI-compatible model-endpoint check), plus a tested platform-independent Rust event journal. The broader product specification is staged in `SPEC.md`; features not implemented must not be represented as available.

## Build and test

Prerequisites: Rust stable, JDK 17, Android SDK (platform 35/build tools), Gradle 8.9.

```sh
cargo fmt --all -- --check
cargo clippy --workspace --all-targets -- -D warnings
cargo test --workspace
gradle --no-daemon assembleDebug
```

`./scripts/verify.sh` runs Rust checks and assembles Android when `ANDROID_HOME` is set. CI runs Rust checks, produces a debug APK artifact, then installs and launches it on an Android emulator. Rust checks and Android assembly passed for current source in workflow `50352078696`; its emulator leg failed during a duplicate Gradle rebuild. The workflow now reuses the APK artifact in the emulator job to avoid rebuilding. The current CI APK is debug-signed and is not a release build. See `PROGRESS.md` for verified status and `DECISIONS.md` for architecture choices.

## Security and status

No API keys are currently handled by the app. Never add provider credentials to source, logs, or issue reports. This foundation does not yet provide the complete agent, file manager, browser, Linux, provider setup, or game preview described in the roadmap.
