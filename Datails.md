# Screen Canvas (`Datails.md`)

Comprehensive technical reference, architecture guide, module/function catalog, data schemas, signing certificate details, and release workflow for **Screen Canvas**. Kept in the repository root and updated alongside every release.

---

## 1. Project Identity & Runtime Summary

| Property | Value |
| :--- | :--- |
| **App Name** | `Screen Canvas` |
| **Version Name** | `2.0.0-beta10` |
| **Version Code** | `38` |
| **Application ID** | `com.aistudio.screencanvas.kmpqzx` |
| **Package / Namespace** | `com.example` |
| **Min / Target / Compile SDK** | `24` / `36` / `36` (`minorApiLevel = 1`) |
| **Build Toolchain** | AGP `9.1.1`, Kotlin `2.4.21`, Jetpack Compose BOM `2024.09.00`, Material 3, KSP `2.3.5` |
| **Artifact Output** | `/apk/Screen-Canvas-v2.0.0-beta10.apk` (previous APKs replaced on each release) |

### High-Level Architecture

Screen Canvas operates two isolated drawing environments sharing the same rendering primitives (`DrawingStroke`, `ShapeCorrector`, `StrokeEraseHelper`, `drawStrokeList`, Material 3 glassmorphic UI components):

1. **System-Wide Floating Overlay (`com.example.overlay`)**:
   - Runs inside `OverlayDrawingService` via `WindowManager` (`TYPE_APPLICATION_OVERLAY`), using `OverlayLifecycleOwner` to host a `ComposeView` tree.
   - Supports live screen annotation over other apps, pass-through **Touch Mode** (making the canvas window `FLAG_NOT_TOUCHABLE` while keeping the floating pill interactive), a Quick Settings `TileService` (`ScreenCanvasTileService`), and `QuickTileLaunchActivity` / launcher shortcut (`ACTION_LAUNCH_OVERLAY_SHORTCUT`).
   - Backed by `DrawingRepository` (`screen_canvas_prefs` DataStore).

2. **Free Canvas Infinite-Paper Workspace (`com.example.freecanvas`)**:
   - Full-screen in-app drawing studio launched inside `MainActivity` / `ScreenCanvasScreen` (or via launcher shortcut `ACTION_OPEN_FREE_CANVAS_SHORTCUT` or incoming `.dcf` share/open intent).
   - Fixed **8000 × 8000** world coordinate space with **0.25x – 20.0x** two-finger pinch zoom and pan, paper presets & custom background colors, ruled/grid page decorations, persistent save slots (`n + 1` grid), rich transformable text boxes with bundled fonts and trash-drop deletion, PNG image export, and versioned `.dcf` (Drawing Canvas File) export/import/share.
   - Backed by `FreeCanvasRepository` (`free_canvas_prefs` DataStore).

---

## 2. Release & Update Workflow Protocol

For **every future version/update**, follow this mandatory release pipeline:

1. **Code & Docs**:
   - Implement code changes and keep tests updated in `app/src/test/java/com/example/`.
   - Increment `versionCode` and update `versionName` in `app/build.gradle.kts`.
   - Update **`/Datails.md`** to document any new/changed classes, functions, preferences, DCF fields, permissions, or changelog notes.
2. **Test & Verify Build**:
   - Run JVM & Robolectric test suite: `gradle :app:testDebugUnitTest`
   - Build APK: `gradle :app:assembleDebug` (or release build when upload keystore env vars are supplied)
   - Verify applet compilation via `compile_applet`.
3. **Package & Replace APK in `/apk/`**:
   - Remove older APK files in `/apk/`.
   - Copy the newly compiled APK into `/apk/Screen-Canvas-v<versionName>.apk` (for example `/apk/Screen-Canvas-v2.0.0-beta10.apk`).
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

### Active Workspace Signing Certificate (`2.0.0-beta10`)
Verified directly from `debug.keystore` and `apk/Screen-Canvas-v2.0.0-beta10.apk`:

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

### Why Beta 5 Had a Different Signature
- Beta 5 was compiled in an earlier ephemeral container environment with a different auto-generated `debug.keystore` that was overwritten when snapshots/environments rotated (`Nov 29 2026` keystore in this workspace).
- An `.apk` only contains the **public** X.509 certificate, never the private key; Beta 5's private key is not present in the workspace, so Beta 9 cannot be re-signed with Beta 5's old key.
- Because `applicationId` remains `com.aistudio.screencanvas.kmpqzx` and `debug.keystore` / `debug.keystore.base64` are preserved in this workspace, uninstalling Beta 5 once allows installing Beta 9+ and **all subsequent versions built from this project (including Beta 10) update in-place** using this same certificate.

---

## 4. Manifest, Permissions, Intents & Providers

### Permissions (`app/src/main/AndroidManifest.xml`)
- `android.permission.SYSTEM_ALERT_WINDOW`: Required for `OverlayDrawingService` to draw full-screen annotations and the floating tool pill over other applications.
- `android.permission.VIBRATE`: Used by `vibrateWithFallback()` when haptic clicks/long-presses fall back to `Vibrator` / `VibratorManager`.

### Components & Intent Filters
1. **`ScreenCanvasApplication`** (`android:name=".ScreenCanvasApplication"`): Minimal `Application` subclass for fast cold launch (singleton repositories initialize lazily on demand).
2. **`MainActivity`** (`android:launchMode="singleTop"`, `exported="true"`):
   - Standard `MAIN` / `LAUNCHER` entry point.
   - `android.service.quicksettings.action.QS_TILE_PREFERENCES`: Long-pressing the Quick Settings tile opens Settings/Main UI.
   - Custom action `com.example.ACTION_OPEN_FREE_CANVAS_SHORTCUT`: Launches directly into Free Canvas (`shortcuts.xml` id `open_free_canvas`).
   - `.dcf` File Open / View / Share handling:
     - `ACTION_VIEW` for `file` and `content` URIs (`mimeType="*/*"`, `application/octet-stream`, `application/vnd.screencanvas.dcf`, or `pathPattern=".*\\.dcf"` / `".*\\..*\\.dcf"`).
     - `ACTION_SEND` and `ACTION_SEND_MULTIPLE` for `application/vnd.screencanvas.dcf` and `application/octet-stream`.
