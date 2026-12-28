# 🎨 Screen Canvas

Draw, annotate, highlight, check off tasks, and take notes anywhere on Android — right on top of any app with the floating **Overlay**, or inside **Free Canvas**, an expansive infinite workspace with multi-page PDF annotation, rich text boxes with per-line checkboxes, custom fonts, and portable `.dcf` packages.

> **Latest version:** `2.5.3` · **Package:** `com.miladmoro88.screencanvas` · **Author:** MiladMoro88  
> **Developers:** Looking for architecture details, module maps, DataStore keys, signing info, or full engineering history? See **[`README_Technical.md`](./README_Technical.md)**.

---

## ✨ Highlights

- **Floating System-Wide Overlay** — Sketch, underline, highlight, and point over any app, video, browser, or presentation.
- **Pass-Through Touch Mode** — Switch seamlessly between drawing and interacting with the app underneath while keeping your notes visible.
- **Images in Free Canvas** — Insert images straight from Android's zero-permission Photo Picker at the center of your viewport, move/pinch/rotate/delete them with the exact same controls and dashed selection border as text boxes, interleave them naturally with strokes and text, and **long-press any image** to open **Image Settings** with non-destructive 4-side swipe cropping (showing trimmed areas dimmed outside the frame) and a **Rounded Corners** toggle.
- **System-Wide Drag & Drop** — Drag PDFs, `.dcf` canvas packages, images, Settings XML backups, or custom fonts straight over Screen Canvas from another app. A smart parser identifies each file and opens a review popup so you can import them immediately (or drop an image straight onto an editable Free Canvas at the exact drop point).
- **Infinite & Paged Free Canvas** — Choose either a truly **Infinite Canvas** centered on `(0, 0)` (with no scrollbars, coordinate bookmarks, **Center Viewpoint**, and an optional fading **Viewpoint Change Marker**) or a **Paged Canvas** (`A5`/`A4`/`A3` presets, portrait/landscape rotation, optional **Seamless** stacking, **Auto-Add Pages**, and **Auto-Remove Empty Pages** that protects manually appended pages).
- **Quick Actions & Save Info** — Tap the top bar title for a compact **Quick Actions** menu (Save Now / **Import To Edit** in view-only PDF mode, Center Viewpoint, Append Page, Insert Image, and compact **Bookmarks** with **Add/Remove Bookmark** toggle); hold the title for **Save Info** (renaming, temporary save indicator, export, bookmark management, and **Import To Edit** in view-only PDF mode).
- **Smart Checklists & Rich Text** — Place, move, rotate, resize, and format text boxes with bold, italic, underline, strikethrough, adaptive colors, custom fonts, and **per-textbox line checkboxes** (`Squiggly`, `Straight`, or `Dashed` checked styles).
- **Multi-Page PDF Annotation** — Open, view read-only, or edit PDFs directly with sharp zooming, page bookmarks, auto-hiding scrollbar, and `.pdf` export (not available on Infinite Canvases).
- **Smart Shape Auto-Correction** — Draw a rough line, arrow, checkmark, triangle, rectangle, circle, ellipse, star, heart, or polygon and hold still briefly to snap it into a clean (or filled!) shape.
- **Smart Floating Toolbar & Bubble** — Starts centered on the screen, remembers where you dragged it per orientation during your session, supports **double-tap collapse**, and optionally **auto-collapses** into a compact bubble after 5 seconds of inactivity.
- **Fast Startup & Version-Validated Cache** — Keeps a lean warm cache (Main Menu icons, drawables, theme colors, default font, and save index) without holding custom fonts or canvas bitmaps in memory, reports first frame readiness to Android so cold starts stay fast even after the OS reclaims the background process, and validates cached data against the app version automatically.
- **Material You, Blur & Searchable Settings** — Adaptive light/dark themes, expressive spring animations, live or snapshot-tracked frosted-glass blur, **Sync Settings**, **XML Import/Export**, **App Language** (`English` / `فارسی` RTL), and instant settings search.

---

## 🚀 Getting Started

1. **Install the APK** — Download `apk/Screen-Canvas-v2.5.3.apk` and install it on Android 7.0 (API 24) or newer.
2. **Allow Overlay Permission (for Overlay mode)** — Tap **Show Overlay** on the Main Menu and grant *Display over other apps* when prompted. Free Canvas works right away without extra permissions.
3. **Quick Ways to Launch**
   - **Quick Settings Tile:** Add the *Screen Canvas* tile to your notification shade to toggle the floating overlay from anywhere.
   - **Home-Screen Shortcuts:** Long-press the Screen Canvas icon to jump straight into *Show Overlay* or *Free Canvas*.
   - **Open With / Share:** Open or share any `.pdf` or `.dcf` file straight into Screen Canvas from your file manager or messaging app.

---

## 🧭 Using Screen Canvas

### 🏠 Main Menu
The Main Menu organizes everything into four clean cards:
- **Welcome Card** — App icon, title, and a gently shifting Material You gradient.
- **Overlay Card** — Live miniature phone preview matching your orientation, pill direction, and transparency behind the **Show Overlay** / **Stop Overlay** button and a live green/red status pill.
- **Free Canvas Card** — Launches **Free Canvas** with a smooth morph animation (portrait & landscape!) and lists your saved canvases in a scrollable box with a floating **New** pill. **Long-press any save** directly on the Main Menu to rename, export, delete, or open a saved PDF as view-only.
- **Settings Card** — Instant **search pill**, collapsible **App**, **Overlay**, and **Free Canvas** groups, **Sync Settings**, **Import/Export Settings**, and **Reset Settings**.

