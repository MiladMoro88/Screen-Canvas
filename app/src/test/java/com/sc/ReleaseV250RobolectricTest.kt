package com.sc

import android.graphics.Bitmap
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.sc.freecanvas.FREE_CANVAS_IMAGE_MAX_CROP_SUM
import com.sc.freecanvas.FreeCanvasBookmark
import com.sc.freecanvas.FreeCanvasDcfCodec
import com.sc.freecanvas.FreeCanvasImageItem
import com.sc.freecanvas.FreeCanvasImageSettingsModal
import com.sc.freecanvas.FreeCanvasImageStorage
import com.sc.freecanvas.FreeCanvasPageDecoration
import com.sc.freecanvas.FreeCanvasPagePreset
import com.sc.freecanvas.FreeCanvasPagedLayout
import com.sc.freecanvas.FreeCanvasQuickActionsMenu
import com.sc.freecanvas.FreeCanvasSaveSlot
import com.sc.freecanvas.FreeCanvasType
import com.sc.freecanvas.FreeCanvasUiState
import com.sc.freecanvas.trimPagedCanvasEdgeEmptyPages
import com.sc.ui.AppDragDropPopupModal
import com.sc.ui.AppDropFileKind
import com.sc.ui.AppDropParser
import com.sc.ui.ParsedDropBatch
import com.sc.ui.ParsedDropItem
import com.sc.ui.theme.ScreenCanvasTheme
import android.net.Uri
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.util.zip.ZipInputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ReleaseV250RobolectricTest {

  @get:Rule val composeTestRule = createComposeRule()

  private fun createTinyPngBytes(width: Int = 8, height: Int = 6): ByteArray {
    val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    bmp.eraseColor(android.graphics.Color.rgb(66, 133, 244))
    val out = ByteArrayOutputStream()
    bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
    bmp.recycle()
    return out.toByteArray()
  }

  @Test
  fun `image item crop clamping corner radius and hit test`() {
    val base =
      FreeCanvasImageItem(
        id = 1L,
        imageFileId = "img_test.png",
        centerX = 200f,
        centerY = 300f,
        widthWorld = 400f,
        heightWorld = 200f,
        cropLeft = 0f,
        cropTop = 0f,
        cropRight = 0f,
        cropBottom = 0f,
        rotationDegrees = 0f,
        roundedCorners = true,
        zOrder = 10L,
      )
    assertTrue(base.croppedCornerRadiusWorld() > 0f)
    assertEquals(0f, base.copy(roundedCorners = false).croppedCornerRadiusWorld(), 0.001f)

    val overCropped = base.withCrop(left = 0.7f, top = 0.8f, right = 0.6f, bottom = 0.5f)
    val insets = overCropped.sanitizedCrop()
    assertTrue(insets.left + insets.right <= FREE_CANVAS_IMAGE_MAX_CROP_SUM + 0.001f)
    assertTrue(insets.top + insets.bottom <= FREE_CANVAS_IMAGE_MAX_CROP_SUM + 0.001f)

    val rightCropped = base.withCrop(right = 0.5f)
    assertTrue(rightCropped.containsPoint(Offset(100f, 300f)))
    assertFalse(rightCropped.containsPoint(Offset(350f, 300f)))
  }

  @Test
  fun `image storage round trip sanitize and trim`() {
    val tempRoot = Files.createTempDirectory("sc_img_test_").toFile()
    try {
      val png = createTinyPngBytes(12, 8)
      val saved = FreeCanvasImageStorage.writeImageBytes(tempRoot, "../escape/photo.png", png)
      assertTrue(saved.isFile)
      assertEquals(FreeCanvasImageStorage.imagesDir(tempRoot).canonicalPath, saved.parentFile?.canonicalPath)

      val readBack = FreeCanvasImageStorage.readImageBytes(tempRoot, "photo.png")
      assertNotNull(readBack)
      assertTrue(png.contentEquals(readBack!!))

      val dims = FreeCanvasImageStorage.readImageDimensions(saved)
      assertEquals(12 to 8, dims)

      val bmp = FreeCanvasImageStorage.decodeBitmapCached(tempRoot, "photo.png", maxDimPx = 64)
      assertNotNull(bmp)

      FreeCanvasImageStorage.trimForBackground()
      FreeCanvasImageStorage.clearMemoryCache()
      // Disk file must remain intact even after memory cache clear
      assertTrue(saved.isFile)

      FreeCanvasImageStorage.cleanupOrphanedFiles(tempRoot, emptySet())
      assertFalse(saved.exists())
    } finally {
      tempRoot.deleteRecursively()
    }
  }

  @Test
  fun `dcf v2 round trip bundles image under Assets Images without unsupported flag`() {
    val png = createTinyPngBytes(16, 10)
    val imageItem =
      FreeCanvasImageItem(
        id = 7L,
        imageFileId = "img_sample.png",
        centerX = 120f,
        centerY = -40f,
        widthWorld = 320f,
        heightWorld = 200f,
        cropLeft = 0.1f,
        cropTop = 0.05f,
        cropRight = 0.15f,
        cropBottom = 0.0f,
        rotationDegrees = 15f,
        roundedCorners = false,
        zOrder = 42L,
      )
    val slot =
      FreeCanvasSaveSlot(
        id = 1L,
        name = "Image Canvas",
        updatedAtMs = 1_700_000_000_000L,
        lightBackgroundColor = Color.White,
        darkBackgroundColor = Color(0xFF101216),
        activeBackgroundOverride = null,
        pageDecoration = FreeCanvasPageDecoration.BLANK,
        strokes = emptyList(),
        textItems = emptyList(),
        imageItems = listOf(imageItem),
      )

    val zipBytes =
      FreeCanvasDcfCodec.encodeDcfZipBytes(
        slot = slot,
        imageBytesProvider = { id -> if (id == "img_sample.png") png else null },
      )

    var foundAssetEntry = false
    ZipInputStream(zipBytes.inputStream()).use { zis ->
      var entry = zis.nextEntry
      while (entry != null) {
        if (entry.name == "Assets/Images/img_sample.png") {
          foundAssetEntry = true
        }
        entry = zis.nextEntry
      }
    }
    assertTrue("Expected Assets/Images/img_sample.png in exported DCF zip", foundAssetEntry)

    val decoded = FreeCanvasDcfCodec.decodeDcfPackage(zipBytes)
    assertNotNull(decoded)
    assertFalse("Valid v2 images must not trigger unsupported-images warning", decoded!!.hasUnsupportedImages)
    val payload = decoded.payloads.single()
    assertEquals(1, payload.imageItems.size)
    val restored = payload.imageItems.first()
    assertEquals("img_sample.png", restored.imageFileId)
    assertEquals(120f, restored.centerX, 0.01f)
    assertEquals(-40f, restored.centerY, 0.01f)
    assertEquals(0.1f, restored.cropLeft, 0.001f)
    assertEquals(0.15f, restored.cropRight, 0.001f)
    assertEquals(15f, restored.rotationDegrees, 0.01f)
    assertFalse(restored.roundedCorners)
    assertEquals(42L, restored.zOrder)
    assertTrue(png.contentEquals(payload.embeddedImages["img_sample.png"]!!))
  }

  @Test
  fun `auto remove empty pages defaults true and guards edge trimming`() {
    val defaultState = FreeCanvasUiState()
    assertTrue(defaultState.autoRemoveEmptyPagesEnabled)

    val layout =
      FreeCanvasPagedLayout(
        preset = FreeCanvasPagePreset.A4,
        rotated = false,
        pageCount = 5,
      )
    val imageOnMiddle =
      FreeCanvasImageItem(
        id = 3L,
        imageFileId = "mid.png",
        centerX = layout.pageWidth * 0.5f,
        centerY = layout.pageHeight * 2.5f + layout.pageGap(false) * 2f,
        widthWorld = 200f,
        heightWorld = 150f,
        zOrder = 1L,
      )
    val stateWithTrailingAndLeadingEmpty =
      FreeCanvasUiState(
        canvasType = FreeCanvasType.PAGED,
        pagedLayout = layout,
        imageItems = listOf(imageOnMiddle),
        autoRemoveEmptyPagesEnabled = false,
      )
    val kept = trimPagedCanvasEdgeEmptyPages(stateWithTrailingAndLeadingEmpty)
    assertEquals(5, kept.effectivePagedLayout?.safePageCount)

    val trimmed =
      trimPagedCanvasEdgeEmptyPages(
        stateWithTrailingAndLeadingEmpty.copy(autoRemoveEmptyPagesEnabled = true)
      )
    assertEquals(3, trimmed.effectivePagedLayout?.safePageCount)
    assertEquals(1, trimmed.imageItems.size)
  }

  @Test
  fun `image settings modal renders rounded corners checkbox and dispatches toggle`() {
    var toggledValue: Boolean? = null
    val item =
      FreeCanvasImageItem(
        id = 9L,
        imageFileId = "missing_for_unit_test.png",
        centerX = 0f,
        centerY = 0f,
        widthWorld = 300f,
        heightWorld = 200f,
        roundedCorners = true,
      )
    composeTestRule.setContent {
      ScreenCanvasTheme {
        FreeCanvasImageSettingsModal(
          visible = true,
          visibleState = MutableTransitionState(true),
          item = item,
          disableBlur = true,
          canvasBackdrop = null,
          bitmapProvider = { null },
          onDismiss = {},
          onCropChange = { _, _, _, _, _ -> },
          onRoundedCornersChange = { _, checked -> toggledValue = checked },
          onResetCrop = {},
          onDeleteImage = {},
        )
      }
    }

    composeTestRule.onNodeWithTag("image_settings_modal").assertIsDisplayed()
    composeTestRule.onNodeWithTag("image_settings_rounded_corners_row").performClick()
    assertEquals(false, toggledValue)
  }

  @Test
  fun `quick actions insert image triggers callback and renders bookmark group`() {
    var insertClicked = false
    composeTestRule.setContent {
      ScreenCanvasTheme {
        FreeCanvasQuickActionsMenu(
          visible = true,
          visibleState = MutableTransitionState(true),
          isLandscape = false,
          anchorRectInRoot = Rect(24f, 80f, 360f, 180f),
          fallbackTopBarBottomPx = 180,
          fallbackTopBarWidthPx = 0,
          isInfiniteCanvas = true,
          isPagedCanvas = false,
          isPdfViewMode = false,
          disableBlur = true,
          backdrop = null,
          scrollOffsetProvider = { 0 },
          onDismiss = {},
          onSaveNow = {},
          onImportToEdit = {},
          onCenterViewpoint = {},
          onAppendPage = {},
          onInsertImage = { insertClicked = true },
          bookmarks =
            listOf(
              FreeCanvasBookmark(id = 1L, coordX = 0, coordY = 0, name = "Origin"),
              FreeCanvasBookmark(id = 2L, coordX = 50, coordY = 25, name = "Notes"),
            ),
          isCurrentBookmarked = false,
          onJumpToBookmark = {},
          onAddBookmark = {},
        )
      }
    }

    composeTestRule.onNodeWithText("Insert Image").performClick()
    assertTrue(insertClicked)
  }

  @Test
  fun `drag drop parser classifies supported and unsupported files via metadata magic and zip`() {
    assertEquals(
      AppDropFileKind.PDF,
      AppDropParser.classifyByMetadataAndMagic(
        displayName = "doc.bin",
        mimeType = "application/octet-stream",
        headerBytes = "%PDF-1.7".toByteArray(),
      ),
    )
    assertEquals(
      AppDropFileKind.DCF,
      AppDropParser.classifyByMetadataAndMagic(
        displayName = "backup.zip",
        mimeType = "application/zip",
        zipEntryNames = setOf("metadata.xml", "Assets/Images/pic.png"),
      ),
    )
    assertEquals(
      AppDropFileKind.DCF,
      AppDropParser.classifyByMetadataAndMagic(
        displayName = "notes.dcf",
        mimeType = null,
      ),
    )
    assertEquals(
      AppDropFileKind.IMAGE,
      AppDropParser.classifyByMetadataAndMagic(
        displayName = "raw.dat",
        mimeType = null,
        headerBytes = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A),
      ),
    )
    assertEquals(
      AppDropFileKind.IMAGE,
      AppDropParser.classifyByMetadataAndMagic(
        displayName = "photo.jpg",
        mimeType = "image/jpeg",
      ),
    )
    assertEquals(
      AppDropFileKind.IMAGE,
      AppDropParser.classifyByMetadataAndMagic(
        displayName = "clip.bin",
        mimeType = null,
        headerBytes = "RIFF\u0000\u0000\u0000\u0000WEBP".toByteArray(Charsets.ISO_8859_1),
      ),
    )
    assertEquals(
      AppDropFileKind.SETTINGS_XML,
      AppDropParser.classifyByMetadataAndMagic(
        displayName = "Settings_backup.xml",
        mimeType = "application/xml",
        headerBytes = "<?xml version=\"1.0\"?><ScreenCanvasSettings/>".toByteArray(),
      ),
    )
    assertEquals(
      AppDropFileKind.FONT,
      AppDropParser.classifyByMetadataAndMagic(
        displayName = "font.bin",
        mimeType = null,
        headerBytes = byteArrayOf(0x00, 0x01, 0x00, 0x00),
      ),
    )
    assertEquals(
      AppDropFileKind.FONT,
      AppDropParser.classifyByMetadataAndMagic(
        displayName = "custom.otf",
        mimeType = "font/otf",
      ),
    )
    assertEquals(
      AppDropFileKind.UNSUPPORTED,
      AppDropParser.classifyByMetadataAndMagic(
        displayName = "archive.rar",
        mimeType = "application/x-rar-compressed",
        headerBytes = "Rar!".toByteArray(),
      ),
    )
  }

  @Test
  fun `drag drop parser formats file sizes cleanly`() {
    assertEquals(null, AppDropParser.formatFileSize(null))
    assertEquals(null, AppDropParser.formatFileSize(-1L))
    assertEquals("512 B", AppDropParser.formatFileSize(512L))
    assertEquals("2.5 KB", AppDropParser.formatFileSize(2560L))
    assertEquals("1.5 MB", AppDropParser.formatFileSize((1.5 * 1024 * 1024).toLong()))
  }

  @Test
  fun `drag drop popup modal renders item details and confirms import`() {
    var importedBatch: ParsedDropBatch? = null
    val batch =
      ParsedDropBatch(
        items =
          listOf(
            ParsedDropItem(
              uri = Uri.parse("content://example/diagram.png"),
              displayName = "diagram.png",
              mimeType = "image/png",
              sizeBytes = 2048L,
              kind = AppDropFileKind.IMAGE,
            ),
          ),
        droppedOnEditableFreeCanvas = true,
      )
    composeTestRule.setContent {
      ScreenCanvasTheme {
        AppDragDropPopupModal(
          visible = true,
          visibleState = MutableTransitionState(true),
          batch = batch,
          isProcessing = false,
          disableBlur = true,
          backdrop = null,
          onDismiss = {},
          onConfirmImport = { importedBatch = it },
        )
      }
    }

    composeTestRule.onNodeWithTag("app_drag_drop_popup_modal").assertIsDisplayed()
    composeTestRule.onNodeWithText("diagram.png").assertIsDisplayed()
    composeTestRule.onNodeWithTag("app_drag_drop_import_button").performClick()
    assertEquals(batch, importedBatch)
  }
}
