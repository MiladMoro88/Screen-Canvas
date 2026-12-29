package com.sc.freecanvas

import android.content.Context
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.ConcurrentHashMap
import java.util.zip.Inflater
import org.json.JSONArray
import org.json.JSONObject

const val IMPORTED_FONT_ID_PREFIX = "imported_"

enum class ImportedFontVariantRole(val fileBaseName: String) {
  NORMAL("normal"),
  BOLD("bold"),
  THIN("thin"),
  ITALIC("italic"),
  BOLD_ITALIC("bold_italic"),
  THIN_ITALIC("thin_italic"),
}

data class ImportedFontFamily(
  val id: String,
  val displayName: String,
  val normalFileName: String? = null,
  val boldFileName: String? = null,
  val thinFileName: String? = null,
  val italicFileName: String? = null,
  val boldItalicFileName: String? = null,
  val thinItalicFileName: String? = null,
  val supportsVariableBold: Boolean = false,
  val supportsVariableThin: Boolean = false,
  val supportsVariableItalic: Boolean = false,
  val variableWeightMin: Float = 400f,
  val variableWeightMax: Float = 400f,
  val variableSlantMin: Float = 0f,
  val variableSlantMax: Float = 0f,
) {
  val hasNormal: Boolean
    get() = !normalFileName.isNullOrBlank()

  val supportsBold: Boolean
    get() = !boldFileName.isNullOrBlank() || !boldItalicFileName.isNullOrBlank() || supportsVariableBold

  val supportsItalic: Boolean
    get() = !italicFileName.isNullOrBlank() || !boldItalicFileName.isNullOrBlank() || supportsVariableItalic
}

data class ParsedFontMetadata(
  val familyName: String,
  val subfamilyName: String,
  val role: ImportedFontVariantRole,
  val extension: String,
  val normalizedBytes: ByteArray,
  val roleMatchScore: Int = 50,
  val isVariableFont: Boolean = false,
  val supportsVariableBold: Boolean = false,
  val supportsVariableThin: Boolean = false,
  val supportsVariableItalic: Boolean = false,
  val variableWeightMin: Float = 400f,
  val variableWeightMax: Float = 400f,
  val variableSlantMin: Float = 0f,
  val variableSlantMax: Float = 0f,
)

data class ImportedFontsBatchResult(
  val families: List<ImportedFontFamily>,
  val newlyVisibleFamilies: List<ImportedFontFamily>,
  val variantOnlyFamilies: List<String>,
  val importedFileCount: Int,
)

private object ImportedFontCache {
  val typefaces = ConcurrentHashMap<String, Typeface>()
  val fontFamilies = ConcurrentHashMap<String, FontFamily>()
}

internal object SfntFontMetadataParser {
  private val SUPPORTED_EXTENSIONS = setOf("ttf", "otf", "ttc", "woff")

  fun isSupportedFontFileName(fileName: String?): Boolean {
    if (fileName.isNullOrBlank()) return false
    val ext = fileName.substringAfterLast('.', "").lowercase()
    return ext in SUPPORTED_EXTENSIONS
  }

  fun parseAndNormalize(rawBytes: ByteArray, fileNameHint: String?): ParsedFontMetadata? {
    if (rawBytes.size < 16) return null
    val extHint = fileNameHint?.substringAfterLast('.', "")?.lowercase().orEmpty()
    val unwrapped =
      when {
        isWoff1Header(rawBytes) -> unwrapWoff1ToSfnt(rawBytes) ?: return null
        else -> rawBytes
      }
    val magic = readTag(unwrapped, 0) ?: return null
    val outputExt =
      when {
        magic == "ttcf" -> "ttc"
        magic == "OTTO" -> "otf"
        magic == "\u0000\u0001\u0000\u0000" || magic == "true" || magic == "typ1" -> "ttf"
        else -> return null
      }

    val sfntOffset =
      if (magic == "ttcf") {
        if (unwrapped.size < 16) return null
        val tableCount = readUInt32(unwrapped, 8)
        if (tableCount <= 0L) return null
        readUInt32(unwrapped, 12).toInt()
      } else {
        0
      }

    val tables = parseTableDirectory(unwrapped, sfntOffset) ?: return null
    val names = tables["name"]?.let { parseNameTable(unwrapped, it.first, it.second) }.orEmpty()
    val os2 = tables["OS/2"]?.let { parseOs2Table(unwrapped, it.first, it.second) }
    val head = tables["head"]?.let { parseHeadTable(unwrapped, it.first, it.second) }
    val post = tables["post"]?.let { parsePostTable(unwrapped, it.first, it.second) }
    val fvar = tables["fvar"]?.let { parseFvarTable(unwrapped, it.first, it.second) }

    val fallbackFromFile = cleanFamilyNameFromFileName(fileNameHint)
    val rawFamily =
      names[16]?.takeIf { it.isNotBlank() }
        ?: names[1]?.takeIf { it.isNotBlank() }
        ?: fallbackFromFile
        ?: "Imported Font"
    val subfamily =
      names[17]?.takeIf { it.isNotBlank() }
        ?: names[2]?.takeIf { it.isNotBlank() }
        ?: ""
    val fullName = names[4]?.takeIf { it.isNotBlank() }.orEmpty()
    val postScriptName = names[6]?.takeIf { it.isNotBlank() }.orEmpty()

    val cleanFamily = sanitizeDisplayFamilyName(rawFamily, subfamily, fallbackFromFile)
    val (role, score) =
      classifyVariantRoleAndScore(
        subfamilyName = subfamily,
        rawFamilyName = rawFamily,
        fullName = fullName,
        postScriptName = postScriptName,
        fileNameHint = fileNameHint,
        os2 = os2,
        head = head,
        post = post,
        fvar = fvar,
      )

    val finalExt = if (extHint == "otf" && outputExt == "otf") "otf" else outputExt

    return ParsedFontMetadata(
      familyName = cleanFamily,
      subfamilyName = subfamily,
      role = role,
      extension = finalExt,
      normalizedBytes = unwrapped,
      roleMatchScore = score,
      isVariableFont = fvar != null,
      supportsVariableBold = fvar?.supportsBold ?: false,
      supportsVariableThin = false,
      supportsVariableItalic = fvar?.supportsItalic ?: false,
      variableWeightMin = fvar?.weightMin ?: 400f,
      variableWeightMax = fvar?.weightMax ?: 400f,
      variableSlantMin = fvar?.slantMin ?: 0f,
      variableSlantMax = fvar?.slantMax ?: 0f,
    )
  }

