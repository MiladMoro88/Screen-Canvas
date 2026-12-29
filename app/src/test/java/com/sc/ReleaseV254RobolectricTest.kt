package com.sc

import android.content.Context
import android.net.Uri
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.IntSize
import androidx.test.core.app.ApplicationProvider
import com.sc.freecanvas.FreeCanvasFontStorage
import com.sc.freecanvas.FreeCanvasPagePreset
import com.sc.freecanvas.FreeCanvasPagedLayout
import com.sc.freecanvas.FreeCanvasPdfStorage
import com.sc.freecanvas.FreeCanvasQuickActionsMenu
import com.sc.freecanvas.FreeCanvasRepository
import com.sc.freecanvas.ImportedFontVariantRole
import com.sc.freecanvas.SfntFontMetadataParser
import com.sc.freecanvas.clampFreeCanvasPan
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ReleaseV254RobolectricTest {
  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun pagedLayoutPerPageCoordinateHelpersRoundTripAcrossPages() {
    val layout =
      FreeCanvasPagedLayout(
        preset = FreeCanvasPagePreset.A4,
        rotated = false,
        pageCount = 6,
      )
    val samplePages = listOf(0, 1, 2, 3, 5)
    val localYs = listOf(0f, 120.5f, layout.pageHeight * 0.5f, layout.pageHeight - 10f)

    for (seamless in listOf(false, true)) {
      for (pageIdx in samplePages) {
        for (localY in localYs) {
          val visualY = layout.pageTopVisual(pageIdx, seamless) + localY
          assertEquals(
            pageIdx,
            layout.pageIndexAtVisualY(visualY, seamless),
          )
          val computedLocalY = layout.visualYToPageLocalY(visualY, pageIdx, seamless)
          assertEquals(localY, computedLocalY, 0.01f)

          val docY = layout.pageLocalYToDocY(pageIdx, computedLocalY)
          assertEquals(layout.pageTopDoc(pageIdx) + localY, docY, 0.01f)
          assertEquals(layout.visualYToDocY(visualY, pageIdx, seamless), docY, 0.01f)

          val (decodedPage, decodedLocalY) = layout.docYToPageIndexAndLocalY(docY)
          assertEquals(pageIdx, decodedPage)
          assertEquals(localY, decodedLocalY, 0.01f)
          assertEquals(visualY, layout.docYToVisualY(docY, seamless), 0.01f)
        }
      }
    }
  }

  @Test
  fun startAndAppendViewPointsHaveZeroVerticalDriftOnPage3AndBeyond() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = FreeCanvasRepository.createForTesting(context)
    runBlocking { repo.awaitInitialLoad() }
    repo.updateViewportSize(IntSize(1080, 1920))
    repo.createNewPagedCanvasSlot()
    repo.setSeamlessPages(false)

    // Ensure at least 6 pages exist
    while (repo.state.value.effectivePagedLayout!!.safePageCount < 6) {
      val lastIdx = repo.state.value.effectivePagedLayout!!.safePageCount - 1
      repo.appendPageAfter(lastIdx)
    }

    val layout = repo.state.value.effectivePagedLayout!!
    val testPages = listOf(0, 1, 2, 3, 5)

    for (pageIdx in testPages) {
      assertTrue(repo.jumpToPage(pageIdx + 1, topBarBottomPx = 180))
      val snap = repo.state.value
      val scale = snap.renderScale
      val panX = snap.panOffset.x
      val panY = snap.panOffset.y

      val targetLocalY = 260f
      val startVisY = layout.pageTopVisual(pageIdx, seamless = false) + targetLocalY
      val startVisX = 320f
      val startViewPt = Offset(startVisX * scale + panX, startVisY * scale + panY)

      val expectedStartDocY = layout.visualYToDocY(startVisY, pageIdx, seamless = false)

      val movedLocalY = 390f
      val movedVisY = layout.pageTopVisual(pageIdx, seamless = false) + movedLocalY
      val movedVisX = 410f
      val movedViewPt = Offset(movedVisX * scale + panX, movedVisY * scale + panY)
      val expectedMovedDocY = layout.visualYToDocY(movedVisY, pageIdx, seamless = false)

      repo.startStrokeAtViewPoint(startViewPt)
      repo.appendViewPoints(listOf(movedViewPt))
      val activePoints = repo.state.value.activeStroke?.points
      assertNotNull("Expected active stroke points on page ${pageIdx + 1}", activePoints)
      assertTrue("Expected at least 2 points on page ${pageIdx + 1}", activePoints!!.size >= 2)

      val p0 = activePoints.first()
      val p1 = activePoints.last()
      assertEquals("Page ${pageIdx + 1} start point Y drift", expectedStartDocY, p0.y, 0.5f)
      assertEquals("Page ${pageIdx + 1} moved point Y drift", expectedMovedDocY, p1.y, 0.5f)
      assertEquals(pageIdx, layout.pageIndexAtDocY(p0.y))
      assertEquals(pageIdx, layout.pageIndexAtDocY(p1.y))
      // Ensure moved point did NOT jump downward by pageIdx * pageGap
      assertEquals(movedLocalY - targetLocalY, p1.y - p0.y, 0.5f)

      repo.finishStroke()
    }
  }

  @Test
  fun jumpToPagePlacesPagedAndPdfPagesTenPixelsBelowTopBar() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = FreeCanvasRepository.createForTesting(context)
    runBlocking { repo.awaitInitialLoad() }
    repo.updateViewportSize(IntSize(1080, 1920))

    val topBarBottomPx = 180
    val expectedScreenTopY = topBarBottomPx + 10f

    // 1. Paged canvas (pages 1 and 3)
    repo.createNewPagedCanvasSlot()
    repo.setSeamlessPages(false)
    while (repo.state.value.effectivePagedLayout!!.safePageCount < 4) {
      repo.appendPageAfter(repo.state.value.effectivePagedLayout!!.safePageCount - 1)
    }
    val pagedLayout = repo.state.value.effectivePagedLayout!!
    for (pageNumber in listOf(1, 3)) {
      assertTrue(repo.jumpToPage(pageNumber, topBarBottomPx = topBarBottomPx))
      val snap = repo.state.value
      val targetTop = pagedLayout.pageTopVisual(pageNumber - 1, seamless = false)
      val screenTopY = (targetTop * snap.zoom) + snap.panOffset.y
      assertEquals(
        "Paged page $pageNumber should sit 10px below topbar",
        expectedScreenTopY,
        screenTopY,
        0.5f,
      )
    }

    // 2. Clamp helper honors minTopMarginPx even when larger than default margin
    val clamped =
      clampFreeCanvasPan(
        pan = Offset(0f, 190f),
        zoom = 1f,
        viewportSize = IntSize(1080, 1920),
        canvasWidth = 1000f,
        canvasHeight = 4000f,
        isPdf = true,
        isInfinite = false,
        baseScale = 1f,
        minTopMarginPx = 190f,
      )
    assertEquals(190f, clamped.y, 0.01f)

    // 3. PDF canvas (pages 1 and 2)
    val pdfBytes = FreeCanvasPdfStorage.createTestPdfBytes(listOf(600 to 800, 600 to 800, 600 to 800))
    val pdfFile = File(context.cacheDir, "v254_bookmark_jump.pdf").apply { writeBytes(pdfBytes) }
    try {
      val imported = runBlocking { repo.importPdfFromUri(context, Uri.fromFile(pdfFile)) }
      assertNotNull(imported)
      val doc = repo.state.value.activePdfDocument!!
      for (pageNumber in listOf(1, 2)) {
        assertTrue(repo.jumpToPage(pageNumber, topBarBottomPx = topBarBottomPx))
        val snap = repo.state.value
        val targetTop = doc.pages[pageNumber - 1].top
        val screenTopY = (targetTop * snap.zoom) + snap.panOffset.y
        assertEquals(
          "PDF page $pageNumber should sit 10px below topbar",
          expectedScreenTopY,
          screenTopY,
          0.5f,
        )
      }
    } finally {
      pdfFile.delete()
    }
  }

  @Test
  fun resetAndNewCanvasAndInAppPdfViewModeClearImagesAndSetOriginFlag() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = FreeCanvasRepository.createForTesting(context)
    runBlocking { repo.awaitInitialLoad() }
    repo.updateViewportSize(IntSize(1080, 1920))

    // Reset canvas clears images
    assertNotNull(repo.addImageAtViewportCenter("img_a", 200, 200))
    assertEquals(1, repo.state.value.imageItems.size)
    assertNotNull(repo.state.value.selectedImageId)
    repo.resetCanvasSession()
    assertTrue(repo.state.value.imageItems.isEmpty())
    assertNull(repo.state.value.selectedImageId)
    assertFalse(repo.state.value.pdfViewOpenedFromInAppSave)

    // Reset to empty canvas clears images
    assertNotNull(repo.addImageAtViewportCenter("img_b", 200, 200))
    assertEquals(1, repo.state.value.imageItems.size)
    repo.resetToEmptyCanvas()
    assertTrue(repo.state.value.imageItems.isEmpty())
    assertNull(repo.state.value.selectedImageId)
    assertFalse(repo.state.value.pdfViewOpenedFromInAppSave)

    // New infinite canvas slot clears images
    assertNotNull(repo.addImageAtViewportCenter("img_c", 200, 200))
    assertEquals(1, repo.state.value.imageItems.size)
    repo.createNewInfiniteCanvasSlot()
    assertTrue(repo.state.value.imageItems.isEmpty())
    assertNull(repo.state.value.selectedImageId)
    assertFalse(repo.state.value.pdfViewOpenedFromInAppSave)

    // Opening a saved PDF slot in view-only mode sets pdfViewOpenedFromInAppSave=true and clears images
    val pdfBytes = FreeCanvasPdfStorage.createTestPdfBytes(listOf(600 to 800))
    val pdfFile = File(context.cacheDir, "v254_view_mode.pdf").apply { writeBytes(pdfBytes) }
    try {
      val importedSlot = runBlocking { repo.importPdfFromUri(context, Uri.fromFile(pdfFile)) }
      assertNotNull(importedSlot)
      assertNotNull(repo.addImageAtViewportCenter("img_d", 200, 200))
      assertEquals(1, repo.state.value.imageItems.size)

      val opened = repo.openSavedPdfSlotInViewMode(importedSlot!!.id)
      assertNotNull(opened)
      assertTrue(repo.state.value.isPdfViewMode)
      assertTrue(repo.state.value.pdfViewOpenedFromInAppSave)
      assertTrue(repo.state.value.imageItems.isEmpty())
      assertNull(repo.state.value.selectedImageId)
    } finally {
      pdfFile.delete()
    }
  }

  @Test
  fun fontParserCleansNamesPrunesStaticWeightsAndGroupsVariablePairs() {
    assertEquals("Raleway", SfntFontMetadataParser.cleanFamilyNameFromFileName("Raleway-Italic.ttf"))
    assertEquals("Raleway", SfntFontMetadataParser.cleanFamilyNameFromFileName("Raleway-Italic[wght].ttf"))
    assertEquals("Raleway", SfntFontMetadataParser.cleanFamilyNameFromFileName("Raleway-VariableFont_wght.ttf"))
    assertEquals("MyFont", SfntFontMetadataParser.cleanFamilyNameFromFileName("MyFont-BoldIt.ttf"))

    val context = ApplicationProvider.getApplicationContext<Context>()
    val testFilesDir = File(context.cacheDir, "v254_fonts_test").apply {
      deleteRecursively()
      mkdirs()
    }
    try {
      // Static multi-weight batch: Regular, Light, Medium, SemiBold, Bold, Black, Italic, BoldItalic
      val staticBatch =
        listOf(
          "Alpha-Light.ttf" to buildSyntheticTtf("Alpha", "Light", 300, 0, 0, 0f, false),
          "Alpha-Medium.ttf" to buildSyntheticTtf("Alpha", "Medium", 500, 0, 0, 0f, false),
          "Alpha-Regular.ttf" to buildSyntheticTtf("Alpha", "Regular", 400, 0x40, 0, 0f, false),
          "Alpha-SemiBold.ttf" to buildSyntheticTtf("Alpha", "SemiBold", 600, 0x20, 1, 0f, false),
          "Alpha-Black.ttf" to buildSyntheticTtf("Alpha", "Black", 900, 0x20, 1, 0f, false),
          "Alpha-Bold.ttf" to buildSyntheticTtf("Alpha", "Bold", 700, 0x20, 1, 0f, false),
          "Alpha-Italic.ttf" to buildSyntheticTtf("Alpha", "Italic", 400, 0x01, 2, -12f, false),
          "Alpha-BoldItalic.ttf" to buildSyntheticTtf("Alpha", "Bold Italic", 700, 0x21, 3, -12f, false),
        )
      // Verify parsed roles & score ranking favor Regular/Bold/Italic/BoldItalic over extra weights
      val parsedStatic = staticBatch.mapNotNull { (name, bytes) -> SfntFontMetadataParser.parseAndNormalize(bytes, name) }
      val bestNormal = parsedStatic.filter { it.role == ImportedFontVariantRole.NORMAL }.maxBy { it.roleMatchScore }
      val bestBold = parsedStatic.filter { it.role == ImportedFontVariantRole.BOLD }.maxBy { it.roleMatchScore }
      assertEquals("Regular", bestNormal.subfamilyName)
      assertEquals("Bold", bestBold.subfamilyName)

      val staticResult =
        FreeCanvasFontStorage.importFontPayloads(
          filesDir = testFilesDir,
          payloads = staticBatch,
          existingFamilies = emptyList(),
        )
      val alphaFamily = staticResult.families.single { it.displayName == "Alpha" }
      assertEquals("normal.ttf", alphaFamily.normalFileName)
      assertEquals("bold.ttf", alphaFamily.boldFileName)
      assertEquals("italic.ttf", alphaFamily.italicFileName)
      assertEquals("bold_italic.ttf", alphaFamily.boldItalicFileName)
      assertNull(alphaFamily.thinFileName)
      assertNull(alphaFamily.thinItalicFileName)
      val alphaDir = File(FreeCanvasFontStorage.importedFontsDir(testFilesDir), alphaFamily.id)
      assertFalse(File(alphaDir, "thin.ttf").exists())
      assertFalse(File(alphaDir, "thin_italic.ttf").exists())

      // Variable upright + italic pair across separate imports with prefix/shorthand name
      val varUpright =
        FreeCanvasFontStorage.importFontPayloads(
          filesDir = testFilesDir,
          payloads =
            listOf(
              "Raleway[wght].ttf" to
                buildSyntheticTtf("Raleway", "Regular", 400, 0x40, 0, 0f, includeFvarWght = true),
            ),
          existingFamilies = staticResult.families,
        )
      val varCombined =
        FreeCanvasFontStorage.importFontPayloads(
          filesDir = testFilesDir,
          payloads =
            listOf(
              "Raleway-Italic[wght].ttf" to
                buildSyntheticTtf("Raleway Italic", "Italic", 400, 0x01, 2, -10f, includeFvarWght = true),
            ),
          existingFamilies = varUpright.families,
        )
      val ralewayFamilies = varCombined.families.filter { it.displayName.startsWith("Raleway") }
      assertEquals("Expected upright and italic variable fonts to group into 1 family", 1, ralewayFamilies.size)
      val raleway = ralewayFamilies.single()
      assertEquals("normal.ttf", raleway.normalFileName)
      assertEquals("italic.ttf", raleway.italicFileName)
      assertTrue(raleway.supportsVariableBold)
      assertFalse(raleway.supportsVariableThin)
    } finally {
      testFilesDir.deleteRecursively()
    }
  }

  @Test
  fun quickActionsHidesImportToEditWhenPdfViewOpenedFromInAppSave() {
    composeTestRule.setContent {
      MaterialTheme {
        FreeCanvasQuickActionsMenu(
          visible = true,
          visibleState = MutableTransitionState(true),
          isLandscape = false,
          anchorRectInRoot = Rect(100f, 100f, 180f, 180f),
          fallbackTopBarBottomPx = 180,
          fallbackTopBarWidthPx = 1080,
          isInfiniteCanvas = false,
          isPagedCanvas = false,
          isPdfEditMode = false,
          canRemovePage = false,
          isPdfViewMode = true,
          pdfViewOpenedFromInAppSave = true,
          disableBlur = true,
          backdrop = null,
          scrollOffsetProvider = { 0 },
          onDismiss = {},
          onSaveNow = {},
          onImportToEdit = {},
          onCenterViewpoint = {},
          onAppendPage = {},
          onInsertImage = {},
        )
      }
    }
    composeTestRule.onNodeWithTag("quick_actions_import_to_edit_button").assertDoesNotExist()
  }

  @Test
  fun quickActionsShowsImportToEditWhenPdfViewOpenedExternally() {
    composeTestRule.setContent {
      MaterialTheme {
        FreeCanvasQuickActionsMenu(
          visible = true,
          visibleState = MutableTransitionState(true),
          isLandscape = false,
          anchorRectInRoot = Rect(100f, 100f, 180f, 180f),
          fallbackTopBarBottomPx = 180,
          fallbackTopBarWidthPx = 1080,
          isInfiniteCanvas = false,
          isPagedCanvas = false,
          isPdfEditMode = false,
          canRemovePage = false,
          isPdfViewMode = true,
          pdfViewOpenedFromInAppSave = false,
          disableBlur = true,
          backdrop = null,
          scrollOffsetProvider = { 0 },
          onDismiss = {},
          onSaveNow = {},
          onImportToEdit = {},
          onCenterViewpoint = {},
          onAppendPage = {},
          onInsertImage = {},
        )
      }
    }
    composeTestRule.onNodeWithTag("quick_actions_import_to_edit_button").assertIsDisplayed()
  }

  private fun buildSyntheticTtf(
    familyName: String,
    subfamilyName: String,
    weightClass: Int,
    fsSelection: Int,
    macStyle: Int,
    italicAngle: Float,
    includeFvarWght: Boolean,
  ): ByteArray {
    val tables = linkedMapOf<String, ByteArray>()
    tables["OS/2"] = ByteBuffer.allocate(68).order(ByteOrder.BIG_ENDIAN).apply {
      putShort(4, weightClass.toShort())
      putShort(62, fsSelection.toShort())
    }.array()
    tables["head"] = ByteBuffer.allocate(54).order(ByteOrder.BIG_ENDIAN).apply {
      putShort(44, macStyle.toShort())
    }.array()
    tables["post"] = ByteBuffer.allocate(32).order(ByteOrder.BIG_ENDIAN).apply {
      putInt(4, (italicAngle * 65536f).toInt())
    }.array()
    tables["name"] = buildNameTable(
      mapOf(
        1 to familyName,
        2 to subfamilyName,
        4 to "$familyName $subfamilyName".trim(),
        6 to "$familyName-$subfamilyName".replace(" ", ""),
      )
    )
    if (includeFvarWght) {
      tables["fvar"] = ByteBuffer.allocate(36).order(ByteOrder.BIG_ENDIAN).apply {
        putInt(0, 0x00010000)
        putShort(4, 16)
        putShort(6, 2)
        putShort(8, 1)
        putShort(10, 20)
        putShort(12, 0)
        putShort(14, 0)
        // axis record at offset 16
        put(16, 'w'.code.toByte())
        put(17, 'g'.code.toByte())
        put(18, 'h'.code.toByte())
        put(19, 't'.code.toByte())
        putInt(20, 100 * 65536) // minValue = 100
        putInt(24, 400 * 65536) // defaultValue = 400
        putInt(28, 900 * 65536) // maxValue = 900
        putShort(32, 0)
        putShort(34, 256)
      }.array()
    }

    val numTables = tables.size
    val baos = ByteArrayOutputStream()
    val dos = DataOutputStream(baos)
    dos.writeInt(0x00010000) // TrueType flavor
    dos.writeShort(numTables)
    dos.writeShort(numTables * 16)
    dos.writeShort(0)
    dos.writeShort(0)

    var dataOffset = 12 + numTables * 16
    for ((tag, bytes) in tables) {
      dos.write(tag.toByteArray(Charsets.ISO_8859_1))
      dos.writeInt(0)
      dos.writeInt(dataOffset)
      dos.writeInt(bytes.size)
      dataOffset += (bytes.size + 3) and 3.inv()
    }
    for (bytes in tables.values) {
      dos.write(bytes)
      val pad = (4 - (bytes.size % 4)) % 4
      repeat(pad) { dos.writeByte(0) }
    }
    dos.flush()
    return baos.toByteArray()
  }

  private fun buildNameTable(entries: Map<Int, String>): ByteArray {
    val stringData = ByteArrayOutputStream()
    val records = ArrayList<IntArray>()
    for ((nameId, value) in entries) {
      val encoded = value.toByteArray(Charsets.UTF_16BE)
      val offset = stringData.size()
      stringData.write(encoded)
      records.add(intArrayOf(3, 1, 0x0409, nameId, encoded.size, offset))
    }
    val stringBytes = stringData.toByteArray()
    val storageOffset = 6 + records.size * 12
    val buf = ByteBuffer.allocate(storageOffset + stringBytes.size).order(ByteOrder.BIG_ENDIAN)
    buf.putShort(0)
    buf.putShort(records.size.toShort())
    buf.putShort(storageOffset.toShort())
    for (rec in records) {
      buf.putShort(rec[0].toShort())
      buf.putShort(rec[1].toShort())
      buf.putShort(rec[2].toShort())
      buf.putShort(rec[3].toShort())
      buf.putShort(rec[4].toShort())
      buf.putShort(rec[5].toShort())
    }
    buf.put(stringBytes)
    return buf.array()
  }
}
