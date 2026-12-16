# Screen Canvas (`README.md`)

Comprehensive technical reference, architecture guide, module/function catalog, data schemas, signing certificate details, and release workflow for **Screen Canvas**. Kept in the repository root and updated alongside every release.

---

## 1. Project Identity & Runtime Summary

| Property | Value |
| :--- | :--- |
| **App Name** | `Screen Canvas` |
| **Author** | `MiladMoro88` |
| **Version Name** | `2.1.1` |
| **Version Code** | `65` |
| **Application ID** | `com.miladmoro88.screencanvas` |
| **Package / Namespace** | `com.sc` |
| **Min / Target / Compile SDK** | `24` / `36` / `36` (`minorApiLevel = 1`) |
| **Build Toolchain** | AGP `9.1.1`, Kotlin `2.4.21`, Jetpack Compose BOM `2024.09.00`, Material 3, KSP `2.3.5` |
| **Artifact Output** | `/apk/Screen-Canvas-v2.1.1.apk` (previous APKs replaced on each release) |

### High-Level Architecture

Screen Canvas operates two isolated drawing environments sharing the same rendering primitives (`DrawingStroke`, `ShapeCorrector`, `StrokeEraseHelper`, `drawStrokeList`, Material 3 glassmorphic UI components):

1. **System-Wide Floating Overlay (`com.sc.overlay`)**:
   - Runs inside `OverlayDrawingService` via `WindowManager` (`TYPE_APPLICATION_OVERLAY`), using `OverlayLifecycleOwner` to host a `ComposeView` tree.
   - Supports live screen annotation over other apps, pass-through **Touch Mode** (making the canvas window `FLAG_NOT_TOUCHABLE` while keeping the floating pill interactive), a Quick Settings `TileService` (`ScreenCanvasTileService`), and `QuickTileLaunchActivity` / launcher shortcut (`ACTION_LAUNCH_OVERLAY_SHORTCUT`).
   - Backed by `DrawingRepository` (`screen_canvas_prefs` DataStore).

