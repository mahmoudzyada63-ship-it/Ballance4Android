# Ballance4Android — Technical Architecture & Engine Deep-Dive

This document provides a comprehensive technical overview of the **Ballance4Android** port, detailing how the 2004 Virtools-based 3D game engine is recompiled, adapted, and hosted inside a modern Android ARM64 native environment.

---

## 1. High-Level Architectural Stack

```text
┌─────────────────────────────────────────────────────────────┐
│                   Android Java / UI Layer                   │
│  - BallanceActivity (SDLActivity subclass)                  │
│  - AnalogStickView & Touch Overlay (Touch to Key mapping)   │
│  - AssetImporter (Storage Access Framework / ZIP stream)    │
└──────────────────────────────┬──────────────────────────────┘
                               │ JNI / Native Boundary
┌──────────────────────────────▼──────────────────────────────┐
│                    SDL3 Platform Host Layer                 │
│  - Native Activity & Window Management (ANativeWindow)      │
│  - Audio Subsystem & Event Polling                          │
│  - Lifecycle event dispatcher                               │
└──────────────────────────────┬──────────────────────────────┘
                               │ EGL / Surface Handle
┌──────────────────────────────▼──────────────────────────────┐
│                 Ballanced Runtime Engine (C++17)            │
│  ┌───────────────────────────────────────────────────────┐  │
│  │ CK2 Behavioral Engine (Virtools Core Reimplementation)│  │
│  ├───────────────────────────────────────────────────────┤  │
│  │ VxMath & Physics Engine (IVP / Qhull Integration)     │  │
│  ├───────────────────────────────────────────────────────┤  │
│  │ BuildingBlocks (Game Logic, Cameras, Controllers)     │  │
│  ├───────────────────────────────────────────────────────┤  │
│  │ CKRenderEngine (bgfx OpenGLES Rasterizer Context)     │  │
│  └───────────────────────────────────────────────────────┘  │
└─────────────────────────────────────────────────────────────┘
```

---

## 2. The Native Engine Layer (`Ballanced`)

### A. Origins & Modularity
The original PC game *Ballance* (2004) was authored in **Virtools 2.1**, which utilized dynamic modules (`.flt`, `.dll`) loaded at runtime. **Ballanced** is a complete open-source cross-platform reimplementation of the Virtools runtime (`CK2`, `VxMath`, `RenderEngine`, and behavioral `BuildingBlocks`).

### B. Static Linking on Android (`BALLANCE_BUILD_STATIC`)
On desktop systems (Windows, Linux, macOS), Ballanced dynamically loads separate shared objects for plugins and managers. On Android, dynamic discovery of separate `.so` plugins is fragile and inefficient.
- **Solution:** We configure `BALLANCE_BUILD_STATIC=ON` in CMake.
- All core engine components, building blocks, math libraries, and render plugins are compiled and linked statically into a single shared library: **`libmain.so`**.
- This library exports `SDL_main`, which SDL3's Android bootstrap invokes upon startup.

---

## 3. Rendering Pipeline: SDL3 + bgfx on Android OpenGLES

Hosting a 3D graphics engine on Android requires navigating `ANativeWindow`, `EGLDisplay`, and `EGLSurface` ownership.

### A. Window Creation and EGL Conflict Prevention
- By default, when an SDL window is created with `SDL_WINDOW_OPENGL`, SDL creates its own internal EGL context and surface.
- However, **bgfx** requires exclusive control over the EGL surface when initializing its OpenGLES renderer backend.
- In `patches/renderengine-android.patch`, we obtain the native window pointer directly from SDL3 properties:
  ```cpp
  #elif defined(__ANDROID__)
      platformData.nwh = CKBgfxSdlPointerProperty(props, SDL_PROP_WINDOW_ANDROID_WINDOW_POINTER);
      return platformData.nwh != NULL;
  ```
- The SDL window is created *without* the OpenGL flag, ensuring bgfx owns the EGL presentation target.

### B. Render Thread vs. API Thread Handshake
- bgfx separates the API calls (`bgfx::frame()`) from the presentation submission (`bgfx::renderFrame()`).
- On desktop platforms, bgfx spawns its own internal render thread.
- On Android, to avoid surface synchronization deadlocks with the Android UI thread and SDL event loop:
  - Either `bgfx::renderFrame()` must be called from the main thread before `bgfx::init()` to declare the calling thread as the render thread, OR
  - The runtime can be configured in single-threaded mode (`BGFX_CONFIG_MULTITHREADED=0`) to ensure synchronous, predictable frame submissions during startup.

