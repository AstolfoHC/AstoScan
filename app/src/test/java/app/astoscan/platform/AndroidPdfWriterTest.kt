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

import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.offset
import org.junit.Test

class AndroidPdfWriterTest {

    @Test fun `portrait smaller than A4 is unchanged`() {
        val (w, h) = constrainToMaxFormat(100.0, 150.0)
        assertThat(w).isEqualTo(100.0)
        assertThat(h).isEqualTo(150.0)
    }

    @Test fun `portrait taller than A4 is constrained preserving ratio`() {
        val (w, h) = constrainToMaxFormat(210.0, 400.0)
        assertThat(h).isCloseTo(297.0, offset(0.1))
        assertThat(w / h).isCloseTo(210.0 / 400.0, offset(0.001))
    }

    @Test fun `landscape wider than A4 is constrained preserving ratio`() {
        val (w, h) = constrainToMaxFormat(300.0, 200.0)
        assertThat(w).isCloseTo(297.0, offset(0.1))
        assertThat(w / h).isCloseTo(300.0 / 200.0, offset(0.001))
    }

    @Test fun `exactly A4 is unchanged`() {
        val (w, h) = constrainToMaxFormat(210.0, 297.0)
        assertThat(w).isCloseTo(210.0, offset(0.001))
        assertThat(h).isCloseTo(297.0, offset(0.001))
    }

    @Test fun `exactly Letter is unchanged`() {
        val (w, h) = constrainToMaxFormat(215.9, 279.4)
        assertThat(w).isCloseTo(215.9, offset(0.001))
        assertThat(h).isCloseTo(279.4, offset(0.001))
    }

    @Test fun `landscape orientation is preserved`() {
        val (w, h) = constrainToMaxFormat(400.0, 250.0)
        assertThat(w).isGreaterThan(h)
    }

    @Test fun `landscape smaller than A4 is unchanged`() {
        val (w, h) = constrainToMaxFormat(297.0, 150.0)
        assertThat(w).isCloseTo(297.0, offset(0.001))
        assertThat(h).isCloseTo(150.0, offset(0.001))
    }

    @Test fun `auto paper is the image plus margins`() {
        val layout = computePdfPageLayout(
            100.0, 150.0,
            app.astoscan.domain.export.PdfLayout(
                app.astoscan.domain.export.PaperSize.AUTO, marginMm = 5f
            ),
        )
        assertThat(layout.pageWidthMm).isEqualTo(110f)
        assertThat(layout.pageHeightMm).isEqualTo(160f)
        assertThat(layout.imageXMm).isEqualTo(5f)
        assertThat(layout.imageYMm).isEqualTo(5f)
        assertThat(layout.imageWidthMm).isEqualTo(100f)
        assertThat(layout.imageHeightMm).isEqualTo(150f)
    }

    @Test fun `a4 paper fits and centers a portrait image`() {
        val layout = computePdfPageLayout(
            100.0, 150.0,
            app.astoscan.domain.export.PdfLayout(
                app.astoscan.domain.export.PaperSize.A4, marginMm = 10f
            ),
        )
        assertThat(layout.pageWidthMm).isEqualTo(210f)
        assertThat(layout.pageHeightMm).isEqualTo(297f)
        // 190 x 277 available: the image ratio drives the scale
        assertThat(layout.imageWidthMm).isCloseTo(184.66f, offset(0.1f))
        assertThat(layout.imageHeightMm).isCloseTo(277f, offset(0.1f))
        assertThat(layout.imageXMm).isCloseTo((210f - layout.imageWidthMm) / 2f, offset(0.01f))
        assertThat(layout.imageYMm).isCloseTo((297f - layout.imageHeightMm) / 2f, offset(0.01f))
    }

    @Test fun `landscape paper swaps the paper dimensions`() {
        val layout = computePdfPageLayout(
            100.0, 150.0,
            app.astoscan.domain.export.PdfLayout(
                app.astoscan.domain.export.PaperSize.A4, landscape = true
            ),
        )
        assertThat(layout.pageWidthMm).isEqualTo(297f)
        assertThat(layout.pageHeightMm).isEqualTo(210f)
        assertThat(layout.imageWidthMm).isLessThanOrEqualTo(297f)
        assertThat(layout.imageHeightMm).isLessThanOrEqualTo(210f)
    }
}
