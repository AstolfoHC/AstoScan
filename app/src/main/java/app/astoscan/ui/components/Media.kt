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
package app.astoscan.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.text.format.Formatter
import android.util.LruCache
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.DateFormat
import java.util.Date

private object ThumbnailCache {
    private val maxBytes = (Runtime.getRuntime().maxMemory() / 8).toInt()
    private val cache = object : LruCache<String, Bitmap>(maxBytes) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    fun get(key: String): Bitmap? = cache.get(key)
    fun put(key: String, value: Bitmap) {
        cache.put(key, value)
    }
}

@Composable
fun DocumentThumbnail(
    file: File?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
) {
    val bitmap by produceState<Bitmap?>(
        initialValue = file?.let { ThumbnailCache.get(it.absolutePath) },
        file,
    ) {
        if (file == null) {
            value = null
            return@produceState
        }
        val cached = ThumbnailCache.get(file.absolutePath)
        if (cached != null) {
            value = cached
            return@produceState
        }
        val loaded = withContext(Dispatchers.IO) {
            runCatching { BitmapFactory.decodeFile(file.absolutePath) }.getOrNull()
        }
        loaded?.let { ThumbnailCache.put(file.absolutePath, it) }
        value = loaded
    }

    val current = bitmap
    if (current != null) {
        Image(
            bitmap = current.asImageBitmap(),
            contentDescription = null,
            contentScale = contentScale,
            modifier = modifier,
        )
    } else {
        Box(
            modifier = modifier.background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Outlined.Description,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Original AstoScan illustration for empty states: stacked pages crossed by a scan beam. */
@Composable
fun ScanIllustration(modifier: Modifier = Modifier) {
    val accent = MaterialTheme.colorScheme.primary
    val paper = MaterialTheme.colorScheme.onSurface
    val surface = MaterialTheme.colorScheme.surfaceVariant

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val pageW = w * 0.46f
        val pageH = h * 0.58f
        val left = (w - pageW) / 2f
        val top = (h - pageH) / 2f

        // Back pages
        drawRoundRect(
            color = surface,
            topLeft = Offset(left + w * 0.10f, top - h * 0.06f),
            size = Size(pageW, pageH),
            cornerRadius = CornerRadius(w * 0.03f),
        )
        drawRoundRect(
            color = surface,
            topLeft = Offset(left + w * 0.05f, top - h * 0.03f),
            size = Size(pageW, pageH),
            cornerRadius = CornerRadius(w * 0.03f),
        )
        // Front page
        drawRoundRect(
            color = paper.copy(alpha = 0.08f),
            topLeft = Offset(left, top),
            size = Size(pageW, pageH),
            cornerRadius = CornerRadius(w * 0.03f),
        )
        drawRoundRect(
            color = paper.copy(alpha = 0.65f),
            topLeft = Offset(left, top),
            size = Size(pageW, pageH),
            cornerRadius = CornerRadius(w * 0.03f),
            style = Stroke(width = w * 0.008f),
        )
        // Text lines
        repeat(4) { index ->
            val y = top + pageH * (0.24f + index * 0.11f)
            drawLine(
                color = paper.copy(alpha = 0.35f),
                start = Offset(left + pageW * 0.14f, y),
                end = Offset(left + pageW * (if (index == 3) 0.48f else 0.82f), y),
                strokeWidth = w * 0.012f,
            )
        }
        // Scan beam
        val beamY = top + pageH * 0.72f
        drawLine(
            color = accent,
            start = Offset(left - w * 0.06f, beamY),
            end = Offset(left + pageW + w * 0.06f, beamY),
            strokeWidth = w * 0.018f,
        )
        // Corner brackets
        val bracket = w * 0.05f
        val stroke = w * 0.014f
        drawLine(accent, Offset(left - w * 0.06f, beamY - bracket), Offset(left - w * 0.06f, beamY), stroke)
        drawLine(accent, Offset(left + pageW + w * 0.06f, beamY), Offset(left + pageW + w * 0.06f, beamY - bracket), stroke)
    }
}

@Composable
fun EmptyState(
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        ScanIllustration(modifier = Modifier.size(180.dp, 140.dp))
        Spacer(Modifier.height(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (action != null) {
            Spacer(Modifier.height(16.dp))
            action()
        }
    }
}

fun formatFileSize(context: android.content.Context, bytes: Long?): String =
    if (bytes == null) "?" else Formatter.formatShortFileSize(context, bytes)

fun formatDate(millis: Long): String =
    DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(millis))

fun formatDateTime(millis: Long): String =
    DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(millis))

val DocumentCardShape = androidx.compose.foundation.shape.RoundedCornerShape(20.dp)

@Suppress("unused")
private val unusedColor = Color.Transparent
