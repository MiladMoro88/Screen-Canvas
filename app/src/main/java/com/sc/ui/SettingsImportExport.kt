package com.sc.ui

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.sc.drawing.CanvasHighlightPalette
import com.sc.drawing.CanvasPalette
import com.sc.drawing.DrawingRepository
import com.sc.drawing.DrawingUiState
import com.sc.drawing.GestureAction
import com.sc.drawing.GestureTrigger
import com.sc.drawing.OverlayDirection
import com.sc.drawing.OverlaySize
import com.sc.drawing.OverlayTransparency
import com.sc.freecanvas.CheckboxCheckedLineStyle
import com.sc.freecanvas.FreeCanvasExportResult
import com.sc.freecanvas.FreeCanvasFontOption
import com.sc.freecanvas.FreeCanvasGestureDefaults
import com.sc.freecanvas.FreeCanvasPageDecoration
import com.sc.freecanvas.FreeCanvasPageDecorationType
import com.sc.freecanvas.FreeCanvasRepository
import com.sc.freecanvas.FreeCanvasTextPalette
import com.sc.freecanvas.FreeCanvasUiState
import com.sc.freecanvas.exportBytesToDestination
import com.sc.watercanvas.WaterCanvasDifficulty
import com.sc.watercanvas.WaterCanvasRepository
import com.sc.watercanvas.WaterCanvasUiState
import java.io.StringReader
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory

internal data class SettingsImportError(
  val key: String,
  val rawValue: String,
  val reason: String,
)

internal data class ValidatedSettingsPatch(
  // App / General
  val screenAlwaysOn: Boolean? = null,
  val autoHideTopBarInFreeCanvas: Boolean? = null,
  val rotateScreenIndependently: Boolean? = null,
  val disableBlur: Boolean? = null,
  val enhancedBlurEnabled: Boolean? = null,
  val fastStartupEnabled: Boolean? = null,
  val appLanguage: com.sc.drawing.AppLanguage? = null,
  val syncSettingsEnabled: Boolean? = null,
  // Overlay
  val overlayDirection: OverlayDirection? = null,
  val overlayHorizontalLtr: Boolean? = null,
  val overlaySize: OverlaySize? = null,
  val overlayTransparency: OverlayTransparency? = null,
  val overlayDoubleClickToCollapseEnabled: Boolean? = null,
  val overlayAutoCollapseOverlayEnabled: Boolean? = null,
  val overlayBrushThicknessPx: Float? = null,
  val overlayHighlightThicknessPx: Float? = null,
  val overlayHighlightOpacityPercent: Int? = null,
  val overlayEraserThicknessPx: Float? = null,
  val overlaySelectedColor: Color? = null,
  val overlaySelectedHighlightColor: Color? = null,
  val overlayPaletteColors: List<Color>? = null,
  val overlayHighlightPaletteColors: List<Color>? = null,
  val overlayStrokeEraserEnabled: Boolean? = null,
  val overlayShapeAutoCorrectionEnabled: Boolean? = null,
  val overlayAlignToEightAxisEnabled: Boolean? = null,
  val overlayGestureBindings: Map<GestureTrigger, GestureAction>? = null,
  // Free Canvas
  val fcLightBackgroundColor: Color? = null,
  val fcDarkBackgroundColor: Color? = null,
  val fcHasBackgroundOverride: Boolean = false,
  val fcActiveBackgroundOverride: Color? = null,
  val fcPageDecoration: FreeCanvasPageDecoration? = null,
  val fcPageDecorationType: FreeCanvasPageDecorationType? = null,
  val fcOverlayDirection: OverlayDirection? = null,
  val fcHorizontalLtr: Boolean? = null,
  val fcOverlaySize: OverlaySize? = null,
  val fcOverlayTransparency: OverlayTransparency? = null,
  val fcDoubleClickToCollapseEnabled: Boolean? = null,
  val fcAutoCollapseOverlayEnabled: Boolean? = null,
  val fcBrushThicknessPx: Float? = null,
  val fcHighlightThicknessPx: Float? = null,
  val fcHighlightOpacityPercent: Int? = null,
  val fcEraserThicknessPx: Float? = null,
  val fcSelectedColor: Color? = null,
  val fcSelectedHighlightColor: Color? = null,
  val fcPaletteColors: List<Color>? = null,
  val fcHighlightPaletteColors: List<Color>? = null,
  val fcMathFunctionsDetectionEnabled: Boolean? = null,
  val fcRelativeSizeScaling: Boolean? = null,
  val fcStrokeEraserEnabled: Boolean? = null,
  val fcShapeAutoCorrectionEnabled: Boolean? = null,
  val fcAlignToEightAxisEnabled: Boolean? = null,
  val fcTextFontSizeWorld: Float? = null,
  val fcSelectedTextColorIndex: Int? = null,
  val fcCheckboxCheckedLineStyle: CheckboxCheckedLineStyle? = null,
  val fcTextPaletteColors: List<Color?>? = null,
  val fcDefaultTextFont: FreeCanvasFontOption? = null,
  val fcAutoSaveEnabled: Boolean? = null,
  val fcAutoSaveManualSavesOnly: Boolean? = null,
  val fcSaveViewpointLocationEnabled: Boolean? = null,
  val fcPreserveCanvasBackground: Boolean? = null,
  val fcGestureBindings: Map<GestureTrigger, GestureAction>? = null,
  // Water Canvas (enabled flag + progress)
  val waterCanvasDiscovered: Boolean? = null,
  val waterCanvasEnabled: Boolean? = null,
  val waterCanvasLevelNumber: Int? = null,
  val waterCanvasScore: Int? = null,
  val waterCanvasLevelSeed: Long? = null,
  val waterCanvasDifficulty: WaterCanvasDifficulty? = null,
  val waterCanvasIntroSeen: Boolean? = null,
)

internal data class SettingsImportResult(
  val patch: ValidatedSettingsPatch,
  val appliedCount: Int,
  val errors: List<SettingsImportError>,
)

internal const val SETTINGS_XML_ROOT_TAG = "screenCanvasSettings"
internal const val SETTINGS_XML_SCHEMA_VERSION = "1"

private inline fun <reified T : Enum<T>> parseEnumValueStrict(
  raw: String,
  fullKey: String,
  errors: MutableList<SettingsImportError>,
): T? {
  val match = enumValues<T>().firstOrNull { it.name.equals(raw.trim(), ignoreCase = false) }
  if (match == null) {
    errors.add(
      SettingsImportError(
        fullKey,
        raw,
        "Invalid value (expected one of: ${enumValues<T>().joinToString(", ") { it.name }})",
      )
    )
  }
  return match
}