### 🖌️ Floating Overlay
- **Tools:** Brush, Highlighter, Eraser, Undo, Redo, and **Touch Mode**.
- **On-the-Fly Controls:** Tap an active tool again to adjust thickness, opacity, and colors. Long-press any color swatch to set it as your default (marked with a crisp outer ring).
- **Smart Positioning & Collapse:** Opens centered on the viewport and remembers your last dragged position separately for portrait and landscape during the current session. Drag it anywhere along the edge, double-tap to collapse into a draggable tool bubble, or let it **auto-collapse** after 5 seconds without interaction. Rapid Undo/Redo taps never trigger collapse.

### 📄 Free Canvas & PDF Studio
- **Two Canvas Types:**
  - **Infinite Canvas:** Unbounded workspace centered around `(0, 0)` with no scrollbars, **Center Viewpoint** shortcut in Quick Actions, integer coordinate bookmarks (`(x,y)`), and an optional fading **Viewpoint Change Marker**. Image export crops tightly around drawn content (falling back to the current viewport if either side exceeds `8000 px`).
  - **Paged Canvas:** Multi-page vector canvas defaulting to **A4** (configurable presets **A5 / A4 / A3**, portrait/landscape rotation, optional **Seamless** stacking, and **Auto-Add Pages**). Drawing stays clipped inside pages, consecutive empty pages at the start/end collapse down to one (leaving manually appended pages untouched), and canvases export cleanly to multi-page `.pdf`.
- **Quick Actions & Save Info:** Tap the top bar title to open **Quick Actions** (left-aligned Save Now / **Import To Edit** in view-only PDF mode, Center Viewpoint on infinite canvases, Append Page / Insert Image outside view-only mode, compact **Bookmarks** pills, and a smart **Add Bookmark / Remove Bookmark** toggle). Hold the top bar title to open **Save Info** (showing a *Temporary Save* label on unsaved canvases, or **Import To Edit** in place of Save Now on view-only PDFs).
- **Paper & Patterns:** Choose from 8 paper presets or any custom color, with *Blank*, *Close / Normal / Far Lines*, *Small / Big Grid*, *Dotted*, *Densely Dotted*, *Large Dots*, and *Densely Spaced Large Dots* styles (*Solid*, *Dashed*, or *Dotted* line types).
- **Text Boxes & Checkboxes:** Tap **Text (T)** to create a box, tap to select, double-tap to edit, drag/pinch/twist to move, resize, or rotate, and drop on the trash circle to delete.
  - Hold the **Text** button in the overlay pill to toggle **Checkbox every line** for new boxes.
  - Hold any placed text box to open its dedicated style menu with **Behavior → Checkbox every line**.
  - Tap a checkbox to check/uncheck just that line without selecting the text box — checked lines draw a toned-down **Squiggly**, **Straight**, or **Dashed** strikethrough.
- **Touch Mode Persistence:** Switching between saves or creating a new canvas keeps Touch Mode active if you turned it on; picking a drawing tool returns to drawing.
- **PDF View & Editing:** Choose **View the PDF** (read-only) or **Edit the PDF** when opening external PDFs. Use **Import To Edit** from the top bar, Quick Actions, or Save Info to turn a view-only PDF into an editable save. Manage named page bookmarks, jump straight to any page, or long-press any saved PDF on the Main Menu to open it as **View-Only**.
- **Auto Save & Auto-Hide Top Bar:** Active saves auto-save every 30 seconds by default, and the top bar tucks away after 3 seconds of inactivity when enabled.

### ✨ Smart Shapes, Gestures & Backups
- **Hold to Snap Shapes:** Pause briefly at the end of a stroke to snap lines, arrows, checkmarks, polygons, stars, hearts, circles, and ellipses — or scribble inside a closed loop and hold to fill it.
- **Multi-Touch Gestures:** Configure 2-, 3-, and 4-finger gestures independently for Overlay and Free Canvas (two fingers stay reserved for pan/zoom inside Free Canvas).
- **Blur Modes:** **Enable Blur** adds frosted glass everywhere (always live on bars and overlays). **Enhanced Blur** upgrades popups to continuous live blur; when off, popups use crisp, pixel-aligned snapshot blur.
- **Import / Export Settings:** Back up all App, Overlay, and Free Canvas settings (excluding the hidden Easter egg, saves, and custom fonts) to `Settings_[date_time].xml`, or restore with automatic per-setting validation.

---

## ⚙️ Complete Settings Reference

Every setting in Screen Canvas is listed below. You can also find any option instantly using the **Search settings** bar on the Main Menu.

### 📱 App Settings (Main Menu → App)

| Setting | Default | What It Does |
| :--- | :---: | :--- |
| **Enable Blur** | On | Adds frosted-glass blur behind popups, top bars, and floating in-app overlays. Turn off for maximum clarity or lower-end devices. |
| **Enhanced Blur** | Off | Sub-setting under *Enable Blur*. When **On**, all popups use continuous live blur. When **Off**, popups use a fast, pixel-aligned static snapshot blur while bars and overlays remain live. |
| **Screen Always-On** | On | Prevents your screen from sleeping while Screen Canvas is open. |
| **Auto-Hide TopBar in Free Canvas** | On | Smoothly hides the Free Canvas top bar (and portrait status bar) after 3 seconds without navigation/bar interaction; reveals on pan, zoom, scroll, or bar tap. |
| **Rotate Screen Independently** | Off | Uses device orientation sensors to rotate Screen Canvas even when Android auto-rotate is locked (paused inside Water Canvas). |
| **Fast Startup** | On | Keeps a lightweight background service running so Screen Canvas opens noticeably faster on relaunch. |
| **Toggle Easter Egg** | Hidden | Appears only after unlocking the hidden Water Canvas mini-game (tap the Main Menu version pill 7 times). Turns the bottom pull-up gesture and Water Canvas launcher shortcut on or off. |

