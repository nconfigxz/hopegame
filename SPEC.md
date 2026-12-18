# Hopegame — Product and Engineering Specification

## Product intent
Hopegame is an offline-first Android workbench for building HTML games with a user-owned model provider. The user controls provider credentials and can inspect every agent event. This repository is an initial foundation milestone, not a claim that the complete product brief is already implemented.

## Environment findings (2026-12-18)
The checkout is a clean, nearly empty Git repository (only a minimal README). This runner has no Rust, Java, Gradle, Android SDK, NDK, or emulator installed. `gh auth status` succeeds for the connected account. Therefore local Android build/emulator evidence is unavailable; CI is the intended verification path. GitHub Actions and hosted runner availability must be verified by an actual run before calling a build green.

## Architecture (target)
- Native Android shell: Kotlin/Compose or Views for Android-only lifecycle, WebView, notifications, keystore, and permissions. Black launch window and black system splash.
- Rust library: provider/agent orchestration, tool registry, event log, project filesystem operations, token/context accounting, local HTTP server, and persistence. Narrow JNI boundary; no UI work on Rust worker threads.
- SQLite event store + project files in app-private per-session directories. Event records are append-only; UI order derives from persisted sequence numbers.
- Game preview served from a loopback Rust server, never `file://`, under an isolated per-session origin. WebView has no app secrets and a minimal validated bridge.
- Provider keys encrypted using Android Keystore-backed encryption; redact before logging or persisting model-visible events.
- Linux strategy: Android restrictions vary by OS/ABI. A bundled rootfs/proot is a high-risk target requiring device/CI proof; maintain native safe project tools as an always-available fallback. Never claim full Linux support absent device evidence.
- Browser automation: Android WebView inspection and user-visible takeover first; full independent browser automation is high-risk and must be spiked before exposure.

## Milestones
1. **Foundation (this change):** decision/spec/progress records, small Rust core with tests, Android shell scaffold, least-privilege CI for Rust checks and universal debug APK artifact. Hosted build is the source of truth.
2. **App shell:** black launch, responsive workbench, first-run/settings flows, lifecycle and accessibility, instrumented launch test.
3. **Project and preview:** isolated per-session files, local server, WebView, export/share, editor and file manager.
4. **BYOK agent:** multiple OpenAI-compatible/Anthropic-compatible providers, model discovery, streaming event log, plugin tools, robust cancellation/retry, token ring and compaction.
5. **Game-building experience:** browser mode, game toolkit, skills, subagents, replay/checkpoints, Linux capability spike and fallback.
6. **Hardening/release:** hostile-device tests, performance evidence, signing, reproducible release, audit, tagged APK.

## Acceptance tests / commands
- `./scripts/verify.sh`: format, lint, and Rust unit tests; Android Gradle checks when SDK is available.
- `cargo fmt --all -- --check`, `cargo clippy --workspace --all-targets -- -D warnings`, `cargo test --workspace`.
- CI must assemble APKs for `arm64-v8a`, `armeabi-v7a`, `x86_64`, and `x86`; test APK installs and launches on emulator. Release artifact must have SHA-256 checksum and explicit signing provenance.
- Event store tests assert monotonic sequence, preservation of exact serialized event payload, and reopen recovery.
- Provider integration tests cover malformed tool calls, stream interruption, cancellation, 429/5xx retry policy, and redaction before release.

## Initial performance budgets (targets, to be measured on named hardware; not yet verified)
| Metric | Budget |
|---|---:|
| Cold launch to first interactive frame | <= 1.5 s on Pixel 6 class device |
| Chat/list frame rate | >= 60 fps; p95 frame <= 16.7 ms |
| Idle / active memory | <= 180 / 400 MiB |
| Universal APK | <= 100 MiB |
| 100k-line text open / 5 MiB single-line open | <= 500 ms / <= 1 s to first visible content |
| 10k-event history initial render | <= 500 ms, virtualized |
| Rust tool dispatch overhead | p95 <= 10 ms excluding I/O |
| Agent background energy | measure on hardware; target <= 5% battery/hour excluding network/model |

## Risks and fallbacks
- No local toolchains: use CI; do not claim local verification.
- Hosted Android emulator instability/time limits: split Rust and emulator workflows, retain full logs/artifacts, retry after diagnosing; never silently skip required evidence.
- Rootfs/proot incompatibility under Android exec restrictions: retain embedded native tools and clearly expose active capability.
- WebView hot patching arbitrary JS cannot guarantee state preservation: patch supported modules/CSS where safe, otherwise explicit reload fallback.
- Provider API metadata is inconsistent: model discovery plus editable per-model overrides.
- Signing secrets may not exist: produce debug-signed CI artifact and document signing; never generate or publish a secret casually.

## Product safety and quality constraints
No plaintext keys, no remote telemetry, user-confirmed permissions, app-private project roots, validated tool schemas, bounded outputs/timeouts, reduced-motion support, accessible labels/touch targets, and an explicit limitations screen for capabilities not proven on the device.