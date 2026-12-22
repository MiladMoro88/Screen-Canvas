# Screen Canvas

Draw, annotate, highlight, and take notes anywhere on Android — right on top of any app with the floating **Overlay**, or inside **Free Canvas**, a spacious infinite workspace with PDF annotation, rich text, custom fonts, and portable `.dcf` packages.

**Latest version:** `2.2.12`  
**Package:** `com.miladmoro88.screencanvas` · **Author:** MiladMoro88  
**Technical docs:** Looking for architecture details, data schemas, signing certificates, or full changelog? See **[`README_Technical.md`](./README_Technical.md)**.

---

## Highlights

- **Floating System-Wide Overlay** — Sketch, underline, highlight, and point over any app, video, browser, or presentation.
- **Pass-Through Touch Mode** — Tap a button or use a gesture to interact with the app underneath while keeping your drawings visible.
- **Free Canvas Infinite Paper** — An expansive `8000 × 8000` canvas with pinch-to-zoom (`0.25x`–`40x`), paper color presets, ruled/grid/dot decorations, and persistent saves.
- **Multi-Page PDF Annotation** — Open and annotate PDFs directly with crisp zooming, page bookmarks, auto-hiding scrollbar, and `.pdf` export.
- **Smart Shape Auto-Correction** — Draw a rough line, arrow, checkmark, triangle, rectangle, circle, ellipse, star, heart, or polygon and hold still briefly to snap it into a clean shape (even filled shapes!).
- **Rich Text & Custom Fonts** — Place, move, rotate, resize, and style text boxes with bold, italic, underline, strikethrough, custom colors, and imported `.ttf` / `.otf` / `.ttc` / `.woff` fonts.
- **Portable `.dcf` Packages & Image/PDF Export** — Share editable drawings (including embedded PDFs and custom fonts) as `.dcf` files, or export crisp PNGs and PDFs.
- **Material You Design & Blur Controls** — Adaptive light/dark theming, animated Main Menu cards, glassmorphic blur (**Enable Blur** & optional **Enhanced Blur** live mode), and expressive spring animations.
- **Searchable & Syncable Settings** — Find any setting instantly from the Main Menu search bar, or turn on **Sync Settings** to merge shared Overlay and Free Canvas preferences into one **General Settings** group.

---

## Getting Started

1. **Install the APK** — Download the latest release APK (`apk/Screen-Canvas-v2.2.12.apk`) and install it on Android 7.0 (API 24) or newer.
2. **Grant Overlay Permission (for Overlay mode)** — Tap **Show Overlay** on the Main Menu and allow *Display over other apps* when prompted. Free Canvas works right away without extra permissions.
3. **Quick Launch Options**
   - **Quick Settings Tile:** Pull down the notification shade and add the *Screen Canvas* tile to toggle the overlay from anywhere.
   - **App Shortcuts:** Long-press the Screen Canvas icon on your home screen to jump directly into *Show Overlay* or *Free Canvas*.
   - **Open With / Share:** Open or share any `.pdf` or `.dcf` file straight into Screen Canvas from your file manager or messaging app.

---

## Using Screen Canvas

### 1. The Main Menu
The redesigned Main Menu organizes everything into four clean cards:
- **Welcome Card** — Displays the app icon, title, and a softly animated Material You gradient.
- **Overlay Card** — Features an adaptive phone preview (matching your current orientation, pill direction, and transparency) fading smoothly behind the **Show Overlay** / **Stop Overlay** button and a live green/red status pill.
- **Free Canvas Card** — Launches **Free Canvas** with a smooth morph animation and shows your saved canvases inside a scrollable box with a floating **New** pill at the bottom.
- **Settings Card** — Includes a live **search pill**, collapsible **App**, **Overlay**, and **Free Canvas** groups, the **Sync Settings** switch, and **Reset Settings**.

### 2. Floating Overlay
When active, a compact floating tool pill sits along the edge of your screen:
- **Tools:** Brush, Highlighter, Eraser, Undo, Redo, and **Touch Mode** (pass taps through to the app underneath).
- **Customize on the Fly:** Tap an active tool again to open quick sliders for thickness, opacity, and colors. In color palettes, tap a circle to edit it or **long-press** it to make it the default color (marked with a crisp white/black selection ring).
- **Drag & Collapse:** Drag the pill anywhere along the edge, swipe it inward to tuck it away, or **double-tap** anywhere on the pill (in both Overlay and Free Canvas) to collapse it into a compact draggable tool bubble.

