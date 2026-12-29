# Contributing to tdlib-android

Contributions are welcome from anyone! Whether you want to improve the `:ktx` coroutines wrapper, optimize build scripts, fix typos, or suggest features, feel free to open an issue or submit a pull request.

## CI/CD Pipeline Architecture

Releases are **unattended and auto-published** to Maven Central once all mechanical CI gates pass:

```text
upstream version/schema change → check-upstream.yml (daily 06:00 UTC) detects →
build.yml runs 4-ABI matrix → verify-abi-count.sh + TdApi.java + smoke-test.sh gates →
auto-publish to Maven Central + GitHub Release + VERSION/TDLIB_VERSION commit →
smoke-test-publish.yml verifies on Maven Central
```

1. **Upstream Watchdog (`check-upstream.yml`)**: Polls `tdlib/td` `CMakeLists.txt` version and `td_api.tl` schema commit SHA via the GitHub API daily at `06:00 UTC` (also supports `workflow_dispatch`).
2. **Multitarget Compiler (`build.yml`)**: Spawns a parallel Docker build matrix for all 4 required ABIs on Ubuntu Actions runners with pinned NDK `27.2.12479018` and `fail-fast: true`.
3. **Binary Verification (`verify-abi-count.sh`)**: Direct ELF validation via `readelf -h` (architecture check) and `readelf -lW` (16 KB `0x4000` LOAD segment alignment on 64-bit ABIs).
4. **Verification Compile (`smoke-test.sh` & `smoke-test-publish.yml`)**: Verifies the locally assembled `:core` and `:ktx` AARs before publishing, then pulls the published `:core` artifact from Maven Central to verify live resolution and compilation.
5. **Manual Republish (`publish.yml`)**: `workflow_dispatch` fallback to republish an existing GitHub Release tag to Maven Central if needed.

## Local Development & Builds

Although all heavy compilations (C++ Docker builds) run strictly on GitHub runners to prevent local system freezes, you can build and run tests for Java and Kotlin modules locally:

```bash
# Verify configurations and modular task lists
./gradlew help

# Assemble Kotlin Coroutine and sample wrappers
./gradlew assemble
```

## Absolute Constraints (Never Bypass)
* **4 ABIs always**: `arm64-v8a`, `armeabi-v7a`, `x86_64`, `x86`. Never exclude or reduce.
* **Never commit `.so` or `TdApi.java`**: Keep these binary/giant generated artifacts strictly gitignored.
* **Fail-fast matrix**: A compilation drop in any ABI aborts the release immediately.
* **Security scans**: Stage checks (`gitleaks` and `git diff --check`) must pass before commits.

## Community & Security

- Read our [Code of Conduct](CODE_OF_CONDUCT.md) for community standards and reporting guidelines.
- Review our [Security Policy](SECURITY.md) to report vulnerabilities privately.
