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
package app.astoscan.data

import android.content.Context
import app.astoscan.THUMBNAIL_SIZE_DP
import app.astoscan.data.db.DocumentEntity
import app.astoscan.platform.ImageProcessor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Owns the scanning session currently displayed by the app. A session is
 * either a brand new scan (stored in [scratchDir]) or an existing gallery
 * document opened for edition (stored in its own document directory).
 */
class ScanSession(
    context: Context,
    private val documents: DocumentRepository,
    private val logger: Logger,
    private val scratchDir: File,
) {
    private val appContext = context.applicationContext
    private val thumbnailSizePx =
        (THUMBNAIL_SIZE_DP * appContext.resources.displayMetrics.density).toInt()

    private var scope: CoroutineScope = newScope()

    private val _repository = MutableStateFlow<ImageRepository?>(null)
    val repository: StateFlow<ImageRepository?> = _repository.asStateFlow()

    private val _activeDocumentId = MutableStateFlow<String?>(null)
    val activeDocumentId: StateFlow<String?> = _activeDocumentId.asStateFlow()

    val scratchDirectory: File get() = scratchDir

    private fun newScope() = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun currentRepository(): ImageRepository =
        _repository.value ?: error("No scanning session is open")

    /** Opens the unsaved scan session, creating it if necessary. */
    suspend fun openScratch() = openDir(scratchDir, null)

    /** Opens an existing gallery document for viewing or edition. */
    suspend fun openDocument(id: String) = openDir(documents.documentDir(id), id)

    /** Discards the current unsaved scan and starts from an empty session. */
    suspend fun clearScratch() {
        scratchDir.deleteRecursively()
        openScratch()
    }

    private suspend fun openDir(dir: File, documentId: String?) = withContext(Dispatchers.IO) {
        scope.cancel()
        scope = newScope()
        dir.mkdirs()
        val repository =
            ImageRepository(dir, ImageProcessor(thumbnailSizePx), scope, logger)
        _activeDocumentId.value = documentId
        _repository.value = repository
    }

    /**
     * Saves the current session into the gallery. For a new scan, the session
     * directory becomes the document directory. For an already saved
     * document, only its metadata is refreshed.
     */
    suspend fun saveActiveToGallery(name: String): DocumentEntity {
        val activeId = _activeDocumentId.value
        return if (activeId != null) {
            documents.syncFromDirectory(activeId)
            documents.get(activeId) ?: error("Document $activeId disappeared")
        } else {
            val document = documents.importSession(scratchDir, name)
            openDocument(document.id)
            document
        }
    }

    /** Refreshes the Room metadata of the document being edited, if any. */
    suspend fun syncActiveDocument() {
        _activeDocumentId.value?.let { documents.syncFromDirectory(it) }
    }

    /** Called when the active document has been deleted from the gallery. */
    suspend fun onActiveDocumentDeleted() {
        if (_activeDocumentId.value != null) {
            clearScratch()
        }
    }
}
