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
package app.astoscan.platform

import android.content.res.AssetManager
import android.graphics.Bitmap
import android.util.Log
import com.tom_roush.pdfbox.cos.COSArray
import com.tom_roush.pdfbox.cos.COSDictionary
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.filter.FilterFactory
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream.AppendMode
import com.tom_roush.pdfbox.pdmodel.PDResources
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.common.PDStream
import com.tom_roush.pdfbox.pdmodel.font.PDFontDescriptor
import com.tom_roush.pdfbox.pdmodel.graphics.color.PDDeviceGray
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject
import app.astoscan.BuildConfig
import app.astoscan.data.PdfWriter
import app.astoscan.domain.Bitonal
import app.astoscan.domain.EncodedImage
import app.astoscan.domain.PageToExport
import app.astoscan.domain.export.PaperSize
import app.astoscan.domain.export.PdfLayout
import app.astoscan.domain.packBitonal
import app.astoscan.imageprocessing.ColorMode
import app.astoscan.imageprocessing.EstimatedDimensions
import app.astoscan.imageprocessing.OcrTextBox
import app.astoscan.imageprocessing.PaperFormats
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.util.Calendar
import java.util.Locale
import kotlin.math.min

class AndroidPdfWriter(
    private val runOcr: suspend (Bitmap) -> List<OcrTextBox>,
    val assets: AssetManager,
) : PdfWriter {

    override suspend fun writePdfFromJpegs(
        pages: List<PageToExport<EncodedImage>>,
        outputStream: OutputStream,
        disableOcr: Boolean,
        layout: PdfLayout,
        onPageCompleted: (Int) -> Unit,
    ) {
        val doc = PDDocument()
        doc.documentInformation.creationDate = Calendar.getInstance()
        doc.documentInformation.creator = "AstoScan ${BuildConfig.VERSION_NAME}"
        doc.documentInformation.producer = "AstoScan"
        doc.use { document ->
            val ocrDocument = OcrDocument(document, assets)
            for ((index, page) in pages.withIndex()) {
                val jpegOrPng = page.image.get()
                val blackAndWhite = page.page.colorMode == ColorMode.BLACK_AND_WHITE
                val image = if (blackAndWhite)
                    createCcittG4Image(document, packBitonal(jpegOrPng))
                else
                    JPEGFactory.createFromByteArray(document, jpegOrPng.bytes)

                // PDF has 72 points (units) per inch, 1 inch = 25.4 mm
                val pointsPerMm = 72f / 25.4f

                val widthPx = image.width.toFloat()
                val heightPx = image.height.toFloat()

                val dimensions = page.estimatedDimensions()
                val (widthMm, heightMm) = when (dimensions) {
                    is EstimatedDimensions.Physical ->
                        constrainToMaxFormat(dimensions.widthMm, dimensions.heightMm)
                    else -> {
                        // No physical dimensions available
                        val maxDimMm = PaperFormats.A4.heightMm
                        val scalePxToMm = maxDimMm / maxOf(widthPx, heightPx)
                        constrainToMaxFormat(widthPx * scalePxToMm, heightPx * scalePxToMm)
                    }
                }

                val pageLayout = computePdfPageLayout(widthMm, heightMm, layout)
                val widthPoints = pageLayout.pageWidthMm * pointsPerMm
                val heightPoints = pageLayout.pageHeightMm * pointsPerMm

                val pdfPage = PDPage(PDRectangle(widthPoints, heightPoints))
                document.addPage(pdfPage)

                val contentStream =
                    PDPageContentStream(document, pdfPage, AppendMode.OVERWRITE, false)
                contentStream.drawImage(
                    image,
                    pageLayout.imageXMm * pointsPerMm,
                    pageLayout.imageYMm * pointsPerMm,
                    pageLayout.imageWidthMm * pointsPerMm,
                    pageLayout.imageHeightMm * pointsPerMm,
                )

                if (!disableOcr) {
                    try {
                        // Black and white pages carry four times the pixels for the PDF. Text
                        // recognition gets the same size as with the other modes.
                        val bitmap = if (blackAndWhite) halfSize(jpegOrPng.toBitmap())
                        else jpegOrPng.toBitmap()
                        val ocrTextBoxes = runOcr(bitmap)
                        val pdfPageDimensions = PageDimensions(
                            imageWidth = bitmap.width,
                            imageHeight = bitmap.height,
                            imageX = pageLayout.imageXMm * pointsPerMm,
                            imageY = pageLayout.imageYMm * pointsPerMm,
                            imageWidthPt = pageLayout.imageWidthMm * pointsPerMm,
                            imageHeightPt = pageLayout.imageHeightMm * pointsPerMm,
                        )
                        ocrDocument.addPage(pdfPage, ocrTextBoxes, pdfPageDimensions)
                    } catch (e: Exception) {
                        Log.e("AndroidPdfWriter", "Failed to run OCR on page $index", e)
                    }
                }
                contentStream.close()

                onPageCompleted(index + 1)
            }
            document.save(outputStream)
        }
    }
}