  private fun isWoff1Header(bytes: ByteArray): Boolean =
    bytes.size >= 44 &&
      bytes[0] == 'w'.code.toByte() &&
      bytes[1] == 'O'.code.toByte() &&
      bytes[2] == 'F'.code.toByte() &&
      bytes[3] == 'F'.code.toByte()

  private fun unwrapWoff1ToSfnt(woff: ByteArray): ByteArray? =
    runCatching {
      val dis = DataInputStream(ByteArrayInputStream(woff))
      dis.readInt()
      val flavor = dis.readInt()
      dis.readInt()
      val numTables = dis.readUnsignedShort()
      dis.readUnsignedShort()
      dis.readInt()
      dis.skipBytes(24)
      if (numTables <= 0 || numTables > 256) return null

      data class WoffEntry(
        val tag: Int,
        val offset: Int,
        val compLen: Int,
        val origLen: Int,
        val origChecksum: Int,
      )

      val entries = ArrayList<WoffEntry>(numTables)
      for (i in 0 until numTables) {
        entries.add(
          WoffEntry(
            tag = dis.readInt(),
            offset = dis.readInt(),
            compLen = dis.readInt(),
            origLen = dis.readInt(),
            origChecksum = dis.readInt(),
          )
        )
      }

      val baos = ByteArrayOutputStream()
      val dos = DataOutputStream(baos)
      dos.writeInt(flavor)
      dos.writeShort(numTables)
      var maxPower2 = 1
      var log2 = 0
      while (maxPower2 * 2 <= numTables) {
        maxPower2 *= 2
        log2++
      }
      val searchRange = maxPower2 * 16
      dos.writeShort(searchRange)
      dos.writeShort(log2)
      dos.writeShort(numTables * 16 - searchRange)

      var dataOffset = 12 + numTables * 16
      val unpackedTables = ArrayList<ByteArray>(numTables)
      for (entry in entries) {
        if (entry.offset < 0 || entry.compLen < 0 || entry.offset + entry.compLen > woff.size) {
          return null
        }
        val tableBytes =
          if (entry.compLen < entry.origLen) {
            val inflater = Inflater()
            inflater.setInput(woff, entry.offset, entry.compLen)
            val out = ByteArray(entry.origLen)
            val count = inflater.inflate(out)
            inflater.end()
            if (count != entry.origLen) return null
            out
          } else {
            woff.copyOfRange(entry.offset, entry.offset + entry.origLen)
          }
        unpackedTables.add(tableBytes)
        dos.writeInt(entry.tag)
        dos.writeInt(entry.origChecksum)
        dos.writeInt(dataOffset)
        dos.writeInt(tableBytes.size)
        val padded = (tableBytes.size + 3) and 3.inv()
        dataOffset += padded
      }

      for (tableBytes in unpackedTables) {
        dos.write(tableBytes)
        val rem = tableBytes.size % 4
        if (rem != 0) {
          for (p in 0 until (4 - rem)) dos.writeByte(0)
        }
      }
      dos.flush()
      baos.toByteArray()
    }.getOrNull()

  private data class Os2Info(val weightClass: Int, val fsSelection: Int)
  private data class HeadInfo(val macStyle: Int)
  private data class PostInfo(val italicAngle: Float)
  private data class FvarInfo(
    val supportsBold: Boolean,
    val supportsItalic: Boolean,
    val weightMin: Float,
    val weightMax: Float,
    val slantMin: Float,
    val slantMax: Float,
  )

  private fun parseTableDirectory(
    bytes: ByteArray,
    sfntOffset: Int,
  ): Map<String, Pair<Int, Int>>? {
    if (sfntOffset < 0 || sfntOffset + 12 > bytes.size) return null
    val numTables = readUInt16(bytes, sfntOffset + 4)
    if (numTables <= 0 || numTables > 256 || sfntOffset + 12 + numTables * 16 > bytes.size) {
      return null
    }
    val map = HashMap<String, Pair<Int, Int>>(numTables)
    for (i in 0 until numTables) {
      val rec = sfntOffset + 12 + i * 16
      val tag = readTag(bytes, rec) ?: continue
      val offset = readUInt32(bytes, rec + 8).toInt()
      val length = readUInt32(bytes, rec + 12).toInt()
      if (offset >= 0 && length > 0 && offset.toLong() + length.toLong() <= bytes.size.toLong()) {
        map[tag] = offset to length
      }
    }
    return map
  }

  private fun parseNameTable(bytes: ByteArray, tableOffset: Int, tableLength: Int): Map<Int, String> {
    if (tableLength < 6) return emptyMap()
    val count = readUInt16(bytes, tableOffset + 2)
    val stringStorageOffset = tableOffset + readUInt16(bytes, tableOffset + 4)
    val tableEnd = tableOffset + tableLength
    val best = HashMap<Int, Pair<Int, String>>()
    for (i in 0 until count) {
      val rec = tableOffset + 6 + i * 12
      if (rec + 12 > tableEnd) break
      val platformId = readUInt16(bytes, rec)
      val languageId = readUInt16(bytes, rec + 4)
      val nameId = readUInt16(bytes, rec + 6)
      if (nameId !in setOf(1, 2, 4, 6, 16, 17)) continue
      val strLen = readUInt16(bytes, rec + 8)
      val strOffset = stringStorageOffset + readUInt16(bytes, rec + 10)
      if (strOffset < tableOffset || strOffset + strLen > tableEnd || strLen <= 0) continue

      val decoded =
        when (platformId) {
          0, 3 -> String(bytes, strOffset, strLen, Charsets.UTF_16BE)
          1 -> String(bytes, strOffset, strLen, Charsets.ISO_8859_1)
          else -> null
        }?.trim()?.takeIf { it.isNotEmpty() } ?: continue

      val langBonus =
        when {
          platformId == 3 && languageId == 0x0409 -> 10
          platformId == 1 && languageId == 0 -> 8
          platformId == 0 && languageId == 0 -> 6
          else -> 0
        }
      val platformPriority =
        when (platformId) {
          3 -> 3
          0 -> 2
          else -> 1
        }
      val priority = langBonus + platformPriority
      val existing = best[nameId]
      if (existing == null || priority > existing.first) {
        best[nameId] = priority to decoded
      }
    }
    return best.mapValues { it.value.second }
  }

