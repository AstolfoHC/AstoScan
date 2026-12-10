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

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.astoscan.AppContainer
import app.astoscan.data.OcrLanguage
import app.astoscan.domain.ExportQuality
import app.astoscan.domain.export.ExportFormat
import app.astoscan.domain.export.PaperSize
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class AppearanceSettingsUiState(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = true,
)

data class SettingsUiState(
    val defaultColorMode: DefaultColorMode = DefaultColorMode.AUTO,
    val appearance: AppearanceSettingsUiState = AppearanceSettingsUiState(),
    val export: ExportSettingsUiState = ExportSettingsUiState(),
    val installedOcrLanguages: Set<String> = emptySet(),
    val enabledOcrLanguages: Set<String> = emptySet(),
    val currentDownload: OcrDownloadUiState? = null,
)

data class ExportSettingsUiState(
    val dirUri: String? = null,
    val dirName: String? = null,
    val format: ExportFormat = ExportFormat.PDF,
    val quality: ExportQuality = ExportQuality.BALANCED,
    val filenameStyle: DefaultFilenameStyle = DefaultFilenameStyle.SCAN_DATE_TIME,
    val paperSize: PaperSize = PaperSize.AUTO,
    val marginMm: Float = 0f,
    val landscape: Boolean = false,
    val includeOcr: Boolean = true,
    val jpegQuality: Int = 80,
)

data class OcrDownloadUiState(
    val language: OcrLanguage,
    val downloadedBytes: Long = 0,
    val totalBytes: Long? = null,
    val failed: Boolean = false,
)

class SettingsViewModel(container: AppContainer) : ViewModel() {

    private val repo = container.settingsRepository
    private val ocrLanguageRepo = container.ocrLanguageRepository
    private val logger = container.logger

    private val _installedLanguages = MutableStateFlow<Set<String>>(emptySet())
    private val _ocrDownload = MutableStateFlow<OcrDownloadUiState?>(null)
    private var downloadJob: Job? = null

    private val _dirName = MutableStateFlow<String?>(null)
    val dirName: StateFlow<String?> = _dirName

    private val appearanceState =
        combine(repo.themeMode, repo.dynamicColor) { themeMode, dynamicColor ->
            AppearanceSettingsUiState(themeMode, dynamicColor)
        }

    private val exportDirState =
        combine(repo.exportDirUri, _dirName) { uri, name -> uri to name }

    private val exportBasics =
        combine(repo.exportFormat, repo.exportQuality, repo.defaultFilenameStyle) {
                format, quality, filenameStyle -> Triple(format, quality, filenameStyle)
        }

    private data class ExportExtras(
        val paperSize: PaperSize,
        val marginMm: Float,
        val landscape: Boolean,
        val includeOcr: Boolean,
        val jpegQuality: Int,
    )

    private val exportExtras = combine(
        repo.pdfPaperSize,
        repo.pdfMarginMm,
        repo.pdfLandscape,
        repo.includeOcr,
        repo.jpegQuality,
    ) { paper, margin, landscape, ocr, jpeg ->
        ExportExtras(paper, margin, landscape, ocr, jpeg)
    }

    private val exportSettingsState =
        combine(exportDirState, exportBasics, exportExtras) { (dirUri, dirName), basics, extras ->
            ExportSettingsUiState(
                dirUri = dirUri,
                dirName = dirName,
                format = basics.first,
                quality = basics.second,
                filenameStyle = basics.third,
                paperSize = extras.paperSize,
                marginMm = extras.marginMm,
                landscape = extras.landscape,
                includeOcr = extras.includeOcr,
                jpegQuality = extras.jpegQuality,
            )
        }

    private data class OcrState(
        val installed: Set<String>,
        val enabled: Set<String>,
        val download: OcrDownloadUiState?,
    )

    private val ocrState = combine(
        _installedLanguages,
        ocrLanguageRepo.enabledLanguages,
        _ocrDownload,
    ) { installed, enabled, download -> OcrState(installed, enabled, download) }