### 3. Free Canvas & PDF Studio
- **Paper & Decorations:** Pick from 8 curated paper presets or any custom color, and switch between *Blank*, *Close / Normal / Far Lines*, *Small / Big Grid*, *Dotted*, and *Densely Dotted* styles (with *Solid*, *Dashed*, or *Dotted* line styles).
- **Navigation:** Use two fingers to pan and pinch-zoom smoothly. When viewing a PDF, an interactive left-edge scrollbar appears while scrolling and shows the current page number.
- **Text Boxes:** Tap **Text (T)** to insert a text box, tap to select, double-tap to edit, drag with one finger (or pinch/twist with two fingers) to position and rotate, and drop onto the bottom trash icon to delete. **Hold** any text box to open its dedicated style menu (size, font, bold/italic/underline/strikethrough, color, and live preview).
- **Bookmarks & Save Info:** Open the info menu in Free Canvas or PDF view to manage named page bookmarks (tap to jump straight to a page, or tap the trash icon to remove one), rename your file, or export. You can also long-press any saved PDF entry in Free Canvas's Saves list and choose **Open as View-Only** to read it without leaving edit marks.
- **Auto Save:** When editing a saved slot, Screen Canvas automatically saves your progress every 30 seconds (configurable under **Saves**).
- **Auto-Hide Top Bar:** Enable *Auto-Hide Top Bar* in **App** settings to tuck the toolbar (and status bar in portrait) out of the way after 3 seconds of inactivity.

### 4. Smart Shape Auto-Correction & Eraser Modes
- **Hold to Snap:** Draw a rough shape in one continuous stroke and pause for a moment — lines, corners, arrows, checkmarks, triangles, rectangles, squares, rounded rectangles, diamonds, parallelograms, trapezoids, pentagons, hexagons, octagons, stars, hearts, semicircles, circles, and ellipses snap cleanly into place.
- **Quick Fill:** Scribble inside a closed loop (or outline + scribble in one stroke) and hold to fill it with a solid shape.
- **8-Axis Alignment:** Snap lines and shapes neatly to horizontal, vertical, and 45° angles.
- **Stroke Eraser:** Toggle *Stroke Eraser* to delete entire strokes or filled shapes with a single swipe instead of erasing pixel by pixel.

### 5. Multi-Touch Gestures
Customize 2-, 3-, and 4-finger gestures (tap, double-tap, triple-tap, hold, tap-hold, swipe, and pinch) separately for **Overlay** and **Free Canvas** — for example, three-finger swipe left/right to undo/redo, or pinch to switch tools. Two-finger pan/zoom stays reserved in Free Canvas so navigation never conflicts with gestures.

### 6. Blur & Performance Settings
Under **Settings → App → Enable Blur**:
- **Enable Blur (On by default):** Adds clean frosted-glass blur behind popups and bars using fast static snapshots so scrolling and animations stay responsive.
- **Enhanced Blur (Off by default):** Upgrades popups to continuous real-time live blur that updates every frame behind moving backgrounds.

### 7. Sync Settings
Toggle **Sync Settings** in the Main Menu Settings card to merge shared **Overlay** and **Free Canvas** preferences (pill appearance, brush, highlighter, eraser, and shape correction) into a single **General Settings** group that stays synchronized in real time. Multi-touch gestures always stay separate between Overlay and Free Canvas. Turning Sync off splits the two groups back immediately.

### 8. Exporting, Sharing & Custom Fonts
- **`.dcf` (Screen Canvas Document):** Editable package format preserving vector strokes, text boxes, paper style, embedded PDFs, and custom fonts. Recipients without an installed font are prompted to install it or fall back to the default font.
- **PNG & PDF Export:** Export the current view as a high-resolution PNG, or export single/multi-page non-PDF canvases and annotated PDFs (preserving full resolution even on long pages) directly to `Downloads/ScreenCanvas` (or any custom folder you choose).
- **Custom Fonts:** Import `.ttf`, `.otf`, `.ttc`, or `.woff` fonts under **Text → Default Font → Import Font** to use them across Free Canvas text boxes and `.dcf` exports.

---

## Tips & FAQ

**Can I use Free Canvas in dark mode without losing black ink visibility?**  
Yes. When your system switches between light and dark theme, Screen Canvas adapts ink colors automatically (and preserves your chosen light/dark paper colors).

**Where are my exported files saved?**  
By default, exports go to `Downloads/ScreenCanvas`. You can pick a different folder under **Settings → Free Canvas → Saves → Export Location**.

**Is there a way to start fresh without deleting my saved files?**  
Use **Reset Canvas** inside Free Canvas to clear only the active canvas, or tap **New** inside the Free Canvas card on the Main Menu to open a blank workspace.

**Does Screen Canvas need internet access or an account?**  
No. All drawing, saves, PDF rendering, font imports, and exports happen 100% locally on your device.

---

## Building From Source

For full technical documentation — including architecture, package/module reference, DataStore keys, `.dcf` schema, signing notes, testing commands, and complete release history — see **[`README_Technical.md`](./README_Technical.md)**.
