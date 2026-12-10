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

import org.assertj.core.api.Assertions.assertThat
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.File
import java.util.zip.ZipInputStream
import kotlin.io.path.createTempDirectory

class ZipWriterTest {

    @Test
    fun writes_all_entries_with_their_content() {
        val file = File(createTempDirectory().toFile(), "archive.zip")
        val entries = listOf(
            ZipEntrySource("folder/page_001.txt") { ByteArrayInputStream("hello".toByteArray()) },
            ZipEntrySource("folder/page_002.txt") { ByteArrayInputStream("world".toByteArray()) },
        )

        writeZip(file, entries)

        assertThat(file).exists()
        val read = mutableMapOf<String, String>()
        ZipInputStream(file.inputStream()).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                read[entry.name] = zip.readBytes().toString(Charsets.UTF_8)
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }
        assertThat(read).containsExactly(
            java.util.Map.entry("folder/page_001.txt", "hello"),
            java.util.Map.entry("folder/page_002.txt", "world"),
        )
    }

    @Test
    fun file_name_sanitization() {
        assertThat(sanitizeFileName("Scan 2026-01-02")).isEqualTo("Scan 2026-01-02")
        assertThat(sanitizeFileName("a/b:c*d?e")).isEqualTo("a_b_c_d_e")
        assertThat(sanitizeFileName("  ")).isEqualTo("AstoScan")
        assertThat(sanitizeFileName("name.")).isEqualTo("name")
    }

    @Test
    fun jpeg_quality_override() {
        val options = ExportOptions(quality = app.astoscan.domain.ExportQuality.LOW)
        assertThat(options.effectiveJpegQuality()).isEqualTo(60)
        assertThat(options.copy(jpegQuality = 95).effectiveJpegQuality()).isEqualTo(95)
    }
}