  private fun parseOs2Table(bytes: ByteArray, offset: Int, length: Int): Os2Info? {
    if (length < 64) return null
    val weight = readUInt16(bytes, offset + 4)
    val fsSelection = readUInt16(bytes, offset + 62)
    return Os2Info(weightClass = weight, fsSelection = fsSelection)
  }

  private fun parseHeadTable(bytes: ByteArray, offset: Int, length: Int): HeadInfo? {
    if (length < 46) return null
    val macStyle = readUInt16(bytes, offset + 44)
    return HeadInfo(macStyle = macStyle)
  }

  private fun parsePostTable(bytes: ByteArray, offset: Int, length: Int): PostInfo? {
    if (length < 8) return null
    return PostInfo(italicAngle = readFixed(bytes, offset + 4))
  }

  private fun parseFvarTable(bytes: ByteArray, offset: Int, length: Int): FvarInfo? {
    if (length < 16) return null
    val axesOffset = offset + readUInt16(bytes, offset + 4)
    val axisCount = readUInt16(bytes, offset + 8)
    val axisSize = readUInt16(bytes, offset + 10)
    if (axisSize < 20 || axesOffset + axisCount * axisSize > offset + length) return null
    var supportsBold = false
    var supportsItalic = false
    var weightMin = 400f
    var weightMax = 400f
    var slantMin = 0f
    var slantMax = 0f
    for (i in 0 until axisCount) {
      val rec = axesOffset + i * axisSize
      val tag = readTag(bytes, rec) ?: continue
      val minVal = readFixed(bytes, rec + 4)
      val maxVal = readFixed(bytes, rec + 12)
      when (tag) {
        "wght" -> {
          weightMin = minVal
          weightMax = maxVal
          if (maxVal >= 650f) supportsBold = true
        }
        "ital" -> if (maxVal >= 1f) supportsItalic = true
        "slnt" -> {
          slantMin = minVal
          slantMax = maxVal
          if (minVal <= -6f || maxVal >= 6f) supportsItalic = true
        }
      }
    }
    return FvarInfo(
      supportsBold = supportsBold,
      supportsItalic = supportsItalic,
      weightMin = weightMin,
      weightMax = weightMax,
      slantMin = slantMin,
      slantMax = slantMax,
    )
  }

  private fun tokenizeCamelAndPunct(raw: String): Set<String> {
    if (raw.isBlank()) return emptySet()
    val expanded =
      raw
        .replace(Regex("\\[[^\\]]*\\]"), " ")
        .replace(Regex("([a-z0-9])([A-Z])"), "$1 $2")
        .replace(Regex("([A-Z]+)([A-Z][a-z])"), "$1 $2")
        .lowercase()
    return expanded.split(Regex("[^a-z0-9]+")).filter { it.isNotBlank() }.toSet()
  }

