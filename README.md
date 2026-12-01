# ToDuo

An offline Android scratchpad for Retroid Pocket Duo. View the full page on one screen and write on the other.

<img src="docs/poster.png" width="900" alt="ToDuo: dual-screen handwriting, drawing tools, symbols, paper styles and themes">

Device photo: [Retroid](https://www.goretroid.com/products/retroid-pocket-duo-handheld). App screens captured from ToDuo.

## Features

- Landscape US Letter page with a magnified editor and four orientations.
- Pen, highlighter, stroke/area erasers, undo and redo.
- Box, tick and cross stamps with independent sizes.
- Plain, horizontal ruled, vertical ruled and grid paper; five page colors and five themes.
- Pinch zoom, two-finger pan, horizontal/vertical scrollbars and an optional viewport outline.
- Automatic local saving, full-page PNG export at 200 DPI and a home-screen widget.
- Android 11 or newer. No account or network access required.

## Controls

Write with one finger; use two fingers to pan or pinch. Tap the selected drawing tool again for its options. **Symbols** opens the stamp picker; **More** contains paper, color, theme, export and clear options.

The bottom-left eye button toggles the viewport outline. The adjacent arrow returns to the page's top-left corner. **Fit width** resets horizontal cropping.

Add **ToDuo · Page** from your launcher's Android widget picker. On Cocoon 3.12, the preview can remain stale until the launcher restarts.

## Build

Requires Windows, PowerShell, JDK 17+, Android SDK platform 35 and build-tools 35.0.0.

```powershell
$env:ANDROID_HOME = "C:\Android\Sdk"
.\build.ps1
```

The APK is written to `dist/ToDuo.apk`. Add `-Debug` for a debug build. `-SdkRoot` and `-JavaHome` can override the environment. The local development signing key is stored in `.local/` and excluded from Git.

## Test

```powershell
.\tools\verify.ps1
.\tools\verify.ps1 -Run -Serial DEVICE_SERIAL -Adb C:\Android\Sdk\platform-tools\adb.exe
```

Device tests require a connected Duo and restore its saved page, editor settings and rotation settings after testing.

## AI Usage Statement

OpenAI Codex was used during the development of ToDuo.
