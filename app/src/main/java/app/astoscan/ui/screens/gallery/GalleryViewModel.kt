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
package app.astoscan.ui.screens.gallery

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.astoscan.data.DocumentRepository
import app.astoscan.data.ScanSession
import app.astoscan.data.db.FolderEntity
import app.astoscan.data.db.ScannedDocument
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class GalleryViewMode { GRID, LIST }

enum class GallerySort {
    DATE_DESC,
    DATE_ASC,
    NAME_ASC,
    NAME_DESC,
    SIZE_DESC,
    MODIFIED_DESC,
}

sealed interface GalleryEvent {
    data class Deleted(val count: Int) : GalleryEvent
    data class Duplicated(val count: Int) : GalleryEvent
    data class FavoritesChanged(val favorite: Boolean) : GalleryEvent
    data class MovedToFolder(val folderName: String?) : GalleryEvent
    data class Error(val message: String) : GalleryEvent
}

data class GalleryUiState(
    val documents: List<ScannedDocument> = emptyList(),
    val filteredDocuments: List<ScannedDocument> = emptyList(),
    val folders: List<FolderEntity> = emptyList(),
    val query: String = "",
    val sort: GallerySort = GallerySort.DATE_DESC,
    val viewMode: GalleryViewMode = GalleryViewMode.GRID,
    val favoritesOnly: Boolean = false,
    val selectedFolderId: Long? = null,
    val selection: Set<String> = emptySet(),
    val isLoading: Boolean = true,
) {
    val isSelectionMode: Boolean get() = selection.isNotEmpty()
    val selectedDocuments: List<ScannedDocument>
        get() = documents.filter { it.id in selection }
}

class GalleryViewModel(
    private val documents: DocumentRepository,
    private val session: ScanSession,
) : ViewModel() {

    private val query = MutableStateFlow("")
    private val sort = MutableStateFlow(GallerySort.DATE_DESC)
    private val viewMode = MutableStateFlow(GalleryViewMode.GRID)
    private val favoritesOnly = MutableStateFlow(false)
    private val selectedFolderId = MutableStateFlow<Long?>(null)
    private val selection = MutableStateFlow<Set<String>>(emptySet())

    private val _events = MutableSharedFlow<GalleryEvent>()
    val events = _events.asSharedFlow()

    val uiState: StateFlow<GalleryUiState> =
        combine(
            documents.documents,
            documents.folders,
            query,
            sort,
            combine(viewMode, favoritesOnly, selectedFolderId, selection) { view, fav, folder, sel ->
                Filters(view, fav, folder, sel)
            },
        ) { docs, folders, query, sort, filters ->
            val filtered = docs
                .asSequence()
                .filter { doc ->
                    val q = query.trim()
                    q.isEmpty() ||
                        doc.name.contains(q, ignoreCase = true) ||
                        (doc.ocrText?.contains(q, ignoreCase = true) == true) ||
                        (doc.folderName?.contains(q, ignoreCase = true) == true)
                }
                .filter { !filters.favoritesOnly || it.isFavorite }
                .filter { filters.selectedFolderId == null || it.folderId == filters.selectedFolderId }
                .sortedWith(sort.comparator())
                .toList()
            GalleryUiState(
                documents = docs,
                filteredDocuments = filtered,
                folders = folders,
                query = query,
                sort = sort,
                viewMode = filters.viewMode,
                favoritesOnly = filters.favoritesOnly,
                selectedFolderId = filters.selectedFolderId,
                selection = filters.selection,
                isLoading = false,
            )
        }.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            GalleryUiState()
        )

    private data class Filters(
        val viewMode: GalleryViewMode,
        val favoritesOnly: Boolean,
        val selectedFolderId: Long?,
        val selection: Set<String>,
    )

    fun setQuery(value: String) {
        query.value = value
    }

    fun setSort(value: GallerySort) {
        sort.value = value
    }

    fun toggleViewMode() {
        viewMode.value =
            if (viewMode.value == GalleryViewMode.GRID) GalleryViewMode.LIST else GalleryViewMode.GRID
    }

    fun setFavoritesOnly(value: Boolean) {
        favoritesOnly.value = value
    }

    fun selectFolder(folderId: Long?) {
        selectedFolderId.value = folderId
    }

    fun toggleSelection(id: String) {
        selection.value = selection.value.let {
            if (id in it) it - id else it + id
        }
    }

    fun selectAll() {
        val visible = uiState.value.filteredDocuments.map { it.id }.toSet()
        selection.value =
            if (selection.value.containsAll(visible) && visible.isNotEmpty()) emptySet()
            else visible
    }

    fun clearSelection() {
        selection.value = emptySet()
    }

    fun deleteSelected() {
        val ids = selection.value.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            try {
                documents.deleteMany(ids)
                if (session.activeDocumentId.value in ids) {
                    session.onActiveDocumentDeleted()
                }
                selection.value = emptySet()
                _events.emit(GalleryEvent.Deleted(ids.size))
            } catch (e: Exception) {
                _events.emit(GalleryEvent.Error(e.message ?: "delete failed"))
            }
        }
    }

    fun duplicateSelected() {
        val ids = selection.value.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            var count = 0
            ids.forEach { id ->
                if (documents.duplicate(id) != null) count++
            }
            selection.value = emptySet()
            _events.emit(GalleryEvent.Duplicated(count))
        }
    }

    fun setFavoriteSelected(favorite: Boolean) {
        val ids = selection.value.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            documents.setFavorite(ids, favorite)
            selection.value = emptySet()
            _events.emit(GalleryEvent.FavoritesChanged(favorite))
        }
    }

    fun moveSelectedToFolder(folderId: Long?, folderName: String?) {
        val ids = selection.value.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            documents.moveToFolder(ids, folderId)
            selection.value = emptySet()
            _events.emit(GalleryEvent.MovedToFolder(folderName))
        }
    }

    fun rename(id: String, name: String) {
        viewModelScope.launch { documents.rename(id, name) }
    }

    fun delete(id: String) {
        viewModelScope.launch {
            documents.delete(id)
            if (session.activeDocumentId.value == id) session.onActiveDocumentDeleted()
            _events.emit(GalleryEvent.Deleted(1))
        }
    }

    fun duplicate(id: String) {
        viewModelScope.launch {
            if (documents.duplicate(id) != null) _events.emit(GalleryEvent.Duplicated(1))
        }
    }

    fun toggleFavorite(id: String) {
        viewModelScope.launch {
            val document = documents.get(id) ?: return@launch
            documents.setFavorite(listOf(id), !document.isFavorite)
        }
    }

    fun createFolder(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch { documents.createFolder(name) }
    }

    fun renameFolder(id: Long, name: String) {
        viewModelScope.launch { documents.renameFolder(id, name) }
    }

    fun deleteFolder(id: Long) {
        viewModelScope.launch {
            documents.deleteFolder(id)
            if (selectedFolderId.value == id) selectedFolderId.value = null
        }
    }
}

fun GallerySort.comparator(): Comparator<ScannedDocument> = when (this) {
    GallerySort.DATE_DESC -> compareByDescending { it.createdAt }
    GallerySort.DATE_ASC -> compareBy { it.createdAt }
    GallerySort.NAME_ASC -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.name }
    GallerySort.NAME_DESC -> compareByDescending(String.CASE_INSENSITIVE_ORDER) { it.name }
    GallerySort.SIZE_DESC -> compareByDescending { it.sizeBytes }
    GallerySort.MODIFIED_DESC -> compareByDescending { it.modifiedAt }
}
