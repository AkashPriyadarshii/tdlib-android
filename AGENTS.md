# tdlib-android — AGENTS.md
# Canonical repository context file. Keep updated with actual workflows and constraints.

## Identity
Community-maintained TDLib prebuilt AAR for Android. Auto-updated and auto-published via CI.
GitHub org: tdlib-android. Maven Central: io.github.tdlib-android.
Author: Akash Priyadarshi (@AkashPriyadarshii).

## Modules
- `:core` — prebuilt `.aar` with `libtdjni.so` (4 ABIs) + `TdApi.java` + `Client.java` + `consumer-rules.pro`
- `:ktx` — Kotlin Coroutines/Flow wrapper (~218 lines)
- `:sample` — minimal usage example

## Key Files
- `VERSION` — current library release version (`0.1.7`), read by `build.gradle.kts` files
- `TDLIB_VERSION` — current shipped upstream TDLib version (`1.8.73`)
- `.github/workflows/check-upstream.yml` — daily `06:00 UTC` upstream poller (`workflow_dispatch` also supported), triggers `build.yml` + `smoke-test-publish.yml`
- `.github/workflows/build.yml` — 4-ABI Docker matrix build, ELF/smoke gates, unattended Maven Central publish, GitHub Release, and `VERSION`/`TDLIB_VERSION` commit
- `.github/workflows/publish.yml` — manual `workflow_dispatch` republish from an existing GitHub Release tag
- `.github/workflows/smoke-test-publish.yml` — post-publish Maven Central propagation + compile verification
- `.github/workflows/rotate-reminder.yml` — `workflow_dispatch`-only workflow opening an annual secrets rotation issue
- `.github/workflows/update-metrics.yml` — daily `07:00 UTC` downloads chart + `docs/` literal sync
- `scripts/verify-abi-count.sh` — hard gate: all 4 ABIs (`readelf -h`) + 16 KB `0x4000` LOAD alignment on 64-bit ABIs (`readelf -lW`)
- `core/consumer-rules.pro` — R8 keep rules, ships with `:core` AAR
- `ktx/src/main/kotlin/io/github/tdlibandroid/ktx/TdClient.kt` — core wrapper

## Agent Teams
- ci-agent: `.github/workflows/` + `scripts/` | Skill: `tdlib-ci-expert`
- gradle-agent: `core/build.gradle.kts` + `ktx/build.gradle.kts` + `gradle/` | Skill: `maven-publish-expert`
- kotlin-agent: `ktx/src/` + `sample/` | Skill: `kotlin-jni-expert`
- docs-agent: `README.md` + `CONTRIBUTING.md` + `AGENTS.md` + `CLAUDE.md` + `docs/`

## Skills Loaded
All skills in `.agents/skills/`:
- `tdlib-ci-expert.md` — CI/YAML/Docker/NDK specialist
- `kotlin-jni-expert.md` — TDLib JNI + Kotlin coroutines specialist
- `maven-publish-expert.md` — Sonatype/GPG/Maven Central specialist

## Scheduled Tasks
- Daily at `06:00 UTC`: upstream TDLib version & `td_api.tl` schema watchdog (`check-upstream.yml`, triggers `build.yml` on change)
- Daily at `07:00 UTC`: downloads telemetry chart & `docs/` literal sync (`update-metrics.yml`)
- Manual only (`workflow_dispatch`): `rotate-reminder.yml` (secrets rotation reminder) and `publish.yml` (republish existing release tag)

## Release Policy & Workflow
Unattended auto-publish to Maven Central IS intentional for this repository (no human-in-the-loop PR gate before publishing), enforced by mechanical CI gates:

```text
upstream version/schema change → check-upstream.yml (daily 06:00 UTC) detects →
build.yml runs 4-ABI matrix (fail-fast: true) → verify-abi-count.sh + TdApi.java size + smoke-test.sh gates →
unattended auto-publish to Maven Central + GitHub Release + VERSION/TDLIB_VERSION commit →
smoke-test-publish.yml verifies on Maven Central
```

## Constraints
- ₹0 budget, GitHub Actions free tier (public repo)
- Zero local C++ builds required — CI only
- `minSdk 26`, `compileSdk 36`, `targetSdk 36`
- 4 ABIs always: `arm64-v8a`, `armeabi-v7a`, `x86_64`, `x86`. Never reduce.
- Never commit `.so` files or `TdApi.java` (generated artifacts, gitignored)
- `fail-fast: true` in ABI matrix — never publish partial ABI set
- BSL-1.0 for `:core` (TDLib license), Apache 2.0 for `:ktx` wrapper

## Secrets Required
- `SONATYPE_USERNAME`, `SONATYPE_PASSWORD` — Sonatype Central Portal user token
- `GPG_SIGNING_KEY`, `GPG_KEY_ID`, `GPG_KEY_PASSWORD` — in-memory GPG signing

## Code Rules
- No placeholders. No TODOs in shipped code.
- All bash scripts: `set -euo pipefail`. All exit codes checked.
- Every CI failure path opens a GitHub Issue. No silent errors.
- `:ktx`: thin bridge only. No application logic, no auth helpers, no DSL.
- Gradle: version read from `VERSION` file always. Never hardcoded.
- `consumer-rules.pro` must ship with every `:core` release — never skip.
- `.so` validation: `readelf -h` + `readelf -lW` alignment check, never file size.

## Antipatterns — NEVER DO
- Commit `libtdjni.so` or `TdApi.java` to git
- Reduce ABI count below 4
- Publish without all 4 ABIs verified by `verify-abi-count.sh`
- Bypass mechanical release gates (`fail-fast: true`, `verify-abi-count.sh`, `TdApi.java` size check, `smoke-test.sh`)
- Add application-layer logic to `:ktx` module
- Hardcode TDLib or library version in any Gradle build file
- Silent error handling anywhere in CI scripts
- Use file size to validate `.so` (use `readelf -h` and `readelf -lW`)
- Omit `consumer-rules.pro` from `:core` module
- Cache Docker layers in GitHub Actions (10GB limit exceeded)
- Push without `gitleaks` + `git diff --check` passing