  private fun classifyVariantRoleAndScore(
    subfamilyName: String,
    rawFamilyName: String,
    fullName: String,
    postScriptName: String,
    fileNameHint: String?,
    os2: Os2Info?,
    head: HeadInfo?,
    post: PostInfo?,
    fvar: FvarInfo?,
  ): Pair<ImportedFontVariantRole, Int> {
    val fileStem = fileNameHint?.substringAfterLast('/')?.substringBeforeLast('.').orEmpty()
    val fileStemLower = fileStem.lowercase()
    val subWords = tokenizeCamelAndPunct(subfamilyName)
    val fileWords = tokenizeCamelAndPunct(fileStem)
    val fullWords = tokenizeCamelAndPunct(fullName)
    val psWords = tokenizeCamelAndPunct(postScriptName)
    val rawFamWords = tokenizeCamelAndPunct(rawFamilyName)
    val styleWords = subWords + fileWords + fullWords + psWords
    val hasFvar = fvar != null

    val italicByFlags =
      ((os2?.fsSelection ?: 0) and 0x0201) != 0 ||
        ((head?.macStyle ?: 0) and 2) != 0 ||
        kotlin.math.abs(post?.italicAngle ?: 0f) >= 1.5f
    val italicByText =
      "italic" in styleWords ||
        "ital" in styleWords ||
        "oblique" in styleWords ||
        "slanted" in styleWords ||
        "italic" in rawFamWords ||
        "oblique" in rawFamWords ||
        "bolditalic" in styleWords ||
        "semibolditalic" in styleWords ||
        "extrabolditalic" in styleWords ||
        "blackitalic" in styleWords ||
        "thinitalic" in styleWords ||
        "lightitalic" in styleWords ||
        "mediumitalic" in styleWords ||
        fileStemLower.endsWith("-it") ||
        fileStemLower.endsWith("_it") ||
        fileStemLower.endsWith("-ita") ||
        fileStemLower.endsWith("_ita") ||
        fileStemLower.endsWith("-i") ||
        fileStemLower.endsWith("_i") ||
        fileStemLower.endsWith("-bi") ||
        fileStemLower.endsWith("_bi") ||
        fileStemLower.endsWith("boldit")
    val isItalic = italicByFlags || italicByText

    // Variable fonts represent only upright (NORMAL) and italic (ITALIC) files;
    // bold/bold-italic are derived via the wght axis so we never duplicate axis files.
    if (hasFvar) {
      return if (isItalic) {
        ImportedFontVariantRole.ITALIC to 105
      } else {
        ImportedFontVariantRole.NORMAL to 105
      }
    }

    val weightClass = os2?.weightClass?.takeIf { it in 1..1000 } ?: 400
    val hasSemiBoldWord =
      "semibold" in styleWords ||
        "semibolditalic" in styleWords ||
        "demibold" in styleWords ||
        (("semi" in styleWords || "demi" in styleWords) &&
          ("bold" in styleWords || "bolditalic" in styleWords || "boldit" in styleWords))
    val hasExtraBoldWord =
      "extrabold" in styleWords ||
        "extrabolditalic" in styleWords ||
        "ultrabold" in styleWords ||
        (("extra" in styleWords || "ultra" in styleWords) &&
          ("bold" in styleWords || "bolditalic" in styleWords || "boldit" in styleWords))
    val hasExtraLightWord =
      "extralight" in styleWords ||
        "ultralight" in styleWords ||
        (("extra" in styleWords || "ultra" in styleWords) && "light" in styleWords)
    val explicitRegular =
      ("regular" in subWords || "normal" in subWords || "book" in subWords || "roman" in subWords) &&
        !(
          "bold" in subWords ||
            "semibold" in subWords ||
            "demibold" in subWords ||
            "extrabold" in subWords ||
            "ultrabold" in subWords ||
            "heavy" in subWords ||
            "black" in subWords
        )

    val isBoldByFlags =
      ((os2?.fsSelection ?: 0) and 0x20) != 0 ||
        ((head?.macStyle ?: 0) and 1) != 0 ||
        weightClass >= 600
    val isBoldByText =
      "bold" in styleWords ||
        hasSemiBoldWord ||
        hasExtraBoldWord ||
        "heavy" in styleWords ||
        "black" in styleWords ||
        "bolditalic" in styleWords ||
        "blackitalic" in styleWords ||
        "bold" in rawFamWords ||
        fileStemLower.endsWith("-b") ||
        fileStemLower.endsWith("_b") ||
        fileStemLower.endsWith("-bd") ||
        fileStemLower.endsWith("_bd") ||
        fileStemLower.endsWith("-bi") ||
        fileStemLower.endsWith("_bi") ||
        fileStemLower.endsWith("boldit")
    val isBold = !explicitRegular && (isBoldByFlags || isBoldByText)

    val role =
      when {
        isBold && isItalic -> ImportedFontVariantRole.BOLD_ITALIC
        isBold -> ImportedFontVariantRole.BOLD
        isItalic -> ImportedFontVariantRole.ITALIC
        else -> ImportedFontVariantRole.NORMAL
      }

    // Score each candidate so selecting multiple static weights picks only the ideal
    // representator for Regular, Bold, Italic, and Bold-Italic (ignoring redundant weights).
    val score =
      when (role) {
        ImportedFontVariantRole.NORMAL,
        ImportedFontVariantRole.ITALIC -> {
          when {
            "regular" in styleWords || "normal" in styleWords || "roman" in styleWords -> 100
            weightClass in 390..450 &&
              "medium" !in styleWords &&
              "light" !in styleWords &&
              "thin" !in styleWords &&
              !hasExtraLightWord -> 95
            "book" in styleWords -> 85
            role == ImportedFontVariantRole.ITALIC &&
              "oblique" !in styleWords &&
              "medium" !in styleWords &&
              "light" !in styleWords &&
              "thin" !in styleWords &&
              !hasExtraLightWord -> 92
            "oblique" in styleWords &&
              "medium" !in styleWords &&
              "light" !in styleWords &&
              "thin" !in styleWords &&
              !hasExtraLightWord -> 82
            "medium" in styleWords || weightClass in 480..550 -> 60
            !hasExtraLightWord && ("light" in styleWords || weightClass in 280..360) -> 40
            hasExtraLightWord || weightClass in 180..279 -> 20
            "thin" in styleWords || "hairline" in styleWords || weightClass in 1..179 -> 10
            else -> 75
          }
        }
        ImportedFontVariantRole.BOLD,
        ImportedFontVariantRole.BOLD_ITALIC -> {
          when {
            ("bold" in styleWords || "bolditalic" in styleWords || "boldit" in styleWords) &&
              !hasSemiBoldWord &&
              !hasExtraBoldWord &&
              "black" !in styleWords &&
              "heavy" !in styleWords -> 100
            weightClass in 680..750 && !hasSemiBoldWord && !hasExtraBoldWord -> 95
            hasSemiBoldWord || weightClass in 580..679 -> 75
            hasExtraBoldWord || weightClass in 760..850 -> 55
            "black" in styleWords ||
              "heavy" in styleWords ||
              "blackitalic" in styleWords ||
              weightClass >= 851 -> 40
            else -> 70
          }
        }
        ImportedFontVariantRole.THIN,
        ImportedFontVariantRole.THIN_ITALIC -> 10
      }

    return role to score
  }

  private fun sanitizeDisplayFamilyName(
    rawFamily: String,
    subfamily: String,
    fallbackFromFile: String?,
  ): String {
    val trimmed =
      rawFamily
        .replace(Regex("\\[[^\\]]*\\]"), "")
        .replace(Regex("\\bVariable\\s*Font\\b", RegexOption.IGNORE_CASE), "")
        .trim()
    val stripRegex =
      Regex(
        "\\s*[-_]?\\b(VariableFont|Regular|Normal|Roman|Book|BoldItalic|Bold Italic|BoldIt|SemiBoldItalic|ExtraBoldItalic|BlackItalic|ThinItalic|Thin Italic|LightItalic|MediumItalic|Bold|SemiBold|DemiBold|ExtraBold|UltraBold|Heavy|Black|Thin|Hairline|ExtraLight|UltraLight|Light|Medium|Italic|Ital|Oblique|It)\\b\\s*$",
        RegexOption.IGNORE_CASE,
      )
    var candidate = trimmed
    if (
      subfamily.isNotBlank() &&
        !subfamily.equals("Regular", ignoreCase = true) &&
        candidate.endsWith(" $subfamily", ignoreCase = true)
    ) {
      candidate = candidate.dropLast(subfamily.length + 1).trim()
    }
    repeat(3) {
      val stripped = candidate.replace(stripRegex, "").trim()
      if (stripped.isNotBlank()) candidate = stripped
    }
    return candidate.ifBlank { fallbackFromFile ?: trimmed.ifBlank { "Imported Font" } }
  }