    val uiState = combine(
        repo.defaultColorMode,
        appearanceState,
        exportSettingsState,
        ocrState,
    ) { colorMode, appearance, export, ocr ->
        SettingsUiState(
            defaultColorMode = colorMode,
            appearance = appearance,
            export = export,
            installedOcrLanguages = ocr.installed,
            enabledOcrLanguages = ocr.enabled,
            currentDownload = ocr.download,
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        SettingsUiState()
    )

    private suspend fun refreshInstalledLanguages() {
        _installedLanguages.value = ocrLanguageRepo.getInstalledLanguages()
    }

    init {
        viewModelScope.launch {
            refreshInstalledLanguages()
        }
    }

    fun setDefaultColorMode(pref: DefaultColorMode) {
        viewModelScope.launch { repo.setDefaultColorMode(pref) }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { repo.setThemeMode(mode) }
    }

    fun setDynamicColor(enabled: Boolean) {
        viewModelScope.launch { repo.setDynamicColor(enabled) }
    }

    fun setExportDirUri(uri: String?) {
        viewModelScope.launch {
            repo.setExportDirUri(uri)
            refreshExportDirName()
        }
    }

    fun setExportFormat(format: ExportFormat) {
        viewModelScope.launch { repo.setExportFormat(format) }
    }

    fun setExportQuality(quality: ExportQuality) {
        viewModelScope.launch { repo.setExportQuality(quality) }
    }

    fun setDefaultFilenameStyle(style: DefaultFilenameStyle) {
        viewModelScope.launch { repo.setDefaultFilenameStyle(style) }
    }

    fun setPdfPaperSize(paperSize: PaperSize) {
        viewModelScope.launch { repo.setPdfPaperSize(paperSize) }
    }

    fun setPdfMarginMm(marginMm: Float) {
        viewModelScope.launch { repo.setPdfMarginMm(marginMm) }
    }

    fun setPdfLandscape(landscape: Boolean) {
        viewModelScope.launch { repo.setPdfLandscape(landscape) }
    }

    fun setIncludeOcr(include: Boolean) {
        viewModelScope.launch { repo.setIncludeOcr(include) }
    }

    fun setJpegQuality(quality: Int) {
        viewModelScope.launch { repo.setJpegQuality(quality) }
    }

    fun refreshExportDirName() {
        viewModelScope.launch {
            val uri = repo.exportDirUri.first()
            _dirName.value = uri?.let { repo.resolveExportDirName(it) }
        }
    }

    fun onLanguageClick(code: String) {
        if (uiState.value.installedOcrLanguages.contains(code)) {
            setOcrLanguageEnabled(code, !uiState.value.enabledOcrLanguages.contains(code))
        } else {
            installLanguage(code)
        }
    }

    fun installLanguage(code: String) {
        downloadJob?.cancel()
        downloadJob = viewModelScope.launch {
            _ocrDownload.value = OcrDownloadUiState(OcrLanguage(code))
            try {
                ocrLanguageRepo.downloadLanguage(code) { progress ->
                    _ocrDownload.value =
                        _ocrDownload.value?.copy(
                            downloadedBytes = progress.downloadedBytes,
                            totalBytes = progress.totalBytes,
                        )
                }
                ocrLanguageRepo.setLanguageEnabled(code, true)
                refreshInstalledLanguages()
                _ocrDownload.value = null
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logger.e("OcrDownload", "Download failed for $code", e)
                _ocrDownload.value = _ocrDownload.value?.copy(failed = true)
            }
        }
    }

    fun cancelOcrDownload() {
        downloadJob?.cancel()
        _ocrDownload.value = null
    }

    fun setOcrLanguageEnabled(code: String, enabled: Boolean) {
        viewModelScope.launch {
            ocrLanguageRepo.setLanguageEnabled(code, enabled)
        }
    }

    fun onRemoveLanguage(code: String) {
        viewModelScope.launch {
            ocrLanguageRepo.deleteLanguage(code)
            refreshInstalledLanguages()
        }
    }
}