### 🎈 Overlay & Appearance Settings (Main Menu → Overlay, or General when synced)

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

### 🖼️ Free Canvas Settings (Main Menu → Free Canvas, or inside Free Canvas)

| Subgroup | Setting | Default | What It Does |
| :--- | :--- | :---: | :--- |
| **Canvas** | **Canvas Background** | White / Dark | Pick from 8 curated paper presets or any custom color. Locked automatically while viewing an imported PDF. |
| **Canvas** | **Page Decoration** | Large Grid | Choose *Blank*, *Close / Normal / Far Lines*, *Small / Big Grid*, *Dotted*, or *Densely Dotted*. |
| **Canvas** | **Canvas Decoration Type** | Solid | Switches lined/grid decorations between *Solid*, *Dashed*, and *Dotted* (hidden on dot grids and Blank). |
| **Appearance** | *Same as Overlay above* | — | Shares **Expanded Overlay** (*Direction*, *LTR*, *Size*, *Transparency*) and **Collapsed Bubble** (*Double-Click To Collapse*, *Auto Collapse*). Synced live when **Sync Settings** is on. |
| **Brush / Highlighter / Eraser** | *Same as Overlay above* | — | Brush size & palette, Highlighter size, opacity & palette, Eraser size & Stroke Eraser. Synced live when **Sync Settings** is on. |
| **Text** | **Text Size** | `44px` | Default size for newly created text boxes (`16px`–`120px`). Placed text popups allow up to `250px` (or larger via pinch). |
| **Text** | **Text Palette** | Adaptive + 4 | Slot 0 is **Adaptive Text Color** (automatically dark on light paper, light on dark paper; tap for info, long-press to select). Slots 1–4 are customizable; long-press any swatch to make it default. |
| **Text** | **Checkbox Checked Line Style** | Squiggly | Controls the strikethrough line style drawn over checked lines across all text boxes: **Squiggly**, **Straight**, or **Dashed** (rendering only; never alters saved files). |
| **Text** | **Default Font** | System Font | Pick among 7 built-in fonts or any imported `.ttf`/`.otf`/`.ttc`/`.woff` font family. Tap **Import Font** to add new fonts or the trash icon to delete custom ones. |
| **Saves** | **Auto Save** | On | Automatically saves changes on the active save slot every 30 seconds without interrupting typing. |
| **Saves** | **Auto-Save Manual Saves Only** | Off | Sub-setting under *Auto Save*. When **On**, skips blank initial canvases and only auto-saves slots you manually saved, loaded, or imported. |
| **Saves** | **Save Viewpoint Location** | On | Remembers and restores your last pan and zoom position per save slot. |
| **Saves** | **Save Export Location** | `Downloads/ScreenCanvas` | Choose a custom folder for exported PNGs, PDFs, `.dcf` files, and settings XML backups, or reset to default. |
| **Saves** | **Preserve Canvas Background** | On | Saves each canvas with its own paper color. When **Off**, only drawings are saved and your current background is used. Disabled on PDF saves. |
| **Tools** | **Relative Size Scaling** | On | Keeps brush, highlighter, eraser, and newly placed text looking the same physical size on screen regardless of zoom level. |
| **Tools** | **Gestures** | 3F/4F presets | Customize 3- and 4-finger gestures for Free Canvas (2-finger gestures remain reserved for pan/zoom). Always kept separate from Overlay gestures. |
| **Tools** | **Shape Auto-Correction / Align to 8 Axis** | On / On | Same hold-to-snap and 45° alignment controls as Overlay. Synced live when **Sync Settings** is on. |

### 🔗 Global Controls (Main Menu → Settings Card)

| Control | Default | What It Does |
| :--- | :---: | :--- |
| **Search settings** | — | Opens a morphing search popup to locate and edit any App, Overlay, or Free Canvas setting immediately. |
| **Sync Settings** | Off | Merges shared Overlay and Free Canvas settings into a single **General** section (Free Canvas values take priority when enabling). Gestures always stay separate. |
| **Import/Export Settings** | — | Export all settings to `Settings_[date_time].xml` or import a backup with per-entry validation and an error summary if any entry is invalid. |
| **Reset Settings** | — | Resets App, Overlay, and Free Canvas preferences to defaults after confirmation (keeps your saved drawings and imported fonts). |

---

## 💡 Tips & FAQ

- **Can I switch between dark and light mode without losing black ink?**  
  Yes! Ink colors adapt automatically when your system theme changes while preserving your chosen light and dark paper colors.
- **Where are my exported files saved?**  
  By default, everything goes to `Downloads/ScreenCanvas`. You can pick any folder under **Settings → Free Canvas → Saves → Save Export Location**.
- **Does Screen Canvas need internet access or an account?**  
  No. All drawing, saves, PDF rendering, font imports, and backups stay 100% private on your device.