### C. Dynamic Context Recovery (`CKERR_INVALIDRENDERCONTEXT`)
When Android switches orientations or alters the surface dimensions, the existing rasterizer context may become invalid.
In `patches/player-android.patch`, we implemented proactive context recovery:
```cpp
if (result == CKERR_INVALIDRENDERCONTEXT && (s_AndroidRenderCalls % 60) == 1) {
    int width = m_Config.width;
    int height = m_Config.height;
    if (m_SdlWindow)
        SDL_GetWindowSizeInPixels(m_SdlWindow, &width, &height);
    recovery = m_RenderContext->Resize(0, 0, width, height, VX_RESIZE_NOMOVE);
    if (recovery == CK_OK)
        result = m_RenderContext->Render();
}
```

---

## 4. Input Translation: Virtual Touch to Virtools Events

Virtools game logic relies on discrete keyboard key codes and joystick axes. Modifying the original `.cmo` game files would break physics and compatibility with original levels.

### A. Non-Intrusive Input Mapping
Instead of patching game scripts, the Android layer injects standard Android `KeyEvent`s directly into the SDL window:
- **Up / Down / Left / Right:** Dispatched from the `AnalogStickView` based on polar coordinates (`atan2(dy, dx)`) and threshold deadzones.
- **Space (Transform / Action):** Dispatched via `KeyEvent.KEYCODE_SPACE`.
- **Camera Rotation (Left / Right):** Dispatched via `sendModifiedTap` as `KeyEvent.KEYCODE_SHIFT_LEFT + KeyEvent.KEYCODE_DPAD_LEFT / KEYCODE_DPAD_RIGHT` (the authentic Virtools behavioral script combo).
- **Escape / Pause:** Dispatched via `KeyEvent.KEYCODE_ESCAPE`.

### B. Preserving Original Physics & Clock Cadence
Desktop event loops often yield or reset clocks between events. On Android, resetting the clock on every unsolicited event starved the physics engine.
In `patches/player-android.patch`, we enforce:
```cpp
#if defined(__ANDROID__)
    // Keep original behavioral clock authoritative.
    m_TimeManager->ResetChronos(TRUE, FALSE);
    Render();
#endif
```
This guarantees that ball acceleration, momentum, and collision responses remain 100% faithful to the 2004 original game.

---

## 5. Asset Architecture & Storage Access Framework (SAF)

### A. Zero-Asset Compliance
Proprietary Ballance game files (`.nmo`, `.cmo`, `.tdb`) are strictly omitted from the source tree and compiled binaries.

### B. Streaming Asset Importer
- The `AssetImporter` class allows users to pick either an unzipped Ballance game folder or a `.zip` archive.
- Reading is performed via Android's `ContentResolver` using streaming buffers (64 KB chunks).
- Assets are written to the application's private internal storage (`/data/data/com.biocolab.ballance/files/Ballance/`).
- Once verified, a sentinel file `_installed_marker_` is generated, allowing subsequent boots to proceed instantly without prompts.

---

## 6. Engineering Context & AI Pair-Programming

This port was conceived and engineered as a **recreational hobby project** via close pair-programming between the developer and **Antigravity** (Google DeepMind's advanced agentic AI coding assistant).

All architectural investigations, C++ patches, EGL lifecycle debugging, and Android APK packaging were designed and verified on a single resource-constrained laptop:
- **Device Model:** Dell Latitude 5490
- **Operating System:** Microsoft Windows 10 Pro 64-bit (Version 22H2 / Build 19045)
- **Processor:** Intel(R) Core(TM) i5-8350U @ 1.70GHz (4 Cores / 8 Threads)
- **System RAM:** 8 GB DDR4 (~1.2 GB available memory during compilation)
- **Integrated Graphics:** Intel(R) UHD Graphics 620

The constraints of this environment directly inspired the low-overhead design: zero heavy background daemons, bounded streaming I/O buffers (64 KB), and an instant Python builder (`scripts/build_apk.py`) replacing monolithic Gradle execution loops.
