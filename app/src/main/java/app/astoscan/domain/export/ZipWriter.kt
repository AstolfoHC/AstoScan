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

import java.io.File
import java.io.InputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** One entry of a ZIP archive, with lazy content so that pages are not kept in memory. */
class ZipEntrySource(
    val name: String,
    val open: () -> InputStream,
)

/** Writes a ZIP archive, streaming each entry one at a time. */
fun writeZip(output: File, entries: List<ZipEntrySource>) {
    ZipOutputStream(output.outputStream().buffered()).use { zip ->
        entries.forEach { entry ->
            zip.putNextEntry(ZipEntry(entry.name))
            entry.open().use { input -> input.copyTo(zip) }
            zip.closeEntry()
        }
    }
}
