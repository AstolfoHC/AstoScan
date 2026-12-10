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
package app.astoscan.ui.screens.export

import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import androidx.core.net.toUri
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.astoscan.AppContainer
import app.astoscan.R
import app.astoscan.data.DocumentRepository
import app.astoscan.data.FileManager
import app.astoscan.data.ScanSession
import app.astoscan.domain.ExportQuality
import app.astoscan.domain.export.ExportEngine
import app.astoscan.domain.export.ExportFile
import app.astoscan.domain.export.ExportFormat
import app.astoscan.domain.export.ExportOptions
import app.astoscan.domain.export.ExportSource
import app.astoscan.domain.export.PaperSize
import app.astoscan.domain.export.PdfLayout
import app.astoscan.domain.export.sanitizeFileName
import app.astoscan.ui.screens.settings.DefaultFilenameStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.util.concurrent.CancellationException
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

sealed interface ExportEvent {
    data object RequestSave : ExportEvent
    data class Share(val files: List<ExportFile>) : ExportEvent
}

data class ExportProgress(
    val completedPages: Int,
    val totalPages: Int,
) {
    val progress = if (totalPages > 0) completedPages.toFloat() / totalPages else 0f
}

data class ExportUiState(
    val format: ExportFormat = ExportFormat.PDF,
    val quality: ExportQuality = ExportQuality.BALANCED,
    val jpegQuality: Int = 80,
    val paperSize: PaperSize = PaperSize.AUTO,
    val marginMm: Float = 0f,
    val landscape: Boolean = false,
    val includeOcr: Boolean = true,
    val filename: String = "",
    val sourceName: String = "",
    val sourceCount: Int = 1,
    val pageCount: Int = 0,
    val selectedPages: Set<Int>? = null,
    val isGenerating: Boolean = false,
    val progress: ExportProgress? = null,
    val result: List<ExportFile> = emptyList(),
    val isSaving: Boolean = false,
    val savedBundle: SavedBundle? = null,
    val hasShared: Boolean = false,
    val error: ExportError? = null,
) {
    val totalSize: Long get() = result.sumOf { it.file.length() }
    val hasResult: Boolean get() = result.isNotEmpty()
    val hasSavedOrShared: Boolean get() = savedBundle != null || hasShared
    val isBlackAndWhiteAsJpeg: Boolean
        get() = format == ExportFormat.JPEG
}

data class SavedItem(
    val uri: Uri,
    val fileName: String,
    val mimeType: String,
)

data class SavedBundle(
    val items: List<SavedItem>,
    val saveDir: SaveDir? = null,
)

data class SaveDir(
    val uri: Uri,
    val name: String?,
)

sealed class ExportError {
    data class OnPrepareOrShare(
        val message: String,
        val throwable: Throwable,
    ) : ExportError()

    data class OnSave(
        val messageRes: Int,
        val saveDir: SaveDir?,
        val throwable: Throwable? = null,
    ) : ExportError()
}