- **What is the hidden Water Canvas game?**  
  Tap the version pill at the bottom of the Main Menu 7 times to unlock it, then pull upward past the bottom of the Main Menu to play a relaxing water-pouring physics puzzle (portrait mode). Long-press the version pill after unlocking to reset it.

---

## 🗒️ Changelog

### 2.5.3 (Latest)
- **Remove Page Popup Blur Fix:** Fixed the **Remove Page** confirmation popup in Paged Canvas and editable PDF mode so it properly captures and blurs the content behind it under the popup blur category (live with **Enhanced Blur** on, snapshot-tracked when off).
- **Drag & Drop File Detection Fix:** Fixed drag-and-drop failing on Android `content://` files that arrive with numeric provider IDs and no file extensions by properly unwrapping the Activity for drop permissions, snapshotting URIs synchronously on drop, reading real filenames/metadata, streaming dropped files once into a local temp cache for reliable parsing and import, detecting PDFs/images/DCF packages/Settings XML/fonts by magic bytes and ZIP contents, and restoring the missing file extension automatically.

### 2.5.2
- **Water Canvas in Settings XML Backup:** Exporting settings now includes whether Water Canvas is discovered/enabled as well as your Water Canvas progress (level number, score, seed, difficulty, and intro status). Importing a Settings XML restores those values automatically while remaining compatible with older backups that omit them.
- **Persian (RTL) Free Canvas Scrollbar Fix:** Fixed the Free Canvas vertical scrollbar and page indicator being heavily padded away from the left edge when the app language is Persian in both portrait and landscape orientations.

### 2.5.1
- **Release Edition & Smaller APK:** Screen Canvas has moved from debug builds to a **release edition** with release shrinking and unused-resource stripping enabled for a noticeably smaller, cleaner APK.
- **Leaner & Lazier Fast Startup:** Removed custom font and thumbnail bitmap preloading from the Fast Startup process, deferred cache warming onto a low-priority background thread after startup so the app stays responsive, stopped the background service from pointlessly restarting after Android reclaims it, added Android's `reportFullyDrawn()` startup signal, and cleared cached Free Canvas images automatically when the app version changes.
- **PDF Page Management & Canvas Settings:** Unlocked **Canvas Settings** inside PDF canvases and brought **Append Page** to Quick Actions in editable PDF mode (new blank pages follow your Paged Canvas size preset, background color, and decoration without triggering auto-add/auto-remove). Added **Remove Page** directly under **Append Page** in both Paged Canvas and editable PDF modes with a confirmation popup; removing a PDF page only hides it from the canvas layout and leaves the original PDF file untouched.
- **Drag & Drop Blur & UI Polish:** Classified drag-and-drop hover and review popups under the popup blur behavior so they blur smoothly when blur is enabled; added the missing header divider, scroll fade, and tactile close button to **Image Settings**; bumped the save name font size in **Saves Info**; fixed RTL landscape Free Canvas open/close morph label alignment; and disabled drag/pinch selection on zoomed-in images or textboxes covering the entire viewport so you can draw over them and zoom out with two fingers.
- **Legacy Cleanup:** Purged all pre-2.0.0 migration tools (while keeping post-2.0.0 migrations, including the `8000×8000` → infinite `(0, 0)` origin migration), removed obsolete image placeholder compatibility warnings now that images are fully supported, and removed unused Rubik font weights (keeping only the active normal, italic, bold, and bold-italic shapes).

### 2.5.0
- **Images in Free Canvas:** Quick Actions **Insert Image** now opens Android's zero-permission Photo Picker and places the chosen image at the center of your viewport. Selected images use the exact same dashed border, drag-to-move, 2-finger pinch/rotate, drag-to-trash, and undo/redo controls as text boxes, and interleave naturally with strokes and text by drawing order.
- **Image Settings Modal:** Hold any placed image to open **Image Settings** with a large aspect-ratio-matched preview, direct 4-side edge swipe cropping (non-destructive — trimmed areas stay visible outside the crop border under a dimmed scrim), **Reset Crop**, **Delete Image**, and a **Rounded Corners** checkbox (default **On**, updating both preview and placed canvas image).
- **DCF v2 Image Storage & Export:** Placed images persist under `free_canvas_images/` locally and export/import seamlessly inside `.dcf` archives under `Assets/Images/` (with DCF XML bumped to `version="2"`).
- **Auto-Remove Empty Pages Toggle:** Added **Auto-Remove Empty Pages** (default **On**) directly under **Auto-Add Pages** in Paged Canvas settings, Free Canvas Settings, Main Menu Settings, and Settings Search.
- **Quick Actions Bookmark Spacing:** Tightened the gap between the last bookmark button and the **Add/Remove Bookmark** button while keeping it clearly larger than the spacing between bookmark pills.
- **System-Wide Drag & Drop:** Added Android drag-and-drop support across the entire app for PDFs, `.dcf` packages, images (dropped straight at the drop coordinates on an editable Free Canvas, or offering *Open Canvas & Insert* outside one), Settings XML backups, and custom fonts — with a live dashed hover overlay, MIME/extension/magic-byte/ZIP classification, and a Material 3 confirmation popup GUI.