  internal fun cleanFamilyNameFromFileName(fileNameHint: String?): String? {
    if (fileNameHint.isNullOrBlank()) return null
    val base = fileNameHint.substringAfterLast('/').substringBeforeLast('.')
    val stripped =
      base
        .replace(Regex("\\[[^\\]]*\\]"), "")
        .replace(
          Regex(
            "[-_\\s]+(VariableFont|Variable|Regular|Normal|Roman|Book|BoldItalic|Bold_Italic|Bold-Italic|BoldIt|SemiBoldItalic|ExtraBoldItalic|BlackItalic|ThinItalic|Thin_Italic|Thin-Italic|LightItalic|MediumItalic|Bold|SemiBold|DemiBold|ExtraBold|UltraBold|Heavy|Black|Thin|Hairline|ExtraLight|UltraLight|Italic|Ital|Oblique|Medium|Light|It|Bd|Bi|Wght|Slnt|Opsz|Wdth).*$",
            RegexOption.IGNORE_CASE,
          ),
          "",
        )
        .replace(Regex("[-_]+"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()
    return stripped.ifBlank { base.replace(Regex("[-_]+"), " ").trim().takeIf { it.isNotEmpty() } }
  }

  private fun readTag(bytes: ByteArray, offset: Int): String? {
    if (offset < 0 || offset + 4 > bytes.size) return null
    return String(bytes, offset, 4, Charsets.ISO_8859_1)
  }

  private fun readUInt16(bytes: ByteArray, offset: Int): Int {
    if (offset < 0 || offset + 2 > bytes.size) return 0
    return ((bytes[offset].toInt() and 0xFF) shl 8) or (bytes[offset + 1].toInt() and 0xFF)
  }

  private fun readUInt32(bytes: ByteArray, offset: Int): Long {
    if (offset < 0 || offset + 4 > bytes.size) return 0L
    return ByteBuffer.wrap(bytes, offset, 4).order(ByteOrder.BIG_ENDIAN).int.toLong() and 0xFFFFFFFFL
  }

  private fun readFixed(bytes: ByteArray, offset: Int): Float {
    if (offset < 0 || offset + 4 > bytes.size) return 0f
    return ByteBuffer.wrap(bytes, offset, 4).order(ByteOrder.BIG_ENDIAN).int / 65536f
  }
}

internal object FreeCanvasFontStorage {

  fun familyIdForName(displayName: String): String {
    val slug =
      displayName.lowercase()
        .replace(Regex("[^a-z0-9]+"), "_")
        .trim('_')
        .ifEmpty { "font" }
    return "$IMPORTED_FONT_ID_PREFIX$slug"
  }

  private fun resolveMatchingFamilyId(
    parsedFamilyName: String,
    existingFamilies: Map<String, ImportedFontFamily>,
  ): Pair<String, String> {
    val directId = familyIdForName(parsedFamilyName)
    if (existingFamilies.containsKey(directId)) {
      return directId to existingFamilies[directId]!!.displayName
    }
    val parsedCompact = parsedFamilyName.lowercase().replace(Regex("[^a-z0-9]+"), "")
    if (parsedCompact.isNotEmpty()) {
      for ((id, fam) in existingFamilies) {
        val existingCompact = fam.displayName.lowercase().replace(Regex("[^a-z0-9]+"), "")
        if (existingCompact.isNotEmpty() && existingCompact == parsedCompact) {
          return id to fam.displayName
        }
      }
      // Prefix fallback for families whose variant file embeds a trailing shorthand (e.g., "Raleway Italic")
      val bestPrefix =
        existingFamilies.values
          .filter { fam ->
            val ec = fam.displayName.lowercase().replace(Regex("[^a-z0-9]+"), "")
            ec.length >= 3 &&
              parsedCompact.startsWith(ec) &&
              parsedCompact.removePrefix(ec) in
                setOf("it", "ita", "italic", "ital", "oblique", "bd", "bi", "bold", "boldit", "bolditalic", "regular", "normal", "var", "variable", "wght")
          }
          .maxByOrNull { it.displayName.length }
      if (bestPrefix != null) {
        return bestPrefix.id to bestPrefix.displayName
      }
    }
    return directId to parsedFamilyName
  }

  fun importedFontsDir(filesDir: File): File = File(filesDir, "imported_fonts")

  fun variantFile(filesDir: File, familyId: String, fileName: String): File =
    File(File(importedFontsDir(filesDir), familyId), fileName)

  fun importFontsFromUris(
    context: Context,
    uris: List<Uri>,
    existingFamilies: List<ImportedFontFamily>,
  ): ImportedFontsBatchResult {
    val payloads = ArrayList<Pair<String, ByteArray>>(uris.size)
    for (uri in uris) {
      val displayName = resolveUriFileName(context, uri)
      val bytes =
        runCatching {
          context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
        }.getOrNull() ?: continue
      if (bytes.isEmpty()) continue
      if (
        displayName != null &&
          displayName.contains('.') &&
          !SfntFontMetadataParser.isSupportedFontFileName(displayName)
      ) {
        val probe = SfntFontMetadataParser.parseAndNormalize(bytes, displayName) ?: continue
        payloads.add((displayName) to probe.normalizedBytes)
      } else {
        payloads.add((displayName ?: "imported_font.ttf") to bytes)
      }
    }
    return importFontPayloads(
      filesDir = context.filesDir,
      payloads = payloads,
      existingFamilies = existingFamilies,
    )
  }

  fun importFontPayloads(
    filesDir: File,
    payloads: List<Pair<String, ByteArray>>,
    existingFamilies: List<ImportedFontFamily>,
  ): ImportedFontsBatchResult {
    if (payloads.isEmpty()) {
      return ImportedFontsBatchResult(
        families = existingFamilies,
        newlyVisibleFamilies = emptyList(),
        variantOnlyFamilies = emptyList(),
        importedFileCount = 0,
      )
    }

    val familyMap = LinkedHashMap<String, ImportedFontFamily>(existingFamilies.size + payloads.size)
    val hadNormalBefore = HashSet<String>()
    existingFamilies.forEach { fam ->
      familyMap[fam.id] = fam
      if (fam.hasNormal) hadNormalBefore.add(fam.id)
    }

    // Parse all files first, then prune each (familyId, role) to only its best representator
    // (NORMAL, BOLD, ITALIC, BOLD_ITALIC) so selecting multiple weights or variable font sets
    // never stores redundant weights or lets a weaker weight overwrite Regular/Bold/Italic.
    val parsedItems =
      payloads.mapNotNull { (fileNameHint, rawBytes) ->
        SfntFontMetadataParser.parseAndNormalize(rawBytes, fileNameHint)
      }
    if (parsedItems.isEmpty()) {
      return ImportedFontsBatchResult(
        families = existingFamilies,
        newlyVisibleFamilies = emptyList(),
        variantOnlyFamilies = emptyList(),
        importedFileCount = 0,
      )
    }

    // Ensure upright/base families are registered before matching shorthand variant names
    val selectedByFamilyAndRole = LinkedHashMap<Pair<String, ImportedFontVariantRole>, Pair<String, ParsedFontMetadata>>()
    val orderedParsed = parsedItems.sortedByDescending { it.roleMatchScore }
    val provisionalFamilies = LinkedHashMap<String, ImportedFontFamily>(familyMap)
    for (parsed in orderedParsed) {
      val (familyId, displayName) = resolveMatchingFamilyId(parsed.familyName, provisionalFamilies)
      if (!provisionalFamilies.containsKey(familyId)) {
        provisionalFamilies[familyId] = ImportedFontFamily(id = familyId, displayName = displayName)
      }
      val normalizedRole =
        when (parsed.role) {
          ImportedFontVariantRole.THIN -> ImportedFontVariantRole.NORMAL
          ImportedFontVariantRole.THIN_ITALIC -> ImportedFontVariantRole.ITALIC
          else -> parsed.role
        }
      val key = familyId to normalizedRole
      val existingPick = selectedByFamilyAndRole[key]
      if (existingPick == null || parsed.roleMatchScore > existingPick.second.roleMatchScore) {
        selectedByFamilyAndRole[key] = displayName to parsed.copy(role = normalizedRole)
      }
    }

    var importedFileCount = 0
    val touchedFamilyIds = LinkedHashSet<String>()

    for ((key, pick) in selectedByFamilyAndRole) {
      val (familyId, role) = key
      val (displayName, parsed) = pick
      val familyDir = File(importedFontsDir(filesDir), familyId)
      if (!familyDir.exists()) familyDir.mkdirs()

      val targetFileName = "${role.fileBaseName}.${parsed.extension}"
      val targetFile = File(familyDir, targetFileName)
      val writeOk =
        runCatching {
          targetFile.writeBytes(parsed.normalizedBytes)
          Typeface.createFromFile(targetFile)
          true
        }.getOrDefault(false)
      if (!writeOk || !targetFile.exists() || targetFile.length() <= 0L) {
        runCatching { targetFile.delete() }
        continue
      }

      evictCachesForFamily(familyId)

      val current =
        familyMap[familyId]
          ?: ImportedFontFamily(id = familyId, displayName = displayName)

      val updated =
        when (role) {
          ImportedFontVariantRole.NORMAL ->
            current.copy(
              normalFileName = targetFileName,
              supportsVariableBold = current.supportsVariableBold || parsed.supportsVariableBold,
              supportsVariableThin = false,
              supportsVariableItalic = current.supportsVariableItalic || parsed.supportsVariableItalic,
              variableWeightMin = minOf(current.variableWeightMin, parsed.variableWeightMin),
              variableWeightMax = maxOf(current.variableWeightMax, parsed.variableWeightMax),
              variableSlantMin = minOf(current.variableSlantMin, parsed.variableSlantMin),
              variableSlantMax = maxOf(current.variableSlantMax, parsed.variableSlantMax),
            )
          ImportedFontVariantRole.BOLD -> current.copy(boldFileName = targetFileName)
          ImportedFontVariantRole.ITALIC ->
            current.copy(
              italicFileName = targetFileName,
              supportsVariableBold = current.supportsVariableBold || parsed.supportsVariableBold,
              variableWeightMin = minOf(current.variableWeightMin, parsed.variableWeightMin),
              variableWeightMax = maxOf(current.variableWeightMax, parsed.variableWeightMax),
              variableSlantMin = minOf(current.variableSlantMin, parsed.variableSlantMin),
              variableSlantMax = maxOf(current.variableSlantMax, parsed.variableSlantMax),
            )
          ImportedFontVariantRole.BOLD_ITALIC -> current.copy(boldItalicFileName = targetFileName)
          ImportedFontVariantRole.THIN,
          ImportedFontVariantRole.THIN_ITALIC -> current
        }
      familyMap[familyId] = updated
      touchedFamilyIds.add(familyId)
      importedFileCount++
    }

    val finalFamilies = familyMap.values.toList()
    val newlyVisible =
      touchedFamilyIds.mapNotNull { id ->
        val fam = familyMap[id]
        if (fam != null && fam.hasNormal && id !in hadNormalBefore) fam else null
      }
    val variantOnly =
      touchedFamilyIds.mapNotNull { id ->
        val fam = familyMap[id]
        if (fam != null && !fam.hasNormal) fam.displayName else null
      }
    return ImportedFontsBatchResult(
      families = finalFamilies,
      newlyVisibleFamilies = newlyVisible,
      variantOnlyFamilies = variantOnly,
      importedFileCount = importedFileCount,
    )
  }

  internal fun evictCachesForFamily(familyId: String) {
    ImportedFontCache.fontFamilies.remove(familyId)
    ImportedFontCache.typefaces.keys.removeAll { it.startsWith("$familyId|") }
  }

  internal fun clearCaches() {
    ImportedFontCache.fontFamilies.clear()
    ImportedFontCache.typefaces.clear()
  }

  internal fun deleteImportedFontFiles(filesDir: File, familyId: String) {
    evictCachesForFamily(familyId)
    val familyDir = File(importedFontsDir(filesDir), familyId)
    if (familyDir.exists()) {
      runCatching { familyDir.deleteRecursively() }
    }
  }

  @OptIn(ExperimentalTextApi::class)
  fun tryComposeFontFamily(context: Context?, family: ImportedFontFamily): FontFamily? {
    if (context == null) return null
    val filesDir = context.filesDir
    val normalFile =
      family.normalFileName?.let { variantFile(filesDir, family.id, it) }?.takeIf { it.isFile && it.length() > 0L }
    if (normalFile == null) {
      evictCachesForFamily(family.id)
      return null
    }
    ImportedFontCache.fontFamilies[family.id]?.let { return it }

    val fonts = ArrayList<Font>(4)
    fonts.add(Font(file = normalFile, weight = FontWeight.Normal, style = FontStyle.Normal))

    val boldFile =
      family.boldFileName?.let { variantFile(filesDir, family.id, it) }?.takeIf { it.exists() }
    if (boldFile != null) {
      fonts.add(Font(file = boldFile, weight = FontWeight.Bold, style = FontStyle.Normal))
    } else if (family.supportsVariableBold && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      fonts.add(
        Font(
          file = normalFile,
          weight = FontWeight.Bold,
          style = FontStyle.Normal,
          variationSettings = FontVariation.Settings(FontVariation.weight(700)),
        )
      )
    }

    val italicFile =
      family.italicFileName?.let { variantFile(filesDir, family.id, it) }?.takeIf { it.exists() }
    if (italicFile != null) {
      fonts.add(Font(file = italicFile, weight = FontWeight.Normal, style = FontStyle.Italic))
    } else if (family.supportsVariableItalic && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val italSettings =
        if (family.variableSlantMin <= -6f) {
          FontVariation.Settings(FontVariation.slant(-10f))
        } else {
          FontVariation.Settings(FontVariation.italic(1f))
        }
      fonts.add(
        Font(
          file = normalFile,
          weight = FontWeight.Normal,
          style = FontStyle.Italic,
          variationSettings = italSettings,
        )
      )
    }

    val boldItalicFile =
      family.boldItalicFileName?.let { variantFile(filesDir, family.id, it) }?.takeIf { it.exists() }
    if (boldItalicFile != null) {
      fonts.add(Font(file = boldItalicFile, weight = FontWeight.Bold, style = FontStyle.Italic))
    } else if (
      italicFile != null &&
        family.supportsVariableBold &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
    ) {
      fonts.add(
        Font(
          file = italicFile,
          weight = FontWeight.Bold,
          style = FontStyle.Italic,
          variationSettings = FontVariation.Settings(FontVariation.weight(700)),
        )
      )
    } else if (
      family.supportsVariableBold &&
        family.supportsVariableItalic &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
    ) {
      val settings =
        if (family.variableSlantMin <= -6f) {
          FontVariation.Settings(FontVariation.weight(700), FontVariation.slant(-10f))
        } else {
          FontVariation.Settings(FontVariation.weight(700), FontVariation.italic(1f))
        }
      fonts.add(
        Font(
          file = normalFile,
          weight = FontWeight.Bold,
          style = FontStyle.Italic,
          variationSettings = settings,
        )
      )
    }

    return runCatching { FontFamily(fonts) }
      .getOrNull()
      ?.also { ImportedFontCache.fontFamilies[family.id] = it }
  }

  fun composeFontFamily(context: Context?, family: ImportedFontFamily): FontFamily =
    tryComposeFontFamily(context, family) ?: FontFamily.Default

  fun tryLoadAndroidTypeface(
    context: Context?,
    family: ImportedFontFamily,
    isBold: Boolean,
    isItalic: Boolean,
  ): Typeface? {
    if (context == null) return null
    val filesDir = context.filesDir
    val normalFile =
      family.normalFileName?.let { variantFile(filesDir, family.id, it) }?.takeIf { it.isFile && it.length() > 0L }
    val boldFile =
      family.boldFileName?.let { variantFile(filesDir, family.id, it) }?.takeIf { it.isFile && it.length() > 0L }
    val italicFile =
      family.italicFileName?.let { variantFile(filesDir, family.id, it) }?.takeIf { it.isFile && it.length() > 0L }
    val boldItalicFile =
      family.boldItalicFileName?.let { variantFile(filesDir, family.id, it) }?.takeIf { it.isFile && it.length() > 0L }
    if (normalFile == null && boldFile == null && italicFile == null && boldItalicFile == null) {
      evictCachesForFamily(family.id)
      return null
    }

    val effectiveBold = isBold && family.supportsBold
    val effectiveItalic = isItalic && family.supportsItalic
    val cacheKey = "${family.id}|b=$effectiveBold|i=$effectiveItalic"
    ImportedFontCache.typefaces[cacheKey]?.let { return it }

    val resolved: Typeface? =
      when {
        effectiveBold && effectiveItalic -> {
          when {
            boldItalicFile != null -> runCatching { Typeface.createFromFile(boldItalicFile) }.getOrNull()
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
              italicFile != null &&
              family.supportsVariableBold -> {
              runCatching {
                Typeface.Builder(italicFile).setFontVariationSettings("'wght' 700").build()
              }.getOrNull()
            }
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
              normalFile != null &&
              family.supportsVariableBold &&
              family.supportsVariableItalic -> {
              val axisSetting =
                if (family.variableSlantMin <= -6f) "'wght' 700, 'slnt' -10"
                else "'wght' 700, 'ital' 1"
              runCatching {
                Typeface.Builder(normalFile).setFontVariationSettings(axisSetting).build()
              }.getOrNull()
            }
            boldFile != null ->
              runCatching { Typeface.create(Typeface.createFromFile(boldFile), Typeface.ITALIC) }
                .getOrNull()
            italicFile != null ->
              runCatching { Typeface.create(Typeface.createFromFile(italicFile), Typeface.BOLD) }
                .getOrNull()
            else -> normalFile?.let { runCatching { Typeface.createFromFile(it) }.getOrNull() }
          }
        }
        effectiveBold -> {
          when {
            boldFile != null -> runCatching { Typeface.createFromFile(boldFile) }.getOrNull()
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
              normalFile != null &&
              family.supportsVariableBold -> {
              runCatching {
                Typeface.Builder(normalFile).setFontVariationSettings("'wght' 700").build()
              }.getOrNull()
            }
            else -> normalFile?.let { runCatching { Typeface.createFromFile(it) }.getOrNull() }
          }
        }
        effectiveItalic -> {
          when {
            italicFile != null -> runCatching { Typeface.createFromFile(italicFile) }.getOrNull()
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
              normalFile != null &&
              family.supportsVariableItalic -> {
              val axisSetting =
                if (family.variableSlantMin <= -6f) "'slnt' -10" else "'ital' 1"
              runCatching {
                Typeface.Builder(normalFile).setFontVariationSettings(axisSetting).build()
              }.getOrNull()
            }
            else -> normalFile?.let { runCatching { Typeface.createFromFile(it) }.getOrNull() }
          }
        }
        else -> normalFile?.let { runCatching { Typeface.createFromFile(it) }.getOrNull() }
      }

    if (resolved != null) {
      ImportedFontCache.typefaces[cacheKey] = resolved
    }
    return resolved
  }

  fun loadAndroidTypeface(
    context: Context?,
    family: ImportedFontFamily,
    isBold: Boolean,
    isItalic: Boolean,
  ): Typeface = tryLoadAndroidTypeface(context, family, isBold, isItalic) ?: Typeface.DEFAULT

  fun encodeImportedFontsJson(families: List<ImportedFontFamily>): String {
    val arr = JSONArray()
    families.forEach { fam ->
      val obj = JSONObject()
      obj.put("id", fam.id)
      obj.put("displayName", fam.displayName)
      fam.normalFileName?.let { obj.put("normalFile", it) }
      fam.boldFileName?.let { obj.put("boldFile", it) }
      fam.thinFileName?.let { obj.put("thinFile", it) }
      fam.italicFileName?.let { obj.put("italicFile", it) }
      fam.boldItalicFileName?.let { obj.put("boldItalicFile", it) }
      fam.thinItalicFileName?.let { obj.put("thinItalicFile", it) }
      if (fam.supportsVariableBold) obj.put("varBold", true)
      if (fam.supportsVariableThin) obj.put("varThin", true)
      if (fam.supportsVariableItalic) obj.put("varItalic", true)
      if (fam.variableWeightMin != 400f) obj.put("wMin", fam.variableWeightMin.toDouble())
      if (fam.variableWeightMax != 400f) obj.put("wMax", fam.variableWeightMax.toDouble())
      if (fam.variableSlantMin != 0f) obj.put("sMin", fam.variableSlantMin.toDouble())
      if (fam.variableSlantMax != 0f) obj.put("sMax", fam.variableSlantMax.toDouble())
      arr.put(obj)
    }
    return arr.toString()
  }

  fun parseImportedFontsJson(rawJson: String?): List<ImportedFontFamily> {
    if (rawJson.isNullOrBlank()) return emptyList()
    return runCatching {
      val arr = JSONArray(rawJson)
      val out = ArrayList<ImportedFontFamily>(arr.length())
      for (i in 0 until arr.length()) {
        val obj = arr.optJSONObject(i) ?: continue
        val id = obj.optString("id", "").trim()
        val displayName = obj.optString("displayName", "").trim()
        if (id.isEmpty() || displayName.isEmpty()) continue
        out.add(
          ImportedFontFamily(
            id = id,
            displayName = displayName,
            normalFileName = obj.optString("normalFile", "").takeIf { it.isNotBlank() },
            boldFileName = obj.optString("boldFile", "").takeIf { it.isNotBlank() },
            thinFileName = obj.optString("thinFile", "").takeIf { it.isNotBlank() },
            italicFileName = obj.optString("italicFile", "").takeIf { it.isNotBlank() },
            boldItalicFileName = obj.optString("boldItalicFile", "").takeIf { it.isNotBlank() },
            thinItalicFileName = obj.optString("thinItalicFile", "").takeIf { it.isNotBlank() },
            supportsVariableBold = obj.optBoolean("varBold", false),
            supportsVariableThin = obj.optBoolean("varThin", false),
            supportsVariableItalic = obj.optBoolean("varItalic", false),
            variableWeightMin = obj.optDouble("wMin", 400.0).toFloat(),
            variableWeightMax = obj.optDouble("wMax", 400.0).toFloat(),
            variableSlantMin = obj.optDouble("sMin", 0.0).toFloat(),
            variableSlantMax = obj.optDouble("sMax", 0.0).toFloat(),
          )
        )
      }
      out
    }.getOrDefault(emptyList())
  }

  private fun resolveUriFileName(context: Context, uri: Uri): String? {
    val queried =
      runCatching {
        context.contentResolver
          .query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
          ?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
          }
      }.getOrNull()
    return queried?.takeIf { it.isNotBlank() } ?: uri.lastPathSegment?.substringAfterLast('/')
  }
}