data class PdfPageLayout(
    val pageWidthMm: Float,
    val pageHeightMm: Float,
    val imageXMm: Float,
    val imageYMm: Float,
    val imageWidthMm: Float,
    val imageHeightMm: Float,
)

/**
 * Places an image of [contentWidthMm] x [contentHeightMm] on the requested
 * paper, centered and with the requested margin. With [PaperSize.AUTO], the
 * page is exactly the image plus margins.
 */
fun computePdfPageLayout(
    contentWidthMm: Double,
    contentHeightMm: Double,
    layout: PdfLayout,
): PdfPageLayout {
    val width = contentWidthMm.toFloat().coerceAtLeast(1f)
    val height = contentHeightMm.toFloat().coerceAtLeast(1f)
    val margin = layout.marginMm.coerceAtLeast(0f)

    if (layout.paperSize == PaperSize.AUTO) {
        return PdfPageLayout(
            pageWidthMm = width + 2 * margin,
            pageHeightMm = height + 2 * margin,
            imageXMm = margin,
            imageYMm = margin,
            imageWidthMm = width,
            imageHeightMm = height,
        )
    }

    val paperWidth = if (layout.landscape) layout.paperSize.heightMm else layout.paperSize.widthMm
    val paperHeight = if (layout.landscape) layout.paperSize.widthMm else layout.paperSize.heightMm
    val maxMargin = min(paperWidth, paperHeight) / 2f - 5f
    val safeMargin = margin.coerceIn(0f, maxMargin.coerceAtLeast(0f))
    val availableWidth = (paperWidth - 2 * safeMargin).coerceAtLeast(1f)
    val availableHeight = (paperHeight - 2 * safeMargin).coerceAtLeast(1f)
    val scale = min(availableWidth / width, availableHeight / height)
    val imageWidth = width * scale
    val imageHeight = height * scale
    return PdfPageLayout(
        pageWidthMm = paperWidth,
        pageHeightMm = paperHeight,
        imageXMm = (paperWidth - imageWidth) / 2f,
        imageYMm = (paperHeight - imageHeight) / 2f,
        imageWidthMm = imageWidth,
        imageHeightMm = imageHeight,
    )
}

// Same sequence of calls as PDFBox's own CCITTFactory, which is not usable here because it
// insists on an ALPHA_8 bitmap. The filter reads a set bit as black, so /BlackIs1 is left out.
private fun createCcittG4Image(document: PDDocument, bitonal: Bitonal): PDImageXObject {
    val encoded = ByteArrayOutputStream()
    val decodeParms = COSDictionary().apply {
        setInt(COSName.COLUMNS, bitonal.width)
        setInt(COSName.ROWS, bitonal.height)
    }
    FilterFactory.INSTANCE.getFilter(COSName.CCITTFAX_DECODE)
        .encode(ByteArrayInputStream(bitonal.bits), encoded, decodeParms, 0)

    val image = PDImageXObject(
        document,
        ByteArrayInputStream(encoded.toByteArray()),
        COSName.CCITTFAX_DECODE,
        bitonal.width,
        bitonal.height,
        1,
        PDDeviceGray.INSTANCE,
    )
    decodeParms.setInt(COSName.K, -1)
    image.cosObject.setItem(COSName.DECODE_PARMS, decodeParms)
    return image
}

