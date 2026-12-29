<div align="center">
  <img src="docs/favicon.svg" width="96" height="96" alt="tdlib-android logo" />
  <h1>tdlib-android</h1>
  <p><strong>Precompiled TDLib for Android across all 4 ABIs. Zero local NDK. Zero source compile.</strong></p>
  <p>
    <a href="https://github.com/AkashPriyadarshii/tdlib-android/releases"><img src="https://img.shields.io/github/v/release/AkashPriyadarshii/tdlib-android?style=flat-square&color=27a644&label=release" alt="Latest GitHub release version" /></a>
    <a href="https://central.sonatype.com/artifact/io.github.tdlib-android/core"><img src="https://img.shields.io/maven-central/v/io.github.tdlib-android/core?style=flat-square&color=27a644&label=Maven%20Central" alt="Maven Central version badge" /></a>
    <a href="https://github.com/AkashPriyadarshii/tdlib-android/actions"><img src="https://img.shields.io/github/actions/workflow/status/AkashPriyadarshii/tdlib-android/build.yml?branch=main&style=flat-square&label=CI" alt="CI build status – passing or failing" /></a>
    <a href="LICENSE"><img src="https://img.shields.io/badge/License-BSL%201.0%20%2F%20Apache%202.0-blue.svg?style=flat-square" alt="License: BSL 1.0 / Apache 2.0" /></a>
    <a href="#downloads--adoption"><img src="https://img.shields.io/endpoint?url=https%3A%2F%2Fraw.githubusercontent.com%2FAkashPriyadarshii%2Ftdlib-android%2Fmain%2Fdocs%2Fdownloads-badge.json&style=flat-square" alt="Total downloads from GitHub and Maven Central" /></a>
  </p>
  <p>By <strong>Akash Priyadarshi</strong> · BSL 1.0 / Apache 2.0 · Kotlin &amp; C++ · zero local NDK</p>
  <p>
    <a href="#why-tdlib-android">Why</a> ·
    <a href="#key-features">Features</a> ·
    <a href="#architecture--data-flow">Architecture</a> ·
    <a href="#ecosystem-comparison">Comparison</a> ·
    <a href="#installation">Install</a> ·
    <a href="#downloads--adoption">Downloads</a> ·
    <a href="#ecosystem">Ecosystem</a>
  </p>
  <p>
    <a href="https://buymeacoffee.com/AkashPriyadarshi"><img src="https://img.shields.io/badge/Buy%20Me%20a%20Coffee-ffdd00?style=flat-square&logo=buy-me-a-coffee&logoColor=black" alt="Support the project on Buy Me a Coffee" /></a>
  </p>
</div>

<p align="center">
  <a href="https://tdlib-android.vercel.app">
    <img src="docs/banner.svg" alt="tdlib-android documentation site screenshot showing features, installation, and architecture overview" width="100%" style="max-width:850px; border-radius:8px;" />
  </a>
</p>

