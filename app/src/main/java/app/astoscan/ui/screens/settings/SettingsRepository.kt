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
package app.astoscan.ui.screens.settings

import android.content.Context
import androidx.core.net.toUri
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.documentfile.provider.DocumentFile
import app.astoscan.R
import app.astoscan.domain.ExportQuality
import app.astoscan.domain.export.ExportFormat
import app.astoscan.domain.export.PaperSize
import app.astoscan.imageprocessing.ColorMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK;

    companion object {
        fun fromName(name: String?): ThemeMode =
            entries.firstOrNull { it.name == name } ?: SYSTEM
    }
}

class SettingsRepository(
    private val context: Context,
    private val dataStore: DataStore<Preferences>,
    private val scope: CoroutineScope,
) {

    private val DEFAULT_COLOR_MODE = stringPreferencesKey("default_color_mode")
    private val DEFAULT_FILENAME_STYLE = stringPreferencesKey("default_filename_style")
    private val EXPORT_DIR_URI = stringPreferencesKey("export_dir_uri")
    private val EXPORT_FORMAT = stringPreferencesKey("export_format")
    private val EXPORT_QUALITY = stringPreferencesKey("export_quality")
    private val THEME_MODE = stringPreferencesKey("theme_mode")
    private val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
    private val PDF_PAPER_SIZE = stringPreferencesKey("pdf_paper_size")
    private val PDF_MARGIN_MM = floatPreferencesKey("pdf_margin_mm")
    private val PDF_LANDSCAPE = booleanPreferencesKey("pdf_landscape")
    private val INCLUDE_OCR = booleanPreferencesKey("include_ocr")
    private val JPEG_QUALITY = intPreferencesKey("jpeg_quality")

    val defaultColorMode: Flow<DefaultColorMode> =
        dataStore.data.map { prefs ->
            when (prefs[DEFAULT_COLOR_MODE]) {
                "AUTO" -> DefaultColorMode.AUTO
                "COLOR" -> DefaultColorMode.COLOR
                "GRAYSCALE" -> DefaultColorMode.GRAYSCALE
                "BLACK_AND_WHITE" -> DefaultColorMode.BLACK_AND_WHITE
                else -> DefaultColorMode.AUTO
            }
        }

    val exportDirUri: Flow<String?> =
        dataStore.data.map { prefs ->
            prefs[EXPORT_DIR_URI]
        }

    fun resolveExportDirName(uri: String): String? {
        return DocumentFile.fromTreeUri(context, uri.toUri())?.name
    }

    val exportFormat: Flow<ExportFormat> =
        dataStore.data.map { prefs -> ExportFormat.fromName(prefs[EXPORT_FORMAT]) }

    val exportQuality: Flow<ExportQuality> =
        dataStore.data.map { prefs ->
            when (prefs[EXPORT_QUALITY]) {
                "LOW" -> ExportQuality.LOW
                "HIGH" -> ExportQuality.HIGH
                "BALANCED", null -> ExportQuality.BALANCED
                else -> ExportQuality.BALANCED
            }
        }

    val defaultFilenameStyle: StateFlow<DefaultFilenameStyle> =
        dataStore.data
            .map { prefs ->
                when (prefs[DEFAULT_FILENAME_STYLE]) {
                    "DATE" -> DefaultFilenameStyle.DATE
                    "SCAN_DATE_TIME" -> DefaultFilenameStyle.SCAN_DATE_TIME
                    else -> DefaultFilenameStyle.SCAN_DATE_TIME
                }
            }
            .stateIn(
                scope = scope,
                started = SharingStarted.Eagerly,
                initialValue = DefaultFilenameStyle.SCAN_DATE_TIME
            )

    val themeMode: Flow<ThemeMode> =
        dataStore.data.map { prefs -> ThemeMode.fromName(prefs[THEME_MODE]) }

    val dynamicColor: Flow<Boolean> =
        dataStore.data.map { prefs -> prefs[DYNAMIC_COLOR] ?: true }

    val pdfPaperSize: Flow<PaperSize> =
        dataStore.data.map { prefs -> PaperSize.fromName(prefs[PDF_PAPER_SIZE]) }

    val pdfMarginMm: Flow<Float> =
        dataStore.data.map { prefs -> prefs[PDF_MARGIN_MM] ?: 0f }

    val pdfLandscape: Flow<Boolean> =
        dataStore.data.map { prefs -> prefs[PDF_LANDSCAPE] ?: false }

    val includeOcr: Flow<Boolean> =
        dataStore.data.map { prefs -> prefs[INCLUDE_OCR] ?: true }

    val jpegQuality: Flow<Int> =
        dataStore.data.map { prefs -> prefs[JPEG_QUALITY] ?: 80 }

    suspend fun setDefaultColorMode(mode: DefaultColorMode) {
        dataStore.edit { prefs ->
            prefs[DEFAULT_COLOR_MODE] = mode.name
        }
    }

    suspend fun setExportDirUri(uri: String?) {
        dataStore.edit { prefs ->
            if (uri == null) {
                prefs.remove(EXPORT_DIR_URI)
            } else {
                prefs[EXPORT_DIR_URI] = uri
            }
        }
    }

    suspend fun setExportFormat(format: ExportFormat) {
        dataStore.edit { prefs ->
            prefs[EXPORT_FORMAT] = format.name
        }
    }

    suspend fun setExportQuality(quality: ExportQuality) {
        dataStore.edit { prefs ->
            prefs[EXPORT_QUALITY] = quality.name
        }
    }

    suspend fun setDefaultFilenameStyle(style: DefaultFilenameStyle) {
        dataStore.edit { prefs ->
            prefs[DEFAULT_FILENAME_STYLE] = style.name
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { prefs ->
            prefs[THEME_MODE] = mode.name
        }
    }

    suspend fun setDynamicColor(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[DYNAMIC_COLOR] = enabled
        }
    }

    suspend fun setPdfPaperSize(paperSize: PaperSize) {
        dataStore.edit { prefs ->
            prefs[PDF_PAPER_SIZE] = paperSize.name
        }
    }

    suspend fun setPdfMarginMm(marginMm: Float) {
        dataStore.edit { prefs ->
            prefs[PDF_MARGIN_MM] = marginMm
        }
    }

    suspend fun setPdfLandscape(landscape: Boolean) {
        dataStore.edit { prefs ->
            prefs[PDF_LANDSCAPE] = landscape
        }
    }

    suspend fun setIncludeOcr(include: Boolean) {
        dataStore.edit { prefs ->
            prefs[INCLUDE_OCR] = include
        }
    }

    suspend fun setJpegQuality(quality: Int) {
        dataStore.edit { prefs ->
            prefs[JPEG_QUALITY] = quality.coerceIn(30, 100)
        }
    }
}

enum class DefaultColorMode(val colorMode: ColorMode?, val labelResource: Int) {
    AUTO(null, R.string.color_mode_auto),
    COLOR(ColorMode.COLOR, R.string.color_mode_color),
    GRAYSCALE(ColorMode.GRAYSCALE, R.string.color_mode_grayscale),
    BLACK_AND_WHITE(ColorMode.BLACK_AND_WHITE, R.string.color_mode_black_and_white),
}

enum class DefaultFilenameStyle(val pattern: String) {
    SCAN_DATE_TIME("'Scan' yyyy-MM-dd HH.mm.ss"),
    DATE("yyyy-MM-dd");

    fun filename(): String = filename(Date())

    fun filename(date: Date): String =
        SimpleDateFormat(pattern, Locale.ENGLISH).format(date)
}
