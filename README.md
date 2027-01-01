# 🎨 Screen Canvas

Draw, annotate, highlight, check off tasks, and take notes anywhere on Android — right on top of any app with the floating **Overlay**, or inside **Free Canvas**, an expansive workspace with multi-page PDF annotation, images, rich text boxes with per-line checkboxes, custom fonts, and portable `.dcf` packages.

> **[⬇️ Download Screen Canvas v2.7.2 (Releases Page)](https://github.com/MiladMoro88/Screen-Canvas/releases/tag/v2.7.2)**  
> **Latest version:** `2.7.2` · **Package:** `com.miladmoro88.screencanvas` · **Author:** MiladMoro88  
> **Developers:** Looking for architecture details, module maps, DataStore keys, build workflow, or full technical history? See **[`README_Technical.md`](./README_Technical.md)**.

### 📑 Navigation
- [✨ Highlights](#-highlights)
- [🚀 Getting Started](#-getting-started)
- [🧭 Using Screen Canvas](#-using-screen-canvas)
  - [🏠 Main Menu](#-main-menu)
  - [🖌️ Floating Overlay](#️-floating-overlay)
  - [📄 Free Canvas & PDF Studio](#-free-canvas--pdf-studio)
  - [✨ Smart Shapes, Gestures & Backups](#-smart-shapes-gestures--backups)
- [⚙️ Complete Settings Reference](#️-complete-settings-reference)
- [💡 Tips & FAQ](#-tips--faq)
- [🗒️ Changelog](#️-changelog)

---

## ✨ Highlights

- **Floating System-Wide Overlay** — Sketch, underline, highlight, and point over any app, video, browser, or presentation.
- **Pass-Through Touch Mode** — Switch seamlessly between drawing and interacting with the app underneath while keeping your notes visible.
- **Images in Free Canvas** — Insert images straight from Android's zero-permission Photo Picker, move/pinch/rotate/delete them just like text boxes, layer them naturally with strokes and text, and **long-press any image** to open **Image Settings** with 4-side swipe cropping and **Rounded Corners**.
- **System-Wide Drag & Drop** — Drag PDFs, `.dcf` canvas packages, images, Settings XML backups, or custom fonts straight over Screen Canvas from another app. A smart review popup opens so you can import them immediately (or drop an image straight onto an editable Free Canvas at the drop spot).
- **Infinite & Paged Free Canvas** — Choose a truly **Infinite Canvas** centered on `(0, 0)` (coordinate bookmarks, **Center Viewpoint**, optional fading **Viewpoint Change Marker**) or a **Paged Canvas** (`A5`/`A4`/`A3` presets, rotation, optional **Seamless** stacking, **Auto-Add Pages**, and **Auto-Remove Empty Pages** that keeps manually added pages safe).
- **Quick Actions & Save Info** — Tap the top bar title for **Quick Actions** (Save Now / **Import To Edit** for external view-only PDFs, Center Viewpoint, Append/Remove Page, Insert Image, and compact **Bookmarks**); hold the title for **Save Info** (renaming, exports, and bookmark management).
- **Smart Checklists & Rich Text** — Place, move, rotate, resize, and format text boxes with bold, italic, underline, strikethrough, adaptive colors, custom fonts (with automatic Regular/Bold/Italic variant grouping), and **per-textbox line checkboxes** (`Squiggly`, `Straight`, or `Dashed` checked styles).
- **Multi-Page PDF Annotation** — Open, view read-only, or edit PDFs directly with sharp zooming, page bookmarks landing cleanly below the top bar, an auto-hiding scrollbar, and `.pdf` export.
- **Smart Shape Auto-Correction** — Draw a rough line, arrow, checkmark, triangle, rectangle, circle, ellipse, star, heart, or polygon and hold still briefly to snap it into a clean (or filled!) shape.
- **Fast Startup & Lean Memory** — Opens quickly with a lightweight cache and stays responsive even after Android frees background memory.
- **Material You, Blur & Searchable Settings** — Adaptive light/dark themes, spring animations, live or snapshot frosted-glass blur, **Sync Settings**, **XML Import/Export**, **App Language** (`English` / `فارسی` RTL), and instant settings search.

---

## 🚀 Getting Started

1. **Install the APK** — Click [here to open the releases page of version 2.7.2](https://github.com/MiladMoro88/Screen-Canvas/releases/tag/v2.7.2) to download and install the APK on Android 7.0 (API 24) or newer.
2. **Allow Overlay Permission (for Overlay mode)** — Tap **Show Overlay** (or the permission prompt) on the Main Menu and grant *Display over other apps*. After granting permission, Screen Canvas simply stops asking — tap **Show Overlay** whenever you want to launch it. Free Canvas works right away without extra permissions.
3. **Quick Ways to Launch**
   - **Quick Settings Tile:** Add the *Screen Canvas* tile to your notification shade to toggle the floating overlay from anywhere.
   - **Home-Screen Shortcuts:** Long-press the Screen Canvas icon to jump straight into *Show Overlay* or *Free Canvas*.
   - **Open With / Share:** Open or share any `.pdf` or `.dcf` file straight into Screen Canvas from your file manager or messaging app.

---

## 🧭 Using Screen Canvas

<details>
<summary><strong>Click to expand usage guides (Main Menu, Overlay, Free Canvas & PDF Studio, Shapes & Backups)</strong></summary>

### 🏠 Main Menu
The Main Menu organizes everything into four clean cards:
- **Welcome Card** — App icon, title, and a gently shifting Material You gradient.
- **Overlay Card** — Live miniature phone preview matching your orientation, pill direction, and transparency behind the **Show Overlay** / **Stop Overlay** button (synced with the top bar button colors) and a live green/red status pill.
- **Free Canvas Card** — Launches **Free Canvas** with a smooth morph animation (portrait & landscape!) and lists your saved canvases in a scrollable box with a floating **New** pill. **Long-press any save** directly on the Main Menu to rename, export, delete, or open a saved PDF as view-only.
- **Settings Card** — Instant **search pill**, collapsible **App**, **Overlay**, and **Free Canvas** groups, **Sync Settings**, **Import/Export Settings**, and **Reset Settings**.

### 🖌️ Floating Overlay
- **Tools:** Brush, Highlighter, Eraser, Undo, Redo, and **Touch Mode**.
- **On-the-Fly Controls:** Tap an active tool again to adjust thickness, opacity, and colors. Long-press any color swatch to set it as your default (marked with a crisp outer ring).
- **Smart Positioning & Collapse:** Opens centered on the viewport and remembers your last dragged position separately for portrait and landscape during the current session. Drag it anywhere along the edge, double-tap to collapse into a draggable tool bubble, or let it **auto-collapse** after 5 seconds without interaction. Rapid Undo/Redo taps never trigger collapse.

### 📄 Free Canvas & PDF Studio
- **Two Canvas Types:**
  - **Infinite Canvas:** Unbounded workspace centered around `(0, 0)` with no scrollbars, **Center Viewpoint** shortcut in Quick Actions, integer coordinate bookmarks (`(x,y)`), and an optional fading **Viewpoint Change Marker**. Image export crops tightly around drawn content (falling back to the current viewport if either side exceeds `8000 px`).
  - **Paged Canvas:** Multi-page vector canvas defaulting to **A4** (configurable presets **A5 / A4 / A3**, portrait/landscape rotation, optional **Seamless** stacking, **Auto-Add Pages**, and **Auto-Remove Empty Pages**). Drawing stays clipped cleanly inside each page with exact finger alignment across every page, and canvases export to multi-page `.pdf`.
- **Quick Actions & Save Info:** Tap the top bar title to open **Quick Actions** (Save Now / **Import To Edit** for external view-only PDFs, Center Viewpoint on infinite canvases, Append/Remove Page & Insert Image outside view-only mode, compact **Bookmarks** pills, and a smart **Add/Remove Bookmark** toggle). Hold the top bar title to open **Save Info**.
- **Paper & Patterns:** Choose from 8 paper presets or any custom color, with *Blank*, *Close / Normal / Far Lines*, *Small / Big Grid*, *Dotted*, *Densely Dotted*, *Large Dots*, and *Densely Spaced Large Dots* styles (*Solid*, *Dashed*, or *Dotted* line types).
- **Text Boxes & Checkboxes:** Tap **Text (T)** to create a box, tap to select, double-tap to edit, drag/pinch/twist to move, resize, or rotate, and drop on the trash circle to delete.
  - Hold the **Text** button in the overlay pill to toggle **Checkbox every line** for new boxes.
  - Hold any placed text box to open its dedicated style menu with **Behavior → Checkbox every line**.
  - Tap a checkbox to check/uncheck just that line without selecting the text box — checked lines draw a toned-down **Squiggly**, **Straight**, or **Dashed** strikethrough.
- **Touch Mode Persistence:** Switching between saves or creating a new canvas keeps Touch Mode active if you turned it on; picking a drawing tool returns to drawing.
- **PDF View & Editing:** Choose **View the PDF** (read-only) or **Edit the PDF** when opening external PDFs. External view-only PDFs offer **Import To Edit** and close the app directly when you swipe back. Saved PDFs opened from inside the app as **View-Only** hide redundant Save/Import controls and animate smoothly back to the Main Menu on back.
- **Auto Save & Auto-Hide Top Bar:** Active saves auto-save every 30 seconds by default, and the top bar tucks away after 3 seconds of inactivity when enabled.

### ✨ Smart Shapes, Gestures & Backups
- **Hold to Snap Shapes:** Pause briefly at the end of a stroke to snap lines, arrows, checkmarks, polygons, stars, hearts, circles, and ellipses — or scribble inside a closed loop and hold to fill it.
- **Multi-Touch Gestures:** Configure 2-, 3-, and 4-finger gestures independently for Overlay and Free Canvas (two fingers stay reserved for pan/zoom inside Free Canvas).
- **Blur Modes:** **Enable Blur** adds frosted glass everywhere (always live on bars and overlays). **Enhanced Blur** upgrades popups to continuous live blur; when off, popups use crisp, pixel-aligned snapshot blur.
- **Import / Export Settings:** Back up all App, Overlay, Free Canvas, and Water Canvas settings/progress (excluding saves and custom fonts) to `Settings_[date_time].xml`, or restore with automatic per-setting validation.

</details>

---

## ⚙️ Complete Settings Reference

Every setting in Screen Canvas is listed below. You can also find any option instantly using the **Search settings** bar on the Main Menu.

<details>
<summary><strong>📱 App Settings (Main Menu → App)</strong></summary>

| Setting | Default | What It Does |
| :--- | :---: | :--- |
| **Enable Blur** | On | Adds frosted-glass blur behind popups, top bars, and floating in-app overlays. Turn off for maximum clarity or lower-end devices. |
| **Enhanced Blur** | Off | Sub-setting under *Enable Blur*. When **On**, all popups use continuous live blur. When **Off**, popups use a fast, pixel-aligned static snapshot blur while bars and overlays remain live. |
| **Screen Always-On** | On | Prevents your screen from sleeping while Screen Canvas is open. |
| **Auto-Hide TopBar in Free Canvas** | On | Smoothly hides the Free Canvas top bar (and portrait status bar) after 3 seconds without navigation/bar interaction; reveals on pan, zoom, scroll, or bar tap. |
| **Rotate Screen Independently** | Off | Uses device orientation sensors to rotate Screen Canvas even when Android auto-rotate is locked (paused inside Water Canvas). |
| **Fast Startup** | On | Keeps a lightweight background service running so Screen Canvas opens noticeably faster on relaunch. |
| **App Language** | Auto | Switches live between `English` and `فارسی` (RTL). |
| **Toggle Easter Egg** | Hidden | Appears only after unlocking the hidden Water Canvas mini-game (tap the Main Menu version pill 7 times). Turns the bottom pull-up gesture and Water Canvas launcher shortcut on or off. |

</details>

<details>
<summary><strong>🎈 Overlay & Appearance Settings (Main Menu → Overlay, or General when synced)</strong></summary>

| Subgroup | Setting | Default | What It Does |
| :--- | :--- | :---: | :--- |
| **Appearance → Expanded Overlay** | **Overlay Direction** | Vertical | Arranges the floating tool pill vertically along the side edge or horizontally along the top/bottom edge. |
| **Appearance → Expanded Overlay** | **Left to Right Arrangement** | On | Shown when direction is *Horizontal*. Controls whether tools flow left-to-right or right-to-left. |
| **Appearance → Expanded Overlay** | **Overlay Size** | Medium | Sets the overall button size and pill scale (*Small*, *Medium*, or *Big*). |
| **Appearance → Expanded Overlay** | **Overlay Transparency** | Semi-Transparent | Adjusts the floating toolbar background opacity (*Opaque*, *Semi-Transparent*, or *Transparent*). |
| **Appearance → Collapsed Bubble** | **Double-Click To Collapse** | On | Lets you double-tap the floating toolbar (outside Undo/Redo) to collapse it into a compact circular tool bubble. |
| **Appearance → Collapsed Bubble** | **Auto Collapse** | On | Automatically collapses the floating toolbar into a bubble after **5 seconds** with no interaction. |
| **Brush** | **Brush Size** | `10px` | Default brush stroke thickness (`1px`–`50px`). |
| **Brush** | **Brush Palette** | 10 presets | Customizable color circles shown in the brush popover. Tap to edit a color; long-press to set it as default. |
| **Highlighter** | **Highlight Size** | `50px` | Default highlighter width (`5px`–`120px`). |
| **Highlighter** | **Highlight Opacity** | `40%` | Transparency of highlighter ink (`10%`–`100%`). |
| **Highlighter** | **Highlight Palette** | 4 presets | Customizable fluorescent highlighter swatches. Tap to edit; long-press to set default. |
| **Eraser** | **Eraser Size** | `40px` | Eraser tip diameter (`5px`–`160px`). |
| **Eraser** | **Stroke Eraser** | Off | When **On**, touching any part of a stroke or filled shape removes the whole object at once instead of erasing pixel by pixel. |
| **Tools** | **Gestures** | Presets | Opens **Configure Gestures** to bind 2-, 3-, and 4-finger taps, holds, swipes, and pinches to tools, undo/redo, collapse, or popups. |
| **Tools** | **Shape Auto-Correction** | On | Hold still briefly after sketching to snap rough lines, arrows, checkmarks, polygons, circles, curves, and filled loops. |
| **Tools** | **Align to 8 Axis** | On | Sub-setting under *Shape Auto-Correction*. Snaps corrected lines, arrows, and shapes cleanly to horizontal, vertical, and 45° angles. |

</details>

<details>
<summary><strong>🖼️ Free Canvas Settings (Main Menu → Free Canvas, or inside Free Canvas)</strong></summary>

| Subgroup | Setting | Default | What It Does |
| :--- | :--- | :---: | :--- |
| **Canvas** | **Canvas Background** | White / Dark | Pick from 8 curated paper presets or any custom color. Appended PDF pages also follow this color. |
| **Canvas** | **Page Decoration** | Large Grid | Choose *Blank*, *Close / Normal / Far Lines*, *Small / Big Grid*, *Dotted*, *Densely Dotted*, *Large Dots*, or *Densely Spaced Large Dots*. |
| **Canvas** | **Canvas Decoration Type** | Solid | Switches lined/grid decorations between *Solid*, *Dashed*, and *Dotted* (hidden on dot grids and Blank). |
| **Canvas → Infinite Canvas** | **Viewpoint Change Marker** | Off | Shows a soft fading border marking your previous viewport whenever you move around an infinite canvas. |
| **Canvas → Paged Canvas** | **Page Size & Rotation** | A4 Portrait | Pick **A5 / A4 / A3** and rotate between portrait and landscape. |
| **Canvas → Paged Canvas** | **Page Spacing** | Separated | Choose **Separated** (with gaps) or **Seamless** (edge-to-edge) page layout. |
| **Canvas → Paged Canvas** | **Auto-Add Pages** | On | Adds a blank page automatically when drawing or typing on the last page of a Paged Canvas. |
| **Canvas → Paged Canvas** | **Auto-Remove Empty Pages** | On | Collapses consecutive empty pages at the start or end down to one (manually appended pages are never auto-removed). |
| **Appearance** | *Same as Overlay above* | — | Shares **Expanded Overlay** and **Collapsed Bubble** settings. Synced live when **Sync Settings** is on. |
| **Brush / Highlighter / Eraser** | *Same as Overlay above* | — | Brush, Highlighter, and Eraser controls. Synced live when **Sync Settings** is on. |
| **Text** | **Text Size** | `44px` | Default size for newly created text boxes (`16px`–`120px`). Placed text popups allow up to `250px` (or larger via pinch). |
| **Text** | **Text Palette** | Adaptive + 4 | Slot 0 is **Adaptive Text Color** (automatically dark on light paper, light on dark paper). Slots 1–4 are customizable; long-press any swatch to make it default. |
| **Text** | **Checkbox Checked Line Style** | Squiggly | Controls the strikethrough line style drawn over checked lines across all text boxes: **Squiggly**, **Straight**, or **Dashed**. |
| **Text** | **Default Font** | System Font | Pick among built-in fonts or import `.ttf`/`.otf`/`.ttc`/`.woff` families (smartly grouping Regular, Bold, Italic, and Bold-Italic without saving duplicate weights). |
| **Saves** | **Auto Save** | On | Automatically saves changes on the active save slot every 30 seconds without interrupting typing. |
| **Saves** | **Auto-Save Manual Saves Only** | Off | Sub-setting under *Auto Save*. Skips blank initial canvases and only auto-saves slots you manually saved, loaded, or imported. |
| **Saves** | **Save Viewpoint Location** | On | Remembers and restores your last pan and zoom position per save slot. |
| **Saves** | **Save Export Location** | `Downloads/ScreenCanvas` | Choose a custom folder for exported PNGs, PDFs, `.dcf` files, and settings XML backups, or reset to default. |
| **Saves** | **Preserve Canvas Background** | On | Saves each canvas with its own paper color. When **Off**, only drawings are saved and your current background is used. |
| **Tools** | **Relative Size Scaling** | On | Keeps brush, highlighter, eraser, and newly placed text looking the same physical size on screen regardless of zoom level. |
| **Tools** | **Gestures** | 3F/4F presets | Customize 3- and 4-finger gestures for Free Canvas (2-finger gestures remain reserved for pan/zoom). |
| **Tools** | **Shape Auto-Correction / Align to 8 Axis** | On / On | Same hold-to-snap and 45° alignment controls as Overlay. Synced live when **Sync Settings** is on. |

</details>

<details>
<summary><strong>🔗 Global Controls (Main Menu → Settings Card)</strong></summary>

| Control | Default | What It Does |
| :--- | :---: | :--- |
| **Search settings** | — | Opens a morphing search popup to locate and edit any App, Overlay, or Free Canvas setting immediately. |
| **Sync Settings** | Off | Merges shared Overlay and Free Canvas settings into a single **General** section (Free Canvas values take priority when enabling). Gestures always stay separate. |
| **Import/Export Settings** | — | Export all settings (including Water Canvas progress) to `Settings_[date_time].xml` or import a backup with per-entry validation. |
| **Reset Settings** | — | Resets App, Overlay, and Free Canvas preferences to defaults after confirmation (keeps your saved drawings and imported fonts). |

</details>

---

## 💡 Tips & FAQ

<details>
<summary><strong>Click to expand common questions & tips</strong></summary>

- **Can I switch between dark and light mode without losing black ink?**  
  Yes! Ink colors adapt automatically when your system theme changes while preserving your chosen light and dark paper colors.
- **Where are my exported files saved?**  
  By default, everything goes to `Downloads/ScreenCanvas`. You can pick any folder under **Settings → Free Canvas → Saves → Save Export Location**.
- **Does Screen Canvas need internet access or an account?**  
  No. All drawing, saves, PDF rendering, font imports, and backups stay 100% private on your device.
- **What is the hidden Water Canvas game?**  
  Tap the version pill at the bottom of the Main Menu 7 times to unlock it, then pull upward past the bottom of the Main Menu to play a relaxing water-pouring physics puzzle (portrait mode). Long-press the version pill after unlocking to reset it.

</details>

---

## 🗒️ Changelog

### 2.7.3 (Latest)
- 🧮 **Upgraded 2D Brush Math Detection:** Rebuilt the brush math analyzer around the last **20 strokes** anchored on the drawn `=` line of sight, fixing **1-stroke and 2-stroke radicals (`√`)**, **fractions containing radicals** (e.g., `√(169)/4 = 3.25` with `/` always shown), **multi-digit superscripts** (e.g., `2¹⁰`), stricter diagonal/dot/paren rejection so `0`, `x`, and `p` are never misclassified, and a safeguard preventing equations like `p²=1` from collapsing to `e = 2.718282`.
- 📐 **Native LaTeX Math Rendering in Popups:** The math detection pill (in both **Free Canvas** and the **Overlay**) now renders formulas with a crisp offline **LaTeX renderer** — showing stacked fractions, properly drawn radical roofs, raised exponents, absolute-value bars, `π`, `±`, and italic variables instead of plain text like `√(169)/4`.
- ✍️ **Cursive `x`, `y` & Other Letters:** Both handwriting/text and 2D brush recognition now detect **cursive `x`** (`)(`, `χ`, `×` in equations, `𝑥`), **cursive `y`** (`u`-cup + descender, `γ`, `υ`, `𝑦`), and Unicode script/italic/Greek-lookalike English letters (`a`–`z`, `A`–`Z`).
- ⌨️ **Keyboard Repeated Superscripts & Multiline Detection:** Typing Unicode superscripts (`¹ ² ³ ⁴ ⁵ ...`) in a textbox now works as power shorthand — including consecutive multi-digit exponents like `2¹²=` → `4096` — on any line in a multiline textbox.
- 🪟 **Free Canvas Sub-Popup Closing Animation:** Restored the generous slide-down + fade-out closing animation (without the bottom-edge fade wipe) for Free Canvas's overlay sub-popups while keeping the edge-fade wipe strictly on the over-the-screen overlay.

### 2.7.2
- 🧽 **Erased Drawings Forgotten Immediately:** Brush math detection in both **Free Canvas** and the **Overlay** now immediately forgets strokes removed by the **stroke eraser**, covered by the **area eraser**, cleared with **Clear Canvas**, or changed via **Undo/Redo** and canvas resets — no more stale erased ink breaking new expressions.
- ➗ **Fixed Powers Inside Fractions (e.g., `2²` in Denominators):** Improved fraction and superscript grouping so exponents drawn inside denominators or numerators (even when close to the base digit, brushing near the fraction bar, slightly overhanging the bar, or written small) stay separated and detected as powers instead of collapsing to the base digit. Also merges consecutive superscript digits (like `2¹⁰`).

### 2.7.1
- 🖌️ **Fixed 2D Brush Math Detection (Canvas, PDF & Overlay):** Fixed a bug where the brush math analyzer cancelled itself immediately before finishing recognition; made detection scale-invariant across zoomed infinite canvases, paged canvases, and PDFs (removing hardcoded size limits); fixed stroke timestamp tracking and ML Kit math-symbol preservation (`×`, `÷`, `−`, `√`, `π`, superscripts); added `÷` dot-bar-dot recognition and crossed-bar guards so `+` isn't mistaken for a fraction; and stopped transient model-status check failures from falsely prompting a download.
- 🪟 **Over-the-Screen Overlay Math & Toggle Placement:** Added 2D brush math detection directly to the floating **Overlay** with a dedicated non-focusable top result pill (tap to insert handwritten-style undoable strokes, swipe or wait 5 seconds to dismiss). The **Mathematical Functions Detection** toggle now appears in **Overlay → Tools**, **Free Canvas → Tools**, and merges into **General → Tools** when **Sync Settings** is on.
- 🔤 **Any Single-Letter Equation Variable:** Equations in handwriting, keyboard text, and brush drawing now detect and solve for **any single English letter** (e.g., `n`, `a`, `y`, `t`, `r`, `m`), not just `x`, while keeping `π` and `e` as constants. Handwritten stroke output now includes vector glyphs for every English letter `a`–`z`.
- ☑️ **Forgiving Checkbox Square Gesture:** Drawing a checkbox square on an empty textbox now tolerates small corner gaps, slight overshoot, wobbly edges, and fast strokes while still ignoring circles and ovals.

### 2.7.0
- 🧮 **Mathematical Functions Detection (Handwriting Pad):** Write arithmetic, `sqrt(...)`, `sin`/`cos`/`tan` (degrees default), `log`/`ln`, `π`, `e`, or single-variable `x` equations followed by `=` in English (or Persian digits with `+ - × ÷ / ^`) to pop up **Mathematical result: [expression = result]**. Tap to insert plain text, swipe away, or ignore for 3 seconds to dismiss.
- ✍️ **2D Brush Math Detection (Free Canvas):** Draw math directly with the brush — including fractions, radicals (`√`), superscript exponents, `π`, trig/log functions, and `x` equations — ending with `=`. Uses an ephemeral rolling buffer of your last 25 strokes, prompts to download the English Digital Ink model if missing, solves equations (formatting symmetric roots as `x=±3`), and inserts the answer as **handwritten-style undoable strokes** right after `=`!
- 🎛️ **New Toggle in Tools Settings:** Added **Mathematical Functions Detection** (OFF by default; enabling it prompts to download the English Digital Ink model if not yet installed) directly above **Relative Size Scaling** in both Free Canvas Settings and Main Menu Settings / Search (also included in XML settings backups).
- 🗂️ **Handwriting Models in Main Menu Settings:** Fixed the **Handwriting Detection → Models List** section so it now appears in **both** Free Canvas Settings and Main Menu Settings / Search, powered by one shared live model status store.
- ☑️ **Per-Line RTL / LTR Checkboxes:** Checkboxed lines in a text box now place the rounded square on the **right** when that line starts with Persian/Arabic and on the **left** when it starts with English — per line, not per textbox.

### 2.6.3
- 🇮🇷 **Persian + English Handwriting Models:** The initial download popup now lets you choose **English**, **Persian**, or **both** offline Digital Ink models — downloading both back-to-back with live progress and speed.
- ↔️ **RTL Persian Handwriting Pad & Switcher:** When writing in Persian, previous words slide **to the right** instead of left. A new circular **`En` / `فا`** language switcher replaces the old Undo button (automatically hidden when only one model is downloaded), stays independent of the app language after initial launch, and removes the old `EN · Local` overlay badge.
- ↵ **Newline Button:** Added a circular **Next Line** (`↵`) button to the left of the language switcher so you can start a new line right from the handwriting pad.
- ☑️ **Smart Checkbox Gesture:** Drawing a **square or rounded square** on an empty text box (before the first character) automatically turns on **Checkbox every line** for that box.
- 🗂️ **Handwriting Models List in Text Settings:** Moved model management out of long-pressing **Handwrite** into **Free Canvas Settings → Text → Handwriting Detection → Models List**, with circular Download / red Trash buttons for both Persian and English.
- 🔙 **Predictive Back & Keyboard Fixes:** Added a top drag handle, swipe-down dismiss, and predictive back slide-down animation to the handwriting model download and delete dialogs, and fixed tapping a text box to open the keyboard so it cleanly closes the handwriting pad.

### 2.6.2
- ⏳ **Instant Model Loading Popup:** Tapping **Handwrite** when the model isn't ready immediately slides up a loading popup while checking model status and download metadata, with clear error handling if retrieval fails.
- 🤫 **Safer Hold on Handwrite:** Long-pressing **Handwrite** now slides up the delete-model popup immediately when the model is installed, and silently does nothing if the model isn't downloaded yet.
- 🌍 **Clearer Region vs. Network Errors:** Download popups now distinguish HTTP `403` / region-restricted errors from general internet connection issues (without raw Java exception text).
- ✍️ **Cleaner Handwriting Pad:** The `EN · Local` badge now fades away automatically after 3 seconds, and previous strokes sliding left use an opaque dimmed color so overlapping lines (like `i` over `H`) no longer darken at intersections.
- 👆 **Double-Tap Handwrite Shortcut:** Double-tapping a textbox now opens the Handwriting Pad directly with a helpful toast notification, while tapping the **Handwrite** button itself opens silently without a toast.
- 📤 **Scoped Sharing & Slide-Up Import Popups:** Screen Canvas now appears in Android's Share / Open-With menus strictly for **XML**, **DCF**, **ZIP**, **PDF**, and **image** files — validating Settings XML exports before asking to restore, accepting `.zip` files with valid DCF structure for canvas import, keeping PDF View-Only vs. Edit choices, and letting you place shared images onto a new **Infinite** or **Paged** canvas.
- #️⃣ **Regular Grid Default:** Both Free Canvas and Water Canvas now default to the spacious regular **Grid** background.

### 2.6.1
- 📌 **Pinned Handwrite & Delete Buttons:** **Handwrite** and **Delete** in **Text Settings** now stay pinned at the bottom of the popup instead of scrolling out of view, making them quick to tap anytime.
- 🧹 **Cleaner Behavior Section:** Removed the extra divider lines above and below the **Behavior** title and checkbox toggle in **Text Settings**.
- 🗑️ **Hold Handwrite to Delete Model:** Press and hold the **Handwrite** button to open a confirmation popup to delete the downloaded English handwriting model. Once removed, tapping **Handwrite** again prompts you to download it fresh.
- ⚡ **Live Download Speed & Cleaner Progress Popup:** Fixed the handwriting model download speed getting stuck on *"Connecting…"* until completion — it now updates live against the real ~10 MB download size, and the extra *Remaining* readout has been removed for a cleaner layout.
- 💬 **Friendlier Download Errors:** Removed raw technical error codes from the download failure popup, showing only a clear message with **Cancel** and **Retry**. *(Note: Google hosts this model exclusively on `dl.google.com` with no official mirror, so a VPN is needed once if your region blocks Google downloads; afterward, recognition works 100% offline.)*

<details>
<summary><strong>Click to expand previous versions (2.6.0 → 2.0.0)</strong></summary>

### 2.6.0
- ✍️ **New Handwrite Pad for Text Boxes:** Open any text box's **Text Settings** and tap the new **Handwrite** button (right above **Delete**) to slide up a keyboard-style writing pad with frosted-glass popup blur. Write English words or punctuation using your text box's color — after a 1-second pause, Screen Canvas recognizes the words **locally on your device**, inserts them with smart spacing, and slides your old strokes softly to the left before clearing them as you keep writing.
- 📥 **On-Demand Model Download Popup:** The English handwriting model (`~10 MB` download / `~22 MB` installed) is **not bundled** inside the app. The first time you tap **Handwrite**, a frosted-glass popup displays the download source (**Google ML Kit · en-US Digital Ink**) and estimated size. Tap **Download** to track real-time progress with a progress bar, remaining size, and download speed, then tap the wide **Done** button once installed to jump right into handwriting — everything runs offline locally afterward.
- 🛡️ **Fixed Startup Crash & Reduced APK Size:** Fixed a release-build startup crash affecting both the app and its background service by moving ML Kit initialization off app launch (lazy-loaded only when using **Handwrite**) and preserving required reflection constructors under R8. Release builds now also ship only phone CPU architectures (`arm64-v8a` / `armeabi-v7a`) with compressed native libraries, trimming ~24 MB from the universal APK.
- ↩️ **Matched-Height Undo, Backspace & Close Controls:** The circular **Undo** button (left of **Close**) and circular **Backspace** button (right of **Close**) now match the exact height of the wide **Close** button for comfortable tapping. Undo restores the last word detection's strokes, Backspace clears unfinished strokes or removes the last detected word, and **Close** slides the pad down, unselects the text box, and returns to your previous drawing tool.
- 📦 **Tighter Insert Menu Spacing:** Reduced the extra gap between **Append Page**, **Remove Page**, and **Insert Image** inside **Quick Actions** so they match the crisp spacing in **Bookmarks**.

### 2.5.4
- 🎯 **Fixed Paged Canvas Drawing Offset on Page 3+:** Fixed a bug where strokes on later pages of a Paged Canvas jumped noticeably below your finger (and drew a stray line downward from where you touched), getting worse on each page. Every page now tracks its own vertical coordinates reliably from touch-down to lift-off.
- 🔖 **Exact Bookmark Page Landing:** Jumping to a page bookmark on Paged or PDF canvases now lines up the top of the page cleanly `10 px` below the top bar so nothing gets hidden underneath it.
- 👁️ **Smarter View-Only PDF Mode:** Opening a saved PDF as **View-Only** from inside the app now hides the unneeded **Save / Import To Edit** buttons and plays the normal back animation to the Main Menu. Opening a shared PDF directly from another app keeps **Import To Edit** available and closes the app straight away when you swipe back.
- 🎨 **Matching Overlay Button Colors:** The **Show Overlay** / **Hide Overlay** button on the Main Menu card now uses the exact same colors as the smaller button in the top bar.
- 🔤 **Smarter Multi-Font Imports:** Selecting multiple fonts together (like `Raleway` and `Raleway-Italic`) now groups regular, bold, italic, and bold-italic styles into one family automatically — even if added in separate batches. Variable fonts now keep only the needed upright/italic shapes instead of storing every weight.
- 🖼️ **Reset & New Canvas Clear Images Properly:** Clicking **Reset Canvas** or creating a new Infinite Canvas now removes any previously placed images along with strokes and text.
- 🛡️ **No Surprise Overlay Launch After Permission:** Granting *Display over other apps* from the initial permission prompt no longer launches the overlay automatically — you choose when to tap **Show Overlay**.

### 2.5.3
- 🌫️ **Remove Page Popup Blur Fix:** The **Remove Page** confirmation popup now blurs the canvas behind it properly whenever blur is enabled.
- 📥 **More Reliable Drag & Drop:** Fixed drag-and-drop failing on files shared from Android apps with random numeric names and no file extensions — Screen Canvas now recognizes their real file type automatically and imports them smoothly.

### 2.5.2
- 🎮 **Water Canvas Backup & Restore:** Exporting your settings now saves whether Water Canvas is unlocked/enabled along with your current level, score, difficulty, and progress. Importing restores them automatically while still reading older backups safely.
- 📐 **Persian Scrollbar Alignment Fix:** Fixed the Free Canvas scrollbar sitting too far from the left edge when using Persian (RTL) in both portrait and landscape.

### 2.5.1
- 📦 **Smaller Release Edition:** Moved from debug builds to a sleeker release edition with unused code and resources removed automatically.
- ⚡ **Faster, Lighter Startup:** Trimmed heavy background preloading so the app launches quickly, stays snappy while loading extra screens lazily, and clears old image caches cleanly after updates.
- 📄 **Add & Remove Pages in PDFs:** Unlocked **Canvas Settings** inside editable PDFs and added **Append Page** and **Remove Page** to Quick Actions (removing a PDF page leaves your original file untouched).
- ✨ **Blur & Visual Polish:** Added popup blur to drag-and-drop screens, added missing header styling and close button to **Image Settings**, enlarged the save name inside **Save Info**, fixed a Persian landscape animation glitch, and let you draw freely over zoomed-in images or text boxes filling the screen.
- 🧹 **Cleanup:** Removed outdated pre-2.0 upgrade helpers, obsolete image warning messages, and unused extra font weights.

### 2.5.0
- 🖼️ **Images in Free Canvas:** Insert photos straight from Android's Photo Picker, move/pinch/rotate/delete them like text boxes, layer them naturally with strokes and text, and **long-press** for non-destructive 4-side cropping and **Rounded Corners**.
- 💾 **Portable Images in `.dcf` Backups:** Saved canvases and `.dcf` packages now carry your placed images cleanly.
- 🗑️ **Auto-Remove Empty Pages Toggle:** Added a toggle under Paged Canvas settings to control automatic cleanup of extra blank edge pages.
- 📥 **Drag & Drop Support:** Drag PDFs, `.dcf` files, images, Settings XML backups, or custom fonts right into Screen Canvas with a clean review popup.
- 🔖 **Tidier Quick Actions:** Refined spacing between bookmark pills and the **Add/Remove Bookmark** button.

### 2.4.6
- 👁️ **Import To Edit in Quick Actions & Save Info:** Added **Import To Edit** directly inside Quick Actions and Save Info when reading a PDF in view-only mode.
- ⬅️ **Cleaner Button Alignment:** Left-aligned **Save Now** and **Import To Edit** in Quick Actions so every row lines up nicely.
- 🔖 **Smart Bookmark Toggle:** **Add Bookmark** automatically switches to **Remove Bookmark** when you're already on a bookmarked page or spot.
- 🎮 **Fairer Water Canvas Levels:** Increased gaps between obstacles on higher levels and calmed down the moving catch box on **Easy** (stays still) and **Medium** (gentle movement later on).

### 2.4.5
- 📦 **Quick Actions Spacing:** Tightened padding and gaps in Quick Actions for a cleaner, easier-to-scan menu.
- ⚡ **Lighter Fast Startup:** Kept startup caches lean and automatically clears background memory when you switch apps.
- 🔄 **Smart Cache Checks:** Automatically refreshes cached menu icons and save previews whenever Screen Canvas updates.

### 2.4.4
- ➖ **Cleaner Settings Underlines:** Kept section underlines strictly under group titles for a tidier look.
- ✨ **Snappier Viewpoint Marker:** The infinite-canvas **Viewpoint Change Marker** now fades in and out smoothly in `300ms`.
- 🔖 **Bookmarks in Quick Actions:** Added a compact **Bookmarks** list and quick **Add Bookmark** button right at the bottom of Quick Actions.
- 🔘 **Balanced Save Now Button:** Matched **Save Now** inside Save Info to the same bold pill style as the other buttons.

### 2.4.3
- ♾️ **Infinite Canvas Settings Group:** Grouped infinite-canvas options neatly between **General** and **Paged Canvas**.
- 🧭 **Viewpoint Change Marker:** Added an optional fading border showing where your view was before moving around an infinite canvas.
- 📌 **Protected Manual Pages:** Pages you add yourself with **Append Page** are never deleted automatically.
- ↩️ **Persian Quick Actions Fix:** Fixed Quick Actions alignment when using Persian (RTL) in portrait mode.

### 2.4.2
- 🎞️ **Smooth Empty-Page Cleanup:** Extra blank edge pages now fade out gently while the camera glides smoothly into place.
- 📐 **Better Quick Actions Clearance:** Gave Quick Actions comfortable breathing room outside the top bar in portrait and landscape.
- 🎨 **Clearer Paged Canvas Button:** Improved contrast on **Create a Paged Canvas** in the **New** menu.
- 🔖 **Coordinate Bookmarks & Temporary Save Info:** Infinite canvases now bookmark `(x,y)` coordinates, and holding the title works even before your first save.

### 2.4.1
- 🔄 **Swapped Top Bar Actions:** Tap the canvas title for **Quick Actions** and hold it for **Save Info**, with a crisp highlight until you release.
- 🫧 **Bouncier Pill Quick Actions:** Restyled Quick Actions as compact bouncing pills with smooth staggered entrances.
- ✍️ **Live Cross-Page Drawing:** Strokes near the seam between pages now show up live on every touched page as you draw.
- 🧹 **Automatic Edge Page Cleanup:** Paged canvases automatically keep at most one blank page at the start and end while leaving middle blanks alone.
- 🎯 **Perfect Centering at Any Zoom:** **Center Viewpoint** now smoothly places `(0, 0)` dead-center at every zoom level and cancels right away if you touch the screen.

### 2.4.0
- ♾️ **Infinite Canvas Overhaul:** Standard canvases are now truly infinite around `(0, 0)` with tight image exports.
- 📄 **Paged Canvas Mode:** Added structured multi-page canvases (`A3` / `A4` / `A5`, rotation, Seamless/Separated views, **Auto-Add Pages**, and PDF export).
- 🗂️ **New Canvas Menu:** Added separate **Create an Infinite Canvas** and **Create a Paged Canvas** buttons while automatically migrating older saves.
- ⚙️ **Redesigned Canvas Settings:** Grouped General and Paged Canvas controls cleanly with visual spacing previews.
- ⚡ **Quick Actions Menu:** Introduced a compact dropdown menu for saving, centering, appending pages, and quick actions.

### 2.3.8
- 🌐 **All System Shortcuts Translated:** **Show Overlay**, **Free Canvas**, and **Water Canvas** shortcuts all translate cleanly between English and **فارسی**.
- 🔄 **Stable Independent Auto-Rotation:** Fixed rapid portrait ↔ landscape flickering when independent rotation is enabled.
- 📌 **Fixed Left Landscape Top Bar in Persian:** Kept landscape navigation bars pinned on the left edge in RTL mode.
- 🌍 **App Language Title & Globe Icon:** Added a clear **App Language** header above the language buttons.
- 🎯 **Visible Vertical Overlay in Persian:** Fixed the vertical Free Canvas toolbar disappearing off-screen in RTL mode.
- 📏 **Localized Pixel Units (`پیکسل`):** Translated `px` units across settings and popups when **فارسی** is selected.
- 🔍 **2× Further Free Canvas Zoom-Out:** Lowered minimum zoom to `0.125×`.

### 2.3.7
- ✋ **Persian Active Gesture Count Pill:** Translated the `X active` gesture badge into Persian.
- ⚡ **No Flash When Switching Language:** Switching between **English** and **فارسی** updates smoothly without flashing.

### 2.3.6
- 🌐 **Cleaner Language Selector & Auto-Detect:** Automatically selects **فارسی** on fresh installs when the device language is Persian.
- 🔤 **Lighter Rubik Typography:** Switched Persian UI and built-in **Rubik** font to lighter, cleaner weights.
- 👉 **Consistent Overlay Position:** Fixed default toolbar placement in Persian RTL.
- ✋ **Translated Gestures, Tile & Shortcuts:** Full Persian localization for gesture settings, Quick Settings tile, and shortcuts.
- 📁 **Smart Path Direction:** Kept English folder paths readable inside Persian layouts.

### 2.3.5
- 🌐 **English & Persian (فارسی) Language Support:** Added live switching between **English** and **فارسی**.
- ↩️ **Full RTL Layout & Translation:** Complete Persian UI with right-to-left layout support.
- 🔤 **Bundled Rubik Font:** Added **Rubik** for Persian UI and Free Canvas text boxes.

### 2.3.4
- 🔍 **Re-Baselined Zoom (`1.0×`):** Made the comfortable default view `1.0×` for extra zoom-in headroom.
- ✍️ **Seamless Text Box Editing:** Text editors now match placed box sizes smoothly as you type.
- 🎯 **Centered Initial Text Placement:** New text boxes open centered in the clear canvas area.
- 🔘 **Two New Dot Grid Templates:** Added **Large Dots** and **Densely Spaced Large Dots**.
- 🫧 **Zero-Drift Bubble Collapse:** Fixed vertical shift when collapsing and re-expanding the overlay bubble.

### 2.3.3
- 🔍 **Comfortable Default Zoom:** Fresh canvases open comfortably zoomed in.
- ⌨️ **Enter Key in Text Boxes:** Fixed newline insertion directly from the keyboard.

### 2.3.2
- 🔍 **Search Popup Top Bar Blur:** Search popup now blurs the Main Menu top bar cleanly.
- ✨ **Smooth Saves Box Animations:** New saves fade and scale in with bouncy spring resizing.
- 🫧 **High-Contrast Collapsed Bubble Icons:** Added crisp contrast outlines for dark/light brush colors.
- ⚡ **Broader Fast Startup Warm-Up:** Faster first-launch readiness inside Free Canvas.
- 📄 **Much Faster Large PDF Exports:** Leaves untouched pages intact while exporting annotated pages cleanly.

### 2.3.1
- ✅ **Cleaner Textbox Behavior & Icons:** Refreshed checklist icon and clearer checked strikethrough opacity.
- 🫧 **Bubble Refinements & Rotation Fix:** Fixed bubble positioning after rotating the screen.
- 📊 **Progress Bars for Every Export:** Added exporting progress feedback across PNG, PDF, and `.dcf`.
- 🖼️ **Square, Cached PDF Icons:** Faster Main Menu thumbnails for PDF saves.

### 2.3.0
- ✨ **Per-textbox Checkboxes:** Add interactive checklists to any text box.
- 〰️ **Checkbox Line Styles:** Pick **Squiggly**, **Straight**, or **Dashed** checked lines.
- 💾 **Import/Export Settings (XML):** Back up and restore app settings with validation.
- 🫧 **Appearance Subsections & Auto Collapse:** Double-click and 5-second auto-collapse options with centered overlay placement.
- 📂 **Main Menu Save Long-Press Menu:** Rename, export, delete, or view PDFs directly from the Main Menu.
- ⚡ **Fast Startup:** Optional lightweight background service for faster relaunches.
- ✋ **Persistent Touch Mode:** Touch Mode stays on across canvas switches until you pick a drawing tool.

### 2.2.12
- ✨ Fixed end-of-animation flickering when closing Free Canvas and made the Main Menu top bar slide in cleanly.

### 2.2.11
- ✨ Eliminated predictive-back flicker and added popup blur to the PDF export warning dialog.

### 2.2.10
- ✨ Improved back dismissal, closing animations, Undo/Redo tap safety, Touch Mode toggling, and PDF export warning.

### 2.2.9
- 🌫️ Unified backdrop blur across all bars, overlays, and popups.

### 2.2.8
- ✨ Refined Free Canvas closing animations and fixed Gesture Settings blur flicker.

### 2.2.7
- ⌨️ Added frame-by-frame predictive back keyboard dismissal and viewport-aware closing animations.

### 2.2.6
- 🫧 Added double-tap overlay collapse, long-press default color ring, and faster save previews.

### 2.2.5
- 🔍 Added morphing **Search settings** popup with swipe-down dismissal.

### 2.2.4
- 🌫️ Pixel-aligned popup blur, always-live overlay blur, and save-slot morph opening animation.

### 2.2.3
- 🖼️ Full-resolution tiled PNG export, **Save Now** inside Save Info, and faster highlighter rendering.

### 2.2.2
- 👁️ Added **Open as View-Only** for PDF saves and faster parallel save loading.

### 2.2.1
- ✨ Refined Overlay preview, floating **New** pill, animated **Sync Settings**, and bouncy group expansion.

### 2.2.0
- 🏠 Redesigned Main Menu into four cards with **Sync Settings**, blur options, and bookmark deletion.

### 2.1.4
- 🔄 Added **Rotate Screen Independently**, **Dotted** & **Densely Dotted** decorations, and portrait status bar auto-hide sync.

### 2.1.3
- ⚡ Smoother first-pixel drawing warmup and quieter Touch Mode toggle.

### 2.1.2
- ⏱️ Shortened top bar auto-hide to 3 seconds and polished Save Info layout.

### 2.1.1
- ✨ Improved predictive back unsaved-changes choreography and tactile title feedback.

### 2.1.0
- ✋ Introduced **Touch Mode**, **Auto-Hide TopBar**, Save Info **Bookmarks**, external **View vs Edit PDF** prompt, and shortcuts.

### 2.0.2
- 💾 Added unsaved-changes prompt when switching saves and prevented stray landscape edge strokes.

### 2.0.1
- 💡 Added **Screen Always-On**, improved arrow snapping, and top-edge stroke cancellation.

### 2.0.0
- 🎉 Official v2.0 release featuring **Free Canvas**, full **PDF annotation**, rich text with custom fonts, `.dcf` packages, smart shapes, Material You design, and the hidden **Water Canvas** Easter egg.

</details>