3. **`QuickTileLaunchActivity`** (`exported="true"`, `launchMode="singleInstance"`, `excludeFromRecents="true"`, `noHistory="true"`, `Theme.Translucent.NoTitleBar`):
   - Triggered by the `launch_overlay` launcher shortcut (`com.example.ACTION_LAUNCH_OVERLAY_SHORTCUT`).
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

#### `app/src/main/java/com/example/ScreenCanvasApplication.kt`
- `ScreenCanvasApplication : Application()`: Thin entry class keeping startup lightweight.

#### `app/src/main/java/com/example/MainActivity.kt`
- `MainActivity : ComponentActivity()`:
  - `onCreate(savedInstanceState)`: Enables edge-to-edge (`enableEdgeToEdge()`), wires `MainViewModel`, requests `OverlayDrawingService.ACTION_START` on overlay permission grant, consumes incoming shortcut/`.dcf` intents, and schedules a `1200ms` post-launch background coroutine (`Dispatchers.Default`) to pre-warm `GestureTrigger.entries` and `ShapeCorrector.refine(...)` classloading.
  - `onNewIntent(intent)`: Handles `singleTop` re-entry from shortcuts or external `.dcf` intents.
  - `consumeIncomingIntent(intent)`: Dispatches `ACTION_OPEN_FREE_CANVAS_SHORTCUT` (stops overlay service if active, opens Free Canvas directly without morph delay via `openFreeCanvasDirectlyToken`) or delegates `.dcf` URIs.
  - `handleIncomingDcfUris(uris)`: Reads URIs on `Dispatchers.IO` via `readAndDecodeDcfUri`, filters out non-`.dcf` `SEND` payloads unless `.dcf` JSON decodes cleanly, calls `freeCanvasRepository.importSaveSlots(payloads, openFirst = true)` (creating a new slot and opening it), displays a HUD toast, stops any running overlay, and navigates straight to Free Canvas.
  - `extractIncomingDcfUris(intent)`: Extracts `URI`s from `intent.data`, `EXTRA_STREAM` (single or `ArrayList`), and `ClipData`.

#### `app/src/main/java/com/example/ui/MainViewModel.kt`
- `MainViewModel(application)`: Holds `DrawingRepository.getInstance(application)` and `FreeCanvasRepository.getInstance(application)`. Exposes `uiState: StateFlow<DrawingUiState>` and `freeCanvasState: StateFlow<FreeCanvasUiState>` plus pass-through mutators (`updateSystemDarkTheme`, `setDisableBlur`, `selectBrushColor`, `setAppBrushThickness`, `setAppHighlightThickness`, `setAppHighlightOpacity`, `setAppEraserThickness`, `setStrokeEraserEnabled`, `setShapeAutoCorrectionEnabled`, `setOverlayDirection`, `setHorizontalLeftToRight`, `setOverlaySize`, `setOverlayTransparency`, `setGestureBindings`, `setBrushPaletteColor`, `resetBrushPaletteColor`, `setHighlightPaletteColor`, `resetHighlightPaletteColor`, `resetAllSettings`, etc.).

---

### 5.2 Core Drawing Engine (`com.example.drawing`)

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
  - `GestureDefaults.defaultBindings`: `2F_PINCH_OUT -> SELECT_BRUSH`, `2F_PINCH_IN -> SELECT_ERASER`, `3F_SWIPE_DOWN -> UNDO`, `3F_SWIPE_UP -> REDO`, `3F_TAP -> TOGGLE_OVERLAY_COLLAPSE`, rest `NONE`.
- **Palettes & Stroke Data**:
  - `CanvasPalette` (10 default swatches), `CanvasHighlightPalette` (4 fluorescent swatches).
  - `DrawingStroke(id, points, color, strokeWidthPx, tool, useSharpSegments, highlightGroupId, zOrder)`: Core immutable vector stroke (with chronological `zOrder` used for Free Canvas stroke-vs-text layering). Helper properties `isHighlighter`, `isEraser`, `effectiveAlpha`.
  - `ShapeCorrectionSparkle` & `DrawingUiState`: State model for the system overlay.

