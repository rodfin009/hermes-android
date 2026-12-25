# Hermes Android — app scaffold

Initial Android project skeleton for the plan in `../PLAN.md`: Kotlin +
Jetpack Compose UI, a foreground service, a PRoot/Ubuntu process bridge,
and first-run setup scripts. **This is a scaffold, not a working app, and
no APK has been built from it yet.**

## What is here

- `settings.gradle.kts`, `build.gradle.kts`, `app/build.gradle.kts`
  Gradle (AGP 8.7.3, Kotlin 2.0.21, Compose BOM 2024.12.01),
  compile/target SDK 35, min SDK 26, `arm64-v8a` only.
- `app/src/main/AndroidManifest.xml`
  Permissions: Internet, foreground service (special use), notifications,
  wake lock, boot-completed, battery-optimisation exemption request.
  Cleartext HTTP is allowed **only** to `127.0.0.1`/`localhost`
  (`res/xml/network_security_config.xml`) for local dev/Hermes UIs.
- `MainActivity` + `ui/HermesApp.kt`
  Compose tabs: Hermes (local WebView), Terminal (stub), Preview
  (localhost:3000 WebView), Tasks (stub).
- `service/HermesForegroundService.kt`, `service/BootReceiver.kt`
  Persistent notification, partial WakeLock, `START_STICKY`, restart on
  boot / app update.
- `linux/RootfsInstaller.kt` — stub: download + SHA-256 verify + extract
  Ubuntu ARM64 rootfs (URL/checksum intentionally blank pending research).
- `linux/ProotRunner.kt` — builds PRoot command lines, bind mounts,
  spawns processes. Expects `libproot.so` in `jniLibs/arm64-v8a/`
  (not included; see below).
- `linux/ProcessSupervisor.kt` — restart loop for the in-Ubuntu
  supervisor that keeps the Hermes gateway/cron alive.
- `bridge/AndroidBridge.kt` — task-result notifications; planned
  loopback bridge for URL/clipboard/files.
- `app/src/main/assets/scripts/`
  `setup-ubuntu.sh` (apt, Python, tools; Node install TODO),
  `install-hermes.sh` (official command TODO from research),
  `hermes-supervisor.sh`, `nextjs-smoke.sh`.

## What is missing / not done

1. **No JDK or Android SDK in the authoring environment** (Linux x86_64,
   verified: no `java`, `gradle`, `sdkmanager`, or `adb`), so nothing was
   compiled and **no APK exists**. Kotlin/Gradle files are written to be
   buildable but are unverified by a compiler.
2. `gradle/wrapper/gradle-wrapper.jar` is absent (needs Gradle/Android
   Studio to generate).
3. PRoot ARM64 binaries (`libproot.so` + loader) are not bundled;
   licensing (GPL) and source must be settled first.
4. Ubuntu rootfs is not bundled or pinned (URL + SHA-256 TODO).
5. Hermes install command/version and local UI/API port are TODOs pending
   the research inventory; the Hermes tab points at a placeholder port.
6. Terminal is a placeholder (no PTY/xterm.js wiring yet).
7. No app icon, signing config, or Play/F-Droid packaging.

## How to build (on a machine with the toolchain)

Prerequisites: JDK 17, Android SDK Platform 35 + Build-Tools, an ARM64
device or emulator (a physical REDMI is the real test target).

```bash
# 1. Generate the wrapper once (or open the folder in Android Studio)
gradle wrapper --gradle-version 8.9

# 2. Point Gradle at your SDK
echo "sdk.dir=$ANDROID_HOME" > local.properties

# 3. Build a debug APK
./gradlew :app:assembleDebug
# -> app/build/outputs/apk/debug/app-debug.apk

# 4. Install on a connected device
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Expect first-build fixes (dependency/version drift) since this scaffold
has never been compiled. Record them here as they are resolved.

## Reality constraints (from PLAN.md)

Without root/AVF there is no separate Linux kernel, systemd, or Docker:
this is a full Ubuntu **userland** under PRoot on the Android kernel.
Background permanence is best-effort (foreground service + WakeLock +
battery exemption + boot restart) and must be validated on the user's
REDMI Note 15 — see `../tests/TEST-PLAN.md`.
