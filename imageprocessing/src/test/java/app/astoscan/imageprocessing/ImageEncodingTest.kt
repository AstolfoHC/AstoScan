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
package app.astoscan.imageprocessing

import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.within
import org.junit.Test
import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.Scalar

class ImageEncodingTest {

    init {
        nu.pattern.OpenCV.loadLocally()
    }

    private fun sample(): Mat {
        val mat = Mat(40, 30, CvType.CV_8UC3)
        mat.setTo(Scalar(120.0, 60.0, 200.0))
        return mat
    }

    @Test
    fun png_roundtrip_is_lossless() {
        val source = sample()
        try {
            val encoded = encodePng(source)
            val decoded = decodeJpegOrPng(encoded)
            try {
                assertThat(decoded.width()).isEqualTo(source.width())
                assertThat(decoded.height()).isEqualTo(source.height())
                val original = Core.mean(source)
                val restored = Core.mean(decoded)
                for (i in 0..2) {
                    assertThat(restored.`val`[i]).isCloseTo(original.`val`[i], within(0.001))
                }
            } finally {
                decoded.release()
            }
        } finally {
            source.release()
        }
    }

    @Test
    fun jpeg_roundtrip_keeps_dimensions_and_close_colors() {
        val source = sample()
        try {
            val encoded = encodeJpeg(source, 90)
            assertThat(encoded.size).isGreaterThan(0)
            val decoded = decodeJpegOrPng(encoded)
            try {
                assertThat(decoded.width()).isEqualTo(source.width())
                assertThat(decoded.height()).isEqualTo(source.height())
                val original = Core.mean(source)
                val restored = Core.mean(decoded)
                for (i in 0..2) {
                    assertThat(restored.`val`[i]).isCloseTo(
                        original.`val`[i],
                        org.assertj.core.api.Assertions.offset(15.0),
                    )
                }
            } finally {
                decoded.release()
            }
        } finally {
            source.release()
        }
    }

    @Test
    fun jpeg_quality_changes_file_size() {
        val source = sample()
        try {
            val low = encodeJpeg(source, 30)
            val high = encodeJpeg(source, 95)
            assertThat(high.size).isGreaterThanOrEqualTo(low.size)
        } finally {
            source.release()
        }
    }
}
