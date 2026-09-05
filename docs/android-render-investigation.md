# Android Render Investigation

## Observed device result

The Honor Pad 9 reaches the Ballance game loop: touch controls and Java overlays are visible, level audio and music play, but no bgfx or 3D pixels appear. This narrows the failure to frame submission or presentation rather than assets, SDL activity startup, or game logic.

## Verified local behavior

SDL3 creates an Android `ANativeWindow` for every SDL window and creates an `EGLSurface` only when the window has `SDL_WINDOW_OPENGL`. Ballance creates its SDL window without that flag, so bgfx should own the EGL surface. The current port passes `SDL_PROP_WINDOW_ANDROID_WINDOW_POINTER` to bgfx.

## External references

- [bgfx API reference](https://bkaradzic.github.io/bgfx/bgfx.html) describes `PlatformData.nwh` as the native window handle and `bgfx::frame()` as the presentation boundary.
- [bgfx issue #805](https://github.com/bkaradzic/bgfx/issues/805) documents SDL/Android EGL ownership conflicts when both libraries create a surface.
- [bgfx issue #935](https://github.com/bkaradzic/bgfx/issues/935) records the same SDL/Android surface conflict pattern.
- [Android NDK ANativeWindow reference](https://developer.android.com/ndk/reference/group/a-native-window) identifies `ANativeWindow` as the producer endpoint displayed by the system compositor.

## Next probe

The next diagnostic build forces an opaque final bgfx clear view. If it remains black, bgfx frames are not presenting to the Android surface. If it becomes colored, presentation works and the remaining issue is in the game draw/view pipeline.

## Follow-up evidence

The opaque clear probe remained black while Ballance audio and touch responses continued. This rules out a missing game draw call as the only explanation and points to the Android presentation path.

- [bgfx issue #1337](https://github.com/bkaradzic/bgfx/issues/1337) notes that calling `bgfx::renderFrame()` before `bgfx::init()` declares the caller as the render thread for an embedded integration.
- [bgfx API reference](https://bkaradzic.github.io/bgfx/bgfx.html) describes the API-thread/render-thread handshake between `bgfx::frame()` and `bgfx::renderFrame()`.
- [bgfx issue #805](https://github.com/bkaradzic/bgfx/issues/805) documents that SDL and bgfx competing for an Android EGL surface can prevent correct presentation.

The next implementation therefore makes the SDL main thread the bgfx render thread by calling `bgfx::renderFrame()` before initialization, while the Ballance loop remains the API thread that calls `bgfx::frame()`.
