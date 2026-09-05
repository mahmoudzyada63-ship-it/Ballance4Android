# Building Ballance4Android

This guide provides step-by-step instructions for building the **Ballance4Android** native package from source.

> [!TIP]
> **Low-Memory Optimization & Verification Context:**
> This recreational project was developed and built in partnership with **Antigravity** (Google DeepMind) on a memory-constrained host machine:
> - **Host Laptop:** Dell Latitude 5490
> - **OS:** Windows 10 Pro 64-bit (22H2 / Build 19045)
> - **CPU:** Intel Core i5-8350U (4 Cores / 8 Threads)
> - **Installed RAM:** 8 GB DDR4 (~1.2 GB free physical memory)
> - **GPU:** Intel UHD Graphics 620
> 
> Because C++ compilation of large game engines can quickly exhaust RAM, the configurations below (`-Xmx1536m`, `workers.max=1`) and the instant standalone builder (`scripts/build_apk.py`) were specifically engineered and tested to guarantee stable builds without memory crashes on 8 GB systems.

---

## 1. Prerequisites

Ensure you have the following installed on your host system:

| Tool | Recommended Version | Notes |
|---|---|---|
| **Operating System** | Windows 10/11, Ubuntu 22.04+, or macOS 13+ | 64-bit required |
| **JDK** | OpenJDK 17 | JDK 17 or 21 compatible with AGP 8.7 |
| **Android SDK** | Platforms: API 35, Build-Tools 35.0.0 | Set `ANDROID_HOME` |
| **Android NDK** | `27.3.13750724` (NDK r27) or newer | Set in `local.properties` |
| **CMake** | 3.22.1 or newer | Available via Android SDK tools |
| **Git** | 2.30+ | Required for submodules and patches |

---

## 2. Preparing Source Dependencies & Patches

Ballance4Android relies on upstream **Ballanced** and **SDL3**. We provide automated scripts to clone and patch them.

### On Linux / macOS / Git Bash:
```bash
chmod +x scripts/setup_sources.sh
./scripts/setup_sources.sh
```

### On Windows (PowerShell):
```powershell
Set-ExecutionPolicy -Scope Process -ExecutionPolicy Bypass
.\scripts\setup_sources.ps1
```

This will:
1. Clone `https://github.com/doyaGu/Ballanced.git` (branch `sdl`) with all nested submodules into `native/Ballanced`.
2. Clone `https://github.com/libsdl-org/SDL.git` into `native/SDL`.
3. Apply the Android-specific patches located in `patches/`.

---

## 3. Configuring Low-Memory Settings

If your build machine has 8 GB RAM or less, prevent Gradle and the C++ compiler from exhausting physical memory:

### In `android/gradle.properties`:
```properties
org.gradle.jvmargs=-Xmx1536m -XX:MaxMetaspaceSize=384m
org.gradle.workers.max=1
org.gradle.parallel=false
```

### In `android/local.properties`:
Create `android/local.properties` with the path to your Android SDK and NDK:
```properties
sdk.dir=/path/to/your/android-sdk
ndk.dir=/path/to/your/android-sdk/ndk/27.3.13750724
```

---

## 4. Compiling the APK

There are two ways to compile Ballance4Android:

### Option A: Instant Standalone Builder (Recommended for fast packaging)
If you are modifying Java/UI code or using the prebuilt native libraries (`android/app/src/main/jniLibs/arm64-v8a`), you can build the APK in **less than 10 seconds** without launching heavy Gradle daemons:

- **Windows:** Double-click `scripts/build_apk.bat` or run:
  ```powershell
  python scripts/build_apk.py
  ```
- The APK will be instantly compiled, aligned, and signed at:
  ```text
  ../Ballance4Android-Test.apk
  ```

---

### Option B: Standard Gradle Build (Full Compilation)
To build via Android Gradle Plugin (and compile C++ sources via CMake if enabled):

#### On Linux / macOS:
```bash
cd android
./gradlew :app:assembleDebug --no-daemon --max-workers=1
```

#### On Windows:
```cmd
cd android
gradlew.bat :app:assembleDebug --no-daemon --max-workers=1
```

The resulting debug APK will be generated at:
```text
android/app/build/outputs/apk/debug/app-debug.apk
```

---

## 5. Installing & Running on Device

1. Connect your Android ARM64 device with **USB Debugging** enabled.
2. Install the APK via ADB:
   ```bash
   adb install -r app/build/outputs/apk/debug/app-debug.apk
   ```
3. Start the application:
   ```bash
   adb shell am start -n com.biocolab.ballance/com.biocolab.ballance.BallanceActivity
   ```
4. Stream debug logs to your terminal:
   ```bash
   adb logcat -c
   adb logcat -v time BallanceActivity:V SDL:V BallanceAndroid:V *:S
   ```

---

## 6. Importing Game Assets on First Run

When you open the app for the first time:
1. A dialog will prompt you that **Ballance Game Assets** are required.
2. Choose **"Select Game Folder"** if you copied your legal PC game folder onto your phone storage, OR choose **"Select .ZIP Archive"** to select a compressed archive containing the game assets.
3. The app will extract/copy the assets directly to its private storage and launch the game.