### 2.4.6
- **View-Only PDF Actions in Quick Actions & Save Info** — Added **Import To Edit** (matching the top bar action) under **Save** in Quick Actions and in place of **Save Now** inside Save Info when viewing a PDF in read-only mode, while hiding the **Insert** category (including *Insert Image*) in view-only mode.
- **Left-Aligned Primary Quick Actions Buttons** — Left-aligned the icon and text of **Save Now** and **Import To Edit** inside Quick Actions to match the rest of the menu.
- **Smart Bookmark Toggle & Tighter Bookmark Spacing** — In Quick Actions, **Add Bookmark** automatically changes to **Remove Bookmark** whenever the current page or coordinate is already bookmarked, and spacing between bookmarked page pills is noticeably tighter.
- **Water Canvas High-Level Spacing & Moving Box Difficulty** — Increased minimum spacing between straight, curved, and circular obstacles so high-level puzzles stay fair and navigable even on Easy. **Easy** never has a moving catch box; **Medium (Normal)** keeps slow, small horizontal movement starting at the second level group (L56+); **Hard**, **Extreme**, and **Impossible** remain unchanged.
- **Updated Documentation** — Refreshed `README.md` and `README_Technical.md` to reflect Infinite/Paged canvases, Quick Actions, Viewpoint Change Marker, lightweight Fast Startup caching, Water Canvas tuning, and flexible `.dcf` versioning.

### 2.4.5
- **Tighter Quick Actions Menu Spacing** — Reduced margins and internal padding between buttons and sections in Quick Actions so the menu feels more compact and easier to scan.
- **Truly Lightweight Fast Startup Caching** — Fast Startup now keeps a lean warm cache (theme colors, core Main Menu icons/drawables, save index, default font, up to 4 custom fonts, and up to 6 small thumbnails) while releasing full-resolution PDF pages and native PDF renderers when the app moves to the background or memory gets tight.
- **Version-Validated App & Saves Cache** — Added persistent cache metadata (`app_cache_meta.json`) that validates both normal Main Menu GUI caches and saved-canvas index caches against the current app version, automatically clearing stale cache files and re-caching cleanly after updates.

### 2.4.4
- **Underlines strictly on Settings Group Titles**: Removed thin underlines from individual setting rows (such as *App Language*, *Brush Thickness*, etc.) so only group titles (*General*, *Overlay*, *Free Canvas*, *Infinite Canvas*, *Paged Canvas*, *Expanded Overlay*, *Collapsed Bubble*) display them.
- **Instant 300ms Viewpoint Change Marker fades**: Fade-in now starts immediately when movement begins and completes cleanly in `300ms` without resetting during continuous panning/zooming, and fade-out begins right as movement stops and completes in `300ms`.
- **Bookmarks in Quick Actions**: Added a **Bookmarks** group at the bottom of Quick Actions with dimmer icon-free pill buttons for each saved bookmark (jumping straight to the saved page or coordinate) and an **Add Bookmark** button with a plus icon underneath (matching Save Info behavior).
- **Balanced Save Now button in Save Info**: Updated **Save Now** inside Save Info to match the bold text weight, sizing, shape, and padding of the other Save Info action buttons.

### 2.4.3
- **Infinite Canvas settings group**: Added an **Infinite Canvas** section header with an icon between **General** and **Paged Canvas** inside Free Canvas Canvas settings (with full English/Persian translations and settings search support).
- **Viewpoint Change Marker**: Added an accessibility toggle (off by default) under **Infinite Canvas** that shows a soft, fading gray blurry border marking your previous viewport whenever you pan, zoom, center, or jump around an infinite canvas.
- **Preserved user-appended pages**: Pages you manually add via **Append Page** are now protected from automatic empty-page deletion (including after saving and reopening).
- **Cleaner title underlines**: Restricted thin matching underlines strictly to Settings Group Title Headers inside settings menus and dropdowns, removing them from non-settings cards, Quick Actions, New dialog, and Save Info headers.
- **Quick Actions RTL fix**: Fixed Quick Actions positioning in Persian (RTL) portrait mode so it aligns to the right-side title trigger and stays safely inside screen bounds.

### 2.4.2
- **Smooth empty-page trim animation**: Deleting consecutive empty pages on a Paged Canvas now fades edge pages smoothly and eases the camera (pan and zoom when collapsing to one empty page) into its new position.
- **Quick Actions spacing**: Quick Actions now opens with clear spacing (at least 10px) outside the top bar in both portrait and landscape.
- **Higher-contrast Paged Canvas button**: Updated the **Create a Paged Canvas** button in the **New** dialog with stronger background/text contrast so it reads clearly as active.
- **Consistent underlined icon titles**: Added thin matching underlines beneath icon-and-title headers across Main Menu, Settings, Quick Actions, New dialog, and Save Info.
- **Temporary Save Info**: Long-pressing the Free Canvas top bar title now opens Save Info even before saving, displaying a **Temporary Save** label under **Save Now** that fades out once saved.
- **Infinite Canvas coordinate bookmarks**: Infinite Canvases now bookmark rounded integer coordinates `(coordX,coordY)` instead of page numbers, display `(coordX,coordY)` tags, smoothly teleport on tap, and support renaming (via long-press or the edit button) as well as persistence/DCF export.

