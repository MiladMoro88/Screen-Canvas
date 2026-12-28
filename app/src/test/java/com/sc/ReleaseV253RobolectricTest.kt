package com.sc

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.net.Uri
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.core.app.ApplicationProvider
import com.sc.freecanvas.FreeCanvasRemovePageConfirmDialog
import com.sc.ui.AppDropFileKind
import com.sc.ui.AppDropParser
import com.sc.ui.components.rememberBackdropCaptureState
import com.sc.ui.findActivity
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ReleaseV253RobolectricTest {
  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun parseUrisDetectsExtensionlessNumericFilesByMagicAndRestoresExtensions() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val srcDir = File(context.cacheDir, "v253_drop_src").apply {
      deleteRecursively()
      mkdirs()
    }
    try {
      // 1. PDF with numeric extensionless name
      val pdfFile = File(srcDir, "1000048291").apply {
        writeBytes("%PDF-1.7\n1 0 obj\n<<>>\nendobj\n".toByteArray(Charsets.ISO_8859_1))
      }
      // 2. PNG with numeric extensionless name
      val pngFile = File(srcDir, "2000099112").apply {
        writeBytes(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x00, 0x00, 0x00, 0x0D))
      }
      // 3. DCF ZIP package with numeric extensionless name
      val dcfBytes = ByteArrayOutputStream().use { out ->
        ZipOutputStream(out).use { zos ->
          zos.putNextEntry(ZipEntry("metadata.xml"))
          zos.write("<metadata/>".toByteArray(Charsets.UTF_8))
          zos.closeEntry()
        }
        out.toByteArray()
      }
      val dcfFile = File(srcDir, "3000077333").apply { writeBytes(dcfBytes) }
      // 4. Settings XML with UTF-8 BOM and numeric extensionless name
      val xmlFile = File(srcDir, "4000011222").apply {
        writeBytes(
          "\uFEFF<?xml version=\"1.0\" encoding=\"UTF-8\"?><screenCanvasSettings version=\"1\"><app/></screenCanvasSettings>"
            .toByteArray(Charsets.UTF_8)
        )
      }
      // 5. TTF font with numeric extensionless name
      val fontFile = File(srcDir, "5000055444").apply {
        writeBytes(byteArrayOf(0x00, 0x01, 0x00, 0x00, 0x00, 0x0A, 0x00, 0x80.toByte()))
      }
      // 6. Unsupported binary file with numeric extensionless name
      val binFile = File(srcDir, "6000066555").apply {
        writeBytes(byteArrayOf(0x13, 0x37, 0x42, 0x24, 0x01, 0x02))
      }

      val batch =
        AppDropParser.parseUris(
          context = context,
          uris =
            listOf(
              Uri.fromFile(pdfFile),
              Uri.fromFile(pngFile),
              Uri.fromFile(dcfFile),
              Uri.fromFile(xmlFile),
              Uri.fromFile(fontFile),
              Uri.fromFile(binFile),
            ),
          mimeHints = listOf("application/octet-stream"),
        )

      assertEquals(6, batch.items.size)

      val pdfItem = batch.items[0]
      assertEquals(AppDropFileKind.PDF, pdfItem.kind)
      assertEquals("1000048291.pdf", pdfItem.displayName)
      assertTrue(File(pdfItem.uri.path!!).isFile)

      val pngItem = batch.items[1]
      assertEquals(AppDropFileKind.IMAGE, pngItem.kind)
      assertEquals("2000099112.png", pngItem.displayName)
      assertTrue(File(pngItem.uri.path!!).isFile)

      val dcfItem = batch.items[2]
      assertEquals(AppDropFileKind.DCF, dcfItem.kind)
      assertEquals("3000077333.dcf", dcfItem.displayName)
      assertTrue(File(dcfItem.uri.path!!).isFile)

      val xmlItem = batch.items[3]
      assertEquals(AppDropFileKind.SETTINGS_XML, xmlItem.kind)
      assertEquals("4000011222.xml", xmlItem.displayName)
      assertTrue(File(xmlItem.uri.path!!).isFile)

      val fontItem = batch.items[4]
      assertEquals(AppDropFileKind.FONT, fontItem.kind)
      assertEquals("5000055444.ttf", fontItem.displayName)
      assertTrue(File(fontItem.uri.path!!).isFile)

      val unsupportedItem = batch.items[5]
      assertEquals(AppDropFileKind.UNSUPPORTED, unsupportedItem.kind)
      assertEquals("6000066555", unsupportedItem.displayName)
      // Unsupported file should NOT leave a copy in dropped_imports cache
      assertFalse(unsupportedItem.uri.path!!.contains("dropped_imports"))

      AppDropParser.clearCachedDropFiles(context)
      assertFalse(File(pdfItem.uri.path!!).exists())
    } finally {
      AppDropParser.clearCachedDropFiles(context)
      srcDir.deleteRecursively()
    }
  }

  @Test
  fun findActivityUnwrapsNestedContextWrappers() {
    val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
    val wrappedOnce = ContextWrapper(activity)
    val wrappedTwice = ContextWrapper(wrappedOnce)
    assertSame(activity, wrappedTwice.findActivity())
  }

  @Test
  fun removePageConfirmDialogRendersWithPopupBackdropBlur() {
    composeTestRule.setContent {
      MaterialTheme {
        val backdrop = rememberBackdropCaptureState()
        FreeCanvasRemovePageConfirmDialog(
          pageNumber = 2,
          isPdfCanvas = true,
          disableBlur = false,
          backdrop = backdrop,
          onDismiss = {},
          onConfirmDelete = {},
        )
      }
    }

    composeTestRule.onNodeWithTag("remove_page_confirm_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("remove_page_cancel_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("remove_page_confirm_delete_button").assertIsDisplayed()
  }
}
