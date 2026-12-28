# DepthClock

An Android 10+ (API 29+) live wallpaper app built with **Kotlin**, **Jetpack Compose**, and **OpenGL ES 3.0**, featuring depth-layered customizable clocks, real-time 3D parallax, on-device photo subject segmentation, procedural GPU shaders, and portable `.zip` preset bundles.

## Features

- **OpenGL ES 3.0 3D Parallax Engine**
  - Unified renderer shared between `DepthClockWallpaperService` (Home & Lock Screen) and the live interactive Compose editor (`GLSurfaceView`).
  - **6 Built-in Procedural Shaders** with foreground occlusion layers: *Mountain Dusk*, *Aurora Veil*, *Neon Horizon*, *Liquid Obsidian*, *Deep Cosmos*, and *Botanical Glass*.
  - **User Photo 3D Depth Mode**: ML Kit Subject Segmentation + feathered continuous depth-field synthesis, depth-map UV displacement, depth-of-field blur, and interactive Foreground/Background brush mask refinement.
  - **Atmospheric FX**: Multi-depth floating particles (*Bokeh*, *Stardust*, *Fireflies*, *Snow*), vignette, dimming, and day/night adaptive exposure.
- **Extremely Customizable Clock & Complications**
  - **Digital** (*Horizontal*, *Stacked*, *Editorial Giant*, *Minimal Pill*) and **Analog** (*Minimal*, *Classic Roman*, *Skeleton Tech*, *Dot Matrix*) clocks.
  - Custom `.ttf`/`.otf` font import, variable font weight (100–900), letter spacing, Solid/Gradient/Glassmorphic/Outline fills, 3D extruded drop shadows, outer glow, 5 GPU blend modes, configurable Z-depth plane (*Behind Subject*, *Between Layers*, *In Front*), and 3D perspective X/Y tilt.
  - Direct-manipulation drag, pinch-to-scale, and two-finger rotate on the live preview canvas, plus Undo/Redo.
  - Live complications: Date, Battery % & charging status, Next Alarm, and keyless **Open-Meteo** weather with city search and local caching.
- **Smart Battery & Lock Screen Handling**
  - Adaptive FPS up to 120Hz while tilting/swiping, automatic throttling/sleep when stationary or screen off, minute-boundary wakeups, and 30Hz Low Power mode.
  - `KeyguardManager` Lock Screen detection to automatically fade/hide or independently reposition the app clock so it never collides with Android's system Lock Screen clock.
  - Material You `WallpaperColors` + dynamic photo palette extraction.
- **Offline-First Presets & `.zip` Bundles**
  - Room database preset library with self-contained portable `.zip` import/export (JSON config + embedded photo, mask, depth map, and custom font).

## Building

Requires JDK 17+ and Android SDK 35.

```bash
./gradlew testDebugUnitTest assembleDebug
```