### 2.4.1
- **Swapped Top Bar Triggers & Hold Visual:** Clicking the Free Canvas save name/icon now opens **Quick Actions**, while holding (long-pressing) opens **Saves Info** — with a smooth click-style press highlight that stays active until you release and fades out cleanly.
- **Compact Pill Quick Actions & Bouncier Motion:** Restyled every Quick Actions button as a compact pill with tighter padding, matching the **New** button's color scheme for every button except **Save Now**, paired with a livelier spring bounce and staggered section entrances.
- **Live Border Drawing on Paged Canvases:** Drawing near or across the border between two or more pages now updates every touched page live during the stroke instead of waiting until you lift your finger.
- **Brighter Create Paged Canvas Button:** Refreshed the **Paged Canvas** creation button with a brighter, higher-contrast Material You container color distinct from neighboring options.
- **Automatic Edge Empty-Page Trimming:** Paged canvases now keep at most one consecutive empty page at the beginning or end, trimming extras automatically after erasing, deleting text, clearing, undo/redo, or loading while preserving middle empty pages and anchoring existing drawings.
- **Zoom-Independent, Smoother Center Viewpoint:** Creating a new Infinite Canvas save and tapping **Center Viewpoint** now both reliably place `(0, 0)` at the exact middle of the screen across every zoom level (including after opening morph animations), with a silky ease-out glide that cancels immediately if you touch the canvas.

### 2.4.0
- ♾️ **Infinite Canvas Overhaul:** Standard Free Canvases are now truly infinite around `(0, 0)` with no scrollbars. Image exports crop tightly around drawn content and automatically fall back to the current viewport if either side would exceed `8000 px`. PDF export is hidden for infinite canvases.
- 📄 **Paged Canvas Mode:** Create structured multi-page canvases with **A3**, **A4** (default), or **A5** aspect ratios and a **Rotate** toggle. Drawing is clipped cleanly to each page, **Auto-Add Pages** appends a blank page with a fade-in when drawing or adding text on the last page, and PDF export outputs every page with background, decoration, strokes, and text.
- 🗂️ **New Canvas Options & Legacy Migration:** The **New** dialog now offers distinct **Create an Infinite Canvas** and **Create a Paged Canvas** buttons (both keep the **Canvas** badge in Saves). Legacy `8000×8000` saves and `.dcf` files automatically migrate to infinite coordinates around `(0, 0)`.
- ⚙️ **Canvas Settings Redesign:** Organized **Canvas** settings under **General** (`Canvas Background`, `Canvas Decoration`) and **Paged Canvas** (M3E **A3 / A4 / A5** preset selector with rounded-square buttons + Rotate toggle, client-side **Separated / Seamless** visual preview selector, and **Auto-Add Pages** toggle).
- ⚡ **Quick Actions Dropdown Menu:** Long-press the Free Canvas top bar title/icon area (even when titled *"Free Canvas"*) for a compact, haptic-triggered dropdown with **Save Now**, **Center Viewpoint** (infinite canvas only), **Append Page** (paged canvas only), and **Insert Image** (*Coming soon…*). Follows your blur / Enhanced Blur preferences, and tapping outside closes the menu while passing the click straight through.

### 2.3.8
- 🌐 **All System Shortcuts Translated:** **Show Overlay**, **Free Canvas**, and **Water Canvas** home-screen shortcuts are now all managed as dynamic shortcuts so all three translate cleanly between English and **فارسی** without breaking existing shortcuts on upgrade.
- 🔄 **Stable Independent Auto-Rotation:** Fixed rapid portrait ↔ landscape flickering (and mid-rotation crashes) when **Rotate Screen Independently** is on and system auto-rotate is disabled.
- 📌 **Fixed Left Landscape Top Bar in Persian:** Kept the landscape navigation bar on the left edge in **Main Menu**, **Free Canvas**, and **Water Canvas** when **فارسی** is selected.
- 🌍 **App Language Title & Globe Icon:** Added an **App Language** header with a globe icon directly above the `English` / `فارسی` buttons inside **App** settings.
- 🎯 **Visible Vertical Free Canvas Overlay in Persian:** Fixed a bug where the vertical tool overlay disappeared off-screen in **Free Canvas** when **فارسی** was selected.
- 📏 **Localized Pixel Units (`پیکسل`):** Replaced hardcoded `px` labels throughout settings, popups, and search results with **`پیکسل`** when **فارسی** is selected.
- 🔍 **2× Further Free Canvas Zoom-Out:** Halved the minimum zoom limit (`0.25×` → `0.125×`) so you can zoom out twice as far in **Free Canvas**.

### 2.3.7
- ✋ **Persian Active Gesture Count Pill:** The **`X active`** badge in **Gestures** settings now translates cleanly into Persian when **فارسی** is selected.
- ⚡ **No Flash When Switching Language:** Switching between **English** and **فارسی** now updates in place without flashing or recreating the screen.

### 2.3.6
- 🌐 **Cleaner Language Selector & Auto-Detect on First Install:** Removed the extra title above the `English` / `فارسی` buttons inside the **App** settings dropdown. Clean installs now automatically start in **فارسی** when the device's system language is Persian, without overwriting your choice on later launches.
- 🔤 **Lighter Rubik Typography:** Switched Persian UI text and Free Canvas's built-in **Rubik** font to **Rubik Light** for regular text and **Rubik Regular** for bold text so Persian copy looks lighter and cleaner.
- 👉 **Consistent Overlay Position & Water Canvas Bar Order:** Fixed Free Canvas's default floating toolbar appearing on the left in Persian RTL so both overlays default to the **right** side, and kept the **Water Canvas** floating bar button order fixed in RTL mode.
- ✋ **Persian Gesture Settings, Quick Panel & Shortcuts:** Translated all gesture situations, finger tabs, and gesture actions in **Configure Gestures**, plus Quick Settings tile text and system shortcuts (Android 13+ per-app locale sync and localized dynamic shortcuts).
- 📁 **Smart Path Direction:** Export folder and saved-file path labels now pick LTR or RTL from their first strong character so English file paths stay properly readable inside Persian layouts.