private fun halfSize(bitmap: Bitmap): Bitmap {
    val scaled = Bitmap.createScaledBitmap(bitmap, bitmap.width / 2, bitmap.height / 2, true)
    bitmap.recycle()
    return scaled
}

fun constrainToMaxFormat(widthMm: Double, heightMm: Double): Pair<Double, Double> {
    val maxDim = 297.0   // A4 height
    val minDim = 215.9   // Letter width

    val scale = minOf(
        maxDim / maxOf(widthMm, heightMm),
        minDim / minOf(widthMm, heightMm),
        1.0
    )
    return widthMm * scale to heightMm * scale
}

data class PageDimensions(
    val imageWidth: Int,
    val imageHeight: Int,
    val imageX: Float,
    val imageY: Float,
    val imageWidthPt: Float,
    val imageHeightPt: Float,
)

// Adapted from https://github.com/tesseract-ocr/tesseract/blob/main/src/api/pdfrenderer.cpp
class OcrDocument(
    private val document: PDDocument,
    private val assets: AssetManager,
) {
    private val fontBytes: ByteArray by lazy {
        assets.open("fonts/TesseractGlyphLessFont.ttf").readBytes()
    }

    private val cidToGidMap: ByteArray by lazy {
        ByteArray(65536 * 2) { i -> if (i % 2 == 0) 0x00.toByte() else 0x01.toByte() }
    }

    private var fontDict: COSDictionary? = null

    fun ensureResourcesAreCreated() {
        if (fontDict != null)
            return

        // -- Object 1 : embedded TTF --
        val fontFileStream = PDStream(document)
        fontFileStream.createOutputStream().use { it.write(fontBytes) }
        fontFileStream.cosObject.setInt(COSName.LENGTH1, fontBytes.size)

        // -- Object 2 : CIDToGIDMap stream --
        val cidToGidStream = PDStream(document)
        cidToGidStream.createOutputStream(COSName.FLATE_DECODE).use {
            it.write(cidToGidMap)
        }

        // -- Object 3 : FontDescriptor --
        val fontDescriptor = PDFontDescriptor(COSDictionary())
        fontDescriptor.fontName = "GlyphLessFont"
        fontDescriptor.flags = 5
        fontDescriptor.fontBoundingBox = PDRectangle(0f, 0f, 500f, 750f)
        fontDescriptor.italicAngle = 0f
        fontDescriptor.ascent = 750f
        fontDescriptor.descent = 0f
        fontDescriptor.capHeight = 750f
        fontDescriptor.stemV = 80f
        fontDescriptor.cosObject.setItem(COSName.FONT_FILE2, fontFileStream)

        // -- Object 4 : CIDFont descendant --
        val cidFont = COSDictionary()
        cidFont.setName(COSName.TYPE, "Font")
        cidFont.setName(COSName.SUBTYPE, "CIDFontType2")
        cidFont.setName(COSName.BASE_FONT, "GlyphLessFont")
        val cidSystemInfo = COSDictionary()
        cidSystemInfo.setString(COSName.getPDFName("Registry"), "Adobe")
        cidSystemInfo.setString(COSName.getPDFName("Ordering"), "Identity")
        cidSystemInfo.setInt(COSName.getPDFName("Supplement"), 0)
        cidFont.setItem(COSName.getPDFName("CIDSystemInfo"), cidSystemInfo)
        cidFont.setItem(COSName.FONT_DESC, fontDescriptor)
        cidFont.setInt(COSName.getPDFName("DW"), 500)
        cidFont.setItem(COSName.getPDFName("CIDToGIDMap"), cidToGidStream)

        // -- Object 5 : ToUnicode CMap --
        val toUnicode = buildToUnicodeCMap()
        val toUnicodeStream = PDStream(document)
        toUnicodeStream.createOutputStream().use {
            it.write(toUnicode.toByteArray(Charsets.US_ASCII))
        }

        // -- Object 6 : Font Type0 --
        val fontDict = COSDictionary()
        fontDict.setName(COSName.TYPE, "Font")
        fontDict.setName(COSName.SUBTYPE, "Type0")
        fontDict.setName(COSName.BASE_FONT, "GlyphLessFont")
        fontDict.setName(COSName.ENCODING, "Identity-H")
        val descendants = COSArray()
        descendants.add(cidFont)
        fontDict.setItem(COSName.DESCENDANT_FONTS, descendants)
        fontDict.setItem(COSName.TO_UNICODE, toUnicodeStream)
        this.fontDict = fontDict
    }

    private fun buildToUnicodeCMap(): String = buildString {
        append("/CIDInit /ProcSet findresource begin\n")
        append("12 dict begin\n")
        append("begincmap\n")
        append("/CIDSystemInfo << /Registry (Adobe) /Ordering (UCS) /Supplement 0 >> def\n")
        append("/CMapName /Adobe-Identify-UCS def\n")
        append("/CMapType 2 def\n")
        append("1 begincodespacerange\n")
        append("<0000> <FFFF>\n")
        append("endcodespacerange\n")
        append("1 beginbfrange\n")
        append("<0000> <FFFF> <0000>\n")
        append("endbfrange\n")
        append("endcmap\n")
        append("CMapName currentdict /CMap defineresource pop\n")
        append("end\nend\n")
    }

    fun addPage(
        page: PDPage,
        ocrTextBoxes: List<OcrTextBox>,
        dimensions: PageDimensions,
    ) {
        if (ocrTextBoxes.isEmpty()) return

        ensureResourcesAreCreated()
        val resources = page.resources ?: PDResources().also { page.resources = it }
        val fontResources = resources.cosObject
            .getDictionaryObject(COSName.FONT) as? COSDictionary
            ?: COSDictionary().also {
                resources.cosObject.setItem(COSName.FONT, it)
            }
        fontResources.setItem(COSName.getPDFName("F1"), fontDict)

        val textStream = buildTextStream(ocrTextBoxes, dimensions)
        val pdTextStream = PDStream(document)
        pdTextStream.createOutputStream(COSName.FLATE_DECODE).use {
            it.write(textStream.toByteArray(Charsets.US_ASCII))
        }

        val contentsArray = COSArray()
        val iter = page.contentStreams
        while (iter.hasNext()) contentsArray.add(iter.next().cosObject)
        contentsArray.add(pdTextStream.cosObject)
        page.cosObject.setItem(COSName.CONTENTS, contentsArray)
    }

    private fun buildTextStream(
        ocrTextBoxes: List<OcrTextBox>,
        dimensions: PageDimensions,
    ): String {
        val scaleX = dimensions.imageWidthPt / dimensions.imageWidth
        val scaleY = dimensions.imageHeightPt / dimensions.imageHeight
        val sb = StringBuilder()

        for (textBox in ocrTextBoxes) {
            val x = dimensions.imageX + textBox.box.left * scaleX
            val wordWidth = textBox.box.width * scaleX
            val fontSize = textBox.lineHeight * scaleY * 0.8f
            // nominal width: fontSize / kCharWidth (Tesseract convention)
            val nominalWidth = textBox.text.length * fontSize / 2f
            val hScale = if (nominalWidth > 0f) (wordWidth / nominalWidth) * 100f else 100f
            val baselineY = dimensions.imageY +
                dimensions.imageHeightPt - (textBox.lineBottom * scaleY) + fontSize * 0.2f

            val utf16hex = buildString {
                textBox.text.codePoints().forEach { cp ->
                    append(codepointToUtf16beHex(cp))
                }
            }

            sb.append("BT\n")
            sb.append(String.format(Locale.US, "/F1 %.3f Tf\n", fontSize))
            sb.append(String.format(Locale.US, "%.3f Tz\n", hScale))
            sb.append("3 Tr\n")
            sb.append(String.format(Locale.US, "%.3f %.3f Td\n", x, baselineY))
            sb.append("<${utf16hex}0020> Tj\n")
            sb.append("ET\n")
        }
        return sb.toString()
    }

    private fun codepointToUtf16beHex(cp: Int): String {
        return if (cp < 0x10000) {
            "%04X".format(cp)
        } else {
            val a = cp - 0x10000
            val high = (a shr 10) + 0xD800
            val low = (a and 0x3FF) + 0xDC00
            "%04X%04X".format(high, low)
        }
    }
}