2. **Free Canvas Infinite-Paper Workspace (`com.sc.freecanvas`)**:
   - Full-screen in-app drawing studio launched inside `MainActivity` / `ScreenCanvasScreen` (or via launcher shortcut `ACTION_OPEN_FREE_CANVAS_SHORTCUT` or incoming `.dcf` / `.pdf` share/open intent).
   - Fixed **8000 × 8000** world coordinate space (or exact multi-page **PDF Canvas** geometry matching each imported PDF page's native width/height with viewport-only multithreaded bitmap rendering, full-res tiling for tall 1-page PDFs, tight pan bounds, out-of-page annotation support, and left-edge auto-hiding `300ms` interactive scrollbar) with **0.25x – 40.0x** two-finger pinch zoom (`maxOf(40.0f, fitZoom * 20f)` on PDFs) and pan, paper presets & custom background colors preserved cleanly across PDF sessions, ruled/grid page decorations, persistent save slots (`Save 1`, `Save 2`, ... with dynamic active-slot topbar title, conditional **`New`** / **`Reset Canvas`** actions, direct **`"Saved"`** quick-save, optional **`Save Viewpoint Location`** pan/zoom persistence, static PDF slot icon preview, and **30-second Auto Save** `"Auto-saved!"` save-icon toast), rich transformable text boxes with pixel-sampled PDF auto contrast, bundled/imported fonts and hoisted deletion confirmation, single-active-page PNG image export, single/multi-page non-PDF canvas **`.pdf` export**, and streamed `ZipEntry.STORED` ZIP `.dcf` (`metadata.xml` + `modifications.xml` v1 + page-1 `icon.png` + embedded PDF + `<FontName>-<Variant>.ttf` custom fonts) export/import/share/Open-With support.
   - Backed by `FreeCanvasRepository` (`free_canvas_prefs` DataStore).

3. **Water Canvas Physics Puzzle Game (`com.sc.watercanvas`)**:
   - Hidden Easter-Egg mini-game disabled and hidden by default; unlocked by tapping the pill-styled main-menu version label 7 consecutive times (showing countdown toasts at taps 4–6 and `"Easter egg unlocked."` at tap 7; once discovered, long-pressing resets discovery, toggle visibility, game progress, and random level seed), and revealed directly as a live backdrop (`40%` desaturated primary scrim + quantized backdrop blur) beneath the rising main menu when pulled up anywhere on the scrollable screen (guarded by `Toggle Easter Egg` inside `App` settings) while the pinned top bar cross-fades in place and supports smooth `0.7×` reverse slide-down & 100% predictive back gestures.
   - Fixed non-scrollable **1000 × 1600** world-coordinate physics puzzle where players spend a limited fixed-base (`550f`) level ink budget drawing slippery paths (continuing cleanly across obstacles/glass as a single undo step) to guide 62 semi-transparent water particles from a trapezoid (`\_/`) cup around straight, curved (`CurvedObstacle`), and circular (`1..3` `CircleObstacle`) obstacles (`1-in-20` rare zero-normal-obstacle roll split `50%` zero obstacles/circles total vs `50%` circles-only; progressive brackets L1–L10 `1..3`, L11–L25 `2..3`, L26–L35 `3..4`, L36–L45 `3..5`, L46–L55 `4..6`, L56+ `5..10`) into a capacity-scaled bottom catch box (horizontally oscillating on L46+) with dynamic flowing-water SFX across **5 difficulty tiers** (`Easy` `70%` / `4×`, `Medium` `80%` / `2×`, `Hard` `80%` / `1×`, `Extreme` `85%` / `1×`, `Impossible` `90%` / `1×`), preserving the current level layout across in-game difficulty changes.
   - Backed by `WaterCanvasRepository` (`water_canvas_prefs` DataStore).

---

## 2. Release & Update Workflow Protocol

For **every future version/update**, follow this mandatory release pipeline:

1. **Code & Docs**:
   - Implement code changes and keep tests updated in `app/src/test/java/com/sc/`.
   - Increment `versionCode` and update `versionName` in `app/build.gradle.kts`.
   - Update **`/README.md`** to document any new/changed classes, functions, preferences, DCF fields, permissions, or changelog notes.
2. **Test & Verify Build**:
   - Run JVM & Robolectric test suite: `gradle :app:testDebugUnitTest`
   - Build APK: `gradle :app:assembleDebug` (or release build when upload keystore env vars are supplied)
   - Verify applet compilation via `compile_applet`.
3. **Package & Replace APK in `/apk/`**:
   - Remove older APK files in `/apk/`.
   - Copy the newly compiled APK into `/apk/Screen-Canvas-v<versionName>.apk` (for example `/apk/Screen-Canvas-v2.0.0-pre3.apk`).
   - Optionally verify signature with `apksigner verify --print-certs -v apk/Screen-Canvas-v<versionName>.apk`.

---

## 3. App Signing, Certificates & Build Configuration

### Signing Configs (`app/build.gradle.kts`)
- **`debug` (`signingConfigs.getByName("debugConfig")`)**:
  - Store file: `debug.keystore` (backed up in `debug.keystore.base64` at project root)
  - Store password / Key password: `android`
  - Key alias: `androiddebugkey`
- **`release` (`signingConfigs.create("release")`)**:
  - Reads `KEYSTORE_PATH` (fallback `my-upload-key.jks`), `KEY_ALIAS` (fallback `my-key-alias`), `STORE_PASSWORD`, `KEY_PASSWORD` from environment variables.
  - Note: Neither `my-upload-key.jks` nor release keystore environment variables exist in the container workspace, so workspace APKs are built from `:app:assembleDebug` using `debugConfig`.

### Active Workspace Signing Certificate (`2.0.0-pre3`)
Verified directly from `debug.keystore` and `apk/Screen-Canvas-v2.0.0-pre3.apk`:

| Field | Value |
| :--- | :--- |
| **Signature Scheme** | APK Signature Scheme v2 (`v1=false, v2=true`) |
| **Signer DN** | `CN=Android Debug, O=Android, C=US` |
| **Alias** | `androiddebugkey` |
| **Algorithm / Key Size** | `SHA256withRSA` / `2048-bit RSA` |
| **Serial Number** | `385c0fafa07a70c11082a32b7ed62fa5` |
| **Validity Window** | `Sun Nov 29 12:28:46 UTC 2026` → `Fri Apr 17 12:28:46 UTC 2054` |
| **Keystore MD5** | `6bdf5143cf05d5abf8f31496855f8a4e` (`debug.keystore` and `debug.keystore.base64` match) |
| **Cert SHA-256** | `84:F5:E0:D2:33:F4:FB:C6:CF:A6:91:78:22:27:30:19:96:04:AD:F6:3E:37:9D:32:9D:A2:74:74:2B:FB:A9:12` |
| **Cert SHA-1** | `BA:59:EA:F9:29:5E:BF:5F:A4:BC:A8:02:BC:58:FE:9F:99:96:0F:F8` |
| **Cert MD5** | `500c1f25172de9771d92166538c90df9` |
| **Public Key SHA-256** | `5c11b7b74ca9d70520bb1f2c628067c2707f7d5d629ba7ccb66cbc3383050787` |
| **Public Key SHA-1** | `fa8aeb4f8290ec2889079b775ca80e8f785468cb` |

### Why Beta 5 Had a Different Signature & Package Migration Note
- Beta 5 was compiled in an earlier ephemeral container environment with a different auto-generated `debug.keystore` that was overwritten when snapshots/environments rotated (`Nov 29 2026` keystore in this workspace).
- Starting with `2.0.0-pre3`, `applicationId` transitioned from `com.aistudio.screencanvas.kmpqzx` to **`com.miladmoro88.screencanvas`** (namespace **`com.sc`**) under author **`MiladMoro88`**, while preserving `debug.keystore` / `debug.keystore.base64` so **all subsequent `2.0.0-pre3+` builds update in-place** using this same certificate.

---

## 4. Manifest, Permissions, Intents & Providers

### Permissions (`app/src/main/AndroidManifest.xml`)
- `android.permission.SYSTEM_ALERT_WINDOW`: Required for `OverlayDrawingService` to draw full-screen annotations and the floating tool pill over other applications.
- `android.permission.VIBRATE`: Used by `vibrateWithFallback()` when haptic clicks/long-presses fall back to `Vibrator` / `VibratorManager`.

### Components & Intent Filters
1. **`ScreenCanvasApplication`** (`android:name=".ScreenCanvasApplication"`): Minimal `Application` subclass for fast cold launch (singleton repositories initialize lazily on demand).
2. **`MainActivity`** (`android:launchMode="singleTop"`, `android:configChanges="orientation|screenSize|screenLayout|smallestScreenSize|keyboardHidden"`, `exported="true"`):
   - Standard `MAIN` / `LAUNCHER` entry point.
   - `android.service.quicksettings.action.QS_TILE_PREFERENCES`: Long-pressing the Quick Settings tile opens Settings/Main UI.
   - Custom action `com.sc.ACTION_OPEN_FREE_CANVAS_SHORTCUT`: Launches directly into Free Canvas (`shortcuts.xml` id `open_free_canvas`).
   - `.dcf` & `.pdf` File Open / View / Share handling:
     - `ACTION_VIEW` for `file` and `content` URIs (`application/vnd.screencanvas.dcf`, `application/pdf`, `application/zip`, `application/octet-stream`, etc., plus `*/*` with `pathPattern=".*\\.dcf"`, `".*\\..*\\.dcf"`, `".*\\.pdf"`, `".*\\..*\\.pdf"`).
     - `ACTION_SEND` and `ACTION_SEND_MULTIPLE` scoped specifically to `application/vnd.screencanvas.dcf`, `application/x-dcf`, `application/pdf`, archive/stream, and XML/JSON MIME types (explicitly excluding `*/*` and unrelated video/audio shares).
3. **`QuickTileLaunchActivity`** (`exported="true"`, `launchMode="singleInstance"`, `excludeFromRecents="true"`, `noHistory="true"`, `Theme.Translucent.NoTitleBar`):
   - Triggered by the `launch_overlay` launcher shortcut (`com.sc.ACTION_LAUNCH_OVERLAY_SHORTCUT`).
   - Immediately starts/toggles `OverlayDrawingService` if `Settings.canDrawOverlays(this)` is granted, or opens `ACTION_MANAGE_OVERLAY_PERMISSION`, then `finish()`.
4. **`OverlayDrawingService`** (`exported="false"`): Foreground-less `TYPE_APPLICATION_OVERLAY` dual-window service (`overlayView` + `pillView` + optional gesture popup window).
5. **`ScreenCanvasTileService`** (`exported="true"`, `BIND_QUICK_SETTINGS_TILE`):
   - Marked `TOGGLEABLE_TILE = true` (`meta-data`). Syncs active/inactive tile state (`isOverlayActive` + overlay permission).
6. **`androidx.core.content.FileProvider`** (`authorities="${applicationId}.fileprovider"`):
   - Exposes `res/xml/file_paths.xml`:
     - `external_downloads`: `Download/ScreenCanvas/`
     - `external_app_downloads`: `external-files-path` `Download/ScreenCanvas/`
     - `cache_exports`: `cache-path` `exports/`

---

## 5. Module & Function Reference

### 5.1 App Entry & ViewModel

#### `app/src/main/java/com/sc/ScreenCanvasApplication.kt`
- `ScreenCanvasApplication : Application()`: Thin entry class keeping startup lightweight.

#### `app/src/main/java/com/sc/MainActivity.kt`
- `MainActivity : ComponentActivity()`:
  - `onCreate(savedInstanceState)`: Enables edge-to-edge (`enableEdgeToEdge()`), wires `MainViewModel`, requests `OverlayDrawingService.ACTION_START` on overlay permission grant, consumes incoming shortcut/`.dcf` intents, and schedules a `1200ms` post-launch background coroutine (`Dispatchers.Default`) to pre-warm `GestureTrigger.entries` and `ShapeCorrector.refine(...)` classloading.
  - `onNewIntent(intent)`: Handles `singleTop` re-entry from shortcuts or external `.dcf` intents.
  - `consumeIncomingIntent(intent)`: Dispatches `ACTION_OPEN_FREE_CANVAS_SHORTCUT` (stops overlay service if active, opens Free Canvas directly without morph delay via `openFreeCanvasDirectlyToken`) or delegates `.dcf` / `.pdf` URIs.
  - `handleIncomingDocumentUris(uris, intentMimeType)`: Partitions URIs into PDFs (`isPdfUri` checking MIME, `.pdf` filename, and `%PDF` magic bytes) and `.dcf` packages on `Dispatchers.IO`, imports PDFs into dedicated PDF save slots via `freeCanvasRepository.importPdfFromUri`, decodes `.dcf` ZIP/legacy packages via `readAndDecodeDcfPackageUri` and `beginDcfPackageImport` (prompting `Install` vs `Use Default Font` if embedded custom fonts are missing), opens Free Canvas immediately, and displays HUD/toast status while tracking `isImportingExternalDocument`.
  - `extractIncomingDcfUris(intent)`: Extracts `URI`s from `intent.data`, `EXTRA_STREAM` (single or `ArrayList`), and `ClipData`.

#### `app/src/main/java/com/sc/ui/MainViewModel.kt`
- `MainViewModel(application)`: Holds `DrawingRepository.getInstance(application)`, `FreeCanvasRepository.getInstance(application)`, and `WaterCanvasRepository.getInstance(application)`. Exposes `uiState: StateFlow<DrawingUiState>`, `freeCanvasState: StateFlow<FreeCanvasUiState>`, and `waterCanvasState: StateFlow<WaterCanvasUiState>` plus pass-through mutators (`updateSystemDarkTheme`, `setDisableBlur`, `unlockEasterEgg`, `setEasterEggEnabled`, `forgetEasterEgg`, `selectBrushColor`, `setAppBrushThickness`, `setAppHighlightThickness`, `setAppHighlightOpacity`, `setAppEraserThickness`, `setStrokeEraserEnabled`, `setShapeAutoCorrectionEnabled`, `setOverlayDirection`, `setHorizontalLeftToRight`, `setOverlaySize`, `setOverlayTransparency`, `setGestureBindings`, `setBrushPaletteColor`, `resetBrushPaletteColor`, `setHighlightPaletteColor`, `resetHighlightPaletteColor`, `resetAllSettings`, etc.).

---

### 5.2 Core Drawing Engine (`com.sc.drawing`)

#### `DrawingModels.kt`
- **Tool & Overlay Enums**:
  - `DrawingTool`: `BRUSH`, `HIGHLIGHTER`, `ERASER`.
  - `OverlayDirection`: `VERTICAL`, `HORIZONTAL`.
  - `OverlaySize`: `SMALL`, `MEDIUM`, `BIG`.
  - `OverlayTransparency`: `OPAQUE`, `SEMI_TRANSPARENT`, `TRANSPARENT`.
- **Gesture System**:
  - `GestureFingerGroup`: `TWO_FINGERS`, `THREE_FINGERS`, `FOUR_FINGERS`.
  - `GestureTrigger`: 32 enum entries covering `TAP`, `DOUBLE_TAP`, `TRIPLE_TAP`, `HOLD`, `DOUBLE_TAP_HOLD`, `TRIPLE_TAP_HOLD`, `PINCH_IN`, `PINCH_OUT`, `SWIPE_UP`, `SWIPE_DOWN`, `SWIPE_LEFT`, `SWIPE_RIGHT` across 2F/3F/4F (`GestureTrigger.forGroup(group)`).
  - `GestureAction`: 23 actions including `NONE`, `SELECT_BRUSH`, `SELECT_HIGHLIGHTER`, `SELECT_ERASER`, `TOGGLE_TOUCH_MODE`, `UNDO`, `REDO`, `CLEAR_CANVAS`, `TOGGLE_OVERLAY_COLLAPSE`, `CLOSE_OVERLAY`, `TOGGLE_OVERLAY_DIRECTION`, `TOGGLE_HORIZONTAL_LTR`, `TOGGLE_STROKE_ERASER`, `TOGGLE_SHAPE_AUTO_CORRECTION`, and 9 popup openers (`OPEN_OVERLAY_SIZE_PICKER`, `OPEN_OVERLAY_TRANSPARENCY_PICKER`, `OPEN_BRUSH_SIZE_SLIDER`, `OPEN_BRUSH_COLOR_PICKER`, `OPEN_HIGHLIGHT_SIZE_SLIDER`, `OPEN_HIGHLIGHT_OPACITY_SLIDER`, `OPEN_HIGHLIGHT_COLOR_PICKER`, `OPEN_ERASER_SIZE_SLIDER`, `OPEN_GESTURE_SETTINGS`).
  - `GestureDefaults.defaultBindings`: `2F_PINCH_OUT -> SELECT_BRUSH`, `2F_PINCH_IN -> SELECT_ERASER`, `3F_SWIPE_DOWN -> UNDO`, `3F_SWIPE_UP -> REDO`, `3F_TAP -> TOGGLE_OVERLAY_COLLAPSE`, `4F_TAP -> OPEN_GESTURE_SETTINGS`, rest `NONE`.
- **Palettes & Stroke Data**:
  - `CanvasPalette` (10 default swatches), `CanvasHighlightPalette` (4 fluorescent swatches).
  - `DrawingStroke(id, points, color, strokeWidthPx, tool, useSharpSegments, highlightGroupId, zOrder, isFilled)`: Core immutable vector stroke (with chronological `zOrder` for Free Canvas stroke-vs-text layering and `isFilled` for solid shape auto-correction fills). Helper properties `isHighlighter`, `isEraser`, `effectiveAlpha`.
- `ShapeCorrectionSparkle` & `DrawingUiState`: State model for the system overlay (`overlayTransparency` defaults to `OverlayTransparency.SEMI_TRANSPARENT`).

#### `DrawingRepository.kt`
- Singleton repository backed by `screen_canvas_prefs` DataStore (`Context.drawingDataStore`).
- `awaitInitialLoad()`: Suspends until initial DataStore read completes.
- **Thickness / Palette / Option Setters**:
  - `selectTool`, `selectColor`, `selectHighlightColor`
  - `setAppBrushThickness` / `setOverlayBrushThickness` (range `1f..50f`; overlay-only edits don't overwrite persisted `savedBrushThicknessPx`)
  - `setAppHighlightThickness` / `setOverlayHighlightThickness` (`5f..120f`, default `50f`), `setAppHighlightOpacity` (`10..100%`)
  - `setAppEraserThickness` (`5f..160f`)
  - `setPaletteColor` / `resetPaletteColor`, `setHighlightPaletteColor` / `resetHighlightPaletteColor`
  - `setOverlayDirection`, `setHorizontalLeftToRight`, `setOverlaySize`, `setOverlayTransparency`, `setStrokeEraserEnabled`, `setShapeAutoCorrectionEnabled`, `setDisableBlur`, `setGestureBindings`, `resetAllSettings`.
- **Stroke Lifecycle**:
  - `startStroke(point)`: Starts either stroke eraser tracking (`StrokeEraseHelper`), area eraser (`DrawingTool.ERASER` mask stroke), or brush/highlighter stroke (contiguous highlighter strokes within a gesture can share `highlightGroupId`).
  - `appendPoints(newPoints)`: Filters sub-threshold jitter (< 2px squared), applies stroke eraser on segment transitions or appends to `activeStroke`.
  - `refineActiveStroke()`: Calls `ShapeCorrector.refineWithContext(rawPoints, existingStrokes, activeTool, activeColor)` when `shapeAutoCorrectionEnabled` is true, snapping shapes, supporting single-stroke and multi-stroke interior fill recognition (replacing same-material hollow outlines or inserting cross-material fills immediately behind the preserved outline with undo snapshot restoration), and triggering `ShapeCorrectionSparkle`.
  - `finishStroke()` / `cancelActiveStroke()`: Commits to `undoHistory` (clearing `redoHistory`) or rolls back pre-erase/pre-refine snapshots cleanly.
  - `undo()`, `redo()`, `clearCanvas()`, `resetOverlaySession()`, `setOverlayActive(active)`.
  - `toggleTouchMode()`, `onThreeFingerGesture(isSwipeUp)`, `onPinchSelectTool(selectBrush)`, `executeGestureAction(...)`.

#### `ShapeCorrector.kt`
Pure-geometry single-stroke, multi-shape, and contextual shape recognition triggered after holding still (`SHAPE_CORRECTION_HOLD_MS`).
- `RefinedShapeKind`: `LINE`, `V_CORNER`, `ARROW`, `CHECKMARK`, `TRIANGLE`, `RECTANGLE`, `SQUARE`, `ROUNDED_RECTANGLE`, `PARALLELOGRAM`, `TRAPEZOID`, `DIAMOND`, `PENTAGON`, `HEXAGON`, `OCTAGON`, `STAR`, `HEART`, `SEMICIRCLE`, `CIRCLE`, `ELLIPSE`, `CONIC_CURVE`, `SMOOTH_CURVE`.
  - `refine(rawPoints, alignToEightAxis)` & `refineWithContext(rawPoints, existingStrokes, activeTool, activeColor, alignToEightAxis)`:
    1. Detects single-stroke closed loop + continuous interior scribble (`detectPrefixLoopFollowedByInteriorScribble`) → emits `isFilled = true`.
    2. Multi-stroke context fill: when hatching/scribbling inside an existing closed hollow stroke (`extractClosedPolygonForStroke`), emits `isFilled = true` using the active tool/color (`consumedStrokeIds` removes same-material hollow stroke; cross-material fill sets `insertBeforeStrokeId` behind the outline).
    3. Continuous multi-shape strokes (`detectMultiShapeSequence` / `extractSequentialClosedShapes`): detects up to 2–3 distinct closed polygons drawn cleanly within one unbroken drag (`additionalShapes`), committing/undoing them atomically.
    4. **Closed shapes (`detectClosedShape`)**: Fits `STAR` (10-vertex contour or 5-stroke pentagram), `HEART`, `SEMICIRCLE`, `TRIANGLE`, `RECTANGLE` / `SQUARE`, `ROUNDED_RECTANGLE`, `PARALLELOGRAM`, `TRAPEZOID`, `DIAMOND` (rotated rhombus), `PENTAGON`, `HEXAGON`, `OCTAGON`, `CIRCLE` (Kåsa fit), and `ELLIPSE` (PCA fit).
    5. **Open strokes & context snapping**: Recognizes `LINE` (with optional 45° 8-axis snapping controlled by `alignToEightAxisEnabled`), `CHECKMARK` (asymmetric acute tick), `ARROW` (shaft + backward V-head barbs), `V_CORNER`, `CONIC_CURVE`, and `SMOOTH_CURVE`, and snaps open endpoints cleanly onto nearby existing vertices/segments (`snapShapeToExistingContext`).

#### `StrokeEraseHelper.kt`
- `eraseTouchedStrokes(strokes, segA, segB, eraserRadius)`: Filters out any non-eraser stroke whose expanded AABB + segment-to-segment distance intersects the eraser capsule `(segA..segB, eraserRadius + strokeWidth/2)`, or whose interior is touched when `stroke.isFilled` (`isPointInPolygon`).
- `strokeIntersectsEraserCapsule`: Evaluates exact minimum squared distance between two 2D line segments (`segmentToSegmentDistSq`) and interior containment for filled shapes.

---

### 5.3 Floating System Overlay (`com.sc.overlay`)

#### `MultiTouchGestureTracker.kt`
State machine recognizing 2-, 3-, and 4-finger chords without leaking partial strokes:
- Constants: `HOLD_DURATION_MS = 750L`, `MULTI_TAP_TIMEOUT_MS = 280L`, `SHAPE_CORRECTION_HOLD_MS` (shared with touch views).
- Tracks `maxPointerCount`, initial finger positions, hold timer runnable, and tap chain counter (`tapCount = 1..3`, supporting tap-hold combos `DOUBLE_TAP_HOLD` / `TRIPLE_TAP_HOLD`).
- Disambiguates swipes (exceeding swipe distance threshold along dominant axis), pinches (`detectPinch` enabled in overlay when configured, disabled in Free Canvas so 2F pan/zoom never triggers pinch gestures), taps (emitted synchronously on finger lift or delayed if double/triple tap bindings exist), and holds (emitted asynchronously via `onAsyncAction`).

#### `OverlayDrawingService.kt` (plus modular `OverlayBrushHighlightMenus.kt`, `OverlayCanvasLayer.kt`, `OverlayCanvasTouchContainer.kt`, `OverlayPillCard.kt`, `OverlayPillControls.kt`, `OverlayTextClearMenus.kt`, `OverlayWindowModels.kt`)
Foregroundless overlay window manager hosting the transparent drawing surface + floating pill:
- **Position & Bounds Helpers**:
  - `shouldHorizontalOverlayStartCollapsed`, `computePillOpenTranslation`, `computePillWindowBounds` (`PillWindowBounds`), `computeEdgeSnapTarget` (`EdgeSnapTarget`), `overlaySizeSpec` (`OverlaySizeSpec`), `popoverContainerAlpha`, `hudToastContainerAlpha`, `hudToastShadowElevation`.
- **Window Management**:
  - Dual `WindowManager.LayoutParams` (`canvasParams` full-screen `FLAG_NOT_FOCUSABLE`, dynamically toggles `FLAG_NOT_TOUCHABLE` in Touch Mode; `pillParams` draggable & edge-snapping with smooth spring/animator physics; `popoverWindow` created outside the pill bounds when Brush/Highlight/Text/Clear/Gesture popovers open; `hudToast` floating status pill).
  - `rawMotionEvent` dispatch inside `OverlayCanvasContainer` runs `MultiTouchGestureTracker` + single-finger drawing + `SHAPE_CORRECTION_HOLD_MS` timer + `performHapticFeedback` / `vibrateWithFallback`.
- **Composables**:
  - `OverlayCanvasLayer`, `drawFingerGestureFeedback` (animated concentric finger ripples & directional swipe arrows), `OverlayPillCard`, `CollapseCloseGroup`, `PillBrushButton`, `PillHighlightButton`, `PillEraserButton`, `PillTouchButton`, `PillUndoButton`, `PillRedoButton`, `PillCollapseButton`, `PillCloseButton`, `FloatingBrushSettingsMenu`, `FloatingHighlightSettingsMenu`, `FloatingTextSettingsMenu`, `FloatingClearConfirmMenu`, `pillSwipeToCollapse`.

#### `OverlayGesturePopups.kt`
Standalone animated popover cards triggered by gesture actions (both in `OverlayDrawingService` and `FreeCanvasToolOverlay`):
- `OverlayGestureColorPickerPopup`: Compact swatch strip for quick brush or highlight color switching.
- `OverlayGestureSliderPopup` (`OverlaySliderKind`: `BRUSH_SIZE`, `HIGHLIGHT_SIZE`, `HIGHLIGHT_OPACITY`, `ERASER_SIZE`, `TEXT_SIZE`): Slider + live preview dot/swatch.
- `OverlayGestureSizePickerPopup` (`Small`/`Medium`/`Big`), `OverlayGestureTransparencyPickerPopup` (`Opaque`/`Semi-Transparent`/`Transparent`), `OverlaySegmentedOptionPopup`, `OverlayPopupCloseButton`.

#### `OverlayLifecycleOwner.kt`, `QuickTileLaunchActivity.kt`, `ScreenCanvasTileService.kt`
- `OverlayLifecycleOwner`: Bridges `LifecycleRegistry`, `ViewModelStore`, and `SavedStateRegistryController` so Compose `AndroidView`/`ComposeView` runs inside a `Service`.
- `ScreenCanvasTileService`: Keeps Quick Settings tile subtitle/state (`qs_tile_active` / `qs_tile_inactive`) synchronized via `syncTileState()` and static `requestTileSync(context)`.
- `QuickTileLaunchActivity`: Starts/stops `OverlayDrawingService` on shortcut tap or opens `ACTION_MANAGE_OVERLAY_PERMISSION` if ungranted.

---

### 5.4 Free Canvas Studio (`com.sc.freecanvas`)

#### `FreeCanvasModels.kt`
- Constants: `FREE_CANVAS_WORLD_WIDTH = 8000f`, `FREE_CANVAS_WORLD_HEIGHT = 8000f`, `FREE_CANVAS_MIN_ZOOM = 0.25f`, `FREE_CANVAS_MAX_ZOOM = 20.0f`, `DEFAULT_EXPORT_LOCATION_DISPLAY = "Downloads/ScreenCanvas"`.
- `FreeCanvasPageDecoration`: `BLANK`, `CLOSE_LINES`, `NORMAL_LINES`, `FAR_LINES`, `SMALL_GRID`, `BIG_GRID`.
- `FreeCanvasPageDecorationType`: `SOLID`, `DASHED`, `DOTTED` (persisted independently in `FreeCanvasRepository` & `WaterCanvasRepository`, plus `.dcf` / save slots).
- `FreeCanvasHistorySnapshot(strokes, textItems)`: Unified undo/redo snapshot capturing both vector strokes and rich text boxes.
- `FreeCanvasDeletingText(animId, item, targetWorldPos)`: Ephemeral scale-down + fade-out delete animation state when dropping a text box onto the trash circle.
- `FreeCanvasSaveSlot`: Holds `id`, `name`, `strokes`, `textItems`, `lightBackgroundColor`, `darkBackgroundColor`, `activeBackgroundOverride`, `pageDecoration`, `pageDecorationType`, `hasSavedBackground`, `updatedAtMs`, and `schemaMetadataJson` (preserving future multi-page/PDF fields).
- `FreeCanvasBackgroundPresets`: 8 curated paper swatches (`Almost White`, `Light Blue`, `Light Green`, `Light Purple`, `Cream`, `Gray`, `Dark Gray`, `Black`) + `isLightColor()`.
- `FreeCanvasGestureDefaults`: Excludes 2-finger gestures (reserved for pan/zoom and text box pinch/rotate) and excludes `TOGGLE_TOUCH_MODE`. Defaults `beta11DefaultMigrations`: `3F_SWIPE_UP -> SELECT_BRUSH`, `3F_SWIPE_DOWN -> SELECT_ERASER`, `3F_SWIPE_LEFT -> UNDO`, `3F_SWIPE_RIGHT -> REDO`, `3F_TAP -> SELECT_HIGHLIGHTER`, `4F_TAP -> OPEN_GESTURE_SETTINGS`.
- `FreeCanvasUiState`:
  - `relativeSizeScaling`: Single unified `Boolean` defaulting to **`true`** (`ON`) in Free Canvas governing Brush, Highlighter, and Eraser scaling across zoom levels (`isRelativeScalingEnabled(tool)`).
  - `defaultCustomFontId: String?` & `importedFonts: List<ImportedFontFamily>`: Stores imported font families and default selection.
  - `textPaletteColors: List<Color?>`: Customizable 5-slot text color palette (`defaultPaletteColors`, where index `0` is `null` = Auto Contrast).
  - `viewToCanvas(Offset)`: Inverse transforms viewport `(view - panOffset) / zoom` into `[0..8000]` world space.
  - `effectiveToolWorldThicknessPx(tool)`: Divides thickness by `zoom` when `isRelativeScalingEnabled(tool)` is enabled (keeping visual stroke width constant on screen across zoom levels).
  - `hasAnyDrawing`: True if strokes, active stroke, or any non-empty/active text item exists.
- `adaptStrokeColorForThemeChange(color, fromDark, toDark)`: HSL lightness inversion preserving hue/saturation so black ink drawn on white paper automatically adapts to bright ink on dark paper (and vice versa) on system theme change.
- `clampFreeCanvasPan(...)`: Keeps at least 25% of viewport width/height (up to `220px`) inside the 8000×8000 canvas.

#### `FreeCanvasRepository.kt`
Singleton repository backed by `free_canvas_prefs` DataStore (`Context.freeCanvasDataStore`).
- **Session, Chronological Z-Order, Auto Save & Navigation**:
  - `nextZOrder` / `allocateNextZOrderLocked` / `syncNextZOrderFromContent`: Assigns strictly increasing `zOrder` timestamps/indices across `DrawingStroke` and `FreeCanvasTextItem` so brush/highlighter strokes drawn after a placed text item render **over** that text while earlier strokes stay underneath.
  - `updateViewportSize(IntSize)`: Centers camera at `(4000, 4000)` on standard canvas (or fits multi-page `activePdfDocument` width with top clearance on PDF import/load) and shifts pan smoothly on resize/rotation.
  - `applyTwoFingerTransform(panDelta, zoomFactor, focalViewPoint)` & `setPdfVerticalScrollFraction(fraction)`: Updates pan and pinch zoom around focal centroid (`minZoom..maxZoom`) and lets the left PDF scrollbar scrub vertically without clipping page panning.
  - `activeSaveSlotId` / `autoSaveEnabled` (default `true` via `KEY_AUTO_SAVE_ENABLED`): Automatically saves unsaved changes on an open slot (`autoSaveActiveSlotIfNeeded()`) every 30 seconds inside `FreeCanvasHost` without disturbing keyboard/text editing focus (`editingTextId` stays live), resetting `hasUnsavedChanges` once persisted.
  - `resetCanvasSession()`: Resets transient canvas state without clearing an active `activePdfDocument` on `clearCanvas()` (which clears only ink & text overlays over the PDF). Closing Free Canvas keeps drawings intact and only commits text focus / rolls back accidental edge strokes / clears transient HUD toasts.
  - `cancelOrRollbackRecentEdgeStroke(nowMs)`: Removes an accidental edge stroke started within 48dp of left/right screen edge within 750ms of predictive back gesture start so Android's back swipe never leaves stray marks along screen borders.
- **Text Box Operations & Per-Item Options**:
  - `placeNewTextAtViewportCenter()`: Creates a new `FreeCanvasTextItem` at the current viewport center in `editingTextId` mode with placeholder `"Type Anything"` and the next chronological `zOrder`.
  - `selectText(id)` / `startEditingText(id)` / `updateEditingText(id, newText)` / `commitOrClearTextFocus()` (auto-discards blank edited boxes, pushes unified undo snapshot if modified).
  - `beginSingleFingerTextDrag(textId, pointerView)` / `dragSelectedTextByViewDelta(...)` / `beginSelectedTextTransform()` / `transformSelectedText(panDeltaView, scaleFactor, rotationDeltaDeg, pointerView, markDragging)` / `endSelectedTextTransform(allowTrashDelete)` / `cancelSelectedTextDrag()` / `clearDeletingText(animId)`.
  - `updateTextTrashBounds` / `updateDefaultTextTrashBounds` / `computeIsTextOverTrash`: Evaluates overlap between the dragged text center/rotated bounding box and the bottom-center circular trash target (`1.48x` generous hit radius).
  - Default tool mutators: `setTextFontSize`, `setTextColorIndex`, `setDefaultTextFont` / `setDefaultFontSelection`, `importFonts` / `importFontPayloads`, `setTextPaletteColor`, `resetTextPaletteColor` (`KEY_TEXT_PALETTE_COLORS`), `setRelativeSizeScaling` (`KEY_RELATIVE_SIZE_SCALING`).
  - **Isolated Per-Item Placed Text Mutators**: `beginPlacedTextSliderEdit`, `updatePlacedTextFontSize`, `commitPlacedTextSliderEdit`, `updatePlacedTextFont` / `updatePlacedTextFontSelection` (auto-clearing `isBold`/`isItalic` when switching to an imported font lacking that style), `togglePlacedTextBold`, `togglePlacedTextItalic`, `togglePlacedTextUnderline`, `togglePlacedTextStrikethrough`, `updatePlacedTextPaletteColor`, `updatePlacedTextCustomColor`, `deletePlacedTextItem` — mutate only the targeted placed text item (without changing global defaults or sibling items) and record unified undo/redo snapshots.
- **Save Slots, PDF Import, ZIP DCF Import & Settings**:
  - `saveToSlot(slotIndex, customName)` / `loadFromSlot(slotIndex)` / `deleteSaveSlot(slotIndex)` / `renameSaveSlot(slotIndex, newName)`. Deleting a PDF slot unlinks its private `pdf_slots/<pdfFileId>.pdf` once unreferenced by any remaining slot.
  - `importPdfFromUri(context, uri)`: Copies the selected PDF to internal storage (`pdf_slots/`), parses exact per-page dimensions (`FreeCanvasPdfStorage`), creates a new slot named after the document (`schemaMetadataJson` storing `pdfLayout` + mixed `pages`), and automatically loads it with fitted camera framing.
  - `beginDcfPackageImport(context, packages, openFirst)` & `resolvePendingDcfFontImport(context, installFonts)`: Imports ZIP/JSON `.dcf` packages (restoring embedded PDF files into `pdf_slots/` cleanly), prompts with `FreeCanvasDcfFontPromptDialog` (`Install` vs `Use Default Font`) whenever an archive embeds missing custom font families, optionally warns if XML `version >= 2` contains `<image>` elements, and loads the first imported slot when `openFirst = true`.
  - `setAutoSaveEnabled(enabled)`, `setExportLocation(treeUri, displayPath)`, `setPreserveCanvasBackground(enabled)`, `showHudMessage(msg)`, `clearHudMessage(expectedTimestamp)`, `clearTransientEffects()`, `resetAllSettings()` (preserves `saveSlots`, `importedFonts`, and `lastThemeIsDark`).

#### `FreeCanvasFontStorage.kt`
- `SfntFontMetadataParser`: Parses SFNT (`.ttf`, `.otf`, `.ttc`) and unwraps compressed WOFF1 (`.woff`) streams (`name`, `OS/2`, `head`, and OpenType variable `fvar` tables) to extract normalized family display names, classify variant roles (`NORMAL`, `BOLD`, `THIN`, `ITALIC`, `BOLD_ITALIC`, `THIN_ITALIC`), and detect variable-axis Bold/Thin/Italic support (`wght`, `ital`, `slnt`).
- `FreeCanvasFontStorage`: Stores imported variants under `files/imported_fonts/<familyId>/`, tracks `ImportedFontFamily` capabilities (`hasNormal`, `supportsBold`, `supportsItalic`), caches Compose `FontFamily` (including variable `FontVariation.Settings` on API 26+) and Android `Typeface` instances (`composeFontFamily`, `loadAndroidTypeface`), and only surfaces families with a Normal weight (`hasNormal == true`) in UI font dropdowns.

#### `FreeCanvasText.kt`
- `FreeCanvasFontOption` (7 built-in options, each backed by full Normal/Bold/Italic/Bold-Italic static weights/styles):
  - `SYSTEM_FONT` (`FontFamily.Default`), `COMIC_SANS` (`comic_neue_*`), `VERDANA` (`pt_sans_*`), `MONTSERRAT` (`montserrat_*`), `PLAYFAIR_DISPLAY` (`playfair_display_*`), `ROBOTO_MONO` (`roboto_mono_*`), `LOBSTER_TWO` (`lobster_two_*`; maps legacy `"pacifico"` ID via `fromId` for backward compatibility).
  - Also bundled in `res/font/`: `outfit.ttf`, `plus_jakarta_sans.ttf` (used by app typography `Type.kt`).
- `FreeCanvasTextPalette`: `MIN_FONT_SIZE_WORLD = 16f`, `MAX_FONT_SIZE_WORLD = 120f` (default Settings), `MAX_PLACED_TEXT_SLIDER_FONT_SIZE_WORLD = 250f` (placed text popup default slider max; latches above `250f` when pinched larger), `DEFAULT_FONT_SIZE_WORLD = 44f`, pinch range `10f..4000f`, `defaultPaletteColors` (index `0` = Auto Contrast `#14111D`/`#FFFFFF`, plus 4 customizable slots defaulting to Red `#E53935`, Blue `#1E88E5`, Green `#2E7D32`, Purple `#8E24AA`).
- `FreeCanvasTextItem`: Immutable text box record with `id`, `text`, `centerX`, `centerY`, `fontSizeWorld`, `colorIndex`, `customColorArgb`, `rotationDegrees`, `fontOption`, `customFontId`, `isBold`, `isItalic`, `isUnderline`, `isStrikethrough`, and `zOrder`. Includes `supportsBoldStyle(importedFonts)`, `supportsItalicStyle(importedFonts)`, `resolveComposeFontFamily(...)`, and `resolveAndroidTypeface(...)`.
- `snapTextRotationFourAxes(rawDegrees, thresholdDeg = 8f)`: Snaps rotation to `0°`, `90°`, `180°`, `270°` within `±8°`.
- `measureTextItemWorldBox`, `computeTextItemsWorldBounds`, `hitTestTextItemsWorld` (sorts highest `zOrder` first), `isPointNearSelectedTextWorld`: World-space rotated AABB measurement and hit testing using `StaticLayout` with active font/style flags and synthetic bold/italic flags when needed.
- `drawSingleFreeCanvasTextItemOnAndroidCanvas` / `drawFreeCanvasTextItemsOnAndroidCanvas`: Renders crisp rotated `StaticLayout` text (including bold, italic, underline, and strikethrough spans) onto either Compose's `nativeCanvas` (`drawInterleavedFreeCanvasContent` + `FreeCanvasPreviewTextOverlay`) or offscreen export `Bitmap`.
- `FreeCanvasTextLayer`: Supports `renderCommittedText: Boolean`, animated dashed selection box around `selectedTextId`, scale-down+fade-out `deletingText` animation (`200ms` toward trash icon), and the live rotated/scaled/styled `BasicTextField` editor with `"Type Anything"` placeholder.

#### `FreeCanvasTouchView.kt`
- `FreeCanvasTouchSurface` + `FreeCanvasTouchContainer : FrameLayout`:
  - Separates raw pointer dispatch outside Jetpack Compose `captureBackdrop` layers so backdrop blur never drops `MotionEvent` streams.
  - **1-finger priority**:
    1. Multi-touch tracker check (3F/4F gestures cancel active stroke/text drag cleanly).
    2. If `ACTION_DOWN` hits a `FreeCanvasTextItem`: suppresses immediate dot drawing, records whether that item was already selected (`hitTextWasSelectedOnDown`), and schedules the standard long-press timer (`ViewConfiguration.getLongPressTimeout()`) triggering `onLongPressTextItem(item.id)` (works on both selected and unselected items, consumes `ACTION_UP` once triggered). Moving past touch slop behaves cleanly by selection state:
       - **Already selected** (`selectedTextId` or `editingTextId` matches): activates 1-finger move + reveals bottom Trash Drop circle.
       - **Unselected**: falls back immediately to drawing/erasing with the active tool (`Brush` / `Highlighter` / `Eraser`) using the down point so placed text does not block strokes until explicitly selected.
       - **Tap** without drag selects (`selectText`); **double-tap** opens keyboard (`startEditingText`).
    3. If `ACTION_DOWN` hits empty space while text was selected/edited: commits/clears text focus without leaving an accidental dot.
    4. Otherwise starts a stroke (`startStrokeAtViewPoint`) and schedules `holdRefineRunnable` (`SHAPE_CORRECTION_HOLD_MS`) for shape auto-correction.
    5. Marks strokes starting within `48dp` of left/right viewport edge (`markActiveStrokeStartedFromEdge`) so predictive back cancellation cleanly rolls them back.
  - **2-finger priority**:
    1. If engaged near `selectedTextId` (`shouldEngageSelectedText`)—including seamless transition from a 1F text drag—transforms the text box (drag + pinch resize + 2F twist rotation with 90° snapping).
    2. Otherwise drives silent infinite-canvas pan & pinch-zoom (`applyTwoFingerTransform`).

#### `FreeCanvasPdf.kt` & `FreeCanvasPdfScrollbar.kt`
- **`FreeCanvasPdfDocument` & `FreeCanvasPdfStorage`**: Multi-page PDF geometry model (`FreeCanvasPdfPage(pageIndex, width, height, left, top)`) preserving exact native dimensions per page centered vertically with proportional page gaps; copies imported PDFs under `filesDir/pdf_slots/<pdfFileId>.pdf`, extracts mixed page sizes via Android `PdfRenderer` (with pure-PDF `/MediaBox` fallback), renders quantized cached page bitmaps in `FreeCanvasPdfBitmapCache` (20 MB LRU cache with async background rasterization + fallback blur/placeholder reuse while zooming), and computes initial camera fit (`computePdfInitialPanAndZoom`) plus vertical scroll metrics (`computePdfScrollMetrics`).
- **`FreeCanvasPdfScrollbar`**: Auto-hiding left-edge interactive scrollbar shown whenever a PDF document is active (`isViewingPdf`), displaying live `"Page X / Y"` bubble feedback on pan/scroll or direct thumb drag scrubbing.

#### `FreeCanvasHost.kt`
- **`FreeCanvasHost`**:
  - Shared-element container morph animation (`computeFreeCanvasMorphVisualState`, `MORPHING_OPEN` / `MORPHING_CLOSED`) plus Android `PredictiveBackHandler` and `BackHandler` supporting both settled `OPEN` **and** mid-opening `MORPHING_OPEN` interruption (smoothly reversing enlargement back into the `Free Canvas` button instead of exiting the activity).
  - Runs the `30s` periodic **Auto Save** ticker cleanly in place while any named/active save slot has `hasUnsavedChanges`, hosts the PDF backdrop page renderer + `FreeCanvasPdfScrollbar`, and hosts `FreeCanvasDcfFontPromptDialog` when imported archives carry uninstalled custom fonts.
  - Hosts multi-tier `BackdropCaptureState` stack (`canvasBackdrop`, `settingsBackdrop`, `topModalBackdrop`) so floating bars, settings, `FreeCanvasPlacedTextModal`, save modal, share popup, color picker, and gesture configurator blur layers beneath them cleanly unless `disableBlur` is set.
  - Renders `FreeCanvasStrokesCanvas`, `FreeCanvasTextLayer`, `FreeCanvasScrollbars`, `FreeCanvasToolOverlay`, `FreeCanvasTopBar` (using `bottomCurvedTopBarBorder` with zero top/side borders), floating `DeleteOutline` trash drop circle, `FreeCanvasPlacedTextModal`, and HUD banner toast.

#### `FreeCanvasTextOptionsModal.kt`
- `fontOptionDisplayLabel`: Shared string resolver for all 7 `FreeCanvasFontOption` entries.
- `FreeCanvasFontDropdown`: Material 3 `DropdownMenu` triggered by a styled selector row showing the active font name (built-in or normal-weight imported family) in its own typeface, with each `DropdownMenuItem` styled in its corresponding font and listing only imported fonts that have a Normal style (`hasNormal == true`).
- `FreeCanvasPlacedTextModal`: Compact centered blurred popup (`widthIn(max = 360.dp)` with inset header divider, live styled subtitle preview, and swipe-down/predictive-back dismissal) triggered by holding any placed text item (selected or unselected); edits **only** that item via:
  - **`PlacedTextPreviewCard` (`placed_text_preview_box`)**: Rounded (`18.dp`, `88.dp` tall) cropped world preview displaying *only* the target text item (no other strokes/text), centered and fitted around its rotated bounding box and rendered over exact pixel-aligned canvas background color + `pageDecoration` (`drawWorldRegionPageDecoration`).
  - World-space font size slider (`onFontSizeSliderStart`/`onFontSizeChange`/`onFontSizeSliderEnd`, default max `250px`, dynamically latching higher if pinched > `250px`),
  - Font family dropdown (`FreeCanvasFontDropdown`),
  - 4 icon-only formatting toggles (`B`, `I`, `U`, `S` via `PlacedTextStyleToggleButton`): `Bold` and `Italic` gray out (`StateDescription = "Unavailable"`) when the active imported font lacks that weight/style/variable axis and display a toast via `onUnavailableStyleClick`, while `Underline` and `Strikethrough` remain available for every font,
  - Color selector strip: the 5 customizable text palette circles + a sweep-gradient **Custom** color swatch opening `AnimatedColorPickerModal` (`PaletteEditTarget.PlacedTextCustom`),
  - Full-width tonal **Delete** button (`onDeleteText`).

#### `FreeCanvasToolOverlay.kt`
- Adaptive docked pill toolbar (`Vertical` right edge or `Horizontal` top below top bar, configurable `Small`/`Medium`/`Big` size & `Opaque`/`Semi-Transparent`/`Transparent` opacity) with swipe-to-collapse handle, `Brush`, `Highlight`, `Text (T)`, `Eraser`, `Undo`, `Redo`, and inline popovers (`FloatingBrushSettingsMenu`, `FloatingHighlightSettingsMenu`, `FloatingTextSettingsMenu`, `FloatingClearConfirmMenu`, plus `OverlayGesture*` quick popups).

#### `FreeCanvasSettingsModal.kt`
- Bottom-sheet / card modal with 8 collapsible M3 groups:
  1. **Canvas** (`initiallyExpanded = false`, locked & collapsed when viewing an imported PDF `uiState.isViewingPdf` with hint note): `CanvasBackgroundSection` (8 presets + Custom swatch picker) & `PageDecorationSection` (6 visual pattern tiles + animated M3E 3-button `Canvas Decoration Type` selector [`Solid`, `Dashed`, `Dotted`] that smoothly slides in/out when switching away from or back to `Blank`).
  2. **Overlay**: Direction, Horizontal LTR switch, Size, Transparency.
  3. **Brush**: Size slider, Palette circles.
  4. **Highlighter**: Size slider, Opacity slider, Palette circles.
  5. **Text**: `TextSizeSettingsSection` (`16..120`), `TextPaletteSection` (5 customizable palette circles opening `AnimatedColorPickerModal`), `TextDefaultFontSection` (collapsible `FreeCanvasFontDropdown` + animated `Import Font` button `text_import_font_button` opening Android's document picker for `.ttf`/`.otf`/`.ttc`/`.woff`).
  6. **Eraser**: Size slider, Stroke Eraser toggle.
  7. **Saves**: **`Auto Save`** toggle (`auto_save_switch`, default `ON`) above `SaveExportLocationSection` (SAF folder picker via `OpenDocumentTree` + Reset to `Downloads/ScreenCanvas`) & `PreserveCanvasBackgroundSection` toggle.
  8. **Tools**: Unified `Relative Size Scaling` toggle (governs Brush, Highlighter & Eraser), `GesturesSection` (3F/4F configurator), & `ShapeAutoCorrectionSection` toggle.
- Note: All boolean switches use unified bordered `SettingsToggleCard` styling matching Stroke Eraser.

#### `FreeCanvasSaveModal.kt` & `FreeCanvasSlotDialogs.kt`
- **`FreeCanvasSaveModal`**:
  - Lists saved slots directly (without any trailing empty slot card), displaying a friendly empty-state guide (`"No save files found..."`) when no saves exist, a compact rounded `MaterialTheme` badge (`Canvas` with brush icon or `PDF` with `ic_save_load_page`), highlighted primary styling on the active save slot, and either static `R.drawable.img_pdf_save_icon` for PDF slots or `FreeCanvasSlotPreview` for drawing slots (eliminating heavy live PDF decoding in Saves).
  - Tapping the **active** save slot saves immediately in place without an overwrite dialog and displays a **`"Saved"`** toast with `Icons.Rounded.Save`; tapping another filled slot loads directly when `!uiState.hasAnyDrawing` or prompts `FreeCanvasOverwriteConfirmDialog` when unsaved edits exist.
  - `Load` pill button restores strokes, text items, PDF layout, optional saved viewport (`Save Viewpoint Location`), and (if preserved) background/decoration.
  - Long-pressing any saved slot opens `FreeCanvasSlotActionsDialog` (`Rename`, `Export`, `Delete`).
  - Split footer bar with **`Reset Canvas`** (`free_canvas_reset_canvas_button`, opening conditional `FreeCanvasResetConfirmDialog`: `Yes`/`No` for un-slotted drawings vs `Save changes`/`Discard changes`/`Cancel` when a save slot is active) beside **`New`** (`free_canvas_new_canvas_button`, opening `FreeCanvasNewDialog`).
- **`FreeCanvasSlotDialogs`**:
  - **`FreeCanvasNewDialog` (`free_canvas_import_options_dialog`)**: Unified creation/import modal organized into **Create** (**`New Empty Canvas`** creating & activating a blank `Save N` canvas slot immediately) and **Import** (**`Import a PDF File`** with inline `CircularProgressIndicator` + **`Importing PDF`** and **`Import a Drawing Canvas File`** launching single-file `.dcf` picker with **`Importing Drawing Canvas File`** + linear progress bar, importing and opening the canvas immediately).
  - **`FreeCanvasResetConfirmDialog` (`free_canvas_reset_confirm_dialog`)**: Confirms clearing back to an un-slotted 1-page blank Free Canvas while offering direct **Save changes** / **Discard changes** choices when a save slot is currently active.
  - **`FreeCanvasDeleteFontConfirmDialog` (`settings_delete_font_dialog`)**: Hoisted inside `FreeCanvasHost` above `topModalBackdrop` so deleting an imported font from Settings renders crisply blurred above the Settings dialog without visual clipping.
  - **`FreeCanvasDcfFontPromptDialog` (`free_canvas_dcf_font_prompt_dialog`)**: Legacy confirmation helper kept alongside silent auto-installation on ZIP `.dcf` import.
  - `FreeCanvasSlotPreview`: Live bounding-box-fitted preview thumbnail of Canvas slots via `drawInterleavedFreeCanvasContent` (while PDF slots render static `R.drawable.img_pdf_save_icon`).
  - `FreeCanvasExportFormatDialog`: Two-option chooser on PDF slots (**Export as image** → `.png`, **Export as file** → `.dcf`) and three-option chooser on Canvas slots (**Export as image** → `.png`, **Export as PDF** → `.pdf`, **Export as file** → `.dcf`).
  - `FreeCanvasExportShareDialog`: Confirmation popup showing filename & folder with **Share** (`Intent.ACTION_SEND` + chooser) and **Done** buttons.
  - `FreeCanvasDeleteConfirmDialog`: Destructive confirmation before slot deletion.

#### `FreeCanvasDcf.kt` & `FreeCanvasExport.kt`
- **ZIP `.dcf` Container & Dual-XML Schema (`metadata.xml` + `modifications.xml`, `DCF_XML_VERSION = 1`)**:
  - `.dcf` files are strict valid ZIP archives containing:
    - `metadata.xml` (`<metadata version="1" format="screen_canvas_dcf" appVersionName="...">` encoding slot metadata, `<background>`, `<viewport saved="..." panX="..." panY="..." zoom="..."/>`, `<pdfLayout>`, mixed `<pages>`, and `<extensions>`)
    - `modifications.xml` (`<modifications version="1" format="screen_canvas_dcf">` encoding `<strokes>` and `<textElements>`)
    - `icon.png` (rendered page-1 PDF snapshot + drawings/text via `generatePdfDcfIconPngBytes`, falling back to `res/raw/pdf_icon.png` when rendering fails)
    - `Assets/PDF/<pdfName>.pdf` (when exporting a PDF-backed slot via two-pass CRC32 `ZipEntry.STORED`)
    - `Assets/Fonts/<Family Display Name>/<Family Display Name>-<Variant>.ttf` (bundling only used imported font families using real family + variant filenames such as `Regular`, `Bold`, `Italic`, `Thin`, cleanly disambiguating duplicate names)
  - Decodes ZIP `.dcf` archives (reading root or wrapper-folder `metadata.xml` & `modifications.xml`, embedded PDFs streamed to temp files, and `Assets/Fonts/`, skipping `icon.png` / `__MACOSX`, stripping BOM/XML 1.0 control chars, and flagging `<image>` nodes when XML `version >= 2`); `AndroidManifest.xml` declares scoped `.dcf` + `.pdf` `ACTION_VIEW` & `ACTION_SEND` intent filters so files open/share directly into Screen Canvas without polluting unrelated `*/*` or video share sheets.
  - **Backward & Forward Compatibility**: Legacy `.dcf` data or save slots missing `zOrder` normalize cleanly via `normalizeInterleavedZOrders(strokes, textItems)` and multi-page `pages`, non-default `layoutMode`, `pdfLayout`, `viewport`, and `extensions` metadata blocks (`extractFutureSchemaMetadata` / `schemaMetadataJson`) remain preserved across load/save/re-export cycles.
  - **URI Name Resolution**: `readAndDecodeDcfPackageUri` queries `OpenableColumns.DISPLAY_NAME`, strips `.dcf`, and uses it as preferred slot name.
- **Export & PDF Performance (`FreeCanvasDcf`, `FreeCanvasExport`, `FreeCanvasPdf`, `DrawingCanvasView`)**:
  - **Active-Page PNG Export (`exportFreeCanvasSlotToPng`, `targetPdfPageIndex`)**: For PDF slots, exports only the currently viewed PDF page (plus out-of-page ink/text overlapping that page's midpoint band without pulling neighboring pages), or exports the union bounding box of strokes + rotated text for regular canvases (`yyyy-MM-dd.png`), preserving live PDF luminance auto-text contrast.
  - **Canvas-to-PDF Export (`exportFreeCanvasSlotToPdf`, `writeSlotAsPdfToStream`, `buildCanvasPdfExportPages`)**: Exports non-PDF Canvas slots into single-page or multi-page (using `schemaMetadataJson` `"pages"` definitions cleanly for future multi-page canvases) Android `PdfDocument` `.pdf` files with background color, decorations, ink strokes, and styled text preserved.
  - **Streamed ZIP DCF Export (`exportFreeCanvasSlotToDcf` / `writeDcfZipToStream`)**: Streams `.dcf` ZIP archives directly to the output stream using two-pass buffered CRC32 + `ZipEntry.STORED` for PDF binaries with monotonic `onProgress` callbacks driving a compact `"Exporting..."` `LinearProgressIndicator` toast.
  - **Viewport-Only Multithreaded PDF Renderer & Decoupled Canvas Layer (`FreeCanvasBackgroundAndPdfLayer`, `FreeCanvasPdfBitmapCache`, `DrawingCanvasView`)**: Decouples PDF page rendering (serialized open-renderer reuse + 64MB LRU + full-resolution vertical tiling up to `40,000px` for tall 1-page PDFs + `[320, 560, 880, 1280]` buckets, cancelling off-screen renders via `updateVisiblePages`), pairs with `ActiveStrokePathCache` O(1) incremental ink extension, `ThreadLocal<Paint>` layer allocation avoidance, and zero-allocation text checks during pan/zoom/draw frames.
  - **Duplicate Collision Resolution (`resolveUniqueExportFileName`)**: Case-insensitively appends ` (1)`, ` (2)`, ... before the extension (`file.dcf` → `file (1).dcf`).
  - **Destinations**: SAF user-picked tree (`exportToSafTree`) → Android Q+ `MediaStore.Downloads` (`Download/ScreenCanvas`, `exportToMediaStoreDownloads`) → legacy/FileProvider fallback (`exportToLegacyDownloads`).

---

### 5.5 Water Canvas Physics Game (`com.sc.watercanvas`)

#### `WaterCanvasModels.kt`
- Arena constants: `WATER_WORLD_WIDTH = 1000f`, `WATER_WORLD_HEIGHT = 1600f`, `WATER_STROKE_WIDTH_WORLD = 20f`, `WATER_PARTICLE_RADIUS = 9f`, `WATER_PARTICLE_COUNT = 62` (~1.3× density), `BASE_FIXED_WATER_INK = 550f`.
- `WaterCanvasDifficulty` (5 tiers):
  - `EASY`: `inkMultiplier = 4.0f` (`2200f`), wider catch box (`1.16x`), `0.85x` score, **`0.70f`** (`70%`) win threshold, cup disappears on `Proceed`, counts in-glass capture (`excludeGlassParticles = false`).
  - `MEDIUM` (default, migrating legacy `"normal"`): `inkMultiplier = 2.0f` (`1100f`), `1.0x` box & score, **`0.80f`** (`80%`) win threshold, cup disappears on `Proceed`, counts in-glass capture (`excludeGlassParticles = false`).
  - `HARD`: `inkMultiplier = 1.0f` (`550f`), `0.86x` box, `1.30x` score, **`0.80f`** (`80%`) win threshold, cup disappears on `Proceed` (`glassDisappearsOnProceed = true`), counts in-glass capture (`excludeGlassParticles = false`).
  - `EXTREME`: `inkMultiplier = 1.0f` (`550f`), `0.84x` box, `1.55x` score, **`0.85f`** (`85%`) win threshold, cup stays solid on `Proceed` (`glassDisappearsOnProceed = false`), counts in-glass capture (`excludeGlassParticles = false`).
  - `IMPOSSIBLE`: `inkMultiplier = 1.0f` (`550f`), `0.80x` box, `1.85x` score, **`0.90f`** (`90%`) win threshold, cup stays solid on `Proceed` (`glassDisappearsOnProceed = false`), and excludes fluid trapped inside `GlassBody` from box counts (`excludeGlassParticles = true`).
- Spatial & body records: `Vec2`, `SegmentObstacle`, `CircleObstacle`, `CurvedObstacle` (multi-segment cubic Bezier obstacle), `TargetCatchBox` (`computeTargetCatchBoxHeight(width)` scaling box height `148f..260f` so narrower boxes hold the exact proportional volume beneath the dashed win threshold line, plus horizontal `oscillationAmplitude` / `oscillationSpeedRadPerSec` on L46+), `GlassBody` (trapezoid `\_/` cup `topWidth = 152f`, `bottomWidth = 106f`, transformed via `localToWorld` into 3 rigid walls), `WaterParticle`, `WaterStroke`, `WaterCanvasLevel`, `WaterGamePhase` (`DRAWING`, `SIMULATING`, `WON`, `LOST`), `WaterCanvasBrushPalette` (4 color slots + Custom slot), and `WaterCanvasUiState` (`levelSeed`, `pageDecorationType`, `canReset`).

#### `WaterCanvasLevelGenerator.kt`
- `generateLevel(levelNumber, difficulty, levelSeed)`: Procedural puzzle builder seeded by `levelSeed` (randomized on fresh app install and re-randomized on Easter egg forget/reset):
  - Generates `1` gentle ramp + `1` outer flank circle on level 1, and across **all** difficulties uses progressive obstacle brackets (`1..3` on L1–10, `2..3` on L11–25, `3..4` on L26–35, `3..5` on L36–45, `4..6` on L46–55, `5..10` on L56+) with a rare `1-in-30` (`zeroNormalRoll`) zero-obstacle breather layout (`Level 2+`), curved obstacles (`CurvedObstacle`) alongside straight segments spaced `>= 30°` from the funnel path & neighboring obstacles, `1..3` non-overlapping `CircleObstacle`s, and horizontally oscillating catch boxes starting at **L46–55** (`amplitude = 55..110 px`) and **L56+** (`amplitude = 80..145 px`) with swept clearance checks.
  - Per-line angle distribution (`sampleObstacleAngleDegrees`): `20%` horizontal (`60%` exact `0°`, `40%` slightly tilted `±4..12°`), `20%` vertical (`60%` exact `90°`, `40%` slightly tilted `90° ± 4..12°`), and `60%` diagonal (`±16..74°`), preserving exact angles with safe center-point bounds clamping.
  - Verifies solvability via downward corridor reachability (`hasSolvableDownwardCorridor`) and calibrates fixed base ink (`BASE_FIXED_WATER_INK = 550f * difficulty.inkMultiplier`) cleanly across all 5 tiers.

#### `WaterCanvasPhysics.kt`
- `WaterCanvasPhysics.stepSimulation(state, frameDtSec)`: 5-substep/frame 2D rigid-body + fluid particle engine (`GRAVITY = 1040f`, tuned for slippery low-friction flow with `GLASS_FRICTION = 0.12f`, `PARTICLE_FRICTION = 0.008f`, cup-wall tangential damping `0.008f`, and fluid viscosity `0.022f`):
  - Releases particles immediately when `difficulty.glassDisappearsOnProceed` is true (`Easy`/`Medium`/`Hard`, setting `glassRemovedFromPhysics = true`), or integrates the tipping/falling trapezoid cup (`GlassBody`) when `Extreme`/`Impossible`, while driving horizontally oscillating `TargetCatchBox` velocity transfer and `CircleObstacle` collisions.
  - Counts fluid inside `GlassBody.containsWorldPoint` normally for `Easy`/`Medium`/`Hard`/`Extreme` and excludes in-glass water from capture counts strictly when `difficulty.excludeGlassParticles` (`IMPOSSIBLE`) is enabled.
  - Triggers **`WON`** when `>= difficulty.winThreshold` (`70%` / `80%` / `80%` / `85%` / `90%`) of poured particles calm inside `TargetCatchBox` and triggers **`LOST`** immediately when spilled loss makes victory impossible (`isImpossible`), once calm poured fluid settles outside/short of the goal (`pouredWaterSettledOutside`), or at the simulation timeout—without failing merely because the glass cup stops moving.
- `computeScoreEarned(...)`: Awards bonus points inversely proportional to ink consumed (`inkUsed / inkLimit`), scaled by `difficulty.scoreMultiplier` and capture accuracy.

#### `WaterCanvasRepository.kt` & `WaterCanvasAudio.kt`
- `WaterCanvasRepository`: Persists `water_canvas_prefs` DataStore (including independent `Background Music` & `Sound Effects` `0..100%` levels defaulting to `50%` and pre-mute memory), blocks starting strokes on obstacles/circles/glass while seamlessly splitting, clamping, and resuming active strokes around blocked shapes during continuous drags as a single `undo`/`redo` action, refunds `inkUsed` cleanly on undo/redo/reset, and re-randomizes `levelSeed` on Easter egg reset.
- `WaterCanvasAudio`: Zero-permission `AudioTrack` PCM synthesizer playing a warm mid-register (`<= 587.33 Hz` `D5`) 180-second (3-minute) 6-movement multi-timbre (`WARM_PAD`, `SOFT_EP`, `HARP_PLUCK`, `GLASS_CHIME`) ambient soundtrack (`AMBIENT_SONG_DURATION_SEC = 180.0f`, `buildAmbientTimelineEvents()`) with `8.0s` fade-in, `2.0s` fade-out (`1.0s` on app lifecycle pause), continuous predictive back attenuation, Play/Win/Loss cues, and dynamic flowing-water PCM audio (`setFlowingWaterIntensity`) reactive to live fluid droplet motion/impacts.

#### `WaterCanvasHost.kt` & `WaterCanvasSettingsModal.kt`
- **`WaterCanvasHost`**: Non-scrollable fixed arena rendered with world-aligned `decorationType` strokes, straight + curved + circular obstacles, trapezoid `\_/` cup (fading out when Easy/Medium/Hard starts), animated translucent (`0.56f` alpha) non-round droplet particles without dotted centers, dynamic-height `TargetCatchBox` matching exact fill threshold visuals, Hybrid Top Bar (`"Water Canvas"`), floating Bottom Controls (`Undo` — `Redo` — `Reset` — `Proceed`), animated `WaterCanvasIntroDialog`, slide-in / slide-down **`WaterCanvasResultDialog`** (Win: `Next Level`; Loss: `Retry`), and backdrop blur stack.
- **`WaterCanvasSettingsModal`**: 4-group M3 modal with all groups (`Canvas`, `Brush`, `Game`, and `Sound`) collapsed by default (`initiallyExpanded = false`), featuring a 5-step difficulty slider (`Easy`, `Medium`, `Hard`, `Extreme`, `Impossible`) with a live `[Icon] [Name]` badge to the left of **`Learn more`** (hoisted `WaterDifficultyInfoDialog` rendered in `WaterCanvasHost` outside `topModalBackdrop`, blurring a single rendered snapshot of the Settings popup and backdrop beneath it without cyclic/nested blur loops), plus `Background Music` & `Sound Effects` sliders + inline Mute/Unmute speaker buttons inside `Sound`.

---

### 5.6 Main Screen, Shared UI Components & Theme (`com.sc.ui.*`)

#### `ScreenCanvasScreen.kt`, `EasterEggOverscroll.kt`, `MainMenuSections.kt`, `MainMenuSettingsAndGuides.kt`
- Main host screen switching/overlaying `FreeCanvasHost` and `WaterCanvasHost` over the Home/Overlay Settings scrollable studio:
  - Header (`StudioHeaderCard`) and pinned top-level `ScrolledTopAppBar` (outside `menuTranslationY` using `bottomCurvedTopBarBorder` with zero top/side borders; smoothly cross-fading icons/title/level/score/buttons in place with `WaterCanvasTopBar` during launch, close, and predictive back transitions).
  - Hero action card, Quick controls guide, Collapsible Global Settings (`App` [including hidden-until-discovered **`Toggle Easter Egg`** switch], `Overlay`, `Brush`, `Highlighter`, `Eraser`, `Tools`), modals, and **`VersionLabelPillButton`** (`app_version_text`).
  - **`EasterEggOverscrollBay` & Smooth Water Canvas Transitions (`WaterCanvasSlideEasing`)**: Uses `CubicBezierEasing(0.22f, 1.0f, 0.36f, 1.0f)` for graceful non-rigid enter/exit motion over live `WaterCanvasHost` (`40%` desaturated primary scrim + `WaterBackdropBlurCache` blur). During Water Canvas predictive back (`WATER_PREDICTIVE_BACK_SLIDE_FACTOR = 1.0f`), 100% swipe slides the main menu 100% down while fading the scrim/blur and morphing the topbar back to `Screen Canvas` by 40% back progress.

#### `DrawingCanvasView.kt`
- Shared rendering routines for Overlay, Free Canvas, and cropped text/WaterCanvas previews:
  - `DrawingCanvasView`: Renders `DrawingStroke` list + `activeStroke` + circular eraser cursor.
  - `freeCanvasPageDecorationColor`, `freeCanvasPageDecorationSpacing`, `drawWorldRegionPageDecoration`: Shared page-decoration helper (`CLOSE_LINES` 48u, `NORMAL_LINES` 84u, `FAR_LINES` 132u, `SMALL_GRID` 52u, `BIG_GRID` 116u) aligned directly in world coordinates.
  - `FreeCanvasStrokesCanvas`, `drawInterleavedFreeCanvasContent`, `drawStrokeList`, and `FreeCanvasScrollbars`.

#### `SettingsSections.kt`, `PaletteCustomizer.kt`, `GestureConfiguratorModal.kt`, `InteractiveControls.kt`, `PopupInteractions.kt`, `AutoSizeButtonText.kt`, `BackdropBlur.kt`
- `SettingsSections.kt`: Unified `SettingsToggleCard`, `CollapsibleSettingsGroup`, `ThicknessSliderSection`, `OpacitySliderSection`, `EraserThicknessSection`, `StrokeEraserSection`, `ShapeAutoCorrectionSection`, `GesturesSection`, `OverlayDirectionSection`, `OverlaySizeSection`, `OverlayTransparencySection`, `PaletteColorRowSection`.
- `PaletteCustomizer.kt`: `AnimatedColorPickerModal` with HSV Hue/Saturation-Value canvas + Hex input + preview swatch + Reset; supports `PaletteEditTarget.Brush`, `Highlight`, `CanvasBackground`, `TextPalette`, `PlacedTextCustom`, and `WaterBrushCustom`.
- `GestureConfiguratorModal.kt`: Tabbed (`2 Fingers`, `3 Fingers`, `4 Fingers`) gesture-to-action binding picker modal.
- `InteractiveControls.kt`: `AppHaptics`, `SliderHapticState`, `TactileMotionState`, `rememberTactileMotion`, `tactileScale`, `AnimatedSaveLoadIcon`.
- `PopupInteractions.kt`: `SwipeDownDismissState`, `SwipeToDismissWrapper` preserving vertical drag offset across modal exit animations.
- `BackdropBlur.kt`: Live offscreen backdrop capture (`BackdropCaptureState` with `isRecording` re-entrancy guards preventing cyclic `GraphicsLayer` draw-while-recording crashes) + downsampled `BLUR_DOWNSAMPLE_SCALE = 0.375f` offscreen `RenderEffect.createBlurEffect` (`API 31+`) with scaled-back draw and graceful translucent fallback on `API < 31` or when `disableBlur` is enabled.
- `AutoSizeButtonText.kt`: `SingleLineAutoSizeText` auto-shrinking labels cleanly on compact screens / large font scales.
- `ui/theme/{Color.kt, Theme.kt, Type.kt}`: Material 3 dynamic colors (`dynamicLightColorScheme` / `dynamicDarkColorScheme` on Android 12+) with fallback studio palette, `Outfit` display/headings + `Plus Jakarta Sans` body typography.

---

## 6. DataStore Preference Keys

### Overlay Store (`screen_canvas_prefs`)
- `brush_thickness_px` (`Float`), `highlight_thickness_px` (`Float`), `highlight_opacity_percent` (`Int`), `eraser_thickness_px` (`Float`)
- `selected_color_argb` (`Int`), `selected_highlight_color_argb` (`Int`)
- `overlay_direction` (`String`), `horizontal_ltr` (`Boolean`), `overlay_size` (`String`), `overlay_transparency` (`String`)
- `stroke_eraser_enabled` (`Boolean`), `shape_auto_correction_enabled` (`Boolean`), `align_to_eight_axis_enabled` (`Boolean`), `screen_always_on` (`Boolean`, default `true`), `disable_blur` (`Boolean`), `easter_egg_discovered` (`Boolean`), `easter_egg_enabled` (`Boolean`), `pre1_easter_egg_reset_migrated` (`Boolean`)
- `gesture_bindings_v1` (`String`, `"TRIGGER=ACTION;..."`)
- `palette_colors_argb` (`String`, comma-separated ARGB ints), `highlight_palette_colors_argb` (`String`)

### Water Canvas Store (`water_canvas_prefs`)
- `water_bg_color_argb` (`Int`), `water_has_custom_bg` (`Boolean`), `water_page_decoration` (`String`), `water_page_decoration_type` (`String`)
- `water_brush_palette_argb` (`String`), `water_selected_brush_slot` (`Int`), `water_custom_brush_argb` (`Int`)
- `water_difficulty` (`String`), `water_intro_seen` (`Boolean`), `water_level_seed` (`Long`, randomized on fresh install and re-randomized on Easter egg forget/reset)
- `water_bg_music_percent` (`Int`, default `50`), `water_bg_music_pre_mute_percent` (`Int`, default `50`), `water_sfx_percent` (`Int`, default `50`), `water_sfx_pre_mute_percent` (`Int`, default `50`)

### Free Canvas Store (`free_canvas_prefs`)
- `free_canvas_light_bg_color_argb` (`Int`), `free_canvas_dark_bg_color_argb` (`Int`), `free_canvas_bg_override_color_argb` (`Int`), `free_canvas_page_decoration` (`String`), `free_canvas_page_decoration_type` (`String`)
- `free_canvas_brush_thickness_px` (`Float`), `free_canvas_highlight_thickness_px` (`Float`), `free_canvas_highlight_opacity_percent` (`Int`), `free_canvas_eraser_thickness_px` (`Float`)
- `free_canvas_relative_size_scaling` (`Boolean`, default `true`; migrated from legacy per-tool keys `free_canvas_relative_brush_scaling` / `highlight` / `eraser`)
- `free_canvas_selected_color_argb` (`Int`), `free_canvas_selected_highlight_color_argb` (`Int`)
- `free_canvas_overlay_direction` (`String`), `free_canvas_horizontal_ltr` (`Boolean`), `free_canvas_overlay_size` (`String`), `free_canvas_overlay_transparency` (`String`)
- `free_canvas_stroke_eraser_enabled` (`Boolean`), `free_canvas_shape_auto_correction_enabled` (`Boolean`), `free_canvas_align_to_eight_axis_enabled` (`Boolean`)
- `free_canvas_gesture_bindings_v1` (`String`), `free_canvas_beta11_gesture_defaults_migrated` (`Boolean`)
- `free_canvas_palette_colors_argb` (`String`), `free_canvas_highlight_palette_colors_argb` (`String`), `free_canvas_text_palette_colors_argb` (`String`)
- `free_canvas_save_slots_v1` (`String` JSON array), `free_canvas_last_theme_is_dark` (`Boolean`)
- `free_canvas_export_tree_uri` (`String`), `free_canvas_export_location_display` (`String`), `free_canvas_preserve_canvas_background` (`Boolean`)
- `free_canvas_text_font_size_world` (`Float`), `free_canvas_text_color_index` (`Int`), `free_canvas_text_font_option` (`String`), `free_canvas_text_custom_font_id` (`String`), `free_canvas_imported_fonts_v1` (`String`)
- `free_canvas_auto_save_enabled` (`Boolean`, default `true`), `free_canvas_save_viewpoint_location_enabled` (`Boolean`, default `true`)

---

## 7. Automated Test Suite (`app/src/test/java/com/sc/`)

- **`ExampleUnitTest.kt`**: Baseline JVM sanity check.
- **`ExampleRobolectricTest.kt`**: Tests `MainActivity` launch (`configChanges` in-place rotation flags), Material 3 UI, balanced `OverlayPermissionCard` side margins, connected compact open-top `overlay_status_container` drawer beneath `Show Overlay` (`launch_overlay_button`), lazy `WaterCanvasRepository` non-loading when Easter Egg is off, `AppHaptics` & `SliderHapticState`, overlay controls, settings sliders/switches, gestures, `Reset Settings` modal across Overlay & Free Canvas, animated child `Align to 8 Axis` sub-box collapse/expand & 45° slope toggle behavior, landscape Main Menu left-docked icon-only `ScrolledTopAppBar` rail + settled-bottom-only Easter Egg landscape overscroll toast, 7-tap Easter Egg unlock flow with countdown toasts, long-press reset while unlocked returning to Stage 1 + pre1 legacy-state migration, overscroll dragging directly over groups/cards without shifting the pinned top bar + smooth reverse close + predictive back sliding menu down & morphing topbar while keeping `hasActiveWaterSession` live throughout, Water Canvas landscape rotation preservation & auto-resume on portrait return, and expanded `ShapeCorrector` geometry (`PARALLELOGRAM`, `TRAPEZOID`, `DIAMOND`, `PENTAGON`, `HEXAGON`, `OCTAGON`, `STAR`, `HEART`, `SEMICIRCLE`, `ROUNDED_RECTANGLE`, `ARROW`, `CHECKMARK`, continuous multi-shape strokes, context endpoint snapping, single-stroke fill, and multi-stroke context fill + undo + stroke erase).
- **`FreeCanvasRobolectricTest.kt`**: Comprehensive Robolectric CUJ tests covering direct `ACTION_OPEN_FREE_CANVAS_SHORTCUT` launch (zero Main Menu/morph/theme flash + clean close to Main Menu), morph enter/exit + predictive back interruption during opening morph, in-place portrait/landscape rotation preserving open state & sliding `FreeCanvasTopBar` smoothly without replay morph flicker, Settings isolation (including collapsed `Canvas` lock while viewing PDFs, `Auto Save` with connected open-top `Auto-Save Manual Saves Only` sub-drawer + gating on initial vs manually saved/loaded/imported slots, default-ON `Save Viewpoint Location`, disabled `Preserve Canvas Background` on PDFs, hidden Text Auto swatch, and hoisted `FreeCanvasDeleteFontConfirmDialog`), M3 Expressive bouncy expand & collapse transitions across Main Menu / Free Canvas / Water Canvas Settings, Canvas presets + 6 Page Decoration tiles + animated M3E 3-button Decoration Type selector (`Solid`/`Dashed`/`Dotted`), relative zoom scaling, `40.0x` max zoom (`fitZoom * 20f` on PDFs), 1F Touch Mode pan/fling + double-tap/drag zoom, `Auto-Hide TopBar in Free Canvas` 5s hide/restore (ignoring drawing/erasing/highlighting/text placement & waking on Touch Mode, pan/zoom, or PDF scroll), clickable Save/PDF title with tactile squeeze + rounded-corner highlight → `FreeCanvasSaveInfoModal` & Bookmarks (`bookmarks.xml`), 70%/30% predictive back vs standalone 100% single-back collapse with immediate live backdrop blur & comfortable Cancel restore, `ExternalPdfChoiceModal` View-vs-Edit & read-only PDF View mode, redesigned Saves GUI, tight PDF pan bounds, pixel-sampled PDF auto text contrast, PNG/PDF/`.dcf` export/import, rich text boxes + custom fonts, and symmetric dark/light ink theme adaptation.
- **`WaterCanvasRobolectricTest.kt`**: Lazy `WaterCanvasRepository` initialization until `ensureLoaded()`, static `renderWaterCanvasSnapshotBitmap` full-chrome rendering (top bar + vector icon action circles + wide Proceed pill) and exact first-entry reserve/world pixel parity with live `WaterCanvasHost`, procedural level scaling & non-overlapping obstacle generation (`1..3` L1–10, `2..3` L11–25, `3..4` L26–35, `3..5` L36–45, `4..6` L46–55, `5..10` L56+, rare 1-in-30 0-obstacle roll, `CurvedObstacle`s, `1..3` `CircleObstacle`s, `>= 30°` funnel/neighbor separation, and L46+ moving catch boxes) + randomized seed on install & Easter egg reset, fixed `550f` base ink multipliers (`Easy` `4×` / `70%`, `Medium` `2×` / `80%`, `Hard` `1×` / `80%`, `Extreme` `1×` / `85%`, `Impossible` `1×` / `90%`), capacity-scaled `TargetCatchBox` height matching dashed threshold fill volume, seamless single-undo cross-obstacle strokes, back-gesture active/recent edge stroke cancellation & 100% ink refund, cup disappearing on Easy/Medium/Hard vs solid cup on Extreme/Impossible + strict in-glass exclusion only on `Impossible`, trapezoid cup + 62-particle simulation & ink-efficiency scoring, stopped-glass non-failure check, warm mid-register (`<= 587.5 Hz`) 180s 6-movement ambient music timeline + dynamic flowing-water audio + `8.0s` fade-in / `2.0s` fade-out + predictive-back audio fade + louder cue amplitudes, first-trigger tutorial popup, `"Water Canvas"` hybrid top bar, landscape Water Canvas unavailability overlay + left close rail + exact snapshot reserve alignment, left-to-right floating pill ordering (`Undo -> Redo -> Reset -> Proceed`), `Reset` button, win `Next Level` / loss `Retry` single-button popups, collapsed-by-default 4-group settings, live blur-enabled stacked Learn More & color picker dialog rendering, and `BackdropCaptureState.isRecording` cyclic capture protection.

---

## 8. Version History Summary (Beta 5 → 2.1.1)

- **2.0.0-beta6**: Unified bordered switch card visuals (`SettingsToggleCard`) across all toggles; added 2-option Export dialog (`Export as image` `.png` vs `Export as file` `.dcf`) with Share popup (`Intent.ACTION_SEND`) and `name (1).ext` duplicate numbering; added floating `Import Canvas` batch `.dcf` picker + external Android Share/Open `.dcf` intent support; blocked rename on empty save slots; structured `.dcf` schema v1 with future multi-page & PDF layout preservation.
- **2.0.0-beta7**: Implemented functional Free Canvas Text tool (`T` button → bordered editable box with `"Type Anything"`, auto-contrast default color, long-press quick settings popup, Settings `Text` group with size slider, 5-color strip, and 7 bundled fonts, tap to select, double-tap to edit, 2F pinch resize / move / rotate with 4-axis 90° snapping); preserved Free Canvas drawing across close/back without discarding active canvas; added 8-axis 45° straight line snapping.
- **2.0.0-beta8**: Consolidated Beta 6–8 features and packaging fixes under AGP 9.1.1.
- **2.0.0-beta9** (`versionCode = 37`): Fixed stale HUD toast (`"Deleted Slot 1"`) replaying when reopening Free Canvas after deleting a slot (`clearHudMessage()` on close); added 1-finger swipe-to-move on text boxes alongside a hovering bottom circular Trash Drop target that scales on hover and triggers a 200ms shrink-to-trash delete animation on release.
- **2.0.0-beta10** (`versionCode = 38`): Added hold-on-placed-text `FreeCanvasPlacedTextModal`, M3 font family `DropdownMenu`, 5 customizable Settings Text palette circles matching Brush/Highlighter, unclipped Trash Drop scaling padding, default ON Relative Size Scaling, chronological `zOrder` interleaving of strokes and placed text, and direct Save Slot loading on an empty canvas.
- **2.0.0-beta11** (`versionCode = 39`): Fixed placed text size slider (`250px` base max latching upward when pinched larger), narrowed/centered `FreeCanvasPlacedTextModal` (`widthIn(max = 360.dp)`), set Free Canvas 3F/4F default gestures with migration + Overlay `4F_TAP = Open Gesture Settings`, cleared transient sparkles on close, and consolidated `Relative Size Scaling` into Settings → `Tools`.
- **2.0.0-beta12** (`versionCode = 40`): Added animated `Import Font` (`.ttf`/`.otf`/`.ttc`/`.woff`) under Settings → `Text`, added `B`/`I`/`U`/`S` formatting toggles to `FreeCanvasPlacedTextModal` with unavailable-style grayed state & toast feedback, and upgraded all 6 bundled custom fonts (replacing `Pacifico` with `Lobster Two`) to complete multi-weight/italic families.
- **2.0.0-beta13** (`versionCode = 41`): Made 1-finger drag over unselected placed text draw/erase with the active tool while holding any text opens `FreeCanvasPlacedTextModal` with its cropped background/decoration-aligned `PlacedTextPreviewCard`, plus introduced the version-tap Easter Egg toggle and bottom overscroll WaterCanvas puzzle game.
- **2.0.0-beta14** (`versionCode = 42`): Switched version Easter Egg unlock to silent single-tap with 100ms fading pill feedback and long-press reset, rebuilt WaterCanvas Top Bar as a hybrid header, added bottom `Reset` button between `Proceed` and `Undo`/`Redo`, re-tuned difficulty ink limits (`Easy 4×`, `Normal 2×`), and smoothed overscroll/hatch visuals with desaturated primary bay tinting.
- **2.0.0-beta15** (`versionCode = 43`):
  - **Easter Egg Version Label Fixes**: Fixed the bug where resetting/forgetting the Easter Egg prevented re-unlocking it via version label clicks (`VersionLabelPillButton` now keys pointer gesture state on discovery/forget state), and restricted long-press Easter Egg reset prompt (`ForgetEasterEggConfirmModal`) to show **only** when the Easter Egg is discovered and toggled **OFF**.
  - **WaterCanvas Gameplay, Cup Geometry & Visual Upgrades**: Increased particle count by ~1.3× (`48` → `62`), reshaped the cup from `|_|` to a flared trapezoid `\_/` (`topWidth = 152f`, `bottomWidth = 106f`, expanded `TargetCatchBox` capacity), made water particles `80%` opaque, implemented difficulty-specific win thresholds (`Easy = 65%`, `Normal = 75%`, `Hard = 85%`) while removing hardcoded win percentage copy from strings, added a `PlayArrow` icon + forward-slide click animation to `Proceed`, and replaced Win/Loss popups with single-action buttons (Win: `Next Level` with forward-sliding `ArrowForward`; Loss: `Retry` with spinning `RestartAlt`).
  - **Shared Canvas Decoration Type Selector (Free Canvas & WaterCanvas)**: Added an M3E connected 3-button selector (`Solid`, `Dashed`, `Dotted`, each with a custom vector icon and `AnimatedVisibility` slide transition when toggling `Blank` vs patterned decorations) persisted independently per workspace plus `.dcf` / save slots / PNG exports.
  - **Shape Auto-Correction Expansion & Fill Recognition**: Added `ARROW`, `CHECKMARK`, `DIAMOND`, `PENTAGON`, `HEXAGON`, `STAR`, and `ROUNDED_RECTANGLE` shapes alongside single-stroke closed-loop + interior scribble filling and multi-stroke contextual filling (`refineWithContext` — replacing same-material hollow strokes or layering cross-material Highlighter/Brush fills directly behind preserved outlines with full undo & stroke-eraser interior hit-testing support).
- **2.0.0-pre1** (`versionCode = 44`):
  - **Easter Egg Default-Disabled & 7-Tap / Reset Flow**: Ensured the Easter Egg starts disabled and `Toggle Easter Egg` starts hidden (including a one-time `pre1_easter_egg_reset_migrated` DataStore migration clearing prior beta unlock states on upgrade), restored the 7-tap version unlock procedure (countdown toasts on taps 4–6 and `"Easter egg unlocked."` on tap 7) with silent hold absorption before unlock, and enabled holding the version pill to open `ForgetEasterEggConfirmModal` whenever the Easter Egg is in the unlocked stage (whether toggled ON or OFF) so confirming reset cleanly returns the app and WaterCanvas progress to the locked initial stage.
- **2.0.0-pre2** (`versionCode = 45`):
  - **Documentation & Repository Alignment**: Renamed `Datails.md` to `README.md` with the updated `# Screen Canvas (\`README.md\`)` header and release pipeline docs.
  - **Slippery WaterCanvas Physics**: Lowered surface/cup/particle friction (`GLASS_FRICTION = 0.12f`, `PARTICLE_FRICTION = 0.008f`, cup wall damping `0.008f`, fluid viscosity `0.022f`) and refined in-box settlement detection (`avgInBoxSpeedSq` + `4.5s` capture stability) so fluid slides smoothly along ramps, obstacles, and cup walls.
  - **Overscroll Anywhere + Live Reveal + Pinned Morphing Top Bar + Symmetric Reverse Close**: Separated the stationary `verticalScroll` + `nestedScroll` viewport from the sliding inner menu column so upward overscroll works over settings groups, cards, and empty space while keeping expanded group state intact; revealed `WaterCanvasHost` directly underneath the rising menu instead of a solid color flash; kept `ScrolledTopAppBar` pinned (`translationY = 0`) and cross-fading in place into the WaterCanvas header; and added a smooth `380ms` reverse slide-down & morph close transition.
  - **WaterCanvas Floating Pill Layout & Proceed Emphasis**: Ordered bottom pill controls left-to-right as **`Undo` — `Redo` — `Reset` — `Proceed`**, with `Undo`, `Redo`, and `Reset` styled in muted neutral (`surfaceContainerHighest` / `onSurfaceVariant`) and `Proceed` highlighted in vivid `primary` / `onPrimary` with elevated depth.
- **2.0.0-pre3** (`versionCode = 46`):
  - **Identity & Full Namespace Migration**: Migrated `applicationId` to `com.miladmoro88.screencanvas`, package/namespace to `com.sc`, and `BuildConfig.APP_AUTHOR` to `MiladMoro88`, deleting all legacy `com.example` files and preserving `debug.keystore` signing compatibility.
  - **Smoother Water Canvas Transitions, Cached Backdrop Blur & `"Water Canvas"` Header**: Slowed overscroll enter/exit animations by `0.7×` (`545ms`) for smoother motion, cached quantized `BlurEffect` instances in `WaterBackdropBlurCache` while skipping redundant nested capture behind the blurred overscroll scrim, rendered the live `Water Canvas` menu as the overscroll backdrop under a `40%` color overlay scrim + blur fade-out/in, and updated the top bar title to **`"Water Canvas"`**.
  - **Improved Procedural Level Generator & Random Seeds**: Prevented stacked/overlapping lines and impossible early levels (`1..2` on L2, `1..3` on L3, `1..5` on L4+) with clear drop/catch zones and per-line `20%` horizontal / `20%` vertical (`40%` slight tilt chance inside each) / `60%` diagonal angle sampling; randomized `water_level_seed` on fresh install and re-randomized it on Easter egg forget/reset.
  - **Predictive Back Navigation (Water Canvas & Free Canvas)**: Implemented predictive back on Water Canvas to slide the main menu down from the top and morph the top bar smoothly back to `Screen Canvas` by 40% back progress, and enabled predictive back during Free Canvas's opening morph animation so swiping back interrupts and reverses the button-enlargement animation instead of exiting the app.
  - **Free Canvas Import Canvas Dialog & Borderless Sticky Topbars**: Replaced direct picker launch with a full-width **Import Canvas** button inside the saves modal opening an options dialog (`Import a PDF File` coming-soon toast & `Import a Drawing Canvas File` `.dcf` picker), and removed top/left/right strokes from all sticky topbars (`ScrolledTopAppBar`, `FreeCanvasTopBar`, and `WaterCanvasTopBar`) leaving only the bottom curved edge border.
- **2.0.0-pre4** (`versionCode = 47`):
  - **Water Canvas Win/Loss Slide Animations & Audio Engine**: Added slide-in and button-click slide-down vertical transitions (`WaterCanvasResultDialog`) matching app popups, added synthesized Play/Win/Loss popup sound effects (`WaterCanvasAudio`), and added calm synthesized ambient background music that fades in smoothly on entering Water Canvas and fades out on exiting.
  - **Water Canvas Physics Safeguards & Organic Fluid Visuals**: Excluded water trapped inside `GlassBody` from counting as captured in `TargetCatchBox`, prevented starting or extending ink strokes across the glass cup or level obstacles, added immediate loss detection on impossible water loss or motionless/stalled glass, removed white particle center dots, lowered particle opacity (`0.56f`), and animated non-round organic fluid droplet shapes.
  - **100% Predictive Back Slide, Smoother Enter/Exit & Free Canvas Slot Type Badges**: Updated Water Canvas predictive back to slide the main menu 100% down at 100% swipe (`WATER_PREDICTIVE_BACK_SLIDE_FACTOR = 1.0f`) with smoother `WaterCanvasSlideEasing` transitions, and replaced stroke/text counts in `FreeCanvasSaveModal` with tight semi-transparent rounded `MaterialTheme` badges showing a rounded-square Brush icon + **`Canvas`** or `ic_save_load_page` + **`PDF`**.
- **2.0.0-pre5** (`versionCode = 48`):
  - **Less Aggressive Water Canvas Failure Detection**: Removed premature loss triggering simply because the glass cup stops moving (`WaterCanvasPhysics`).
  - **Louder Sound Effects, 8s Slow Music Fade & Predictive Back Audio Fade**: Boosted default Win/Loss cue amplitudes (`MAX_SFX_GAIN = 0.90f`), slowed background music fade-in and fade-out to `~8.0` seconds, and linked Water Canvas predictive back progress (`0% → 100%`) directly to smooth ambient music attenuation (`0% → 100%` faded).
  - **Water Canvas `Sound` Settings Group**: Added a `Sound` category below `Game` inside `WaterCanvasSettingsModal` with `Background Music` and `Sound Effects` sliders (both defaulting to `50%`) and inline Mute/Unmute speaker icon buttons that remember non-zero volumes, reflect manual `0%` slider drags as muted, and restore `50%` when unmuting from `0%`.
  - **Semi-Transparent Overlay Default**: Updated the Screen Canvas overlay default transparency (`DrawingUiState.overlayTransparency`) from `Opaque` to `Semi-Transparent`.
- **2.0.0-pre6** (`versionCode = 49`):
  - **Free Canvas Full PDF Import, Mixed Page Geometry & Interactive Left Scrollbar**: Added real Android PDF importing via `FreeCanvasPdfStorage` / `FreeCanvasPdfBitmapCache` (`Import a PDF File` spinner with **`Importing...`**, external `application/pdf` `ACTION_VIEW` / `ACTION_SEND` / `%PDF` magic intent handling), preserving every PDF page's exact native dimensions in a centered multi-page workspace + interactive `FreeCanvasPdfScrollbar` on the left edge, locking `Canvas` settings cleanly when viewing a PDF, and preserving the PDF backdrop on `Clear Canvas`.
  - **ZIP `.dcf` container (`modifications.xml` v1 + `Assets/PDF/` + Used-Only `Assets/Fonts/`) & Font Prompt**: Upgraded `.dcf` export/import to ZIP archives bundling `modifications.xml` (`version="1"`), embedded PDF files for PDF slots, and **only** imported custom font families actually referenced on the canvas; displays `FreeCanvasDcfFontPromptDialog` (**Install** vs **Use Default Font**) when missing custom fonts arrive and warns if `version >= 2` `.dcf` files contain `<image>` elements.
  - **Free Canvas 30-Second Auto Save & Collapsed Canvas Settings**: Added `Auto Save` (default `ON`, toggleable in Settings → `Saves`) that persists unsaved active-slot changes every 30s without interrupting live text keyboard focus, and collapsed `Canvas` settings by default.
  - **Water Canvas `Extreme` Tier, Cup Behavior, Fixed Ink & 3-Minute Ambient Music**: Restored counting water in the glass on `Easy`/`Normal`/`Hard` while introducing **`Extreme`** (`90%` win threshold, `4..6` obstacles, solid cup on `Proceed`, and in-glass fluid excluded; `Easy`/`Normal` disappear the cup cleanly on `Proceed`), switched to fixed `550f` base ink scaling with `1..3` obstacles on regular difficulties, added a `Learn more` (`WaterDifficultyInfoDialog`) explainer under `Game`, collapsed all 4 `WaterCanvasSettingsModal` groups by default, and replaced the loop with a curated 3-minute (`180s`) 6-movement multi-timbre ambient soundtrack (`2.0s` fade-out).
- **2.0.0-pre7** (`versionCode = 50`):
  - **Auto-Saved HUD Toast & 2× Max Zoom**: Displays an **`"Auto-saved!"`** toast with a save icon whenever Free Canvas's 30s Auto Save persists slot changes, and doubles maximum zoom to **`40.0x`** (`maxOf(40.0f, fitZoom * 20f)` on PDFs).
  - **Viewport-Only PDF Pipeline, Auto Text Contrast & Active-Page Export**: Decoupled PDF page rendering (`FreeCanvasBackgroundAndPdfLayer`, 3-thread pool, `updateVisiblePages` off-screen job cancellation, crisp highest-res fallback selection, `300ms` auto-fading `2.dp`-padded left scrollbar bubble, and per-page loading spinners) to eliminate flicker; added tight PDF pan bounds (`clampFreeCanvasPan`) while allowing ink/text placement outside PDF page margins; added 3×3 pixel luminance sampling for Auto-color text over PDFs in live rendering, editing, and PNG export; switched PDF image export to export only the currently viewed page (`targetPdfPageIndex`); preserved user Free Canvas background colors & page decorations when opening/saving/closing PDFs; and upgraded `.dcf` export to fast streamed `ZipEntry.STORED` ZIP writing with a live **`"Exporting..."`** progress bar toast.
  - **Water Canvas 5-Tier Stepped Slider, 1..6 Level Obstacle Scaling & Warm Ambient Audio**: Added **`Easy`**, **`Medium`** (replacing `Normal`), **`Hard`** (`80%` goal, cup disappears), **`Extreme`** (`85%` goal, cup stays + counts in-glass water), and **`Impossible`** (`90%` goal, cup stays + excludes in-glass water) as a stepped Slider with an inline `[Icon] [Name]` badge beside `Learn more` (`WaterDifficultyInfoDialog` blurring over Settings); scaled obstacles to `1..3` (`<30`), `1..4` (`30..39`), `1..5` (`40..59`), and `1..6` (`60+`) across all difficulties; kept Water Canvas predictive back sliding `0% → 100%`; and retuned ambient music to a warm mid-register (`<= 587.33 Hz` `D5`) inspired by pre5's gentle tone motif.
- **2.0.0-pre8** (`versionCode = 51`):
  - **Learn More Nested Blur Crash Fix & Clean Layer Capture**: Hoisted `WaterDifficultyInfoDialog` out of `WaterCanvasSettingsModal`'s `topModalBackdrop` capture subtree to sibling level in `WaterCanvasHost` (alongside `AnimatedColorPickerModal`) and removed idle frame-by-frame dual-backdrop invalidation loops, so **Learn more** cleanly captures a single rendered version of the Settings modal and background below it and blurs it once without cyclic self-recording crashes. Added `BackdropCaptureState.isRecording` re-entrancy guards in `BackdropBlur.kt` so `captureBackdrop` and `liveBackdropBlur` never recursively draw a layer while it is recording.
- **2.0.0-pre9** (`versionCode = 52`):
  - **PDF Import Loading Animation**: Preserved vivid button styling and active `CircularProgressIndicator` + `LinearProgressIndicator` (`free_canvas_pdf_import_loading_bar`) inside `FreeCanvasImportOptionsDialog` and `FreeCanvasSaveModal` alongside `rememberSaveable` dialog state across the system file picker, plus external import loading toast support in `FreeCanvasHost`.
  - **Clean Exit from PDF Mode on Active Save Deletion**: Updated `FreeCanvasRepository.deleteSaveSlot` so deleting the currently open PDF save slot cleanly clears `activePdfDocument`, strokes, text items, undo/redo history, and cached bitmaps, returning the workspace directly to centered 1-page (`8000×8000`) Free Canvas mode with immediate backdrop blur invalidation.
  - **Current-Generation `.dcf` Import & Export Hardening**: Added close-shielded stream wrapping in `writeDcfZipToStream` so SAF/MediaStore streams remain open for flushing, switched URI `.dcf` decoding to temp-file `ZipFile` central-directory reading (`decodeDcfPackageFile`) to avoid large-PDF double heap OOM and `ZipInputStream` descriptor quirks, skipped `__MACOSX`/`._*` entries and nested wrapper folders, stripped BOMs and XML 1.0 illegal control characters safely, ensured `importSaveSlots` always receives a `Context` for persisting embedded PDFs, and added raw-XML/JSON container fallbacks.
- **2.0.0-pre10** (`versionCode = 53`):
  - **`.dcf` Archive Emblem & System Share/Open Integration**: Embedded compressed root `icon.png` inside `.dcf` ZIP archives via `writeDcfZipToStream`, added resilient BOM/XML control-char sanitization and `ACTION_VIEW` + `ACTION_SEND` manifest intent filters (`content`/`file` `.dcf` extension & MIME wildcards), and switched Free Canvas manual `.dcf` import to single-file selection (`OpenDocument`) opening immediately.
  - **Free Canvas Saves UI Redesign (`New` & `Reset Canvas`)**: Removed the trailing `"Empty slot"` card in favor of a clear `"No save files found..."` empty-state card; made tapping the active slot perform an immediate in-place save (`"Saved."` toast with save icon) without prompting overwrite; replaced live PDF save-slot decoding with a dedicated static PDF icon graphic (`img_pdf_save_icon.png`); and introduced a split **`Reset Canvas`** (conditional `Yes`/`No` or `Save changes`/`Discard changes`/`Cancel` modal) + **`New`** (**`New Empty Canvas`**, **`Importing PDF`**, **`Importing Drawing Canvas File`** with inline spinners and progress bar) workflow.
  - **Water Canvas Capacity Box, Cross-Obstacle Strokes, Rich Obstacles & Flowing-Water SFX**: Scaled `TargetCatchBox` height dynamically (`148..260 px` via `computeTargetCatchBoxHeight`) so narrow difficulty boxes match their exact dashed threshold fill volume; allowed continuous strokes dragged across obstacles/circles/glass to resume cleanly on the far side as one undoable drag; expanded procedural generation across L1–L60+ (`1-in-30` zero-obstacle roll, `CurvedObstacle` Bezier curves, `1..3` `CircleObstacle`s, `>= 30°` angular separation, L46+ horizontally oscillating catch boxes with swept clearance); and added dynamic flowing-water synthesized SFX (`setFlowingWaterIntensity`).
  - **Rendering & Blur Performance**: Downsampled `liveBackdropBlur` offscreen capture (`0.375f`), eliminated idle frame-polling during import states, pruned stroke `pathCache` lazily past thresholds, skipped unnecessary PDF page scans via `visiblePages`, and removed per-frame allocations inside `DrawingCanvasView`.
- **2.0.0-pre11** (`versionCode = 54`):
  - **Crisp Backdrop Blur, GPU Layer Drawing Cache & Static Water Canvas Snapshot Backdrop**: Reverted `pre10`'s sluggish downsampled backdrop blur back to crisp 1:1 `BlurEffect` capture (`BackdropBlur.kt`), cached committed Free Canvas strokes and text into a RenderNode `GraphicsLayer` so active finger strokes stay O(1) (`DrawingCanvasView.kt`), and stopped running `WaterCanvasHost` physics/animations/audio on the main menu or during overscroll/fling/open-close transitions by rendering & blurring a lightweight cached 1-frame `ImageBitmap` snapshot (`renderWaterCanvasSnapshotBitmap`) until the game is actually entered.
  - **Realistic Flowing Water Audio**: Upgraded `WaterCanvasAudio.kt` (`FlowingWaterSynthState`) with a continuous multi-band Paul Kellet pink-noise stream turbulence synth paired with a 10-voice Minnaert resonant upward-pitch-chirp bubble chorus.
  - **Huge PDF-in-`.dcf` Streaming, Open `PdfRenderer` Session Reuse & Page-1 Thumbnail `icon.png`**: Streamed `*.pdf` entries directly from `.dcf` archives into cache temp files (`embeddedPdfTempFilePath` + `importTempPdfFile`), reused open `PdfRenderer` sessions across sequential page draws (`MAX_OPEN_RENDERER_SESSIONS = 2`) on a serialized single-thread PDF render executor, guarded fallback raw scans >32 MB, stopped infinite PDF page loading spinners on failed pages (`hasFailedPage`), and generated PDF `.dcf` `icon.png` archives from **page 1 + drawings & text** (`generatePdfDcfIconPngBytes`) using `R.raw.pdf_icon` only as fallback.
  - **Free Canvas Slot 1 Bootstrap, Silent Empty-Save Auto-Cleanup & Wide Saves Footer**: Automatically creates and activates `Slot 1` when starting Free Canvas (`init` + `ensureInitialSlotOnOpen`) so 30s Auto Save captures edits immediately, silently auto-deletes empty non-PDF Canvas saves when unloaded (`loadFromSlot`, `createNewEmptyCanvasSlot`, `resetToEmptyCanvas`, `importSaveSlots(openFirst=true)`) with zero prompts or toasts, and stacks `Reset Canvas` and `New` in the Saves modal footer as two full-width buttons.
- **2.0.0-pre12** (`versionCode = 55`):
  - **Silent Empty Non-PDF Canvas Cleanup on Close & App Exit**: Prevented duplicate empty `Slot 1` / `Slot 2` accumulation when entering Free Canvas and closing Free Canvas or backgrounding/closing the app (`FreeCanvasRepository.pruneEmptyCanvasSavesOnClose`, `pruneEmptyCanvasSavesOnAppStop`, `FreeCanvasHost`, and `MainActivity.onStop`); keeps initial empty `Slot 1` strictly in-memory until ink/text is added, strips stale empty non-PDF saves on startup/theme sync, and preserves all empty PDF canvases cleanly without prompts or toasts.
  - **Highlighter & Eraser Size Updates**: Set default Highlighter thickness to **`50px`** (up from `40px`) across Overlay and Free Canvas, raised Highlighter slider max to **`120px`** (`DrawingRepository.MAX_HIGHLIGHT_THICKNESS_PX`), and raised Eraser slider max to **`160px`** (`DrawingRepository.MAX_ERASER_THICKNESS_PX`).
  - **Stability & Performance Optimizations**: Replaced `LruCache.snapshot()` map cloning in `FreeCanvasPdfBitmapCache.getCachedBitmapForPage` with O(1) resolution-tier lookups, added O(log N) binary search for vertical PDF page culling and page indicator tracking (`FreeCanvasPdfDocument.visiblePagesInWorldYRange`, `currentPageNumberAtWorldY`) plus keyed `CircularProgressIndicator` state (`DrawingCanvasView`), cached sanitized gesture maps and reused pointer scratch lists in `FreeCanvasTouchView` and `OverlayCanvasTouchContainer`, cached `bottomCurvedTopBarBorder` `Path` geometry via `drawWithCache` (`BackdropBlur.kt`), remembered `waterSnapshotKey` across recompositions (`ScreenCanvasScreen.kt`), and eliminated per-substep `GlassBody` / `Path` allocations inside `WaterCanvasPhysics` and `WaterCanvasHost`.
- **2.0.0-pre13** (`versionCode = 56`):
  - **Smooth Erasing & Responsive Screen Overlay Drawing**: Enabled unbuffered touch dispatch (`requestUnbufferedDispatch`) on `OverlayCanvasTouchContainer` and `FreeCanvasTouchView`, isolated active-stroke GPU path updates with incremental tail extension (`ActiveStrokePathCache`), batched stroke-eraser touch hits per `ACTION_MOVE` (`StrokeEraseHelper.eraseTouchedStrokesBatch`), and filtered `OverlayDrawingService` pill/popover updates via `DrawingUiState.forOverlayChrome()` so ink/eraser gestures never recompose overlay UI controls.
  - **Main Menu Scroll Restored & Save-Slot Cache Cleanup**: Reverted `pre12`'s degrading `bottomCurvedTopBarBorder` `drawWithCache` and `ScreenCanvasScreen` backdrop snapshot triggers back to clean `pre11`/`pre12` responsiveness while keeping save slots strictly in DataStore/`filesDir` and pruning stale `cacheDir` import/export temp files (`FreeCanvasDcfCacheCleaner.pruneStaleCacheFiles`).
  - **Full-Resolution Tiling for Tall 1-Page PDFs**: Upgraded `FreeCanvasPdfBitmapCache` and `FreeCanvasBackgroundAndPdfLayer` (`FreeCanvasPdf.kt`, `DrawingCanvasView.kt`) with viewport-clipped vertical tile rendering (`renderPdfPageTileToBitmapSync`, `1440px` tiles up to `40,000px` tall) so tall single-page PDFs render at full crisp width resolution instead of downscaling to a blurry 2048px height cap.
  - **`.dcf` Embedded Fonts, Auto-Install Toast, Settings Font Deletion & Dynamic Fallback**: Flushed live active-slot strokes and textboxes prior to export (`FreeCanvasRepository.prepareSlotSnapshotForExport`) so `.dcf` packages reliably bundle `/Assets/Fonts/<font>.ttf` for every used custom font; switched `.dcf` font import to silent auto-installation with an informative HUD toast; added per-entry trash icons with an `"Are you sure that you want to delete [name] font?"` confirmation dialog in Settings → `Text` (`FreeCanvasSettingsModal` / `FreeCanvasFontDropdown`); and added disk-validated dynamic fallback (`tryComposeFontFamily`, `tryLoadAndroidTypeface`, `FreeCanvasText.kt`) so missing or deleted custom fonts automatically fall back everywhere to the Settings Default Font without mutating saved item font IDs.
- **2.0.0-rc1** (`versionCode = 57`):
  - **Dual-XML `.dcf` Format (`metadata.xml` + `modifications.xml`), Real Font Export Names & Page-1 PDF `icon.png`**: Upgraded `.dcf` archives to split slot/page/viewport metadata into `metadata.xml` and vector strokes/text elements into `modifications.xml` (supporting wrapper folders and strict ZIP decoding), exported bundled fonts under real family + variant names (`Assets/Fonts/<Family Name>/<Family Name>-<Variant>.ttf`, resolving multi-font collisions cleanly), and reliably generated page-1 PDF snapshot `icon.png` thumbnails with drawings/text included (falling back to `R.raw.pdf_icon` on render failure).
  - **Canvas-to-PDF Export (`Export as PDF`)**: Added an **`Export as PDF`** option between image and `.dcf` file export on non-PDF Free Canvas slots (`exportFreeCanvasSlotToPdf` / `writeSlotAsPdfToStream` / `buildCanvasPdfExportPages`), preserving background color, decorations, ink, and styled text while supporting multi-page `schemaMetadataJson` page definitions cleanly.
  - **`Save Viewpoint Location`, Dynamic Topbar Titles & `"Save N"` Slot Naming**: Renamed auto-numbered slots from `Slot N` to `Save N`, displayed the active slot's name dynamically in `FreeCanvasTopBar` once the slot has content or a PDF, updated the in-place quick-save toast to `"Saved"`, added **`Save Viewpoint Location`** (default `OFF`, toggleable under Settings → `Saves` above disabled-for-PDF `Preserve Canvas Background`) to save/restore pan & zoom cleanly across slots and `.dcf` `metadata.xml`, and hid the redundant Auto swatch (`0`) in Settings → `Text`.
  - **Scoped `ACTION_SEND` Intent Filters, Hoisted Delete-Font Dialog & Symmetric Theme Ink**: Removed overly broad `*/*` from `ACTION_SEND`/`ACTION_SEND_MULTIPLE` so Screen Canvas no longer appears on unrelated share sheets like videos, hoisted `FreeCanvasDeleteFontConfirmDialog` above `topModalBackdrop` in `FreeCanvasHost`, and tuned `adaptStrokeColorForThemeChange` so dark/light ink inversions remain balanced and reversible across theme switches.
  - **`Align to 8 Axis` Toggle & Adaptive Landscape Support**: Added the nested **`Align to 8 Axis`** switch under `Shape Auto-Correction` across Settings UI and `ShapeCorrector`, redesigned portrait vs landscape top bars across Main Menu, Free Canvas (docked left rail with 2-line `"Free\nCanvas"` empty title + cleared tool pill & PDF scrollbar gap), and Water Canvas (paused unavailability overlay with left close rail + blocking Easter Egg overscroll in landscape + eliminated initial preview/snapshot flash by aligning reserve dimensions).
- **2.0.0-rc2** (`versionCode = 58`):
  - **App-Wide Landscape System Bars & Icon-Only Landscape Topbars**: Hid the status bar across the entire app in horizontal/landscape orientation (`MainActivity`) with transient swipe reveal, converted the landscape `ScrolledTopAppBar` overlay button and Free Canvas `free_canvas_close_button` into compact `48.dp` icon-only `FilledTonalIconButton`s to prevent text overflow, and enabled **`Save Viewpoint Location`** by default (`true`).
  - **Landscape Water Canvas Session Preservation & Settled-Bottom Overscroll Toast**: Preserved active Water Canvas sessions across rotation into landscape (rendering `water_canvas_landscape_overlay` with message + Quit button and automatically resuming interactive Water Canvas when rotated back to portrait), and restricted the landscape Easter Egg blocked toast to appear only after the user has settled at the bottom and then attempts to overscroll upward (`EasterEggOverscroll`).
  - **Flicker-Free Predictive Back & Edge-Stroke Cancellation in Water Canvas**: Kept live `WaterCanvasHost` mounted (`hasActiveWaterSession`) until predictive back or close animations finish (eliminating bottom-button empty circle artifacts, 1-frame flicker, and dash-interval jumps while unloading cleanly post-gesture), and canceled active/recently-committed 40dp edge strokes on back gesture with 100% ink refund (`WaterCanvasRepository.cancelActiveOrRecentEdgeStroke`).
  - **Faster Expand/Collapse Animations, Animated `Align to 8 Axis` & Unsaved Close Confirmation**: Accelerated expand/collapse/width-shrink animations across settings sections, gesture guides, topbar rail padding, and `AutoSizeButtonText`; turned `Align to 8 Axis` into an animated child bordered card (`align_to_eight_axis_card`) with centered text and centered `Switch`; added smooth `AnimatedContent` crossfades on Free Canvas topbar title updates; and added `FreeCanvasCloseUnsavedDialog` prompting **`Save and close`**, **`Discard changes and close`**, or **`Cancel`** when closing Free Canvas with unsaved modifications.
  - **Expanded `ShapeCorrector` (Shapes, Multi-Shape Strokes & Context Snapping)**: Added **`OCTAGON`**, **`PARALLELOGRAM`**, **`TRAPEZOID`**, **`HEART`**, and **`SEMICIRCLE`** detection, continuous multi-shape recognition (splitting 2–3 sequential closed polygons drawn in a single stroke into atomic undoable strokes via `additionalShapes`), and context-aware endpoint/segment snapping onto `existingStrokes` (`snapShapeToExistingContext`).
- **2.0.0-rc3** (`versionCode = 59`):
  - **Reduced Cold Launch & Free Canvas Entry Lag**: Deferred `WaterCanvasRepository` DataStore loading/level generation until `ensureLoaded()` / `awaitInitialLoad()` (triggered only when Easter Egg or Water Canvas is opened), delayed cold-start `FreeCanvasRepository` DataStore parsing and `cacheDir` pruning past Frame 1 with instant `expediteInitialLoad()` when Free Canvas opens, removed root `FreeCanvasUiState` / `WaterCanvasUiState` collection from `MainActivity` and closed `ScreenCanvasScreen`, moved `FreeCanvasRepository.state` collection + dark-theme sync inside `FreeCanvasHost` past the `CLOSED` guard so canvas edits never recompose Main Menu, and throttled hidden-state Water Canvas flow updates on Main Menu.
  - **Authentic Static Water Canvas Snapshot Preview**: Upgraded `renderWaterCanvasSnapshotBitmap` (consumed once per static `waterSnapshotKey` change) to draw the full static `WaterCanvasTopBar` (icon squircle, auto-fitted `"Water Canvas"` title, `"Level X"` / `"Score: Y"`, `Settings` gear, and `ArrowUpward` close circular buttons) alongside the floating `WaterCanvasBottomControls` capsule (`Undo`, `Redo`, and `RestartAlt` vector glyphs inside circular buttons + wide highlighted `Proceed` pill with `PlayArrow` icon and bold label) instead of 4 empty circles.
  - **Flicker-Free Free Canvas Rotation & Sliding Topbar Animation**: Added `android:configChanges="orientation|screenSize|screenLayout|smallestScreenSize|keyboardHidden"` to `MainActivity` in `AndroidManifest.xml` plus saveable open-state preservation in `FreeCanvasHost`, and added a two-stage `FreeCanvasTopBar` rotation transition (`105ms` fast slide-away out of screen -> orientation swap -> `190ms` slide-in from the left edge in landscape or top edge in portrait) eliminating Main Menu flashes and launch-button enlargement replays.
  - **Balanced Overlay Permission Card Side Margins**: Matched Main Menu column horizontal padding to `18.dp` (`18.dp + landscapeRailClearanceDp` on start) and applied `fillMaxWidth()` to `OverlayPermissionCard`'s `AnimatedVisibility` wrapper so the permission card aligns symmetrically with all other Main Menu cards.
  - **Smooth Zero-Jitter Free Canvas Erasing**: Cached immutable `StrokePointBounds` (`DrawingStroke.pointBounds()`) on stroke objects so `StrokeEraseHelper` rejects non-intersecting strokes in O(1) instead of rescanning every stroke point on every touch move; skipped no-op `FreeCanvasRepository._state` updates when erasing across empty canvas space; and decoupled live eraser cursor coordinates into `FreeCanvasRepository.liveEraserCursorCanvasPosition` consumed inside a draw-phase-only `FreeCanvasEraserCursorOverlay` outside `canvasBackdrop` so cursor motion never triggers workspace recomposition or backdrop blur re-recording.
  - **Centered `Align to 8 Axis` Sub-Toggle Box & Minimal Rounded PDF Fallback Icon**: Updated `ShapeAutoCorrectionSection` so enabling `Shape Auto-Correction` slides in a bordered rounded outer container (`align_to_eight_axis_container`) with the `SettingsToggleCard` sub-toggle sliding in horizontally centered inside it, and replaced `img_pdf_save_icon.png` and `res/raw/pdf_icon.png` with a transparent-background minimal rounded document silhouette and rounded `PDF` pill badge (`ContentScale.Fit` in save slot previews).
- **2.0.0-rc4** (`versionCode = 60`):
  - **Pixel-Perfect Water Canvas Transition & Preview Chrome**: Upgraded `renderWaterCanvasSnapshotBitmap` to 1:1 native viewport resolution (`2560px` cap), rendered exact Material `ImageVector` icon geometry (`WaterDrop`, `Settings`, `ArrowUpward`, `Undo`, `Redo`, `RestartAlt`, `PlayArrow`) via `PathParser` traversal, matched `TextMeasurer` typography/spacing, `BorderStroke` stroke insets, `disableBlur` chrome transparency (`POPUP_BLUR_ACTIVE_ALPHA` vs `1f`), and default top/bottom reserves to live `WaterCanvasTopBar` and `WaterCanvasBottomControls` across opening, closing, and predictive back gestures.
  - **Directly Connected Open-Top `Align to 8 Axis` Drawer**: Updated `ShapeAutoCorrectionSection` so expanding `Shape Auto-Correction` squares the parent card's bottom corners (`20.dp -> 0.dp`) and expands a flush `0.dp`-gap nested drawer box underneath (`openTopDrawerBorder`) with continuous left, bottom, and right borders (`20.dp` rounded bottom corners) and no top border.
- **2.0.0** (`versionCode = 61`):
  - **Exact First-Entry Water Canvas Snapshot Level Alignment**: Unified shared typography/chrome measurement (`computeWaterSnapshotChromeLayout` / `computeWaterSnapshotDefaultReservesPx`) across `WaterCanvasHostBody` Frame 0 and `renderWaterCanvasSnapshotBitmap` before `computeWaterWorldTransform`, fixed `WaterCanvasBottomControls` `.onSizeChanged` placement outside `navigationBarsPadding()` / outer padding, and keyed `waterSnapshotKey` on `density.density` and `density.fontScale` so the first-entry preview sits at the exact same vertical coordinates as the live physics level without shifting.
  - **Connected Open-Top `OverlayStatusPill` Status Border (`StudioHeaderCard`)**: Preserved `Show Overlay` (`launch_overlay_button`) as a `CircleShape` pill on `zIndex(1f)` and tucked an always-visible transparent border-only container (`overlay_status_container`, `openTopDrawerBorder` with `20.dp` rounded bottom corners and compact `6.dp` visible vertical padding) halfway underneath it at `zIndex(0f)` via a custom `Layout` so its side border lines touch the pill button's curved outer edges seamlessly above `Free Canvas`.
- **2.0.1** (`versionCode = 62`):
  - **`FreeCanvasCloseUnsavedDialog` Blur & Reversible Unsaved State**: Wired `closeConfirmActive` into `topModalBackdrop` capture and invalidation in `FreeCanvasHost` so `FreeCanvasCloseUnsavedDialog` renders live backdrop blur identically to other popups (respecting `Disable Blur`), and added canonical clean-baseline diffing (`computeHasUnsavedChanges` + dense non-eraser stroke coverage check for Area Eraser) in `FreeCanvasRepository` so erasing everything back to empty or undoing back to the saved baseline clears `hasUnsavedChanges = false`.
  - **PDF Pill Proximity & Centered Landscape Toasts**: Nudged `FreeCanvasPdfScrollbar`'s floating `Page X/N` pill closer beside the scrollbar thumb and removed horizontal left-rail offset / asymmetric cutout padding from `free_canvas_hud_toast` and `free_canvas_exporting_toast` so Free Canvas top banners center symmetrically across the full viewport width in landscape.
  - **Top-Edge Status Bar Reveal Stroke Cancellation**: Tracked system status bar `WindowInsetsCompat.Type.statusBars()` visibility transitions and window focus loss in `FreeCanvasTouchView` + expanded top-edge rollback window (`1200ms`, preserving pre-erase strokes on edge Stroke Eraser gestures) so dragging down from the top edge to reveal the status bar or notification shade cancels/undoes the accidental stroke and suppresses trailing `ACTION_MOVE` recovery until finger up.
  - **`Screen Always-On` Main Menu Toggle**: Added `Screen Always-On` (`screen_always_on`, default `true`) above `Disable Blur` in Main Menu → `App`, controlling `WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON` in `MainActivity`.
  - **Water Canvas `1-in-20` Obstacle Rolls & Difficulty Switch Layout Preservation**: Updated `WaterCanvasLevelGenerator.buildProceduralLayout` to roll zero straight/curved obstacles at `1 in 20` (split `50%` zero obstacles & zero circles total vs `50%` circles-only with `1..3` circles), and updated `rescaleLevelForDifficulty` so switching difficulty in Water Canvas Settings preserves the active level's obstacles, curved obstacles, and circles while rescaling only difficulty targets and ink limit.
  - **Improved Single-Stroke Arrow (`-->`) Recognition**: Updated `ShapeCorrector.fitArrowCandidate` to run on uniform arc-length resampled points ahead of straight-line and closed-loop checks using first-pullback tip localization and wider barb length ratios for both compact stubby arrows and long-shaft compact-head arrows.
- **2.0.2** (`versionCode = 63`):
  - **Landscape Status-Bar Swipe-Down Drawing Prevention**: Added a two-layer defense so pulling down the transient status bar in landscape no longer draws ink on Free Canvas: `FreeCanvasTouchContainer` now buffers initial touches inside the hidden top status-bar bezel (discarding and suppressing downward pull gestures while flushing horizontal strokes and quick taps seamlessly), paired with `MainActivity` `decorView` inset and system UI visibility reveal listeners (`FreeCanvasRepository.onExternalSystemBarReveal`).
  - **Flipped Saves Menu Card vs Action Button & Unsaved Load Prompt**: Replaced the right-side `Load` button on each `FreeCanvasSaveModal` card with a `Save` (`Icons.Rounded.Save`, `free_canvas_save_to_slot_$index`) button for direct active-slot saving or non-active overwrite confirmation, made tapping a save card load that save (`FreeCanvasRepository.saveCurrentCanvasAndLoadSlot`), and added `FreeCanvasLoadUnsavedDialog` (`Save and load` / `Discard changes and load` / `Cancel` with `saveNestedBackdrop` live blur) whenever `hasUnsavedChanges` is true.
- **2.1.0** (`versionCode = 64`):
  - **Free Canvas Touch Mode & 1-Finger Pan / Double-Tap Zoom**: Added a **Touch Mode** toggle icon button (`free_canvas_touch_mode_button`, `Icons.Rounded.TouchApp`) strictly between Text and Eraser in `FreeCanvasToolOverlay`, mapped `THREE_FINGER_HOLD` by default to `GestureAction.TOGGLE_TOUCH_MODE` (toggling off restores the prior drawing tool), and implemented Google Maps-style 1-finger panning + `OverScroller` smooth fling, double-tap in/out zoom, and double-tap-then-vertical-drag continuous focal zoom inside `FreeCanvasTouchView` while keeping 2-finger pinch/pan and multi-finger gestures active.
  - **`Auto-Hide TopBar in Free Canvas` Setting & 5-Second Inactivity Auto-Hide**: Added the **`Auto-Hide TopBar in Free Canvas`** toggle (`auto_hide_topbar_in_free_canvas`, default `true`) in Main Menu → `App`; when enabled, `FreeCanvasTopBar` slides smoothly out after 5 seconds of inactivity (upward in portrait, leftward in landscape, paused while any modal/popover/text editor/stroke is active) and slides back in on any touch, swipe, or interaction across the canvas, overlay pill, top bar, or scrollbars.
  - **Clickable Save/PDF Title → `FreeCanvasSaveInfoModal` & Bookmarks (`bookmarks.xml`)**: Made `FreeCanvasTopBar`'s title interactive (`free_canvas_topbar_save_info_button`) whenever an active save name or PDF View PDF filename is displayed (staying non-clickable on empty `"Free Canvas"` / `"Free\nCanvas"`), opening `FreeCanvasSaveInfoModal` with four bordered sections: **`Save`** (large rounded-square live preview, title + rename pencil button in normal mode, `Canvas`/`PDF` badge or PDF storage path in PDF View mode), **`Export`** (`Export as Image`, `Export as PDF` for non-PDF canvases, and `Export as File` `.dcf`), **`Page`** (editable `Page Number` field + `/ [totalPages]` instant jump, Bookmark toggle, and clickable/long-pressable `Bookmarks` list), and **`Danger Zone`** (`Delete` button with confirmation dialog, hidden in PDF View mode). Added per-slot + transient PDF View `FreeCanvasBookmark` state and `.dcf` `bookmarks.xml` archive persistence.
  - **80% / 20% Unsaved-Changes Back & Close Choreography**: Synchronized Predictive Back, Simple `BackHandler`, and the TopBar Close button so closing Free Canvas with unsaved modifications runs the Free Canvas morph-shrink & chrome exit from `0% → 80%` and slides up `FreeCanvasCloseUnsavedDialog` (`Save and close`, `Discard changes and close`, `Cancel`) over live backdrop blur from `80% → 100%`, smoothly reversing back to fullscreen on `Cancel`/scrim/dismiss and sliding out cleanly without replay flicker on Save or Discard.
  - **External PDF Choice Prompt & Read-Only PDF View Mode**: Opening or sharing an external PDF now displays `ExternalPdfChoiceModal` (**`"What do you want to do with this PDF?"`** → **`View the PDF`** vs **`Edit the PDF`**). **`View the PDF`** opens read-only temporary `pdf_view_cache` mode supporting 1-finger pan/fling, 2-finger pinch/pan, and double-tap/drag zoom (without tool overlay, eraser cursor, 3/4-finger gestures, or save-slot mutation), shows the PDF filename in the TopBar (clickable for PDF info/export/bookmarks), replaces Save + Settings with a single **`Import`** button (`importCurrentPdfViewToEditableSlot`), and clears `pdf_view_cache` + closes the app (`finish()`) on Close or Back.
  - **Flash-Free Direct Shortcut Launch (`ACTION_OPEN_FREE_CANVAS_SHORTCUT`)**: Synced initial dark/light `uiMode` detection, `expediteInitialLoad()`, initial `freeCanvasVisible` / `freeCanvasOpenDirectToken` state in `ScreenCanvasScreen`, and `FreeCanvasLaunchPhase.OPEN` in `FreeCanvasHost` so launching Free Canvas via the Android launcher shortcut opens directly on Frame 0 with zero Main Menu flash, zero background color flash, and zero button enlargement morph, while closing still exits smoothly back to Main Menu.
  - **Material 3 Expressive Bouncy Expandable Boxes**: Added unified M3 Expressive spatial spring physics (`ExpressiveExpandSizeSpring`, `ExpressiveExpandOffsetSpring`, and `ExpressiveChevronSpring` in `SettingsSections.kt`) across all expandable boxes and drawers in Main Menu, Free Canvas Settings, and Water Canvas Settings (`SettingsGroupBox`, `OverlayDirectionSection`, `ShapeAutoCorrectionSection`, `AutoSaveSection`, `PageDecorationSection`, `ToggleEasterEggSection`, `OverlayGestureGuideCard`, `OverlayPermissionCard`, and `PaletteCustomizer`) so surrounding sections bounce organically during expansion.
  - **`Auto-Save Manual Saves Only` Sub-Toggle**: Added **`Auto-Save Manual Saves Only`** (`AUTO_SAVE_MANUAL_SAVES_ONLY`, disabled by default) inside the flush open-top connected drawer directly below **`Auto Save`** in Free Canvas Settings → `Saves`; when enabled, Auto Save skips initial/auto-created blank canvases (`Save 1` bootstrap and `+` new blank canvases) and runs only for slots that were manually saved, explicitly loaded (`loadFromSlot`), or imported (`.dcf`, `.pdf`, or imported out of temporary PDF View mode).
- **2.1.1** (`versionCode = 65`):
  - **Filtered `Auto-Hide TopBar in Free Canvas` Activity Wakeups**: Updated `FreeCanvasTouchView` and `FreeCanvasHost` so drawing, erasing, highlighting, placing/editing/styling text, and clicking those tool buttons/popovers do not wake an auto-hidden TopBar or block auto-hide, while entering/using **Touch Mode**, 1F/2F pan/zoom/fling, PDF scrollbar dragging, and direct TopBar interactions reliably reveal the TopBar and reset the 5-second inactivity timer.
  - **70% / 30% Predictive Back vs Full 100% Single-Back Collapse & Immediate Unsaved Popup Blur**: Switched predictive back with unsaved changes to a **`70%` / `30%`** choreography (`0%–70%` workspace shrink, `70%–100%` unsaved dialog slide-in), restricted that choreography exclusively to dragged predictive back gestures so single back taps/clicks run the full **100%** Free Canvas button collapse first before presenting `FreeCanvasCloseUnsavedDialog` separately, slowed Cancel restore transitions (`420ms` predictive / `360ms` standalone), and fixed initial `screenBackdrop` / `FreeCanvasCloseUnsavedDialog` layer invalidation so backdrop blur renders immediately when `Disable Blur` is `false` without dragging the popup.
  - **Bouncy Expressive Expandable Box Collapse**: Added non-clamping `ExpressiveCollapseBounceEasing` and coordinated `340ms–360ms` corner/content collapse specs across `SettingsSections`, `FreeCanvasSettingsModal`, `MainMenuSections`, `MainMenuSettingsAndGuides`, `PaletteCustomizer`, and `OverlayGesturePopups` so closing expandable groups and sub-drawers bounces cleanly just like expanding them.
  - **Tactile Rounded-Rectangle Save Title Click Feedback**: Updated `FreeCanvasTopBar`'s clickable save/PDF title in both portrait and landscape to play a tactile squeeze bounce plus a `100ms` fading `secondaryContainer` highlight flash clipped to `RoundedCornerShape(14.dp)` matching `VersionLabelPillButton`.

