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

import app.astoscan.domain.ExportQuality

enum class ExportFormat(val mimeType: String, val extension: String) {
    PDF("application/pdf", "pdf"),
    PNG("image/png", "png"),
    JPEG("image/jpeg", "jpg"),
    ZIP("application/zip", "zip");

    companion object {
        fun fromName(name: String?): ExportFormat =
            entries.firstOrNull { it.name == name } ?: PDF
    }
}

enum class PaperSize(val widthMm: Float, val heightMm: Float) {
    AUTO(0f, 0f),
    A4(210f, 297f),
    A5(148f, 210f),
    LETTER(215.9f, 279.4f);

    companion object {
        fun fromName(name: String?): PaperSize =
            entries.firstOrNull { it.name == name } ?: AUTO
    }
}

data class PdfLayout(
    val paperSize: PaperSize = PaperSize.AUTO,
    val landscape: Boolean = false,
    val marginMm: Float = 0f,
)

data class ExportOptions(
    val format: ExportFormat = ExportFormat.PDF,
    val quality: ExportQuality = ExportQuality.BALANCED,
    /** Overrides the JPEG quality implied by [quality] when not null. */
    val jpegQuality: Int? = null,
    val pdfLayout: PdfLayout = PdfLayout(),
    val includeOcr: Boolean = true,
    /** 0-based page indices to export, or null to export every page. */
    val selectedPages: Set<Int>? = null,
    val filename: String = "",
) {
    fun effectiveJpegQuality(): Int = jpegQuality ?: quality.jpegQuality
}

/** A document that can be exported: either a gallery document or the active session. */
data class ExportSource(
    val id: String?,
    val name: String,
    val directory: java.io.File,
)

data class ExportFile(
    val file: java.io.File,
    val mimeType: String,
    val displayName: String,
)

fun sanitizeFileName(name: String): String {
    val cleaned = name.trim()
        .replace(Regex("[\\\\/:*?\"<>|\\u0000-\\u001f]"), "_")
        .trim('.', ' ')
    return cleaned.ifEmpty { "AstoScan" }
}