### 2.3.5
- 🌐 **English & Persian (فارسی) Language Support:** Added a two-button **App Settings** selector at the end of the **App** settings group (styled like the M3E checkbox line style selector) to switch live between **English** and **فارسی**.
- ↩️ **Full RTL Layout & Complete Persian Translation:** Selecting **فارسی** switches the entire app interface into RTL layout direction with full Persian translations across every screen, dialog, setting, and toast, while keeping your explicit **Overlay Direction** arrangement unchanged.
- 🔤 **Rubik Font (GUI & Free Canvas):** Bundled **Rubik** (with full Persian/Arabic and Latin support) for Persian GUI typography and added **Rubik** as a built-in default font option inside Free Canvas text boxes.

### 2.3.4
- 🔍 **Re-Baselined Zoom (`1.0×`):** The comfortable v2.3.3 default view (`1.5×`) is now treated as **`1.0×`**, keeping the `0.25×`–`40×` range unchanged so you get **1.5× more zoom-in headroom** on Free Canvas.
- ✍️ **Seamless Text Box Editing & Smooth Typing:** Selecting a text box to edit no longer jumps wider or shorter — the editor matches placed text box dimensions and smoothly expands as you type.
- 🎯 **Centered Initial Text Placement:** Newly placed text boxes now center inside the unobstructed canvas area, accounting for both the top bar and the expanded floating overlay pill.
- 🔘 **Two New Dot Grid Templates:** Added **Large Dots** and **Densely Spaced Large Dots** alongside the existing dot templates in Canvas Settings and save previews.
- 🫧 **Zero-Drift Bubble Collapse & Expand:** Fixed a bug where collapsing and re-expanding the overlay bubble on the top half of the screen shifted the overlay upward.

### 2.3.3
- 🔍 **Comfortable Default Zoom:** Opening or resetting a standard **Free Canvas** now starts slightly more zoomed in (`1.5×`), giving you more room to write and draw right away.
- ⌨️ **Enter Key in Text Boxes:** Fixed an issue where editing a Free Canvas text box showed a **Done** button instead of an **Enter** key, so you can now insert new lines (and extra checkbox items) directly from the keyboard.

### 2.3.2
- 🔍 **Search Popup Top Bar Blur:** The Settings search popup now blurs the Main Menu top bar underneath it as well, while keeping the standard popup blur rules (live with **Enhanced Blur** on, snapshot-tracked when off).
- ✨ **Smooth Main Menu Saves Box Animations:** Newly added saves (including the temporary **Save 1** created when opening a fresh Free Canvas) now smoothly fade and scale in, and the saves box itself expands and retracts with a bouncy spring whenever saves are added or deleted.
- 🫧 **High-Contrast Collapsed Bubble Icons:** When the overlay is collapsed into a bubble with a very dark Brush/Highlighter in dark mode or a very light Brush/Highlighter in light mode, the icon now renders with a thin opposite-colored border so it stays easy to see.
- ⚡ **Broader Fast Startup Warm-Up:** **Fast Startup** now also pre-warms theme resources, built-in and imported fonts, shape refinement, text bounds measurement, and drawing pipelines in the background to reduce first-launch stutter inside Free Canvas.
- 📄 **Much Faster Large PDF Exports:** Exporting annotated PDFs to `.pdf` now streams unmodified pages through untouched without re-rendering them, appending compact transparent overlays only on pages you actually drew or typed on.

### 2.3.1
- ✅ **Cleaner Textbox Behavior & Icons:** Styled the **Behavior** section inside the placed text box popup to match other category headers, updated the checkbox toggle icon to a checklist icon in both the Text tool popup and placed text box popup, and increased checked strikethrough line opacity so it stays easy to read while remaining softly translucent.
- 🫧 **Bubble Refinements & Rotation Fix:** Defaulted **Auto Collapse** to **off**, trimmed the collapsed bubble size slightly (still wider than the expanded toolbar and scaling with Small/Medium/Big), and fixed a bug where rotating the device while collapsed as a bubble and rotating back could shift the overlay downward.
- 📊 **Progress Bars for Every Export:** Exporting a **PNG image**, **PDF**, or **.dcf file** now shows the **Exporting...** progress bar for both Free Canvas and PDF canvases—whether started from inside Free Canvas or the Main Menu long-press menu.
- 🖼️ **Square, Lightweight & Cached PDF Icons:** PDF save icons are now generated as crisp, compact **square** thumbnails cached on disk and pre-warmed by **Fast Startup**, cutting icon size and making the Main Menu load much faster.