internal fun formatSettingsExportBaseName(timestampMs: Long = System.currentTimeMillis()): String {
  val stamp = SimpleDateFormat("MM-dd-yyyy_HH-mm-ss", Locale.US).format(Date(timestampMs))
  return "Settings_$stamp"
}

private fun formatArgbHex(color: Color): String =
  String.format(Locale.US, "#%08X", color.toArgb())

private fun escapeXml(raw: String): String =
  buildString(raw.length) {
    raw.forEach { ch ->
      when (ch) {
        '&' -> append("&amp;")
        '<' -> append("&lt;")
        '>' -> append("&gt;")
        '"' -> append("&quot;")
        '\'' -> append("&apos;")
        else -> append(ch)
      }
    }
  }

internal fun buildSettingsExportXml(
  drawingState: DrawingUiState,
  freeCanvasState: FreeCanvasUiState,
  waterCanvasState: WaterCanvasUiState = WaterCanvasUiState(),
): String =
  buildString {
    fun appendSetting(indent: String, key: String, value: String) {
      append(indent)
      append("<setting key=\"")
      append(escapeXml(key))
      append("\" value=\"")
      append(escapeXml(value))
      append("\" />\n")
    }

    append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
    append("<")
    append(SETTINGS_XML_ROOT_TAG)
    append(" version=\"")
    append(SETTINGS_XML_SCHEMA_VERSION)
    append("\">\n")

    // App / General settings
    append("  <app>\n")
    appendSetting("    ", "screenAlwaysOn", drawingState.screenAlwaysOn.toString())
    appendSetting("    ", "autoHideTopBarInFreeCanvas", drawingState.autoHideTopBarInFreeCanvas.toString())
    appendSetting("    ", "rotateScreenIndependently", drawingState.rotateScreenIndependently.toString())
    appendSetting("    ", "disableBlur", drawingState.disableBlur.toString())
    appendSetting("    ", "enhancedBlurEnabled", drawingState.enhancedBlurEnabled.toString())
    appendSetting("    ", "fastStartupEnabled", drawingState.fastStartupEnabled.toString())
    appendSetting("    ", "appLanguage", drawingState.appLanguage.code)
    appendSetting("    ", "syncSettingsEnabled", drawingState.syncSettingsEnabled.toString())
    append("  </app>\n")

    // Overlay settings
    append("  <overlay>\n")
    appendSetting("    ", "overlayDirection", drawingState.overlayDirection.name)
    appendSetting("    ", "horizontalLeftToRight", drawingState.horizontalLeftToRight.toString())
    appendSetting("    ", "overlaySize", drawingState.overlaySize.name)
    appendSetting("    ", "overlayTransparency", drawingState.overlayTransparency.name)
    appendSetting(
      "    ",
      "doubleClickToCollapseEnabled",
      drawingState.doubleClickToCollapseEnabled.toString(),
    )
    appendSetting(
      "    ",
      "autoCollapseOverlayEnabled",
      drawingState.autoCollapseOverlayEnabled.toString(),
    )
    appendSetting("    ", "savedBrushThicknessPx", drawingState.savedBrushThicknessPx.toString())
    appendSetting("    ", "savedHighlightThicknessPx", drawingState.savedHighlightThicknessPx.toString())
    appendSetting("    ", "highlightOpacityPercent", drawingState.highlightOpacityPercent.toString())
    appendSetting("    ", "eraserThicknessPx", drawingState.eraserThicknessPx.toString())
    appendSetting("    ", "selectedColor", formatArgbHex(drawingState.selectedColor))
    appendSetting("    ", "selectedHighlightColor", formatArgbHex(drawingState.selectedHighlightColor))
    appendSetting(
      "    ",
      "paletteColors",
      drawingState.paletteColors.joinToString(",") { formatArgbHex(it) },
    )
    appendSetting(
      "    ",
      "highlightPaletteColors",
      drawingState.highlightPaletteColors.joinToString(",") { formatArgbHex(it) },
    )
    appendSetting("    ", "strokeEraserEnabled", drawingState.strokeEraserEnabled.toString())
    appendSetting("    ", "shapeAutoCorrectionEnabled", drawingState.shapeAutoCorrectionEnabled.toString())
    appendSetting("    ", "alignToEightAxisEnabled", drawingState.alignToEightAxisEnabled.toString())
    append("    <gestureBindings>\n")
    drawingState.gestureBindings.entries
      .sortedBy { it.key.ordinal }
      .forEach { (trigger, action) ->
        append("      <binding trigger=\"")
        append(escapeXml(trigger.name))
        append("\" action=\"")
        append(escapeXml(action.name))
        append("\" />\n")
      }
    append("    </gestureBindings>\n")
    append("  </overlay>\n")

    // Free Canvas settings (excludes save slots and imported fonts)
    append("  <freeCanvas>\n")
    appendSetting("    ", "lightBackgroundColor", formatArgbHex(freeCanvasState.lightBackgroundColor))
    appendSetting("    ", "darkBackgroundColor", formatArgbHex(freeCanvasState.darkBackgroundColor))
    appendSetting(
      "    ",
      "activeBackgroundOverride",
      freeCanvasState.activeBackgroundOverride?.let { formatArgbHex(it) } ?: "none",
    )
    appendSetting("    ", "pageDecoration", freeCanvasState.pageDecoration.name)
    appendSetting("    ", "pageDecorationType", freeCanvasState.pageDecorationType.name)
    appendSetting("    ", "overlayDirection", freeCanvasState.overlayDirection.name)
    appendSetting("    ", "horizontalLeftToRight", freeCanvasState.horizontalLeftToRight.toString())
    appendSetting("    ", "overlaySize", freeCanvasState.overlaySize.name)
    appendSetting("    ", "overlayTransparency", freeCanvasState.overlayTransparency.name)
    appendSetting(
      "    ",
      "doubleClickToCollapseEnabled",
      freeCanvasState.doubleClickToCollapseEnabled.toString(),
    )
    appendSetting(
      "    ",
      "autoCollapseOverlayEnabled",
      freeCanvasState.autoCollapseOverlayEnabled.toString(),
    )
    appendSetting("    ", "savedBrushThicknessPx", freeCanvasState.savedBrushThicknessPx.toString())
    appendSetting("    ", "savedHighlightThicknessPx", freeCanvasState.savedHighlightThicknessPx.toString())
    appendSetting("    ", "highlightOpacityPercent", freeCanvasState.highlightOpacityPercent.toString())
    appendSetting("    ", "eraserThicknessPx", freeCanvasState.eraserThicknessPx.toString())
    appendSetting("    ", "selectedColor", formatArgbHex(freeCanvasState.selectedColor))
    appendSetting("    ", "selectedHighlightColor", formatArgbHex(freeCanvasState.selectedHighlightColor))
    appendSetting(
      "    ",
      "paletteColors",
      freeCanvasState.paletteColors.joinToString(",") { formatArgbHex(it) },
    )
    appendSetting(
      "    ",
      "highlightPaletteColors",
      freeCanvasState.highlightPaletteColors.joinToString(",") { formatArgbHex(it) },
    )
    appendSetting("    ", "mathFunctionsDetectionEnabled", freeCanvasState.mathFunctionsDetectionEnabled.toString())
    appendSetting("    ", "relativeSizeScaling", freeCanvasState.relativeSizeScaling.toString())
    appendSetting("    ", "strokeEraserEnabled", freeCanvasState.strokeEraserEnabled.toString())
    appendSetting("    ", "shapeAutoCorrectionEnabled", freeCanvasState.shapeAutoCorrectionEnabled.toString())
    appendSetting("    ", "alignToEightAxisEnabled", freeCanvasState.alignToEightAxisEnabled.toString())
    appendSetting("    ", "textFontSizeWorld", freeCanvasState.textFontSizeWorld.toString())
    appendSetting("    ", "selectedTextColorIndex", freeCanvasState.selectedTextColorIndex.toString())
    appendSetting("    ", "checkboxCheckedLineStyle", freeCanvasState.checkboxCheckedLineStyle.name)
    appendSetting(
      "    ",
      "textPaletteColors",
      freeCanvasState.textPaletteColors
        .mapIndexed { idx, color -> if (idx == 0 || color == null) "auto" else formatArgbHex(color) }
        .joinToString(","),
    )
    appendSetting("    ", "defaultTextFont", freeCanvasState.defaultTextFont.name)
    appendSetting("    ", "autoSaveEnabled", freeCanvasState.autoSaveEnabled.toString())
    appendSetting("    ", "autoSaveManualSavesOnly", freeCanvasState.autoSaveManualSavesOnly.toString())
    appendSetting(
      "    ",
      "saveViewpointLocationEnabled",
      freeCanvasState.saveViewpointLocationEnabled.toString(),
    )
    appendSetting("    ", "preserveCanvasBackground", freeCanvasState.preserveCanvasBackground.toString())
    append("    <gestureBindings>\n")
    freeCanvasState.gestureBindings.entries
      .sortedBy { it.key.ordinal }
      .forEach { (trigger, action) ->
        append("      <binding trigger=\"")
        append(escapeXml(trigger.name))
        append("\" action=\"")
        append(escapeXml(action.name))
        append("\" />\n")
      }
    append("    </gestureBindings>\n")
    append("  </freeCanvas>\n")

    // Water Canvas enabled state and progress
    append("  <waterCanvas>\n")
    appendSetting("    ", "discovered", drawingState.easterEggDiscovered.toString())
    appendSetting("    ", "enabled", drawingState.easterEggEnabled.toString())
    appendSetting("    ", "levelNumber", waterCanvasState.levelNumber.toString())
    appendSetting("    ", "score", waterCanvasState.score.toString())
    appendSetting("    ", "levelSeed", waterCanvasState.levelSeed.toString())
    appendSetting("    ", "difficulty", waterCanvasState.difficulty.name)
    appendSetting("    ", "introSeen", waterCanvasState.introSeen.toString())
    append("  </waterCanvas>\n")

    append("</")
    append(SETTINGS_XML_ROOT_TAG)
    append(">\n")
  }