Precompiled [TDLib](https://github.com/tdlib/td) (Telegram Database Library) for Android. Packaged as standalone Android Archive (AAR) binaries for all 4 native architectures, built in CI, and paired with a Kotlin Coroutines and Flow wrapper.

No compiling C++ from source. No Android NDK wrangling. Works with any Telegram client, bot frontend, cloud storage bridge, or MTProto Android application.

> **Documentation Site:** Setup guides and architecture notes available at [tdlib-android.vercel.app](https://tdlib-android.vercel.app/).
>
> **For AI Coding Agents:** Point your agent to [`https://tdlib-android.vercel.app/llms.txt`](https://tdlib-android.vercel.app/llms.txt) or [`llms-full.txt`](https://tdlib-android.vercel.app/llms-full.txt) for token-efficient API and Gradle context.

---

> [!TIP]
> **Quick navigation:** [Why](#why-tdlib-android) · [Features](#key-features) · [Architecture](#architecture--data-flow) · [Comparison](#ecosystem-comparison) · [Install](#installation) · [Usage](#usage-guide) · [ABI Matrix](#abi-support-matrix) · [CI/CD](#cicd-infrastructure) · [Downloads](#downloads--adoption) · [License](#license) · [Author](#author)


<a id="why-tdlib-android"></a>
## Why tdlib-android

Building TDLib for Android from scratch is notoriously slow and resource-intensive. Compiling native Telegram C++ code requires an Android NDK environment, hours of compilation time, 16+ GB of RAM, and fragile CMake scripts across 4 different architectures.

- **Zero Local NDK:** Drop prebuilt Maven Central dependencies or standalone AARs straight into your Android app without touching CMake or the NDK.
- **Android 15 (16KB Page Size) Ready:** Built with 16KB page alignment (`-Wl,-z,max-page-size=16384`) ensuring forward compatibility across modern Android devices.
- **Kotlin-First Architecture (`:ktx`):** Modern coroutines and reactive `Flow<Update>` update streams replace legacy JNI callback mechanics.
- **Complete Architecture Coverage:** Precompiled `arm64-v8a`, `armeabi-v7a`, `x86_64`, and `x86` native binaries in one package.

---

## Key Features

- **All 4 Android ABIs Included:** `arm64-v8a`, `armeabi-v7a`, `x86_64`, `x86`.
- **Android 15 (16KB Page Size) Compatible:** Built with 16KB page alignment (`-Wl,-z,max-page-size=16384`) ensuring forward compatibility across Pixel 8/9 and modern Android devices.
- **Zero Local Compilation:** Eliminates 30+ minute C++ compile times and out-of-memory crashes on developer workstations.
- **Coroutines & Flow First (`:ktx`):** Thin Kotlin bridge with `suspend fun send()` and reactive `Flow<Update>` update streams.
- **Built-in Proguard / R8 Rules:** Ships with consumer rules (`consumer-rules.pro`) preventing code shrinkers from stripping native JNI entry points.
- **Automated Upstream Tracking:** Scheduled CI monitors upstream `tdlib/td` releases and builds fresh AARs on new versions.
- **Strict ELF Validation:** Every binary is verified via `readelf -h` architecture checks before packaging.

---

## Architecture & Data Flow

```text
+-------------------------------------------------------------+
|                     Android Application                     |
|            (Jetpack Compose / XML / ViewModels)             |
+-------------------------------------------------------------+
                              |
                              v
+-------------------------------------------------------------+
|                 tdlib-android:ktx Module                    |
|   - TdClient (Lifecycle, CoroutineScope)                    |
|   - suspend fun send(Function<T>): T                        |
|   - SharedFlow<Update> (Stateless, Unlimited Buffer)        |
+-------------------------------------------------------------+
                              |
                              v
+-------------------------------------------------------------+
|                 tdlib-android:core Module                   |
|   - Java JNI Glue (Client.java, TdApi.java)                 |
|   - Prebuilt libtdjni.so (Embedded for 4 ABIs)              |
+-------------------------------------------------------------+
                              |
                              v
+-------------------------------------------------------------+
|                   Telegram MTProto Gateway                  |
+-------------------------------------------------------------+
```

---

## Ecosystem Comparison

Why this repository exists compared to historical and abandoned alternatives:

| Solution | Status | ABIs | Kotlin Flow | Auth/NDK Required |
| :--- | :--- | :--- | :--- | :--- |
| **tdlib-android (This Project)** | **Active** | **4 ABIs (arm64, armv7, x86_64, x86)** | **Yes (`:ktx`)** | **Zero (Precompiled AAR)** |
| `xephosbot/tdlib-kmp` (`io.github.xephosbot:tdlib-kmp`) | Active (KMP alpha, `1.8.71-1.0.0-alpha05`) | KMP targets | Yes (KMP) | Zero (Maven Central; Kotlin 2.5+ / JVM 21) |
| `fazilus/tdlib-android` | Archived | Legacy prebuilt | No | Archived / Unmaintained |
| `up9cloud/android-libtdjson` | Raw `.so` tarballs (`v1.8.65`) | Partial | No (Java only) | Manual `.so` setup (no AAR/Kotlin wrapper) |
| `TGX-Android/tdlib` | Internal only | Varies | No | Forked internal API |
| `tdlibx/td-ktx` | Active (`1.8.56-RC10`, Aug 6, 2026) | Partial | Partial | Legacy setup |
| `g000sha256/tdl-coroutines` | Active (`20.0.0`, Dec 23, 2026) | KMP + Android | Yes | Gradle / KMP setup |
| Local NDK Build | Manual | Manual | No | High RAM + Long compile times |

---

## Installation

### Option 1: Maven Central (Recommended)

Add the prebuilt TDLib artifacts directly from Maven Central:

```kotlin
// settings.gradle.kts
dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
    }
}

// app/build.gradle.kts
dependencies {
    // Core prebuilt TDLib with 4 ABIs + Java JNI classes
    implementation("io.github.tdlib-android:core:0.1.7")

    // Kotlin Coroutines & Flow wrapper
    implementation("io.github.tdlib-android:ktx:0.1.7")
}
```

### Option 2: Direct AAR Download (GitHub Releases / Offline)

Download precompiled artifacts from the [latest release](https://github.com/AkashPriyadarshii/tdlib-android/releases/latest):

- `core-release.aar` : Native TDLib binary for all 4 ABIs (~39 MB)
- `ktx-release.aar` : Kotlin Coroutines & Flow wrapper (~44 KB)
- `checksums.txt` : SHA-256 integrity checksums

Place the `.aar` files in your project's `app/libs/` directory:

```kotlin
// settings.gradle.kts
dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
        flatDir { dirs("libs") }
    }
}

// app/build.gradle.kts
dependencies {
    implementation(files("libs/core-release.aar"))
    implementation(files("libs/ktx-release.aar"))
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
}
```

---

## Usage Guide

> [!NOTE]
> Ensure `app/src/main/AndroidManifest.xml` declares `<uses-permission android:name="android.permission.INTERNET" />` so TDLib can open MTProto connections.

### 1. Initialize Native Client

Load the native JNI library and instantiate `TdClient` with your application directory and API credentials:

```kotlin
import io.github.tdlibandroid.ktx.TdClient
import io.github.tdlibandroid.ktx.awaitReady
import io.github.tdlibandroid.ktx.updatesOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.drinkless.tdlib.TdApi

// 1. Load prebuilt native binary
System.loadLibrary("tdjni")

// 2. Instantiate client
val filesDir = context.filesDir.absolutePath + "/tdlib"
val client = TdClient(
    filesDir = filesDir,
    verbosityLevel = 1,                      // 0=Fatal, 1=Error, 2=Warn, 5=Debug
    apiId = YOUR_TELEGRAM_API_ID,           // From https://my.telegram.org
    apiHash = "YOUR_TELEGRAM_API_HASH"
)

// 3. Initialize background worker
client.init()
```

### 2. Collect Real-Time Updates

Listen to incoming Telegram updates reactively using Kotlin Flows:

```kotlin
CoroutineScope(Dispatchers.IO).launch {
    // Collect all updates
    client.updates.collect { update ->
        when (update) {
            is TdApi.UpdateNewMessage -> {
                println("New message received: ${update.message.id}")
            }
            is TdApi.UpdateConnectionState -> {
                println("Connection state: ${update.state}")
            }
        }
    }
}
```

### 3. Filter Specific Update Types

Use `updatesOf<T>()` for clean type-safe subscriptions:

```kotlin
CoroutineScope(Dispatchers.IO).launch {
    client.updatesOf<TdApi.UpdateNewMessage>().collect { update ->
        val message = update.message
        val content = message.content
        if (content is TdApi.MessageText) {
            println("Text: ${content.text.text}")
        }
    }
}
```

### 4. Send Requests (Suspend Functions)

Dispatch requests asynchronously and receive typed results:

```kotlin
CoroutineScope(Dispatchers.IO).launch {
    try {
        // Wait until client completes handshake
        client.awaitReady()

        // Fetch TDLib version
        val response = client.send(TdApi.GetOption("version"))
        if (response is TdApi.OptionValueString) {
            println("Connected to TDLib version: ${response.value}")
        }

        // Fetch current user info
        val me = client.send(TdApi.GetMe())
        println("Logged in as: ${me.firstName} (@${me.usernames?.activeUsernames?.firstOrNull()})")

    } catch (e: TdException) {
        if (e.isFloodWait) {
            println("Rate limited: retry after ${e.floodWaitSeconds} seconds")
        } else if (e.isUnauthorized) {
            println("Session expired or unauthorized")
        } else {
            println("TDLib Error [${e.code}]: ${e.message}")
        }
    }
}
```

### 5. Track File Downloads / Uploads

Track file transfer progress reactively:

```kotlin
CoroutineScope(Dispatchers.IO).launch {
    client.trackFile(fileId = 12345).collect { file ->
        val downloaded = file.local.downloadedSize
        val total = file.expectedSize
        val percent = if (total > 0) (downloaded * 100 / total) else 0
        println("Download progress: $percent% ($downloaded / $total bytes)")
    }
}
```

### 6. Clean Up on App Destruction

Release native pointers and cancel active coroutine scopes:

```kotlin
override fun onDestroy() {
    super.onDestroy()
    client.close()
}
```

---

## ABI Support Matrix

| ABI | Architecture | Target Devices | Real-World Verified |
| :--- | :--- | :--- | :--- |
| **`arm64-v8a`** | AArch64 (64-bit ARM) | Modern Android devices (2016+) | Realme GT 7 (Dimensity 9400e), Pixel 8 |
| **`armeabi-v7a`** | ARMv7 (32-bit ARM) | Legacy / budget Android phones | Verified via readelf |
| **`x86_64`** | AMD64 / Intel 64-bit | Android Studio emulators & ChromeOS | Android 14 / 15 / 16 Emulators |
| **`x86`** | i686 (32-bit x86) | Legacy emulators & embedded hardware | Verified via readelf |

---

## Proguard & R8 Configuration

`core-release.aar` automatically bundles `consumer-rules.pro`:

```proguard
-keep class org.drinkless.tdlib.** { *; }
-dontwarn org.drinkless.tdlib.**
```

No manual ProGuard or R8 rules required in consuming application modules.

---

## Troubleshooting

1. **`java.lang.UnsatisfiedLinkError: dlopen failed: library "libtdjni.so" not found`** — ABI mismatch or packaging exclusion. Ensure the target device architecture is included in `ndk.abiFilters` (`tdlib-android` ships `arm64-v8a`, `armeabi-v7a`, `x86_64`, and `x86`).
2. **Memory issues during local compilation** — Building TDLib from C++ source requires 16+ GB RAM and up to 2 hours. Use `tdlib-android` prebuilt AARs; zero local NDK compilation is performed.
3. **Compatibility with Android 15+ (`compileSdk` / `targetSdk` 36)** — Tested and verified with 16 KB memory page alignment (`-Wl,-z,max-page-size=16384`).

---

## CI/CD Infrastructure

The repository runs completely automated cloud builds using GitHub Actions:

- **Dockerized Matrix Builds:** Cross-compiles OpenSSL and TDLib with Android NDK across 4 independent runner jobs.
- **10GB Swap Space:** Prevents compiler OOM during heavy template instantiation.
- **Fail-Fast Gates:** If any ABI compilation fails, the release pipeline aborts to prevent shipping partial binary sets.
- **Automated Checksums:** SHA-256 hashes generated and verified for all output binaries.

---

## License

- **TDLib Native Code & Java Bindings (`:core`):** [Boost Software License 1.0 (BSL-1.0)](LICENSE-BSL) ([Upstream](https://www.boost.org/LICENSE_1_0.txt)).
- **Kotlin Wrapper Module (`:ktx`):** [Apache License 2.0](LICENSE-APACHE).
- See the consolidated [LICENSE](LICENSE) file for full terms.

---

## Community & Security

- **Security Advisories:** Review our [Security Policy](SECURITY.md) to report vulnerabilities privately.
- **Code of Conduct:** Read our [Code of Conduct](CODE_OF_CONDUCT.md) for community standards.
- **Contributing:** Check [CONTRIBUTING.md](CONTRIBUTING.md) for build constraints and workflow architecture.

---

<a id="downloads--adoption"></a>
## Downloads & Adoption

[![GitHub Release Downloads Badge](https://img.shields.io/endpoint?url=https%3A%2F%2Fraw.githubusercontent.com%2FAkashPriyadarshii%2Ftdlib-android%2Fmain%2Fdocs%2Fdownloads-badge.json&style=for-the-badge&color=27a644)](#downloads--adoption)
[![GitHub Release Downloads](https://img.shields.io/github/downloads/AkashPriyadarshii/tdlib-android/total?style=for-the-badge&logo=github&color=27a644)](https://github.com/AkashPriyadarshii/tdlib-android/releases)
[![Latest Release Downloads](https://img.shields.io/github/downloads/AkashPriyadarshii/tdlib-android/latest/total?style=for-the-badge&logo=github&color=2ea44f)](https://github.com/AkashPriyadarshii/tdlib-android/releases/latest)
[![Maven Central Version](https://img.shields.io/maven-central/v/io.github.tdlib-android/core?style=for-the-badge&logo=apachemaven&color=blue)](https://central.sonatype.com/artifact/io.github.tdlib-android/core)

> [!NOTE]
> **Download Metrics:** The downloads badge shows **total merged downloads** (GitHub Releases + Maven Central/Scarf). The badge and telemetry chart are auto-updated daily via `update-metrics.yml`.
>
> **Maven Central Publisher Insights (Sonatype + Scarf, Sep–Nov 2026):** **27.5K** downloads across **2.6K** unique sources and **252** detected companies (monthly: **4.0K** Sep → **13.3K** Oct → **10.1K** Nov through Nov 27; detected companies: **71** → **124** → **144**). Includes CI re-fetching, evaluation, and automated scanning.

<p align="center">
  <img src="docs/downloads-chart.svg" alt="Release Downloads & Artifact Telemetry" width="100%" style="max-width:850px; border-radius:8px;" />
</p>

<p align="center">
  <a href="https://star-history.com/#AkashPriyadarshii/tdlib-android&Date">
    <img src="https://api.star-history.com/svg?repos=AkashPriyadarshii/tdlib-android&type=Date" alt="Star History Chart" width="100%" style="max-width:850px; border-radius:8px;" />
  </a>
</p>

---

<a id="ecosystem"></a>
## Ecosystem

- [jev-seo](https://github.com/AkashPriyadarshii/jev-seo)
- [jev-superpowers](https://github.com/AkashPriyadarshii/jev-superpowers)
- [jev-curate](https://github.com/AkashPriyadarshii/jev-curate)
- [jev-git](https://github.com/AkashPriyadarshii/jev-git)
- [tdlib-android](https://github.com/AkashPriyadarshii/tdlib-android)
- [kharcha](https://github.com/AkashPriyadarshii/kharcha)

---

## Custom Build / Integration Sprint

For teams shipping production Android apps on TDLib that need tailored native builds or direct troubleshooting beyond standard GitHub Issues:

- **Fixed-Scope Build & Integration Fix ($299):** Custom ABI or upstream TDLib version/flag builds, 16KB page-size/NDK/R8 troubleshooting, or `:core`/`:ktx` integration into an existing Gradle project.
- **Priority Support ($150/mo):** Ongoing dependency updates, upstream TDLib upgrade assistance, and priority issue triage.

To scope a sprint or request support, reach out via [akashpriyadarshi.is-a.dev/contact](https://akashpriyadarshi.is-a.dev/contact).

---

## Author

Maintained by **[Akash Priyadarshi](https://github.com/AkashPriyadarshii)** (Patna, Bihar, India). Built to provide reliable, zero-friction TDLib native distribution for the Android developer community.

- GitHub: [AkashPriyadarshii](https://github.com/AkashPriyadarshii)
- Portfolio: [akashpriyadarshi.is-a.dev](https://akashpriyadarshi.is-a.dev) · Project page: [akashpriyadarshi.is-a.dev/projects/tdlib-android/](https://akashpriyadarshi.is-a.dev/projects/tdlib-android/)
- LinkedIn: [akashpriyadarshii](https://linkedin.com/in/akashpriyadarshii)
- Resume: [akashpriyadarshii.github.io/Resume](https://akashpriyadarshii.github.io/Resume/)

Social: [X/Twitter](https://x.com/Akash__ydv001) · [Threads](https://www.threads.net/@akash.priyadarshii) · [Instagram](https://www.instagram.com/akash.priyadarshii/)

---

## Contributors

See [CONTRIBUTING.md](CONTRIBUTING.md). PRs welcome.

---

Zero local NDK. Zero source compile. Precompiled TDLib for modern Android.