### 2.3.0
- ✨ **Per-textbox checkboxes:** Add checkboxes to every line of individual text boxes from the Text tool popup or a placed text box's new **Behavior** group. Tap any checkbox to check or uncheck it with a toned-down strikethrough line.
- 〰️ **Checkbox Checked Line Style:** Choose **Squiggly** (default), **Straight**, or **Dashed** checked lines across all text boxes inside Free Canvas **Text** settings.
- 💾 **Import/Export Settings (XML):** Save all App, Overlay, and Free Canvas settings to an XML backup or restore them with clear validation error reporting.
- 🫧 **Appearance Subsections, Double-Click & 5s Auto Collapse:** Organized **Appearance** into **Expanded Overlay** and **Collapsed Bubble**, added toggles for **Double-Click To Collapse** and **Auto Collapse** (5 seconds), gave overlays a centered default position that remembers where you dragged them per orientation during each session, and fixed a bug where tapping the collapsed circle bubble failed to resize the overlay window back open.
- 📂 **Main Menu Save Long-Press Menu:** Press and hold any saved canvas on the Main Menu to rename, export, delete, or open saved PDFs as view-only.
- ⚡ **Fast Startup:** Added a default-ON **Fast Startup** toggle in **App** settings backed by a lightweight background service so the app reopens quickly.
- ✋ **Persistent Touch Mode:** Touch Mode now stays enabled when opening, creating, or switching Free Canvas saves until you choose a drawing tool.
- 📱 **Landscape Closing Animation Parity:** The landscape navigation rail now slides in smoothly alongside Free Canvas's closing animation, matching portrait mode.
- 🎨 **Polish & Fixes:** Defaulted **Enhanced Blur** to off, restored the **Adaptive Text Color** slot with an info popup, fixed the text color selection ring sync, added an `X` close button to the **New** popup, and fixed a crash when swiping down the Settings search popup.

### 2.2.12
- Fixed end-of-animation flickering when closing Free Canvas across all closing variants.
- Main Menu top bar now slides in cleanly at 100% opacity without fading in.

### 2.2.11
- Eliminated the 1-frame Main Menu flicker at the start of Free Canvas predictive back close.
- Made the Main Menu top bar slide-in smoothly frame-paced and reversible with predictive back.
- Added popup blur to the PDF export warning dialog.

### 2.2.10
- Fixed predictive back and standard back dismissal on the **New** dialog and other popups.
- Improved portrait and landscape Free Canvas closing animations for buttons under the top bar or outside the viewport.
- Ignored rapid Undo/Redo taps so they never collapse the toolbar into a bubble.
- Made tapping **Touch Mode** while already active keep Touch Mode on.
- Enabled **Export as PDF** on PDF canvases with a confirmation warning.

### 2.2.9
- Unified backdrop blur across all bars, overlays, and popups (bars and overlays stay live; popups follow **Enhanced Blur** with smooth pixel-aligned snapshot blur when off).

### 2.2.8
- Refined Free Canvas closing animation targeting for buttons under the top bar or off-screen, matching the primary button accent color and hiding the static button until arrival.
- Fixed blur flicker on popups like Gesture Settings when **Enhanced Blur** is enabled.

### 2.2.7
- Added frame-by-frame predictive back keyboard dismissal across Search, Saves, and Save Info popups.
- Added viewport-aware outside closing animations for Free Canvas.

### 2.2.6
- Added double-tap overlay collapse into a compact circular tool bubble.
- Added long-press default color selection ring on all color palettes.
- Added fast startup caching for Main Menu save previews and fixed light-mode modal scrim darkening.

### 2.2.5
- Added morphing **Search settings** popup with swipe-down dismissal.
- Matched PDF close surround color and reset Water Canvas strokes on difficulty changes.

### 2.2.4
- Pixel-aligned static popup blur, always-live Free Canvas overlay blur, and save-slot morph opening animation.

### 2.2.3
- Full-resolution tiled PNG export for tall PDFs with timestamped filenames.
- Added **Save Now** inside Save Info, scrolling screenshot support, and faster highlighter rendering.

### 2.2.2
- Added **Open as View-Only** for PDF saves, full-resolution tiled canvas-to-PDF export, and faster parallel save loading.

### 2.2.1
- Refined Main Menu Overlay preview, floating **New** pill, animated **Sync Settings** merge/split, and bouncy group expansion.

### 2.2.0
- Redesigned Main Menu into four cards (Welcome, Overlay, Free Canvas, Settings) with **Sync Settings**, **Enable Blur** + **Enhanced Blur**, bookmark deletion, and improved shape/highlighter rendering.

### 2.1.4
- Added **Rotate Screen Independently**, **Dotted** & **Densely Dotted** page decorations (default **Large Grid**), portrait status bar auto-hide sync, and dynamic Water Canvas shortcut.

### 2.1.3
- Smoother first-pixel drawing warmup and quieter Touch Mode toggle while the top bar is auto-hidden.

### 2.1.2
- Shortened Free Canvas top bar auto-hide to 3 seconds, moved Touch Mode below Eraser, and polished Save Info headers and bouncy collapses.

### 2.1.1
- Improved predictive back unsaved-changes choreography and tactile top bar title feedback.

### 2.1.0
- Introduced Free Canvas **Touch Mode** (1-finger pan/fling & double-tap zoom), **Auto-Hide TopBar**, clickable Save Info with **Bookmarks**, external **View vs Edit PDF** prompt, **Auto-Save Manual Saves Only**, and direct shortcut launch.

### 2.0.2
- Added unsaved-changes prompt when switching saves and prevented landscape status-bar pull-downs from drawing stray ink.

### 2.0.1
- Added **Screen Always-On**, improved arrow auto-correction, reversible unsaved-changes tracking, and top-edge accidental stroke cancellation.

### 2.0.0
- Official v2.0 release featuring the infinite **Free Canvas** studio, full **PDF annotation**, rich text with custom fonts, `.dcf` portable packages, smart shape auto-correction & fills, Material You design, and the hidden **Water Canvas** Easter egg.