#### `DrawingRepository.kt`
- Singleton repository backed by `screen_canvas_prefs` DataStore (`Context.drawingDataStore`).
- `awaitInitialLoad()`: Suspends until initial DataStore read completes.
- **Thickness / Palette / Option Setters**:
  - `selectTool`, `selectColor`, `selectHighlightColor`
  - `setAppBrushThickness` / `setOverlayBrushThickness` (range `1f..50f`; overlay-only edits don't overwrite persisted `savedBrushThicknessPx`)
  - `setAppHighlightThickness` / `setOverlayHighlightThickness` (`5f..70f`), `setAppHighlightOpacity` (`10..100%`)
  - `setAppEraserThickness` (`5f..120f`)
  - `setPaletteColor` / `resetPaletteColor`, `setHighlightPaletteColor` / `resetHighlightPaletteColor`
  - `setOverlayDirection`, `setHorizontalLeftToRight`, `setOverlaySize`, `setOverlayTransparency`, `setStrokeEraserEnabled`, `setShapeAutoCorrectionEnabled`, `setDisableBlur`, `setGestureBindings`, `resetAllSettings`.
- **Stroke Lifecycle**:
  - `startStroke(point)`: Starts either stroke eraser tracking (`StrokeEraseHelper`), area eraser (`DrawingTool.ERASER` mask stroke), or brush/highlighter stroke (contiguous highlighter strokes within a gesture can share `highlightGroupId`).
  - `appendPoints(newPoints)`: Filters sub-threshold jitter (< 2px squared), applies stroke eraser on segment transitions or appends to `activeStroke`.
  - `refineActiveStroke()`: Calls `ShapeCorrector.refine(active.points)` when `shapeAutoCorrectionEnabled` is true and replaces `activeStroke.points` + triggers `ShapeCorrectionSparkle`.
  - `finishStroke()` / `cancelActiveStroke()`: Commits to `undoHistory` (clearing `redoHistory`) or rolls back pre-erase snapshot on `ACTION_CANCEL` / multi-touch escalation.
  - `undo()`, `redo()`, `clearCanvas()`, `resetOverlaySession()`, `setOverlayActive(active)`.
  - `toggleTouchMode()`, `onThreeFingerGesture(isSwipeUp)`, `onPinchSelectTool(selectBrush)`, `executeGestureAction(...)`.

#### `ShapeCorrector.kt`
Pure-geometry single-stroke shape recognition triggered after holding still (`SHAPE_CORRECTION_HOLD_MS`).
- `RefinedShapeKind`: `LINE`, `CIRCLE`, `ELLIPSE`, `TRIANGLE`, `RECTANGLE`, `CURVE`.
- `refine(rawPoints)`:
  1. Filters short (< 4 points or small total length) strokes and computes bounding box, diagonal, path length, endpoint distance, and closure check (`tryBuildClosedLoop`).
  2. **Closed loop (`tryRecognizeClosedShape`)**:
     - Fits circle via **Kåsa algebraic circle fit** (`fitCircleKasa`); evaluates radial RMS error & angular coverage to emit a 96-segment circle (`CIRCLE`).
     - Computes 2D PCA principal axes (`computePcaAxes`) and tests **Ellipse** fit (`fitEllipseFromPca`).
     - Detects corners (`detectPolygonCorners`) for **Triangle** (`fitTriangle` — maximizes vertex area, snaps near-equilateral triangles) or **Rectangle / Square** (`fitRectangleOrSquare` — axis-aligned or PCA-rotated median edge bands with square snapping when aspect ratio is close to 1:1).
  3. **Open stroke**:
     - **Straight Line** (`isStraightLine` + `snapLine45Degrees`): Snaps endpoints to the nearest 45° axis (8 compass directions) when within angular threshold.
     - **Sharp V-Corner** (`tryBuildSingleSharpCorner`): 3-point polygonal elbow when two straight segments meet sharply.
     - **Smooth Conic / Arc** (`tryBuildConicCurve` / `smoothOpenCurve`): Fits rational quadratic Bézier conic or falls back to a 7-pass pinned Chaikin/Laplacian curve smoothing pass.

#### `StrokeEraseHelper.kt`
- `eraseTouchedStrokes(strokes, segStart, segEnd, eraserRadius)`: Filters out any non-eraser stroke whose expanded AABB + segment-to-segment distance intersects the eraser capsule `(segStart..segEnd, eraserRadius + strokeWidth/2)`.
- `strokeIntersectsEraserCapsule`: Evaluates exact minimum squared distance between two 2D line segments (`segmentToSegmentDistanceSq`).

---

### 5.3 Floating System Overlay (`com.example.overlay`)

#### `MultiTouchGestureTracker.kt`
State machine recognizing 2-, 3-, and 4-finger chords without leaking partial strokes:
- Constants: `HOLD_DURATION_MS = 750L`, `MULTI_TAP_TIMEOUT_MS = 280L`, `SHAPE_CORRECTION_HOLD_MS` (shared with touch views).
- Tracks `maxPointerCount`, initial finger positions, hold timer runnable, and tap chain counter (`tapCount = 1..3`, supporting tap-hold combos `DOUBLE_TAP_HOLD` / `TRIPLE_TAP_HOLD`).
- Disambiguates swipes (exceeding swipe distance threshold along dominant axis), pinches (`detectPinch` enabled in overlay when configured, disabled in Free Canvas so 2F pan/zoom never triggers pinch gestures), taps (emitted synchronously on finger lift or delayed if double/triple tap bindings exist), and holds (emitted asynchronously via `onAsyncAction`).

#### `OverlayDrawingService.kt`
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

### 5.4 Free Canvas Studio (`com.example.freecanvas`)

#### `FreeCanvasModels.kt`
- Constants: `FREE_CANVAS_WORLD_WIDTH = 8000f`, `FREE_CANVAS_WORLD_HEIGHT = 8000f`, `FREE_CANVAS_MIN_ZOOM = 0.25f`, `FREE_CANVAS_MAX_ZOOM = 20.0f`, `DEFAULT_EXPORT_LOCATION_DISPLAY = "Downloads/ScreenCanvas"`.
- `FreeCanvasPageDecoration`: `BLANK`, `CLOSE_LINES`, `NORMAL_LINES`, `FAR_LINES`, `SMALL_GRID`, `BIG_GRID`.
- `FreeCanvasHistorySnapshot(strokes, textItems)`: Unified undo/redo snapshot capturing both vector strokes and rich text boxes.
- `FreeCanvasDeletingText(animId, item, targetWorldPos)`: Ephemeral scale-down + fade-out delete animation state when dropping a text box onto the trash circle.
- `FreeCanvasSaveSlot`: Holds `id`, `name`, `strokes`, `textItems`, `lightBackgroundColor`, `darkBackgroundColor`, `activeBackgroundOverride`, `pageDecoration`, `hasSavedBackground`, `updatedAtMs`, and `schemaMetadataJson` (preserving future multi-page/PDF fields).
- `FreeCanvasBackgroundPresets`: 8 curated paper swatches (`Almost White`, `Light Blue`, `Light Green`, `Light Purple`, `Cream`, `Gray`, `Dark Gray`, `Black`) + `isLightColor()`.
- `FreeCanvasGestureDefaults`: Excludes 2-finger gestures (reserved for pan/zoom and text box pinch/rotate) and excludes `TOGGLE_TOUCH_MODE`.
- `FreeCanvasUiState`:
  - `relativeBrushScaling`, `relativeHighlightScaling`, `relativeEraserScaling`: All default to **`true`** (`ON`) in Free Canvas so visual ink thickness remains consistent across zoom levels.
  - `textPaletteColors: List<Color?>`: Customizable 5-slot text color palette (`defaultPaletteColors`, where index `0` is `null` = Auto Contrast).
  - `viewToCanvas(Offset)`: Inverse transforms viewport `(view - panOffset) / zoom` into `[0..8000]` world space.
  - `effectiveToolWorldThicknessPx(tool)`: Divides thickness by `zoom` when `isRelativeScalingEnabled(tool)` is enabled (keeping visual stroke width constant on screen across zoom levels).
  - `hasAnyDrawing`: True if strokes, active stroke, or any non-empty/active text item exists.
- `adaptStrokeColorForThemeChange(color, fromDark, toDark)`: HSL lightness inversion preserving hue/saturation so black ink drawn on white paper automatically adapts to bright ink on dark paper (and vice versa) on system theme change.
- `clampFreeCanvasPan(...)`: Keeps at least 25% of viewport width/height (up to `220px`) inside the 8000×8000 canvas.

#### `FreeCanvasRepository.kt`
Singleton repository backed by `free_canvas_prefs` DataStore (`Context.freeCanvasDataStore`).
- **Session, Chronological Z-Order & Navigation**:
  - `nextZOrder` / `allocateNextZOrderLocked` / `syncNextZOrderFromContent`: Assigns strictly increasing `zOrder` timestamps/indices across `DrawingStroke` and `FreeCanvasTextItem` so brush/highlighter strokes drawn after a placed text item render **over** that text while earlier strokes stay underneath.
  - `updateViewportSize(IntSize)`: Centers camera at `(4000, 4000)` on initial layout and shifts pan smoothly on resize/rotation.
  - `applyTwoFingerTransform(panDelta, zoomFactor, focalViewPoint)`: Updates pan and zoom around focal centroid (`0.25x..20.0x`).
  - `resetCanvasSession()`: Resets transient canvas state when explicitly requested (note: closing Free Canvas does **not** wipe strokes/text—only runs `commitOrClearTextFocus()`, `cancelOrRollbackRecentEdgeStroke()`, and `clearHudMessage()` so drawings stay intact across close/reopen without replaying old HUD toasts).
  - `cancelOrRollbackRecentEdgeStroke(nowMs)`: Removes an accidental edge stroke started within 48dp of left/right screen edge within 750ms of predictive back gesture start so Android's back swipe never leaves stray marks along screen borders.
- **Text Box Operations & Per-Item Options**:
  - `placeNewTextAtViewportCenter()`: Creates a new `FreeCanvasTextItem` at the current viewport center in `editingTextId` mode with placeholder `"Type Anything"` and the next chronological `zOrder`.
  - `selectText(id)` / `startEditingText(id)` / `updateEditingText(id, newText)` / `commitOrClearTextFocus()` (auto-discards blank edited boxes, pushes unified undo snapshot if modified).
  - `beginSingleFingerTextDrag(textId, pointerView)` / `dragSelectedTextByViewDelta(...)` / `beginSelectedTextTransform()` / `transformSelectedText(panDeltaView, scaleFactor, rotationDeltaDeg, pointerView, markDragging)` / `endSelectedTextTransform(allowTrashDelete)` / `cancelSelectedTextDrag()` / `clearDeletingText(animId)`.
  - `updateTextTrashBounds` / `updateDefaultTextTrashBounds` / `computeIsTextOverTrash`: Evaluates overlap between the dragged text center/rotated bounding box and the bottom-center circular trash target (`1.48x` generous hit radius).
  - Default tool mutators: `setTextFontSize`, `setTextColorIndex`, `setDefaultTextFont`, `setTextPaletteColor`, `resetTextPaletteColor` (`KEY_TEXT_PALETTE_COLORS`).
  - **Isolated Per-Item Placed Text Mutators**: `beginPlacedTextSliderEdit`, `updatePlacedTextFontSize`, `commitPlacedTextSliderEdit`, `updatePlacedTextFont`, `updatePlacedTextPaletteColor`, `updatePlacedTextCustomColor`, `deletePlacedTextItem` — mutate only the targeted placed text item (without changing global defaults or sibling items) and record unified undo/redo snapshots.
- **Save Slots, DCF Import & Settings**:
  - `saveToSlot(slotIndex, customName)` / `loadFromSlot(slotIndex)` / `deleteSaveSlot(slotIndex)` / `renameSaveSlot(slotIndex, newName)`.
  - `importSaveSlots(payloads, openFirst)`: Resolves naming collisions cleanly (`rawName` if unused, else `Slot N`), remaps stroke & text IDs, normalizes legacy `zOrder` values, persists slots JSON, and loads slot 0 only when `openFirst = true` (external `SEND`/`VIEW` intents pass `true`; in-app batch `Import Canvas` passes `false`).
  - `setExportLocation(treeUri, displayPath)`, `setPreserveCanvasBackground(enabled)`, `showHudMessage(msg)`, `clearHudMessage(expectedTimestamp)`, `resetAllSettings()` (preserves `saveSlots` and `lastThemeIsDark` while resetting all tool/UI preferences, including `textPaletteColors` and `relative*Scaling = true`).

#### `FreeCanvasText.kt`
- `FreeCanvasFontOption` (7 options):
  - `SYSTEM_FONT` (`FontFamily.Default`), `COMIC_SANS` (`R.font.comic_neue`), `VERDANA` (`R.font.pt_sans`), `MONTSERRAT` (`R.font.montserrat`), `PLAYFAIR_DISPLAY` (`R.font.playfair_display`), `ROBOTO_MONO` (`R.font.roboto_mono`), `PACIFICO` (`R.font.pacifico`).
  - Also bundled in `res/font/`: `outfit.ttf`, `plus_jakarta_sans.ttf` (used by app typography `Type.kt`).
- `FreeCanvasTextPalette`: `MIN_FONT_SIZE_WORLD = 16f`, `MAX_FONT_SIZE_WORLD = 120f`, `DEFAULT_FONT_SIZE_WORLD = 44f`, pinch range `10f..450f`, `defaultPaletteColors` (index `0` = Auto Contrast `#14111D`/`#FFFFFF`, plus 4 customizable slots defaulting to Red `#E53935`, Blue `#1E88E5`, Green `#2E7D32`, Purple `#8E24AA`).
- `FreeCanvasTextItem`: Immutable text box record with `id`, `text`, `centerX`, `centerY`, `fontSizeWorld`, `colorIndex`, `customColorArgb`, `rotationDegrees`, `fontOption`, and `zOrder`.
- `snapTextRotationFourAxes(rawDegrees, thresholdDeg = 8f)`: Snaps rotation to `0°`, `90°`, `180°`, `270°` within `±8°`.
- `measureTextItemWorldBox`, `computeTextItemsWorldBounds`, `hitTestTextItemsWorld` (sorts highest `zOrder` first), `isPointNearSelectedTextWorld`: World-space rotated AABB measurement and hit testing using `StaticLayout`.
- `drawSingleFreeCanvasTextItemOnAndroidCanvas` / `drawFreeCanvasTextItemsOnAndroidCanvas`: Renders crisp rotated `StaticLayout` text onto either Compose's `nativeCanvas` (`drawInterleavedFreeCanvasContent` + `FreeCanvasPreviewTextOverlay`) or offscreen export `Bitmap`, resolving each item's color against customizable `textPaletteColors` or `customColorArgb`.
- `FreeCanvasTextLayer`: Supports `renderCommittedText: Boolean` (`false` inside `FreeCanvasWorkspace` because `FreeCanvasStrokesCanvas` renders committed text interleaved with strokes by `zOrder`), animated dashed selection box around `selectedTextId`, scale-down+fade-out `deletingText` animation (`200ms` toward trash icon), and the live rotated/scaled `BasicTextField` editor with `"Type Anything"` placeholder and auto-opened software keyboard.

#### `FreeCanvasTouchView.kt`
- `FreeCanvasTouchSurface` + `FreeCanvasTouchContainer : FrameLayout`:
  - Separates raw pointer dispatch outside Jetpack Compose `captureBackdrop` layers so backdrop blur never drops `MotionEvent` streams.
  - **1-finger priority**:
    1. Multi-touch tracker check (3F/4F gestures cancel active stroke/text drag cleanly).
    2. If `ACTION_DOWN` hits a `FreeCanvasTextItem`: suppresses drawing; schedules a standard long-press timer (`ViewConfiguration.getLongPressTimeout()`) triggering `onLongPressTextItem(item.id)` (canceled on move past touch slop, multi-touch, or finger lift, and consuming `ACTION_UP` once triggered); drag past touch slop starts 1-finger move + shows trash drop circle; tap selects (`selectText`); double-tap opens keyboard (`startEditingText`).
    3. If `ACTION_DOWN` hits empty space while text was selected/edited: commits/clears text focus without leaving an accidental dot.
    4. Otherwise starts a stroke (`startStrokeAtViewPoint`) and schedules `holdRefineRunnable` (`SHAPE_CORRECTION_HOLD_MS`) for shape auto-correction.
    5. Marks strokes starting within `48dp` of left/right viewport edge (`markActiveStrokeStartedFromEdge`) so predictive back cancellation cleanly rolls them back.
  - **2-finger priority**:
    1. If engaged near `selectedTextId` (`shouldEngageSelectedText`)—including seamless transition from a 1F text drag—transforms the text box (drag + pinch resize + 2F twist rotation with 90° snapping).
    2. Otherwise drives silent infinite-canvas pan & pinch-zoom (`applyTwoFingerTransform`).

#### `FreeCanvasHost.kt`
- `FreeCanvasHost` & `FreeCanvasWorkspace`:
  - Shared-element container morph animation (`computeFreeCanvasMorphVisualState`, `MORPHING_OPEN` / `MORPHING_CLOSED`) plus Android `PredictiveBackHandler` (and `BackHandler` fallback) reverse-morphing back to the `Free Canvas` card bounds.
  - Hosts multi-tier `BackdropCaptureState` stack (`canvasBackdrop`, `settingsBackdrop`, `topModalBackdrop`) so floating bars, settings, `FreeCanvasPlacedTextModal`, save modal, share popup, color picker, and gesture configurator blur layers beneath them cleanly unless `disableBlur` is set.
  - Renders `FreeCanvasStrokesCanvas` (with interleaved strokes + committed text items sorted by `zOrder`), `FreeCanvasTextLayer(renderCommittedText = false)`, sparkle/gesture-feedback animations, `FreeCanvasScrollbars`, `FreeCanvasToolOverlay`, `FreeCanvasTopBar`, floating `DeleteOutline` trash drop circle (wrapped in `Modifier.testTag("free_canvas_text_trash_container").padding(16.dp)` inside `AnimatedVisibility` so `1.18x` hover scale-up never clips against container bounds), `FreeCanvasPlacedTextModal` (opened via `onLongPressTextItem` -> `editingPlacedTextId`), and HUD banner toast.

#### `FreeCanvasTextOptionsModal.kt`
- `fontOptionDisplayLabel`: Shared string resolver for all 7 `FreeCanvasFontOption` entries.
- `FreeCanvasFontDropdown`: Material 3 `DropdownMenu` triggered by a styled selector row showing the active font name in its own typeface (`composeFontFamily()`), with each `DropdownMenuItem` styled in its corresponding font. Shared between `FreeCanvasSettingsModal` and `FreeCanvasPlacedTextModal`.
- `FreeCanvasPlacedTextModal`: Slide-up blurred bottom sheet triggered by holding (long-pressing) a placed text item; edits **only** that item via:
  - World-space font size slider (`onFontSizeSliderStart`/`onFontSizeChange`/`onFontSizeSliderEnd`),
  - Font family dropdown (`FreeCanvasFontDropdown`),
  - Color selector strip: the 5 customizable text palette circles + a sweep-gradient **Custom** color swatch opening `AnimatedColorPickerModal` (`PaletteEditTarget.PlacedTextCustom`),
  - Full-width tonal **Delete** button (`onDeleteText`).

#### `FreeCanvasToolOverlay.kt`
- Adaptive docked pill toolbar (`Vertical` right edge or `Horizontal` top below top bar, configurable `Small`/`Medium`/`Big` size & `Opaque`/`Semi-Transparent`/`Transparent` opacity) with swipe-to-collapse handle, `Brush`, `Highlight`, `Text (T)`, `Eraser`, `Undo`, `Redo`, and inline popovers (`FloatingBrushSettingsMenu`, `FloatingHighlightSettingsMenu`, `FloatingTextSettingsMenu`, `FloatingClearConfirmMenu`, plus `OverlayGesture*` quick popups).

#### `FreeCanvasSettingsModal.kt`
- Bottom-sheet / card modal with 8 collapsible M3 groups:
  1. **Canvas**: `CanvasBackgroundSection` (8 presets + Custom swatch picker) & `PageDecorationSection` (6 visual pattern tiles).
  2. **Overlay**: Direction, Horizontal LTR switch, Size, Transparency.
  3. **Brush**: Size slider, Palette circles, Relative Size Scaling toggle (default ON).
  4. **Highlighter**: Size slider, Opacity slider, Palette circles, Relative Size Scaling toggle (default ON).
  5. **Text**: `TextSizeSettingsSection` (`16..120`), `TextPaletteSection` (5 customizable palette circles opening `AnimatedColorPickerModal`, matching Brush & Highlighter palette UI), `TextDefaultFontSection` (collapsible `FreeCanvasFontDropdown`).
  6. **Eraser**: Size slider, Stroke Eraser toggle, Relative Size Scaling toggle (default ON).
  7. **Saves**: `SaveExportLocationSection` (SAF folder picker via `OpenDocumentTree` + Reset to `Downloads/ScreenCanvas`) & `PreserveCanvasBackgroundSection` toggle.
  8. **Tools**: `GesturesSection` (3F/4F configurator) & `ShapeAutoCorrectionSection` toggle.
- Note: All boolean switches use unified bordered `SettingsToggleCard` styling matching Stroke Eraser.

#### `FreeCanvasSaveModal.kt` & `FreeCanvasSlotDialogs.kt`
- **`FreeCanvasSaveModal`**:
  - Lists `n + 1` slots (existing saves + 1 trailing empty slot).
  - Tapping a filled slot loads the slot **directly** (`onLoadSlot(index)`) when `!uiState.hasAnyDrawing` (completely empty canvas); otherwise opens `FreeCanvasOverwriteConfirmDialog`; tapping the trailing empty slot saves directly.
  - `Load` pill button restores strokes, text items, and (if preserved) background/decoration.
  - Long-pressing a **filled** slot opens `FreeCanvasSlotActionsDialog` (`Rename`, `Export`, `Delete`); long-pressing the empty slot is a no-op (`FreeCanvasRenameSlotDialog` cannot target empty slots).
  - Floating bottom `Import Canvas` pill button (outside the scroll viewport) triggers `OpenMultipleDocuments` for batch `.dcf` import without auto-opening.
- **`FreeCanvasSlotDialogs`**:
  - `FreeCanvasSlotPreview`: Live bounding-box-fitted preview thumbnail of each slot's background + chronologically interleaved strokes & text items via `drawInterleavedFreeCanvasContent` (using `textPaletteColors`).
  - `FreeCanvasExportFormatDialog`: Two-option chooser (**Export as image** → `.png`, **Export as file** → `.dcf`).
  - `FreeCanvasExportShareDialog`: Confirmation popup showing filename & folder with **Share** (`Intent.ACTION_SEND` + chooser) and **Done** buttons.
  - `FreeCanvasDeleteConfirmDialog`: Destructive confirmation before slot deletion.

#### `FreeCanvasDcf.kt` & `FreeCanvasExport.kt`
- **`.dcf` Schema v1 (`FreeCanvasDcfCodec`)**:
  ```json
  {
    "format": "screen_canvas_dcf",
    "schemaVersion": 1,
    "appVersionName": "2.0.0-beta10",
    "exportedAtMs": 1730000000000,
    "slot": {
      "name": "Slot 1",
      "lightBg": -264193,
      "darkBg": -16777216,
      "overrideBg": null,
      "decoration": "BLANK",
      "hasSavedBg": true,
      "updatedAtMs": 1730000000000,
      "worldWidth": 8000.0,
      "worldHeight": 8000.0,
      "layoutMode": "free_canvas",
      "strokes": [
        { "id": 1, "color": -16777216, "width": 15.0, "tool": "BRUSH", "sharp": false, "hlGroup": 0, "zOrder": 1, "points": [[4000.0, 4000.0]] }
      ],
      "textElements": [
        { "id": 1, "text": "Hello", "cx": 4000.0, "cy": 4000.0, "fontSizeWorld": 44.0, "colorIndex": 0, "rotationDeg": 0.0, "fontId": "system_font", "zOrder": 2 }
      ],
      "pages": [
        { "pageIndex": 0, "width": 8000.0, "height": 8000.0, "decoration": "BLANK", "lightBg": -264193, "darkBg": -16777216, "strokes": [...], "textElements": [...] }
      ]
    }
  }
  ```
  - **Backward & Forward Compatibility**: Legacy `.dcf` files or save slots missing `zOrder` normalize cleanly via `normalizeInterleavedZOrders(strokes, textItems)` so existing strokes preserve insertion order and render cleanly behind any newly placed text/strokes; multi-page `pages`, non-default `layoutMode`, `pdfLayout`, and `extensions` metadata blocks (`extractFutureSchemaMetadata` / `schemaMetadataJson`) remain preserved across load/save/re-export cycles.
  - **URI Name Resolution**: `readAndDecodeDcfUri` queries `OpenableColumns.DISPLAY_NAME`, strips `.dcf`, and uses it as preferred slot name.
- **Export Pipeline (`FreeCanvasExport`)**:
  - **PNG Export (`exportFreeCanvasSlotToPng`)**: Computes union bounding box of strokes + rotated text (`computeTextItemsWorldBounds`) clamped cleanly up to `2048px` max edge, renders background + page decoration + chronologically interleaved strokes & text via `drawInterleavedFreeCanvasContent`, names with date `yyyy-MM-dd.png`.
  - **DCF Export (`exportFreeCanvasSlotToDcf`)**: Serializes slot UTF-8 JSON to `<sanitizedSlotName>.dcf`.
  - **Duplicate Collision Resolution (`resolveUniqueExportFileName`)**: Case-insensitively appends ` (1)`, ` (2)`, ... before the extension (`file.dcf` → `file (1).dcf`).
  - **Destinations**: SAF user-picked tree (`exportToSafTree`) → Android Q+ `MediaStore.Downloads` (`Download/ScreenCanvas`, `exportToMediaStoreDownloads`) → legacy/FileProvider fallback (`exportToLegacyDownloads`).

---

### 5.5 Main Screen, Shared UI Components & Theme (`com.example.ui.*`)

#### `ScreenCanvasScreen.kt`
- Main host screen switching/overlaying `FreeCanvasHost` over the Home/Overlay Settings scrollable studio:
  - Header with animated app icon + live active/inactive badge.
  - Hero action card: **Show Overlay / Hide Overlay** primary CTA + secondary **Free Canvas** button (capturing bounds in root for morph animation) + Overlay permission prompt banner when `SYSTEM_ALERT_WINDOW` is missing.
  - Quick controls guide (`OverlayQuickControlsGuideCard` / `GuideRow`).
  - Collapsible Global Settings (`App`, `Overlay`, `Brush`, `Highlighter`, `Eraser`, `Tools`) + `Reset Settings` confirmation modal + bottom `GestureConfiguratorModal` and `AnimatedColorPickerModal` (using shared `SettingsSections`).

#### `DrawingCanvasView.kt`
- Shared rendering routines for both Overlay and Free Canvas:
  - `DrawingCanvasView`: Renders `DrawingStroke` list + `activeStroke` + circular eraser cursor.
  - `FreeCanvasStrokesCanvas`: Transforms `DrawingCanvas` by `panOffset` and `zoom`, draws page decoration lines/grids (`CLOSE_LINES` 48u, `NORMAL_LINES` 84u, `FAR_LINES` 132u, `SMALL_GRID` 52u, `BIG_GRID` 116u) in viewport bounds, caches `Path` objects via stroke ID/point count, and renders committed text boxes + strokes chronologically via `drawInterleavedFreeCanvasContent`.
  - `drawInterleavedFreeCanvasContent`: Sorts visible committed text items and strokes by `zOrder`, partitioning strokes into bands before/between/after text items; bands that contain or precede area erasers run inside `saveLayer` so later area erasers erase earlier strokes without erasing placed text boxes.
  - `drawStrokeList`: Renders Brush strokes cleanly, groups contiguous `HIGHLIGHTER` strokes (`highlightGroupId`) via `saveLayer` / `BlendMode` / chisel caps so self-overlaps maintain uniform semi-transparency without dark seams, and carves `ERASER` area-eraser masks cleanly.
  - `FreeCanvasScrollbars`: Transient vertical/horizontal viewport indicator thumbs aligned below top bar.

#### `SettingsSections.kt`, `PaletteCustomizer.kt`, `GestureConfiguratorModal.kt`, `InteractiveControls.kt`, `PopupInteractions.kt`, `AutoSizeButtonText.kt`, `BackdropBlur.kt`
- `SettingsSections.kt`: Unified `SettingsToggleCard`, `CollapsibleSettingsGroup`, `ThicknessSliderSection`, `OpacitySliderSection`, `EraserThicknessSection`, `StrokeEraserSection`, `ShapeAutoCorrectionSection`, `GesturesSection`, `OverlayDirectionSection`, `OverlaySizeSection`, `OverlayTransparencySection`, `PaletteColorRowSection`.
- `PaletteCustomizer.kt`: `AnimatedColorPickerModal` with HSV Hue/Saturation-Value canvas + Hex input + preview swatch + Reset; supports `PaletteEditTarget.Brush`, `Highlight`, `CanvasBackground`, `TextPalette`, and `PlacedTextCustom`.
- `GestureConfiguratorModal.kt`: Tabbed (`2 Fingers`, `3 Fingers`, `4 Fingers`) gesture-to-action binding picker modal.
- `InteractiveControls.kt`: `AppHaptics`, `SliderHapticState`, `TactileMotionState`, `rememberTactileMotion`, `tactileScale`, `AnimatedSaveLoadIcon`.
- `PopupInteractions.kt`: `SwipeDownDismissState`, `SwipeToDismissWrapper` preserving vertical drag offset across modal exit animations.
- `BackdropBlur.kt`: Live offscreen backdrop capture + `RenderEffect.createBlurEffect` (`API 31+`) with graceful translucent fallback on `API < 31` or when `disableBlur` is enabled.
- `AutoSizeButtonText.kt`: `SingleLineAutoSizeText` auto-shrinking labels cleanly on compact screens / large font scales.
- `ui/theme/{Color.kt, Theme.kt, Type.kt}`: Material 3 dynamic colors (`dynamicLightColorScheme` / `dynamicDarkColorScheme` on Android 12+) with fallback studio palette, `Outfit` display/headings + `Plus Jakarta Sans` body typography.

---

## 6. DataStore Preference Keys

### Overlay Store (`screen_canvas_prefs`)
- `brush_thickness_px` (`Float`), `highlight_thickness_px` (`Float`), `highlight_opacity_percent` (`Int`), `eraser_thickness_px` (`Float`)
- `selected_color_argb` (`Int`), `selected_highlight_color_argb` (`Int`)
- `overlay_direction` (`String`), `horizontal_ltr` (`Boolean`), `overlay_size` (`String`), `overlay_transparency` (`String`)
- `stroke_eraser_enabled` (`Boolean`), `shape_auto_correction_enabled` (`Boolean`), `disable_blur` (`Boolean`)
- `gesture_bindings_v1` (`String`, `"TRIGGER=ACTION;..."`)
- `palette_colors_argb` (`String`, comma-separated ARGB ints), `highlight_palette_colors_argb` (`String`)

### Free Canvas Store (`free_canvas_prefs`)
- `free_canvas_light_bg_color_argb` (`Int`), `free_canvas_dark_bg_color_argb` (`Int`), `free_canvas_bg_override_color_argb` (`Int`), `free_canvas_page_decoration` (`String`)
- `free_canvas_brush_thickness_px` (`Float`), `free_canvas_highlight_thickness_px` (`Float`), `free_canvas_highlight_opacity_percent` (`Int`), `free_canvas_eraser_thickness_px` (`Float`)
- `free_canvas_relative_brush_scaling` (`Boolean`, default `true`), `free_canvas_relative_highlight_scaling` (`Boolean`, default `true`), `free_canvas_relative_eraser_scaling` (`Boolean`, default `true`)
- `free_canvas_selected_color_argb` (`Int`), `free_canvas_selected_highlight_color_argb` (`Int`)
- `free_canvas_overlay_direction` (`String`), `free_canvas_horizontal_ltr` (`Boolean`), `free_canvas_overlay_size` (`String`), `free_canvas_overlay_transparency` (`String`)
- `free_canvas_stroke_eraser_enabled` (`Boolean`), `free_canvas_shape_auto_correction_enabled` (`Boolean`)
- `free_canvas_gesture_bindings_v1` (`String`)
- `free_canvas_palette_colors_argb` (`String`), `free_canvas_highlight_palette_colors_argb` (`String`), `free_canvas_text_palette_colors_argb` (`String`)
- `free_canvas_save_slots_v1` (`String` JSON array), `free_canvas_last_theme_is_dark` (`Boolean`)
- `free_canvas_export_tree_uri` (`String`), `free_canvas_export_location_display` (`String`), `free_canvas_preserve_canvas_background` (`Boolean`)
- `free_canvas_text_font_size_world` (`Float`), `free_canvas_text_color_index` (`Int`), `free_canvas_text_font_option` (`String`)

---

## 7. Automated Test Suite (`app/src/test/java/com/example/`)

- **`ExampleUnitTest.kt`**: Baseline JVM sanity check.
- **`ExampleRobolectricTest.kt`**: Tests `MainActivity` launch, Material 3 UI, `AppHaptics` & `SliderHapticState`, overlay controls, settings sliders/switches, gestures, and `Reset Settings` modal across Overlay & Free Canvas.
- **`FreeCanvasRobolectricTest.kt`**: Comprehensive Robolectric CUJ tests covering:
  - Morph enter/exit & predictive back tinting + shortcut launches (`ACTION_OPEN_FREE_CANVAS_SHORTCUT`).
  - Settings isolation (omitting `App` group and 2F gestures), Canvas presets + 6 Page Decoration tiles, relative zoom scaling (ON by default), HSL theme ink adaptation.
  - 1F stroke drawing, silent 2F pan/zoom (`0.25x..20x`), 3F/4F gestures, highlighter chisel/seam integrity, 45° open shape snapping.
  - Save slots (`n+1`), overwrite prompt vs direct load on completely empty canvas, disabled rename on empty slot, floating `Import Canvas`, 2-button PNG/DCF export format chooser, collision-numbered filenames, Share chooser popup, external `.dcf` intent handling (`SEND` / `VIEW`), and future `pages`/`pdfLayout`/`extensions` round-tripping.
  - Rich text box placement (`"Type Anything"` placeholder), auto-contrast colors, 5-slot customizable Settings Text palette, 7-font dropdown menu (`FreeCanvasFontDropdown`), 4-axis 90° rotation snapping, 1F swipe drag + unclipped bottom trash-drop circle hover scaling & animated deletion, holding placed text to open isolated `FreeCanvasPlacedTextModal` (size, font dropdown, 5+1 colors, custom picker, delete), chronological `zOrder` interleaving of strokes and placed text across live draw, export, and DCF serialization, and session preservation across close/reopen without replaying stale `"Deleted Slot X"` HUD toasts.

---

## 8. Version History Summary (Beta 5 → Beta 10)

- **2.0.0-beta6**: Unified bordered switch card visuals (`SettingsToggleCard`) across all toggles; added 2-option Export dialog (`Export as image` `.png` vs `Export as file` `.dcf`) with Share popup (`Intent.ACTION_SEND`) and `name (1).ext` duplicate numbering; added floating `Import Canvas` batch `.dcf` picker + external Android Share/Open `.dcf` intent support; blocked rename on empty save slots; structured `.dcf` schema v1 with future multi-page & PDF layout preservation.
- **2.0.0-beta7**: Implemented functional Free Canvas Text tool (`T` button → bordered editable box with `"Type Anything"`, auto-contrast default color, long-press quick settings popup, Settings `Text` group with size slider, 5-color strip, and 7 bundled fonts, tap to select, double-tap to edit, 2F pinch resize / move / rotate with 4-axis 90° snapping); preserved Free Canvas drawing across close/back without discarding active canvas; added 8-axis 45° straight line snapping.
- **2.0.0-beta8**: Consolidated Beta 6–8 features and packaging fixes under AGP 9.1.1.
- **2.0.0-beta9** (`versionCode = 37`): Fixed stale HUD toast (`"Deleted Slot 1"`) replaying when reopening Free Canvas after deleting a slot (`clearHudMessage()` on close); added 1-finger swipe-to-move on text boxes alongside a hovering bottom circular Trash Drop target that scales on hover and triggers a 200ms shrink-to-trash delete animation on release.
- **2.0.0-beta10** (`versionCode = 38`):
  - Added hold-on-placed-text gesture (`FreeCanvasTouchView`) opening `FreeCanvasPlacedTextModal` (`FreeCanvasTextOptionsModal.kt`), a slide-up modal for editing only that text item's size, font family, color (5 palette slots + 1 Custom color picker), or deleting it.
  - Replaced inline font chip buttons with a collapsible M3 font family `DropdownMenu` (`FreeCanvasFontDropdown`, items styled in their respective fonts) in both Settings and the held-text popup.
  - Converted Free Canvas Settings Text colors (`TextPaletteSection`) to 5 customizable palette circles opening `AnimatedColorPickerModal`, matching Brush and Highlighter palette customization.
  - Fixed boundary clipping on the floating text Trash Drop circle during `1.18x` hover scale-up via inner `16.dp` padding breathing room.
  - Enabled Relative Size Scaling (`relativeBrushScaling`, `relativeHighlightScaling`, `relativeEraserScaling`) by default (`true`) in Free Canvas.
  - Added chronological `zOrder` interleaving (`drawInterleavedFreeCanvasContent`) across live canvas, slot previews, PNG export, and DCF/DataStore persistence so strokes drawn after a text box render over it while earlier strokes remain beneath it.
  - Updated Save-Load slot clicks so tapping a saved slot on a completely empty Free Canvas loads directly instead of showing the Overwrite confirmation dialog.