internal fun parseAndValidateSettingsXml(xmlContent: String): SettingsImportResult {
  val errors = mutableListOf<SettingsImportError>()
  var patch = ValidatedSettingsPatch()
  var appliedCount = 0

  val trimmed = xmlContent.trim()
  if (trimmed.isEmpty()) {
    return SettingsImportResult(
      patch = patch,
      appliedCount = 0,
      errors = listOf(SettingsImportError("file", "", "XML file is empty")),
    )
  }

  val overlayBindings = mutableMapOf<GestureTrigger, GestureAction>()
  var hasOverlayBindingsSection = false
  val fcBindings = mutableMapOf<GestureTrigger, GestureAction>()
  var hasFcBindingsSection = false

  fun parseBooleanStrict(raw: String, fullKey: String): Boolean? {
    return when (raw.trim().lowercase(Locale.US)) {
      "true" -> true
      "false" -> false
      else -> {
        errors.add(SettingsImportError(fullKey, raw, "Expected true or false"))
        null
      }
    }
  }

  fun parseFloatStrict(raw: String, fullKey: String, min: Float, max: Float): Float? {
    val parsed = raw.trim().toFloatOrNull()
    if (parsed == null || !parsed.isFinite()) {
      errors.add(SettingsImportError(fullKey, raw, "Expected a valid number"))
      return null
    }
    if (parsed < min || parsed > max) {
      errors.add(SettingsImportError(fullKey, raw, "Must be between $min and $max"))
      return null
    }
    return parsed
  }

  fun parseIntStrict(raw: String, fullKey: String, min: Int, max: Int): Int? {
    val parsed = raw.trim().toIntOrNull()
    if (parsed == null) {
      errors.add(SettingsImportError(fullKey, raw, "Expected an integer"))
      return null
    }
    if (parsed < min || parsed > max) {
      errors.add(SettingsImportError(fullKey, raw, "Must be between $min and $max"))
      return null
    }
    return parsed
  }

  fun parseLongStrict(raw: String, fullKey: String): Long? {
    val parsed = raw.trim().toLongOrNull()
    if (parsed == null) {
      errors.add(SettingsImportError(fullKey, raw, "Expected a valid 64-bit integer"))
    }
    return parsed
  }

  fun parseColorStrict(raw: String): Color? {
    val clean = raw.trim()
    if (!clean.startsWith("#")) return null
    val hex = clean.substring(1)
    if (hex.length != 6 && hex.length != 8) return null
    if (!hex.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) return null
    val argbLong =
      if (hex.length == 6) {
        ("FF$hex").toLongOrNull(16)
      } else {
        hex.toLongOrNull(16)
      } ?: return null
    return Color(argbLong.toInt())
  }

  fun parseColorField(raw: String, fullKey: String): Color? {
    val parsed = parseColorStrict(raw)
    if (parsed == null) {
      errors.add(SettingsImportError(fullKey, raw, "Expected #RRGGBB or #AARRGGBB color"))
    }
    return parsed
  }

  fun parseColorList(raw: String, fullKey: String, expectedSize: Int): List<Color>? {
    val parts = raw.split(",").map { it.trim() }
    if (parts.size != expectedSize) {
      errors.add(SettingsImportError(fullKey, raw, "Expected $expectedSize color entries"))
      return null
    }
    val parsed = mutableListOf<Color>()
    for ((idx, part) in parts.withIndex()) {
      val color = parseColorStrict(part)
      if (color == null) {
        errors.add(SettingsImportError("$fullKey[$idx]", part, "Expected #RRGGBB or #AARRGGBB color"))
        return null
      }
      parsed.add(color)
    }
    return parsed
  }

  fun parseTextPaletteList(raw: String, fullKey: String, expectedSize: Int): List<Color?>? {
    val parts = raw.split(",").map { it.trim() }
    if (parts.size != expectedSize) {
      errors.add(SettingsImportError(fullKey, raw, "Expected $expectedSize color entries"))
      return null
    }
    val parsed = mutableListOf<Color?>()
    for ((idx, part) in parts.withIndex()) {
      if (idx == 0) {
        if (part.equals("auto", ignoreCase = true) || part.equals("none", ignoreCase = true)) {
          parsed.add(null)
        } else {
          errors.add(
            SettingsImportError("$fullKey[0]", part, "Adaptive slot 0 must be 'auto'")
          )
          return null
        }
      } else {
        val color = parseColorStrict(part)
        if (color == null) {
          errors.add(
            SettingsImportError("$fullKey[$idx]", part, "Expected #RRGGBB or #AARRGGBB color")
          )
          return null
        }
        parsed.add(color)
      }
    }
    return parsed
  }

  var sawRootTag = false
  try {
    val factory = XmlPullParserFactory.newInstance()
    factory.isNamespaceAware = false
    val parser = factory.newPullParser()
    parser.setInput(StringReader(trimmed))

    var currentSection: String? = null
    var inGestureBindings = false
    var event = parser.eventType
    while (event != XmlPullParser.END_DOCUMENT) {
      when (event) {
        XmlPullParser.START_TAG -> {
          when (parser.name) {
            SETTINGS_XML_ROOT_TAG -> {
              if (!sawRootTag) {
                sawRootTag = true
                val version = parser.getAttributeValue(null, "version")
                if (version != null && version != SETTINGS_XML_SCHEMA_VERSION) {
                  errors.add(
                    SettingsImportError(
                      "version",
                      version,
                      "Unsupported settings schema version (expected $SETTINGS_XML_SCHEMA_VERSION)",
                    )
                  )
                }
              }
            }
            "app", "overlay", "freeCanvas", "waterCanvas" -> {
              if (sawRootTag) {
                currentSection = parser.name
                inGestureBindings = false
              }
            }
            "gestureBindings" -> {
              if (sawRootTag && (currentSection == "overlay" || currentSection == "freeCanvas")) {
                inGestureBindings = true
                if (currentSection == "overlay") hasOverlayBindingsSection = true
                if (currentSection == "freeCanvas") hasFcBindingsSection = true
              }
            }
            "binding" -> {
              if (sawRootTag && inGestureBindings) {
                val triggerRaw = parser.getAttributeValue(null, "trigger").orEmpty()
                val actionRaw = parser.getAttributeValue(null, "action").orEmpty()
                val fullKey = "$currentSection.gestureBindings.$triggerRaw"
                val trigger = parseEnumValueStrict<GestureTrigger>(triggerRaw, fullKey, errors)
                val action = parseEnumValueStrict<GestureAction>(actionRaw, fullKey, errors)
                if (trigger != null && action != null) {
                  if (currentSection == "overlay") {
                    overlayBindings[trigger] = action
                  } else if (currentSection == "freeCanvas") {
                    if (trigger in FreeCanvasGestureDefaults.defaultBindings.keys) {
                      fcBindings[trigger] = action
                    } else {
                      errors.add(
                        SettingsImportError(
                          fullKey,
                          triggerRaw,
                          "Trigger is not supported in Free Canvas",
                        )
                      )
                    }
                  }
                }
              }
            }
            "setting" -> {
              if (sawRootTag && currentSection != null) {
                val key = parser.getAttributeValue(null, "key").orEmpty()
                val rawValue = parser.getAttributeValue(null, "value").orEmpty()
                val fullKey = "$currentSection.$key"
                when (currentSection) {
                  "app" -> {
                    when (key) {
                      "screenAlwaysOn" ->
                        parseBooleanStrict(rawValue, fullKey)?.let {
                          patch = patch.copy(screenAlwaysOn = it)
                          appliedCount++
                        }
                      "autoHideTopBarInFreeCanvas" ->
                        parseBooleanStrict(rawValue, fullKey)?.let {
                          patch = patch.copy(autoHideTopBarInFreeCanvas = it)
                          appliedCount++
                        }
                      "rotateScreenIndependently" ->
                        parseBooleanStrict(rawValue, fullKey)?.let {
                          patch = patch.copy(rotateScreenIndependently = it)
                          appliedCount++
                        }
                      "disableBlur" ->
                        parseBooleanStrict(rawValue, fullKey)?.let {
                          patch = patch.copy(disableBlur = it)
                          appliedCount++
                        }
                      "enhancedBlurEnabled" ->
                        parseBooleanStrict(rawValue, fullKey)?.let {
                          patch = patch.copy(enhancedBlurEnabled = it)
                          appliedCount++
                        }
                      "fastStartupEnabled" ->
                        parseBooleanStrict(rawValue, fullKey)?.let {
                          patch = patch.copy(fastStartupEnabled = it)
                          appliedCount++
                        }
                      "appLanguage" -> {
                        val normalized = rawValue.trim().lowercase()
                        when (normalized) {
                          "en", "english" -> {
                            patch = patch.copy(appLanguage = com.sc.drawing.AppLanguage.ENGLISH)
                            appliedCount++
                          }
                          "fa", "persian", "farsi" -> {
                            patch = patch.copy(appLanguage = com.sc.drawing.AppLanguage.PERSIAN)
                            appliedCount++
                          }
                          else ->
                            errors.add(
                              SettingsImportError(fullKey, rawValue, "Expected 'en' or 'fa'")
                            )
                        }
                      }
                      "syncSettingsEnabled" ->
                        parseBooleanStrict(rawValue, fullKey)?.let {
                          patch = patch.copy(syncSettingsEnabled = it)
                          appliedCount++
                        }
                      else ->
                        errors.add(SettingsImportError(fullKey, rawValue, "Unknown setting key"))
                    }
                  }
                  "overlay" -> {
                    when (key) {
                      "overlayDirection" ->
                        parseEnumValueStrict<OverlayDirection>(rawValue, fullKey, errors)?.let {
                          patch = patch.copy(overlayDirection = it)
                          appliedCount++
                        }
                      "horizontalLeftToRight" ->
                        parseBooleanStrict(rawValue, fullKey)?.let {
                          patch = patch.copy(overlayHorizontalLtr = it)
                          appliedCount++
                        }
                      "overlaySize" ->
                        parseEnumValueStrict<OverlaySize>(rawValue, fullKey, errors)?.let {
                          patch = patch.copy(overlaySize = it)
                          appliedCount++
                        }
                      "overlayTransparency" ->
                        parseEnumValueStrict<OverlayTransparency>(rawValue, fullKey, errors)?.let {
                          patch = patch.copy(overlayTransparency = it)
                          appliedCount++
                        }
                      "doubleClickToCollapseEnabled" ->
                        parseBooleanStrict(rawValue, fullKey)?.let {
                          patch = patch.copy(overlayDoubleClickToCollapseEnabled = it)
                          appliedCount++
                        }
                      "autoCollapseOverlayEnabled" ->
                        parseBooleanStrict(rawValue, fullKey)?.let {
                          patch = patch.copy(overlayAutoCollapseOverlayEnabled = it)
                          appliedCount++
                        }
                      "savedBrushThicknessPx" ->
                        parseFloatStrict(
                          rawValue,
                          fullKey,
                          DrawingRepository.MIN_THICKNESS_PX,
                          DrawingRepository.MAX_THICKNESS_PX,
                        )?.let {
                          patch = patch.copy(overlayBrushThicknessPx = it)
                          appliedCount++
                        }
                      "savedHighlightThicknessPx" ->
                        parseFloatStrict(
                          rawValue,
                          fullKey,
                          DrawingRepository.MIN_HIGHLIGHT_THICKNESS_PX,
                          DrawingRepository.MAX_HIGHLIGHT_THICKNESS_PX,
                        )?.let {
                          patch = patch.copy(overlayHighlightThicknessPx = it)
                          appliedCount++
                        }
                      "highlightOpacityPercent" ->
                        parseIntStrict(
                          rawValue,
                          fullKey,
                          DrawingRepository.MIN_HIGHLIGHT_OPACITY_PERCENT,
                          DrawingRepository.MAX_HIGHLIGHT_OPACITY_PERCENT,
                        )?.let {
                          patch = patch.copy(overlayHighlightOpacityPercent = it)
                          appliedCount++
                        }
                      "eraserThicknessPx" ->
                        parseFloatStrict(
                          rawValue,
                          fullKey,
                          DrawingRepository.MIN_ERASER_THICKNESS_PX,
                          DrawingRepository.MAX_ERASER_THICKNESS_PX,
                        )?.let {
                          patch = patch.copy(overlayEraserThicknessPx = it)
                          appliedCount++
                        }
                      "selectedColor" ->
                        parseColorField(rawValue, fullKey)?.let {
                          patch = patch.copy(overlaySelectedColor = it)
                          appliedCount++
                        }
                      "selectedHighlightColor" ->
                        parseColorField(rawValue, fullKey)?.let {
                          patch = patch.copy(overlaySelectedHighlightColor = it)
                          appliedCount++
                        }
                      "paletteColors" ->
                        parseColorList(rawValue, fullKey, CanvasPalette.defaultColors.size)?.let {
                          patch = patch.copy(overlayPaletteColors = it)
                          appliedCount++
                        }
                      "highlightPaletteColors" ->
                        parseColorList(
                          rawValue,
                          fullKey,
                          CanvasHighlightPalette.defaultColors.size,
                        )?.let {
                          patch = patch.copy(overlayHighlightPaletteColors = it)
                          appliedCount++
                        }
                      "strokeEraserEnabled" ->
                        parseBooleanStrict(rawValue, fullKey)?.let {
                          patch = patch.copy(overlayStrokeEraserEnabled = it)
                          appliedCount++
                        }
                      "shapeAutoCorrectionEnabled" ->
                        parseBooleanStrict(rawValue, fullKey)?.let {
                          patch = patch.copy(overlayShapeAutoCorrectionEnabled = it)
                          appliedCount++
                        }
                      "alignToEightAxisEnabled" ->
                        parseBooleanStrict(rawValue, fullKey)?.let {
                          patch = patch.copy(overlayAlignToEightAxisEnabled = it)
                          appliedCount++
                        }
                      else ->
                        errors.add(SettingsImportError(fullKey, rawValue, "Unknown setting key"))
                    }
                  }
                  "freeCanvas" -> {
                    when (key) {
                      "lightBackgroundColor" ->
                        parseColorField(rawValue, fullKey)?.let {
                          patch = patch.copy(fcLightBackgroundColor = it)
                          appliedCount++
                        }
                      "darkBackgroundColor" ->
                        parseColorField(rawValue, fullKey)?.let {
                          patch = patch.copy(fcDarkBackgroundColor = it)
                          appliedCount++
                        }
                      "activeBackgroundOverride" -> {
                        if (rawValue.trim().equals("none", ignoreCase = true)) {
                          patch =
                            patch.copy(
                              fcHasBackgroundOverride = true,
                              fcActiveBackgroundOverride = null,
                            )
                          appliedCount++
                        } else {
                          parseColorField(rawValue, fullKey)?.let {
                            patch =
                              patch.copy(
                                fcHasBackgroundOverride = true,
                                fcActiveBackgroundOverride = it,
                              )
                            appliedCount++
                          }
                        }
                      }
                      "pageDecoration" ->
                        parseEnumValueStrict<FreeCanvasPageDecoration>(rawValue, fullKey, errors)?.let {
                          patch = patch.copy(fcPageDecoration = it)
                          appliedCount++
                        }
                      "pageDecorationType" ->
                        parseEnumValueStrict<FreeCanvasPageDecorationType>(rawValue, fullKey, errors)?.let {
                          patch = patch.copy(fcPageDecorationType = it)
                          appliedCount++
                        }
                      "overlayDirection" ->
                        parseEnumValueStrict<OverlayDirection>(rawValue, fullKey, errors)?.let {
                          patch = patch.copy(fcOverlayDirection = it)
                          appliedCount++
                        }
                      "horizontalLeftToRight" ->
                        parseBooleanStrict(rawValue, fullKey)?.let {
                          patch = patch.copy(fcHorizontalLtr = it)
                          appliedCount++
                        }
                      "overlaySize" ->
                        parseEnumValueStrict<OverlaySize>(rawValue, fullKey, errors)?.let {
                          patch = patch.copy(fcOverlaySize = it)
                          appliedCount++
                        }
                      "overlayTransparency" ->
                        parseEnumValueStrict<OverlayTransparency>(rawValue, fullKey, errors)?.let {
                          patch = patch.copy(fcOverlayTransparency = it)
                          appliedCount++
                        }
                      "doubleClickToCollapseEnabled" ->
                        parseBooleanStrict(rawValue, fullKey)?.let {
                          patch = patch.copy(fcDoubleClickToCollapseEnabled = it)
                          appliedCount++
                        }
                      "autoCollapseOverlayEnabled" ->
                        parseBooleanStrict(rawValue, fullKey)?.let {
                          patch = patch.copy(fcAutoCollapseOverlayEnabled = it)
                          appliedCount++
                        }
                      "savedBrushThicknessPx" ->
                        parseFloatStrict(
                          rawValue,
                          fullKey,
                          DrawingRepository.MIN_THICKNESS_PX,
                          DrawingRepository.MAX_THICKNESS_PX,
                        )?.let {
                          patch = patch.copy(fcBrushThicknessPx = it)
                          appliedCount++
                        }
                      "savedHighlightThicknessPx" ->
                        parseFloatStrict(
                          rawValue,
                          fullKey,
                          DrawingRepository.MIN_HIGHLIGHT_THICKNESS_PX,
                          DrawingRepository.MAX_HIGHLIGHT_THICKNESS_PX,
                        )?.let {
                          patch = patch.copy(fcHighlightThicknessPx = it)
                          appliedCount++
                        }
                      "highlightOpacityPercent" ->
                        parseIntStrict(
                          rawValue,
                          fullKey,
                          DrawingRepository.MIN_HIGHLIGHT_OPACITY_PERCENT,
                          DrawingRepository.MAX_HIGHLIGHT_OPACITY_PERCENT,
                        )?.let {
                          patch = patch.copy(fcHighlightOpacityPercent = it)
                          appliedCount++
                        }
                      "eraserThicknessPx" ->
                        parseFloatStrict(
                          rawValue,
                          fullKey,
                          DrawingRepository.MIN_ERASER_THICKNESS_PX,
                          DrawingRepository.MAX_ERASER_THICKNESS_PX,
                        )?.let {
                          patch = patch.copy(fcEraserThicknessPx = it)
                          appliedCount++
                        }
                      "selectedColor" ->
                        parseColorField(rawValue, fullKey)?.let {
                          patch = patch.copy(fcSelectedColor = it)
                          appliedCount++
                        }
                      "selectedHighlightColor" ->
                        parseColorField(rawValue, fullKey)?.let {
                          patch = patch.copy(fcSelectedHighlightColor = it)
                          appliedCount++
                        }
                      "paletteColors" ->
                        parseColorList(rawValue, fullKey, CanvasPalette.defaultColors.size)?.let {
                          patch = patch.copy(fcPaletteColors = it)
                          appliedCount++
                        }
                      "highlightPaletteColors" ->
                        parseColorList(
                          rawValue,
                          fullKey,
                          CanvasHighlightPalette.defaultColors.size,
                        )?.let {
                          patch = patch.copy(fcHighlightPaletteColors = it)
                          appliedCount++
                        }
                      "mathFunctionsDetectionEnabled" ->
                        parseBooleanStrict(rawValue, fullKey)?.let {
                          patch = patch.copy(fcMathFunctionsDetectionEnabled = it)
                          appliedCount++
                        }
                      "relativeSizeScaling" ->
                        parseBooleanStrict(rawValue, fullKey)?.let {
                          patch = patch.copy(fcRelativeSizeScaling = it)
                          appliedCount++
                        }
                      "strokeEraserEnabled" ->
                        parseBooleanStrict(rawValue, fullKey)?.let {
                          patch = patch.copy(fcStrokeEraserEnabled = it)
                          appliedCount++
                        }
                      "shapeAutoCorrectionEnabled" ->
                        parseBooleanStrict(rawValue, fullKey)?.let {
                          patch = patch.copy(fcShapeAutoCorrectionEnabled = it)
                          appliedCount++
                        }
                      "alignToEightAxisEnabled" ->
                        parseBooleanStrict(rawValue, fullKey)?.let {
                          patch = patch.copy(fcAlignToEightAxisEnabled = it)
                          appliedCount++
                        }
                      "textFontSizeWorld" ->
                        parseFloatStrict(
                          rawValue,
                          fullKey,
                          FreeCanvasTextPalette.MIN_FONT_SIZE_WORLD,
                          FreeCanvasTextPalette.MAX_FONT_SIZE_WORLD,
                        )?.let {
                          patch = patch.copy(fcTextFontSizeWorld = it)
                          appliedCount++
                        }
                      "selectedTextColorIndex" ->
                        parseIntStrict(
                          rawValue,
                          fullKey,
                          0,
                          FreeCanvasTextPalette.defaultPaletteColors.lastIndex,
                        )?.let {
                          patch = patch.copy(fcSelectedTextColorIndex = it)
                          appliedCount++
                        }
                      "checkboxCheckedLineStyle" ->
                        parseEnumValueStrict<CheckboxCheckedLineStyle>(rawValue, fullKey, errors)?.let {
                          patch = patch.copy(fcCheckboxCheckedLineStyle = it)
                          appliedCount++
                        }
                      "textPaletteColors" ->
                        parseTextPaletteList(
                          rawValue,
                          fullKey,
                          FreeCanvasTextPalette.defaultPaletteColors.size,
                        )?.let {
                          patch = patch.copy(fcTextPaletteColors = it)
                          appliedCount++
                        }
                      "defaultTextFont" ->
                        parseEnumValueStrict<FreeCanvasFontOption>(rawValue, fullKey, errors)?.let {
                          patch = patch.copy(fcDefaultTextFont = it)
                          appliedCount++
                        }
                      "autoSaveEnabled" ->
                        parseBooleanStrict(rawValue, fullKey)?.let {
                          patch = patch.copy(fcAutoSaveEnabled = it)
                          appliedCount++
                        }
                      "autoSaveManualSavesOnly" ->
                        parseBooleanStrict(rawValue, fullKey)?.let {
                          patch = patch.copy(fcAutoSaveManualSavesOnly = it)
                          appliedCount++
                        }
                      "saveViewpointLocationEnabled" ->
                        parseBooleanStrict(rawValue, fullKey)?.let {
                          patch = patch.copy(fcSaveViewpointLocationEnabled = it)
                          appliedCount++
                        }
                      "preserveCanvasBackground" ->
                        parseBooleanStrict(rawValue, fullKey)?.let {
                          patch = patch.copy(fcPreserveCanvasBackground = it)
                          appliedCount++
                        }
                      else ->
                        errors.add(SettingsImportError(fullKey, rawValue, "Unknown setting key"))
                    }
                  }
                  "waterCanvas" -> {
                    when (key) {
                      "discovered" ->
                        parseBooleanStrict(rawValue, fullKey)?.let {
                          patch = patch.copy(waterCanvasDiscovered = it)
                          appliedCount++
                        }
                      "enabled" ->
                        parseBooleanStrict(rawValue, fullKey)?.let {
                          patch = patch.copy(waterCanvasEnabled = it)
                          appliedCount++
                        }
                      "levelNumber" ->
                        parseIntStrict(rawValue, fullKey, 1, Int.MAX_VALUE)?.let {
                          patch = patch.copy(waterCanvasLevelNumber = it)
                          appliedCount++
                        }
                      "score" ->
                        parseIntStrict(rawValue, fullKey, 0, Int.MAX_VALUE)?.let {
                          patch = patch.copy(waterCanvasScore = it)
                          appliedCount++
                        }
                      "levelSeed" ->
                        parseLongStrict(rawValue, fullKey)?.let {
                          patch = patch.copy(waterCanvasLevelSeed = it)
                          appliedCount++
                        }
                      "difficulty" ->
                        parseEnumValueStrict<WaterCanvasDifficulty>(rawValue, fullKey, errors)?.let {
                          patch = patch.copy(waterCanvasDifficulty = it)
                          appliedCount++
                        }
                      "introSeen" ->
                        parseBooleanStrict(rawValue, fullKey)?.let {
                          patch = patch.copy(waterCanvasIntroSeen = it)
                          appliedCount++
                        }
                      else ->
                        errors.add(SettingsImportError(fullKey, rawValue, "Unknown setting key"))
                    }
                  }
                }
              }
            }
          }
        }
        XmlPullParser.END_TAG -> {
          when (parser.name) {
            "gestureBindings" -> inGestureBindings = false
            "app", "overlay", "freeCanvas", "waterCanvas" -> {
              inGestureBindings = false
              currentSection = null
            }
          }
        }
      }
      event = parser.next()
    }
  } catch (e: Throwable) {
    errors.add(
      SettingsImportError(
        key = "xml",
        rawValue = "",
        reason = e.message?.takeIf { it.isNotBlank() } ?: "Malformed XML file",
      )
    )
  }

  if (!sawRootTag) {
    errors.add(
      SettingsImportError(
        key = "root",
        rawValue = "",
        reason = "Missing <$SETTINGS_XML_ROOT_TAG> root element",
      )
    )
  }

  if (hasOverlayBindingsSection && overlayBindings.isNotEmpty()) {
    patch = patch.copy(overlayGestureBindings = overlayBindings.toMap())
    appliedCount += overlayBindings.size
  }
  if (hasFcBindingsSection && fcBindings.isNotEmpty()) {
    patch = patch.copy(fcGestureBindings = fcBindings.toMap())
    appliedCount += fcBindings.size
  }

  return SettingsImportResult(
    patch = patch,
    appliedCount = appliedCount,
    errors = errors,
  )
}