class ExportViewModel(
    container: AppContainer,
    private val session: ScanSession,
    private val documents: DocumentRepository,
) : ViewModel() {

    private val preparationDir = container.preparationDir
    private val fileManager = container.fileManager
    private val settingsRepository = container.settingsRepository
    private val logger = container.logger
    private val appContext = container.applicationContext

    private val _events = MutableSharedFlow<ExportEvent>()
    val events = _events.asSharedFlow()

    private val _uiState = MutableStateFlow(ExportUiState())
    val uiState: StateFlow<ExportUiState> = _uiState.asStateFlow()

    private var sourceIds: List<String>? = null
    private var preparationJob: Job? = null
    private var pendingQuickShare = false

    private data class PreparationKey(
        val ids: List<String>?,
        val options: ExportOptions,
    )

    private var lastPreparationKey: PreparationKey? = null

    /** Configures the export screen for the active session (ids = null) or gallery documents. */
    fun startExport(ids: List<String>? = null, pageCount: Int = 0) {
        sourceIds = ids
        preparationJob?.cancel()
        lastPreparationKey = null
        viewModelScope.launch {
            val format = settingsRepository.exportFormat.first()
            val quality = settingsRepository.exportQuality.first()
            val paperSize = settingsRepository.pdfPaperSize.first()
            val margin = settingsRepository.pdfMarginMm.first()
            val landscape = settingsRepository.pdfLandscape.first()
            val includeOcr = settingsRepository.includeOcr.first()
            val jpegQuality = settingsRepository.jpegQuality.first()
            val filenameStyle = settingsRepository.defaultFilenameStyle.value
            val sources = resolveSources()
            val name = if (sources.size == 1) sources.first().name else "AstoScan"
            _uiState.value = ExportUiState(
                format = format,
                quality = quality,
                jpegQuality = jpegQuality,
                paperSize = paperSize,
                marginMm = margin,
                landscape = landscape,
                includeOcr = includeOcr,
                filename = sanitizeFileName(name),
                sourceName = name,
                sourceCount = sources.size,
                pageCount = pageCount,
            )
            if (pendingQuickShare) {
                pendingQuickShare = false
                _uiState.update { it.copy(format = ExportFormat.PDF) }
                prepareExport()
            }
        }
    }

    /** Generates a PDF export and shares it as soon as it is ready. */
    fun quickShare(ids: List<String>?) {
        pendingQuickShare = true
        startExport(ids)
    }

    private suspend fun resolveSources(): List<ExportSource> {
        val ids = sourceIds
        if (ids == null) {
            val activeId = session.activeDocumentId.value
            val dir = activeId?.let { documents.documentDir(it) } ?: session.scratchDirectory
            val name = activeId?.let { documents.get(it)?.name }
                ?: DocumentRepository.defaultName(System.currentTimeMillis())
            return listOf(ExportSource(activeId, name, dir))
        }
        return ids.mapNotNull { id ->
            documents.get(id)?.let { ExportSource(it.id, it.name, documents.documentDir(it.id)) }
        }
    }

    fun setFormat(format: ExportFormat) = _uiState.update { it.copy(format = format) }
    fun setQuality(quality: ExportQuality) = _uiState.update { it.copy(quality = quality) }
    fun setJpegQuality(quality: Int) =
        _uiState.update { it.copy(jpegQuality = quality.coerceIn(30, 100)) }

    fun setPaperSize(paperSize: PaperSize) = _uiState.update { it.copy(paperSize = paperSize) }
    fun setMarginMm(margin: Float) = _uiState.update { it.copy(marginMm = margin) }
    fun setLandscape(landscape: Boolean) = _uiState.update { it.copy(landscape = landscape) }
    fun setIncludeOcr(include: Boolean) = _uiState.update { it.copy(includeOcr = include) }
    fun setSelectedPages(pages: Set<Int>?) = _uiState.update { it.copy(selectedPages = pages) }

    fun setFilename(name: String) = _uiState.update {
        it.copy(filename = name)
    }

    fun cancelPreparationJob() {
        preparationJob?.cancel()
        _uiState.update { it.copy(isGenerating = false) }
    }

    fun prepareExport() {
        val state = _uiState.value
        val options = ExportOptions(
            format = state.format,
            quality = state.quality,
            jpegQuality = state.jpegQuality,
            pdfLayout = PdfLayout(state.paperSize, state.landscape, state.marginMm),
            includeOcr = state.includeOcr,
            selectedPages = state.selectedPages,
            filename = state.filename,
        )
        val key = PreparationKey(sourceIds, options)
        if (key == lastPreparationKey && _uiState.value.hasResult) return

        preparationJob?.cancel()
        preparationJob = viewModelScope.launch {
            val sources = resolveSources()
            if (sources.isEmpty()) {
                _uiState.update {
                    it.copy(error = ExportError.OnPrepareOrShare(
                        "No document to export", IllegalStateException("empty source")))
                }
                return@launch
            }
            lastPreparationKey = key
            _uiState.update {
                it.copy(
                    isGenerating = true,
                    progress = null,
                    result = emptyList(),
                    savedBundle = null,
                    hasShared = false,
                    error = null,
                )
            }
            try {
                val engine = ExportEngine(appContext, logger, fileManager, preparationDir)
                val files = engine.export(sources, options) { completed, total ->
                    ensureActive()
                    _uiState.update {
                        it.copy(progress = ExportProgress(completed, total))
                    }
                }
                _uiState.update { it.copy(result = files) }
                session.activeDocumentId.value?.let { id ->
                    documents.setLastExportFormat(id, options.format.name)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logger.e("Export", "Failed to prepare export", e)
                _uiState.update {
                    it.copy(error = ExportError.OnPrepareOrShare(
                        e.message ?: "Export failed", e))
                }
            } finally {
                _uiState.update { it.copy(isGenerating = false) }
            }
        }
    }

    fun onShareClicked() {
        val files = _uiState.value.result
        if (files.isEmpty()) return
        viewModelScope.launch {
            _events.emit(ExportEvent.Share(files))
            _uiState.update { it.copy(hasShared = true) }
        }
    }

    fun onSaveClicked() {
        viewModelScope.launch { _events.emit(ExportEvent.RequestSave) }
    }

    fun saveTo(context: Context) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, error = null, savedBundle = null) }
            try {
                val state = _uiState.value
                val saveDir = saveDir()
                val items = withContext(Dispatchers.IO) {
                    saveFiles(context, state.result, saveDir)
                }
                _uiState.update { it.copy(savedBundle = SavedBundle(items, saveDir)) }
            } catch (e: MissingExportDirPermissionException) {
                logger.e("Export", "Missing export dir permission", e)
                _uiState.update {
                    it.copy(error = ExportError.OnSave(
                        R.string.error_export_dir_permission_lost, saveDir()))
                }
            } catch (e: Exception) {
                logger.e("Export", "Failed to save export", e)
                _uiState.update {
                    it.copy(error = ExportError.OnSave(R.string.error_save, saveDir(), e))
                }
            } finally {
                _uiState.update { it.copy(isSaving = false) }
            }
        }
    }

    private suspend fun saveDir(): SaveDir? {
        val uri = settingsRepository.exportDirUri.first()?.toUri() ?: return null
        val name = DocumentFile.fromTreeUri(appContext, uri)?.name
        return SaveDir(uri, name)
    }

    private suspend fun saveFiles(
        context: Context,
        files: List<ExportFile>,
        saveDir: SaveDir?,
    ): List<SavedItem> {
        val saved = mutableListOf<SavedItem>()
        val forMediaScan = mutableListOf<File>()
        for (file in files) {
            val item = if (saveDir == null) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val uri = saveViaMediaStore(context, file)
                    SavedItem(uri, file.displayName, file.mimeType)
                } else {
                    val out = fileManager.copyToExternalDir(file.file)
                    forMediaScan.add(out)
                    SavedItem(out.toUri(), out.name, file.mimeType)
                }
            } else {
                if (!context.contentResolver.persistedUriPermissions.any { perm ->
                        perm.uri == saveDir.uri && perm.isWritePermission
                    }) {
                    throw MissingExportDirPermissionException(saveDir.uri)
                }
                val safFile = saveViaSaf(context, file, saveDir.uri)
                SavedItem(safFile.uri, safFile.name ?: file.displayName, file.mimeType)
            }
            saved.add(item)
        }
        forMediaScan.forEach { mediaScan(context, it, files.first().mimeType) }
        return saved
    }

    private suspend fun mediaScan(context: Context, file: File, mimeType: String): Uri? =
        suspendCoroutine { cont ->
            MediaScannerConnection.scanFile(
                context, arrayOf(file.absolutePath), arrayOf(mimeType)
            ) { _, uri -> cont.resume(uri) }
        }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun saveViaMediaStore(context: Context, export: ExportFile): Uri {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, export.displayName)
            put(MediaStore.MediaColumns.MIME_TYPE, export.mimeType)
            put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
        }
        val collection = MediaStore.Downloads.EXTERNAL_CONTENT_URI
        val uri = resolver.insert(collection, values)
            ?: throw IOException("Failed to create MediaStore entry")
        resolver.openOutputStream(uri)?.use { out ->
            export.file.inputStream().use { input -> input.copyTo(out) }
        } ?: throw IOException("Failed to open output stream")
        return uri
    }

    private fun saveViaSaf(context: Context, export: ExportFile, exportDirUri: Uri): DocumentFile {
        val resolver = context.contentResolver
        val tree = DocumentFile.fromTreeUri(context, exportDirUri)
            ?: throw IllegalStateException("Invalid SAF directory")
        val target = tree.createFile(export.mimeType, export.displayName)
            ?: throw IllegalStateException("Unable to create SAF file")
        resolver.openOutputStream(target.uri)?.use { output ->
            FileInputStream(export.file).use { input -> input.copyTo(output) }
        } ?: throw IllegalStateException("Failed to open SAF output stream")
        return target
    }

    fun cleanUpOldPreparedFiles(thresholdInMillis: Int) {
        fileManager.cleanUpOldFiles(thresholdInMillis)
    }

    fun defaultFilename(style: DefaultFilenameStyle): String = style.filename()
}

class MissingExportDirPermissionException(
    val uri: Uri
) : IllegalStateException(
    "Missing persisted write permission for export dir: $uri"
)
