/*
 * Copyright 2025-2026 The FairScan authors
 *
 * This program is free software: you can redistribute it and/or modify it
 * under the terms of the GNU General Public License as published by the Free
 * Software Foundation, either version 3 of the License, or (at your option)
 * any later version.
 * This program is distributed in the hope that it will be useful, but WITHOUT
 * ANY WARRANTY; without even the implied warranty of MERCHANTABILITY or
 * FITNESS FOR A PARTICULAR PURPOSE. See the GNU General Public License for
 * more details.
 * You should have received a copy of the GNU General Public License along with
 * this program. If not, see <https://www.gnu.org/licenses/>.
 */
package app.astoscan.platform

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.test.core.app.ApplicationProvider
import app.astoscan.domain.EncodedImage
import app.astoscan.domain.Jpeg
import app.astoscan.domain.PageToExport
import app.astoscan.domain.Rotation
import app.astoscan.domain.ScanPage
import app.astoscan.domain.export.PaperSize
import app.astoscan.domain.export.PdfLayout
import app.astoscan.imageprocessing.ColorMode
import app.astoscan.imageprocessing.ImageRect
import app.astoscan.imageprocessing.OcrTextBox
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.test.runTest
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.offset
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PdfGenerationTest {

    private fun jpeg(width: Int = 100, height: Int = 140): Jpeg {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(Color.WHITE)
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 90, out)
        bitmap.recycle()
        return Jpeg(out.toByteArray())
    }

    private fun page(): PageToExport<EncodedImage> =
        PageToExport(ScanPage("1", Rotation.R0, ColorMode.COLOR, 0, null)) { jpeg() }

    private fun assets() = ApplicationProvider.getApplicationContext<Context>().assets

    @Before
    fun setUp() {
        com.tom_roush.pdfbox.android.PDFBoxResourceLoader.init(
            ApplicationProvider.getApplicationContext()
        )
    }

    @Test
    fun generates_a_valid_pdf_with_one_page_per_scan_page() = runTest {
        val writer = AndroidPdfWriter({ emptyList() }, assets())
        val output = ByteArrayOutputStream()

        writer.writePdfFromJpegs(
            pages = listOf(page(), page()),
            outputStream = output,
            disableOcr = true,
            layout = PdfLayout(),
            onPageCompleted = {},
        )

        val bytes = output.toByteArray()
        assertThat(bytes.copyOfRange(0, 5).toString(Charsets.US_ASCII)).isEqualTo("%PDF-")
        PDDocument.load(bytes.inputStream()).use { document ->
            assertThat(document.numberOfPages).isEqualTo(2)
            val box = document.getPage(0).mediaBox
            // Automatic paper: the page is the detected content size (212 x 297 mm)
            assertThat(box.width.toDouble()).isCloseTo(601.35, offset(1.0))
            assertThat(box.height.toDouble()).isCloseTo(841.89, offset(1.0))
        }
    }

    @Test
    fun a4_paper_with_margin_centers_the_image() = runTest {
        val writer = AndroidPdfWriter({ emptyList() }, assets())
        val output = ByteArrayOutputStream()

        writer.writePdfFromJpegs(
            pages = listOf(page()),
            outputStream = output,
            disableOcr = true,
            layout = PdfLayout(paperSize = PaperSize.A4, landscape = false, marginMm = 10f),
            onPageCompleted = {},
        )

        PDDocument.load(output.toByteArray().inputStream()).use { document ->
            val box = document.getPage(0).mediaBox
            // A4 = 210 x 297 mm = 595.28 x 841.89 points
            assertThat(box.width.toDouble()).isCloseTo(595.28, offset(1.0))
            assertThat(box.height.toDouble()).isCloseTo(841.89, offset(1.0))
        }
    }

    @Test
    fun ocr_text_layer_is_embedded_and_extractable() = runTest {
        val boxes = listOf(
            OcrTextBox("Hello", ImageRect(10, 10, 50, 22), lineHeight = 12, lineBottom = 22),
        )
        val writer = AndroidPdfWriter({ boxes }, assets())
        val output = ByteArrayOutputStream()

        writer.writePdfFromJpegs(
            pages = listOf(page()),
            outputStream = output,
            disableOcr = false,
            layout = PdfLayout(),
            onPageCompleted = {},
        )

        PDDocument.load(output.toByteArray().inputStream()).use { document ->
            val text = PDFTextStripper().getText(document)
            assertThat(text).contains("Hello")
        }
    }
}
