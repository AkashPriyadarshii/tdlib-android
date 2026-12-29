# tdlib-android — CLAUDE.md
# Concise entry point for Claude Code sessions.
# Canonical project architecture, release policy, constraints, and antipatterns live in AGENTS.md.

Read [AGENTS.md](AGENTS.md) first for repository identity, modules, scheduled workflows, mechanical release gates, and hard constraints. Load role-specific context from `.agents/skills/` as needed:
- CI / Docker / NDK: `.agents/skills/tdlib-ci-expert.md`
- Kotlin / JNI / `:ktx`: `.agents/skills/kotlin-jni-expert.md`
- Gradle / Maven Central: `.agents/skills/maven-publish-expert.md`

## Claude Session Notes
- **Release Model:** Releases use unattended auto-publish to Maven Central (`build.yml`), gated mechanically by `fail-fast: true`, `scripts/verify-abi-count.sh` (`readelf -h` + `readelf -lW`), `TdApi.java` size check, `scripts/smoke-test.sh`, and `smoke-test-publish.yml`.
- **Versions:** Library wrapper version lives in `VERSION` (`0.1.7`); upstream TDLib version lives in `TDLIB_VERSION` (`1.8.73`). Never hardcode either in Gradle files.
- **Common Commands:**
  - `./gradlew assemble` — assemble Kotlin/sample modules locally (C++/NDK builds run in CI only)
  - `./gradlew help` — inspect Gradle tasks
  - `git status` / `git diff --check` — verify clean tree and LF/whitespace hygiene
- **Commit Rule:** Append `[skip ci]` to doc/config-only commits unless intentionally triggering CI. Never commit generated `.so` binaries or `TdApi.java`.
