# Architecture decisions

## D-001 — Rust core with Android-native shell
- **Context:** The product requires Rust while Android owns lifecycle, WebView, notifications, and Keystore APIs.
- **Options:** Rust-only UI (egui/Slint); Kotlin/Compose-only; Rust domain core plus Kotlin shell.
- **Choice:** Rust core with a thin Kotlin shell and JNI boundary.
- **Reason:** Keeps security-sensitive platform APIs native while sharing core logic and tests across Android ABIs. Rust-only Android UI increases integration and accessibility risk; Kotlin-only violates the core requirement.
- **Fallback:** If JNI setup blocks the first build, ship the shell and compile Rust as a static native library in a subsequent verified milestone; do not represent unlinked Rust as active runtime functionality.

## D-002 — Append-only event log
- **Context:** Exact ordered replay, crash restore, compaction, and rewind need durable event ordering.
- **Options:** Render-only in-memory chat; mutable message rows; append-only event records.
- **Choice:** Append-only sequence-numbered events in SQLite, with UI projection from the log.
- **Reason:** Auditable ordering and recovery are more robust than maintaining separate mutable chat state.
- **Fallback:** If SQLite JNI adds unacceptable complexity, begin with a versioned append-only file store behind the same Rust repository interface and migrate through explicit schema versions.

## D-003 — Loopback preview server, not file URLs
- **Context:** ES modules, service workers, MIME types, CORS and isolation require an origin.
- **Options:** `file://`; remote hosting; loopback HTTP with per-session origin.
- **Choice:** Rust loopback HTTP server with strict path confinement and random per-session origin/token.
- **Reason:** Local/offline, supports web platform features, and avoids exposing project files to remote services.
- **Fallback:** Disable service worker support on WebView versions with incompatible origin behavior; retain ordinary HTTP preview.

## D-004 — CI-first Android build
- **Context:** Runner has no Android/Rust toolchain, but GitHub authentication is available.
- **Options:** Install large toolchains locally; defer build; hosted GitHub Actions.
- **Choice:** Hosted Actions build/test/artifacts and emulator test as available.
- **Reason:** Reproducible Android SDK/NDK environment and persistent artifacts.
- **Fallback:** Record the exact failing workflow and keep local static checks; never claim emulator verification without evidence.

## D-005 — Linux capability is gated by proof
- **Context:** Android execution policies and ABI constraints make a bundled general-purpose Linux distribution risky.
- **Options:** Claim proot availability; attempt privileged/chroot Linux; native constrained tool runner plus optional proot spike.
- **Choice:** Native constrained tools as baseline; evaluate proot/rootfs as an isolated later spike.
- **Reason:** A real, safe capability is preferable to a fake “Linux” toggle. Android sandboxing prohibits assuming chroot or unrestricted exec.
- **Fallback:** Clearly report native mode and its limits on unsupported devices.

## D-006 — Provider secrets must use Keystore-backed encryption
- **Context:** BYOK credentials persist across process death.
- **Options:** Plain preferences; encrypted preferences with Android Keystore key; transient-only keys.
- **Choice:** Keystore-backed encryption and redaction, with no secrets in logs/events.
- **Reason:** Persistent use without plaintext storage.
- **Fallback:** Do not persist a key if Keystore is unavailable; ask for re-entry rather than downgrade security.
