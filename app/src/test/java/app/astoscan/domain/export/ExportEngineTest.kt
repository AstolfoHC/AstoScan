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
package app.astoscan.domain.export

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import androidx.test.core.app.ApplicationProvider
import app.astoscan.data.FileManager
import app.astoscan.data.Logger
import app.astoscan.platform.AndroidPdfWriter
import com.tom_roush.pdfbox.pdmodel.PDDocument
import kotlinx.coroutines.test.runTest
import org.assertj.core.api.Assertions.assertThat
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.zip.ZipInputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ExportEngineTest {

    enum class PageKind { COLOR_JPEG, BW_PNG }

    @get:Rule
    val folder = TemporaryFolder()

    private lateinit var context: Context
    private lateinit var outputDir: File
    private lateinit var engine: ExportEngine
    private val logger = Logger { _, _, _ -> }

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        outputDir = folder.newFolder("output")
        val pdfWriter = AndroidPdfWriter({ emptyList() }, context.assets)
        val fileManager = FileManager(
            folder.newFolder("pdfs"),
            folder.newFolder("external"),
            pdfWriter,
        )
        engine = ExportEngine(context, logger, fileManager, outputDir)
    }

    private fun writeImage(file: File, width: Int = 80, height: Int = 110) {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(Color.WHITE)
        file.outputStream().use {
            bitmap.compress(
                if (file.extension == "png") Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG,
                90,
                it,
            )
        }
        bitmap.recycle()
    }

    /**
     * Creates a document directory. Pages are written as already-processed files,
     * exactly like a real scan, so the export engine reads them without needing
     * OpenCV conversions.
     */
    private fun createDocument(
        id: String = "doc1",
        name: String = "My document",
        kinds: List<PageKind> = listOf(PageKind.COLOR_JPEG),
    ): ExportSource {
        val dir = folder.newFolder("document-$id-$name")
        val processed = File(dir, "scanned_pages").apply { mkdirs() }
        File(dir, "sources").mkdirs()
        val pages = kinds.mapIndexed { index, kind ->
            val pageId = "${1000 + index}"
            when (kind) {
                PageKind.COLOR_JPEG -> {
                    writeImage(File(processed, "$pageId.color.jpg"))
                    """{"id":"$pageId","colorMode":"COLOR"}"""
                }
                PageKind.BW_PNG -> {
                    writeImage(File(processed, "$pageId.black_and_white.png"))
                    """{"id":"$pageId","colorMode":"BLACK_AND_WHITE"}"""
                }
            }
        }
        File(processed, "document.json").writeText(
            """{"version":2,"pages":[${pages.joinToString(",")}]}"""
        )
        return ExportSource(id, name, dir)
    }

    @Test
    fun export_pdf_produces_a_valid_pdf() = runTest {
        val source = createDocument(kinds = listOf(PageKind.COLOR_JPEG, PageKind.COLOR_JPEG))
        val files = engine.export(
            listOf(source),
            ExportOptions(format = ExportFormat.PDF, includeOcr = false),
        )

        assertThat(files).hasSize(1)
        assertThat(files.first().file.extension).isEqualTo("pdf")
        PDDocument.load(files.first().file.inputStream()).use { document ->
            assertThat(document.numberOfPages).isEqualTo(2)
        }
    }

    @Test
    fun export_jpeg_produces_one_file_per_page() = runTest {
        val source = createDocument(kinds = listOf(PageKind.COLOR_JPEG, PageKind.COLOR_JPEG))
        val files = engine.export(listOf(source), ExportOptions(format = ExportFormat.JPEG))

        assertThat(files).hasSize(2)
        files.forEach { exportFile ->
            assertThat(exportFile.file.extension).isEqualTo("jpg")
            val bitmap = BitmapFactory.decodeFile(exportFile.file.absolutePath)
            assertThat(bitmap).isNotNull()
            bitmap.recycle()
        }
    }

    @Test
    fun export_png_produces_one_file_per_page() = runTest {
        val source = createDocument(kinds = listOf(PageKind.BW_PNG, PageKind.BW_PNG))
        val files = engine.export(listOf(source), ExportOptions(format = ExportFormat.PNG))

        assertThat(files).hasSize(2)
        files.forEach { exportFile ->
            assertThat(exportFile.file.extension).isEqualTo("png")
            val bitmap = BitmapFactory.decodeFile(exportFile.file.absolutePath)
            assertThat(bitmap).isNotNull()
            bitmap.recycle()
        }
    }

    @Test
    fun export_zip_contains_all_pages() = runTest {
        val source = createDocument(kinds = listOf(PageKind.COLOR_JPEG, PageKind.BW_PNG))
        val files = engine.export(listOf(source), ExportOptions(format = ExportFormat.ZIP))

        assertThat(files).hasSize(1)
        val entries = zipEntries(files.first().file)
        assertThat(entries).hasSize(2)
        assertThat(entries.first()).startsWith("My document_")
    }

    @Test
    fun multiple_documents_are_packed_in_one_zip() = runTest {
        val files = engine.export(
            listOf(
                createDocument("a", "First", listOf(PageKind.COLOR_JPEG)),
                createDocument("b", "Second", listOf(PageKind.COLOR_JPEG)),
            ),
            ExportOptions(format = ExportFormat.PDF, includeOcr = false),
        )

        assertThat(files).hasSize(1)
        assertThat(files.first().file.extension).isEqualTo("zip")
        val entries = zipEntries(files.first().file)
        assertThat(entries).anyMatch { it.startsWith("First/") }
        assertThat(entries).anyMatch { it.startsWith("Second/") }
    }

    @Test
    fun page_selection_limits_the_export() = runTest {
        val source = createDocument(kinds = listOf(PageKind.COLOR_JPEG, PageKind.COLOR_JPEG))
        val files = engine.export(
            listOf(source),
            ExportOptions(format = ExportFormat.JPEG, selectedPages = setOf(1)),
        )

        assertThat(files).hasSize(1)
    }

    private fun zipEntries(file: File): List<String> {
        val entries = mutableListOf<String>()
        ZipInputStream(file.inputStream()).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                entries.add(entry.name)
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }
        return entries
    }
}
