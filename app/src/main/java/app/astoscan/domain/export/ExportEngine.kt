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
 *
 * Modified by the AstoScan authors for the AstoScan fork.
 */
package app.astoscan.domain.export

import android.content.Context
import app.astoscan.THUMBNAIL_SIZE_DP
import app.astoscan.data.FileManager
import app.astoscan.data.ImageRepository
import app.astoscan.data.Logger
import app.astoscan.domain.EncodedImage
import app.astoscan.domain.Jpeg
import app.astoscan.domain.PageToExport
import app.astoscan.domain.Png
import app.astoscan.domain.jpegsToExport
import app.astoscan.domain.pagesToExport
import app.astoscan.platform.ImageProcessor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext
import java.io.File

/**
 * Generates real export files (PDF, PNG, JPEG, ZIP) from one or several
 * documents. Pages are processed one at a time to keep memory usage low.
 */
class ExportEngine(
    private val context: Context,
    private val logger: Logger,
    private val fileManager: FileManager,
    private val outputDir: File,
) {
    private val thumbnailSizePx =
        (THUMBNAIL_SIZE_DP * context.resources.displayMetrics.density).toInt()

    suspend fun export(
        sources: List<ExportSource>,
        options: ExportOptions,
        onProgress: (completed: Int, total: Int) -> Unit = { _, _ -> },
    ): List<ExportFile> = withContext(Dispatchers.IO) {
        require(sources.isNotEmpty()) { "No document to export" }
        outputDir.mkdirs()

        val pageCounts = sources.map { countPages(it) }
        val totalPages = pageCounts.sum().coerceAtLeast(1)
        var processed = 0
        val produced = mutableListOf<Pair<ExportSource, List<ExportFile>>>()

        for ((sourceIndex, source) in sources.withIndex()) {
            coroutineContext.ensureActive()
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
            try {
                val repository = ImageRepository(
                    source.directory, ImageProcessor(thumbnailSizePx), scope, logger
                )
                val selection =
                    if (sources.size == 1) options.selectedPages else null
                val files = exportSource(
                    source = source,
                    repository = repository,
                    options = options,
                    selection = selection,
                    onPage = { pageIndex ->
                        processed++
                        onProgress(processed, totalPages)
                    },
                )
                produced.add(source to files)
            } finally {
                scope.cancel()
            }
        }

        if (sources.size == 1) {
            produced.first().second
        } else {
            listOf(createGlobalZip(produced))
        }
    }

    private suspend fun countPages(source: ExportSource): Int {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        return try {
            ImageRepository(source.directory, ImageProcessor(thumbnailSizePx), scope, logger)
                .pages().size
        } finally {
            scope.cancel()
        }
    }

    private suspend fun exportSource(
        source: ExportSource,
        repository: ImageRepository,
        options: ExportOptions,
        selection: Set<Int>?,
        onPage: (Int) -> Unit,
    ): List<ExportFile> {
        val baseName = sanitizeFileName(source.name)
        val allPages = pagesToExport(repository, options.quality)
        val pages = if (selection == null) allPages else allPages.filterIndexed { index, _ ->
            index in selection
        }
        val counter = { index: Int -> onPage(index) }

        return when (options.format) {
            ExportFormat.PDF -> {
                var completed = 0
                val pdf = fileManager.generatePdf(
                    pages = pages,
                    disableOcr = !options.includeOcr,
                    layout = options.pdfLayout,
                ) { pageNumber ->
                    completed = pageNumber
                    counter(pageNumber)
                }
                val target = File(outputDir, "$baseName.pdf")
                val generated = uniqueFile(target)
                pdf.file.renameTo(generated)
                if (completed == 0) counter(pages.size)
                listOf(ExportFile(generated, ExportFormat.PDF.mimeType, generated.name))
            }

            ExportFormat.PNG -> {
                val files = mutableListOf<ExportFile>()
                pages.forEachIndexed { index, page ->
                    coroutineContext.ensureActive()
                    val image = page.image.get()
                    val png = if (image is Png) image else {
                        val mat = image.toMat()
                        try {
                            Png.fromMat(mat)
                        } finally {
                            mat.release()
                        }
                    }
                    val file = uniqueFile(File(outputDir, pageFileName(baseName, index, "png")))
                    file.writeBytes(png.bytes)
                    files.add(ExportFile(file, ExportFormat.PNG.mimeType, file.name))
                    counter(index + 1)
                }
                files
            }

            ExportFormat.JPEG -> {
                val jpegPages = jpegsToExport(repository, options.quality)
                    .filterIndexed { index, _ -> selection == null || index in selection }
                val files = mutableListOf<ExportFile>()
                jpegPages.forEachIndexed { index, page ->
                    coroutineContext.ensureActive()
                    val image = page.image.get()
                    val jpeg = if (options.jpegQuality != null) {
                        val mat = image.toMat()
                        try {
                            Jpeg.fromMat(mat, options.effectiveJpegQuality())
                        } finally {
                            mat.release()
                        }
                    } else image
                    val file = uniqueFile(File(outputDir, pageFileName(baseName, index, "jpg")))
                    file.writeBytes(jpeg.bytes)
                    files.add(ExportFile(file, ExportFormat.JPEG.mimeType, file.name))
                    counter(index + 1)
                }
                files
            }

            ExportFormat.ZIP -> {
                val zipFile = uniqueFile(File(outputDir, "$baseName.zip"))
                val entries = pages.mapIndexed { index, page ->
                    val image = page.image.get()
                    val extension = if (image is Png) "png" else "jpg"
                    counter(index + 1)
                    ZipEntrySource(pageFileName(baseName, index, extension)) {
                        java.io.ByteArrayInputStream(image.bytes)
                    }
                }
                writeZip(zipFile, entries)
                listOf(ExportFile(zipFile, ExportFormat.ZIP.mimeType, zipFile.name))
            }
        }
    }

    private fun createGlobalZip(
        produced: List<Pair<ExportSource, List<ExportFile>>>,
    ): ExportFile {
        val zipFile = uniqueFile(File(outputDir, "AstoScan-export-${System.currentTimeMillis()}.zip"))
        val entries = produced.flatMap { (source, files) ->
            val folder = sanitizeFileName(source.name)
            files.map { file ->
                ZipEntrySource("$folder/${file.file.name}") { file.file.inputStream() }
            }
        }
        writeZip(zipFile, entries)
        return ExportFile(zipFile, ExportFormat.ZIP.mimeType, zipFile.name)
    }

    private fun pageFileName(baseName: String, index: Int, extension: String): String =
        "${baseName}_${(index + 1).toString().padStart(3, '0')}.$extension"

    private fun uniqueFile(desired: File): File {
        if (!desired.exists()) return desired
        val base = desired.nameWithoutExtension
        val extension = desired.extension
        var counter = 1
        var candidate: File
        do {
            candidate = File(desired.parentFile, "$base($counter).$extension")
            counter++
        } while (candidate.exists())
        return candidate
    }
}