internal fun exportAllSettingsToXml(
  context: Context,
  drawingState: DrawingUiState,
  freeCanvasState: FreeCanvasUiState,
  waterCanvasState: WaterCanvasUiState = WaterCanvasUiState(),
  timestampMs: Long = System.currentTimeMillis(),
): FreeCanvasExportResult {
  val baseName = formatSettingsExportBaseName(timestampMs)
  val xmlBytes =
    buildSettingsExportXml(drawingState, freeCanvasState, waterCanvasState)
      .toByteArray(Charsets.UTF_8)
  return exportBytesToDestination(
    context = context,
    uiState = freeCanvasState,
    baseName = baseName,
    extension = "xml",
    mimeType = "text/xml",
    fallbackMimeType = "application/xml",
    writeContent = { out -> out.write(xmlBytes) },
  ).copy(mimeType = "text/xml", isImage = false)
}

internal fun applyValidatedSettingsImport(
  result: SettingsImportResult,
  callbacks: MenuSettingsCallbacks,
  onSetSyncSettingsEnabled: (Boolean) -> Unit,
  onSelectOverlayColor: (Color) -> Unit,
  onSelectOverlayHighlightColor: (Color) -> Unit,
  onUpdateOverlayPaletteColor: (Int, Color) -> Unit,
  onUpdateOverlayHighlightPaletteColor: (Int, Color) -> Unit,
  onSaveOverlayGestureBindings: (Map<GestureTrigger, GestureAction>) -> Unit,
  currentOverlayGestures: Map<GestureTrigger, GestureAction>,
  freeCanvasRepo: FreeCanvasRepository,
  waterCanvasRepo: WaterCanvasRepository? = null,
  onSetEasterEggState: ((Boolean?, Boolean?) -> Unit)? = null,
) {
  val p = result.patch

  // 1. App settings
  p.screenAlwaysOn?.let(callbacks.onToggleScreenAlwaysOn)
  p.autoHideTopBarInFreeCanvas?.let(callbacks.onToggleAutoHideTopBarInFreeCanvas)
  p.rotateScreenIndependently?.let(callbacks.onToggleRotateScreenIndependently)
  p.disableBlur?.let(callbacks.onToggleDisableBlur)
  p.enhancedBlurEnabled?.let(callbacks.onToggleEnhancedBlur)
  p.fastStartupEnabled?.let(callbacks.onToggleFastStartup)
  p.appLanguage?.let(callbacks.onSelectAppLanguage)

  // Disable sync temporarily while applying Overlay + Free Canvas fields independently
  // so imported Overlay values aren't overwritten by Free Canvas values when sync is on.
  val targetSync = p.syncSettingsEnabled
  val hadSeparateOverlayAndFc =
    p.overlayDirection != null || p.overlayBrushThicknessPx != null || p.fcOverlayDirection != null
  if (targetSync == false || hadSeparateOverlayAndFc) {
    onSetSyncSettingsEnabled(false)
  }

  // 2. Overlay settings
  p.overlayDirection?.let(callbacks.onSelectOverlayDirection)
  p.overlayHorizontalLtr?.let(callbacks.onToggleOverlayHorizontalLtr)
  p.overlaySize?.let(callbacks.onSelectOverlaySize)
  p.overlayTransparency?.let(callbacks.onSelectOverlayTransparency)
  p.overlayDoubleClickToCollapseEnabled?.let(callbacks.onToggleOverlayDoubleClickToCollapse)
  p.overlayAutoCollapseOverlayEnabled?.let(callbacks.onToggleOverlayAutoCollapseOverlay)
  p.overlayBrushThicknessPx?.let(callbacks.onOverlayBrushSizeChange)
  p.overlayHighlightThicknessPx?.let(callbacks.onOverlayHighlightSizeChange)
  p.overlayHighlightOpacityPercent?.let(callbacks.onOverlayHighlightOpacityChange)
  p.overlayEraserThicknessPx?.let(callbacks.onOverlayEraserSizeChange)
  p.overlayPaletteColors?.forEachIndexed { idx, color ->
    onUpdateOverlayPaletteColor(idx, color)
  }
  p.overlaySelectedColor?.let(onSelectOverlayColor)
  p.overlayHighlightPaletteColors?.forEachIndexed { idx, color ->
    onUpdateOverlayHighlightPaletteColor(idx, color)
  }
  p.overlaySelectedHighlightColor?.let(onSelectOverlayHighlightColor)
  p.overlayStrokeEraserEnabled?.let(callbacks.onToggleOverlayStrokeEraser)
  p.overlayShapeAutoCorrectionEnabled?.let(callbacks.onToggleOverlayShapeAutoCorrection)
  p.overlayAlignToEightAxisEnabled?.let(callbacks.onToggleOverlayAlignToEightAxis)
  p.overlayGestureBindings?.let { imported ->
    val merged = currentOverlayGestures.toMutableMap()
    merged.putAll(imported)
    onSaveOverlayGestureBindings(merged)
  }

  // 3. Free Canvas settings
  if (p.fcLightBackgroundColor != null || p.fcDarkBackgroundColor != null || p.fcHasBackgroundOverride) {
    freeCanvasRepo.applyImportedBackgroundColors(
      lightBackgroundColor = p.fcLightBackgroundColor,
      darkBackgroundColor = p.fcDarkBackgroundColor,
      activeBackgroundOverride = p.fcActiveBackgroundOverride,
      hasOverrideField = p.fcHasBackgroundOverride,
    )
  }
  p.fcPageDecoration?.let(freeCanvasRepo::setPageDecoration)
  p.fcPageDecorationType?.let(freeCanvasRepo::setPageDecorationType)
  p.fcOverlayDirection?.let(freeCanvasRepo::setOverlayDirection)
  p.fcHorizontalLtr?.let(freeCanvasRepo::setHorizontalLeftToRight)
  p.fcOverlaySize?.let(freeCanvasRepo::setOverlaySize)
  p.fcOverlayTransparency?.let(freeCanvasRepo::setOverlayTransparency)
  p.fcDoubleClickToCollapseEnabled?.let(freeCanvasRepo::setDoubleClickToCollapseEnabled)
  p.fcAutoCollapseOverlayEnabled?.let(freeCanvasRepo::setAutoCollapseOverlayEnabled)
  p.fcBrushThicknessPx?.let(freeCanvasRepo::setAppBrushThickness)
  p.fcHighlightThicknessPx?.let(freeCanvasRepo::setAppHighlightThickness)
  p.fcHighlightOpacityPercent?.let(freeCanvasRepo::setAppHighlightOpacity)
  p.fcEraserThicknessPx?.let(freeCanvasRepo::setAppEraserThickness)
  p.fcPaletteColors?.forEachIndexed { idx, color ->
    freeCanvasRepo.setPaletteColor(idx, color)
  }
  p.fcSelectedColor?.let(freeCanvasRepo::selectColor)
  p.fcHighlightPaletteColors?.forEachIndexed { idx, color ->
    freeCanvasRepo.setHighlightPaletteColor(idx, color)
  }
  p.fcSelectedHighlightColor?.let(freeCanvasRepo::selectHighlightColor)
  p.fcMathFunctionsDetectionEnabled?.let(freeCanvasRepo::setMathFunctionsDetection)
  p.fcRelativeSizeScaling?.let(freeCanvasRepo::setRelativeSizeScaling)
  p.fcStrokeEraserEnabled?.let(freeCanvasRepo::setStrokeEraserEnabled)
  p.fcShapeAutoCorrectionEnabled?.let(freeCanvasRepo::setShapeAutoCorrectionEnabled)
  p.fcAlignToEightAxisEnabled?.let(freeCanvasRepo::setAlignToEightAxisEnabled)
  p.fcTextFontSizeWorld?.let(freeCanvasRepo::setTextFontSize)
  p.fcCheckboxCheckedLineStyle?.let(freeCanvasRepo::setCheckboxCheckedLineStyle)
  p.fcTextPaletteColors?.forEachIndexed { idx, color ->
    if (idx > 0) freeCanvasRepo.setTextPaletteColor(idx, color)
  }
  p.fcSelectedTextColorIndex?.let(freeCanvasRepo::setTextColorIndex)
  p.fcDefaultTextFont?.let { font ->
    freeCanvasRepo.setDefaultFontSelection(font, null)
  }
  p.fcAutoSaveEnabled?.let(freeCanvasRepo::setAutoSaveEnabled)
  p.fcAutoSaveManualSavesOnly?.let(freeCanvasRepo::setAutoSaveManualSavesOnly)
  p.fcSaveViewpointLocationEnabled?.let(freeCanvasRepo::setSaveViewpointLocationEnabled)
  p.fcPreserveCanvasBackground?.let(freeCanvasRepo::setPreserveCanvasBackground)
  p.fcGestureBindings?.let { imported ->
    val merged = freeCanvasRepo.state.value.gestureBindings.toMutableMap()
    merged.putAll(imported)
    freeCanvasRepo.setGestureBindings(merged)
  }

  // 4. Water Canvas enabled state and progress
  if (p.waterCanvasDiscovered != null || p.waterCanvasEnabled != null) {
    if (onSetEasterEggState != null) {
      onSetEasterEggState(p.waterCanvasDiscovered, p.waterCanvasEnabled)
    } else if (p.waterCanvasEnabled != null) {
      callbacks.onToggleEasterEgg(p.waterCanvasEnabled)
    }
  }
  waterCanvasRepo?.applyImportedState(
    levelNumber = p.waterCanvasLevelNumber,
    score = p.waterCanvasScore,
    levelSeed = p.waterCanvasLevelSeed,
    difficulty = p.waterCanvasDifficulty,
    introSeen = p.waterCanvasIntroSeen,
  )

  // Restore sync setting last if imported as enabled
  if (targetSync == true) {
    onSetSyncSettingsEnabled(true)
  }
}
