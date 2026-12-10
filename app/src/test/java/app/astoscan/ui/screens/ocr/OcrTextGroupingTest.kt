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
package app.astoscan.ui.screens.ocr

import org.assertj.core.api.Assertions.assertThat
import org.junit.Test
import app.astoscan.imageprocessing.ImageRect
import app.astoscan.imageprocessing.OcrTextBox

class OcrTextGroupingTest {

    private fun box(text: String, left: Int, top: Int, bottom: Int) =
        OcrTextBox(text, ImageRect(left, top, left + 10, bottom), bottom - top, bottom)

    @Test
    fun empty_input_gives_empty_text() {
        assertThat(ocrBoxesToText(emptyList())).isEmpty()
    }

    @Test
    fun words_are_grouped_by_line_and_ordered_left_to_right() {
        val boxes = listOf(
            box("world", left = 60, top = 12, bottom = 20),
            box("hello", left = 10, top = 12, bottom = 20),
            box("second", left = 10, top = 42, bottom = 50),
            box("line", left = 60, top = 42, bottom = 50),
        )
        assertThat(ocrBoxesToText(boxes)).isEqualTo("hello world\nsecond line")
    }

    @Test
    fun whitespace_is_normalized() {
        val boxes = listOf(box("  spaced  ", left = 0, top = 0, bottom = 10))
        assertThat(ocrBoxesToText(boxes)).isEqualTo("spaced")
    }
}
