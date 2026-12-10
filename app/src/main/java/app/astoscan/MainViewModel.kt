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
package app.astoscan

import android.graphics.BitmapFactory
import android.graphics.Matrix
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.astoscan.data.DocumentRepository
import app.astoscan.data.ImageRepository
import app.astoscan.data.Logger
import app.astoscan.data.ScanSession
import app.astoscan.data.db.DocumentEntity
import app.astoscan.domain.CapturedPage
import app.astoscan.domain.Rotation
import app.astoscan.domain.ScanPage
import app.astoscan.ui.NavigationState
import app.astoscan.ui.Screen
import app.astoscan.ui.screens.crop.CropInitState
import app.astoscan.ui.screens.document.CurrentPageUiState
import app.astoscan.ui.screens.document.DocumentUiState
import app.astoscan.ui.state.DocumentUiModel
import app.astoscan.ui.state.PageThumbnail
import app.astoscan.imageprocessing.ColorMode
import app.astoscan.imageprocessing.ImageSize
import app.astoscan.imageprocessing.Quad
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.min

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(
    private val session: ScanSession,
    private val documentRepository: DocumentRepository,
    private val logger: Logger,
) : ViewModel() {

    private val _navigationState = MutableStateFlow(NavigationState.initial())
    val navigationState: StateFlow<NavigationState> = _navigationState
    val currentScreen: StateFlow<Screen> = _navigationState
        .map { it.current }
        .stateIn(viewModelScope, SharingStarted.Eagerly, Screen.Home)

    private val _pages = MutableStateFlow<List<ScanPage>>(emptyList())
    val pages: StateFlow<List<ScanPage>> = _pages

    private val _activeDocument = MutableStateFlow<DocumentEntity?>(null)
    val activeDocument: StateFlow<DocumentEntity?> = _activeDocument

    private val imageRepository: ImageRepository
        get() = session.currentRepository()

    init {
        viewModelScope.launch {
            session.openScratch()
            session.repository.collect { repository ->
                if (repository == null) return@collect
                reloadPages()
                _activeDocument.value =
                    session.activeDocumentId.value?.let { documentRepository.get(it) }
                if (_pages.value.isEmpty() && _navigationState.value.current is Screen.Editor) {
                    navigateTo(Screen.Camera)
                }
            }
        }
    }

    val documentUiModel: StateFlow<DocumentUiModel> =
        _pages.map { pages ->
            pages.map {
                val jpeg = imageRepository.getThumbnail(it.key())
                PageThumbnail(it.key(), jpeg)
            }.toImmutableList()
        }
            .flowOn(Dispatchers.IO)
            .map { DocumentUiModel(it) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.Eagerly,
                initialValue = DocumentUiModel()
            )

    private val _currentPageIndex = MutableStateFlow(0)
    private val _loadingPageId = MutableStateFlow<String?>(null)
    private val currentPageUiState: Flow<CurrentPageUiState?> =
        combine(_currentPageIndex, _pages, _loadingPageId) { index, pages, loadingId ->
            Pair(pages.getOrNull(index), loadingId)
        }
            .mapLatest { (page, loadingId) ->
                page?.let {
                    val isLoading = (it.id == loadingId)
                    val canBeCropped = page.metadata != null
                    val bitmap = try {
                        imageRepository.image(it.key())?.toBitmap()
                    } catch (e: Exception) {
                        logger.e("MainViewModel", "Failed to load image for ${it.id}", e)
                        null
                    }
                    CurrentPageUiState(it.key(), bitmap, it.colorMode, canBeCropped, isLoading)
                }
            }
            .flowOn(Dispatchers.IO)

    val documentUiState: StateFlow<DocumentUiState> =
        combine(_currentPageIndex, currentPageUiState, documentUiModel) { index, page, document ->
            DocumentUiState(index, page, document)
        }
            .stateIn(
                viewModelScope, SharingStarted.Eagerly,
                DocumentUiState(0, null, DocumentUiModel())
            )

    private suspend fun reloadPages() {
        val pages = withContext(Dispatchers.IO) { imageRepository.pages() }
        _pages.value = pages
        if (_currentPageIndex.value >= pages.size) {
            _currentPageIndex.value = (pages.size - 1).coerceAtLeast(0)
        }
    }

    fun onPageSelected(index: Int) {
        _currentPageIndex.value = index
    }

    fun navigateTo(destination: Screen) {
        if (destination is Screen.Editor) {
            require(_pages.value.isNotEmpty()) {
                "Cannot navigate to the editor with zero pages"
            }
            _currentPageIndex.value = min(_pages.value.size - 1, destination.initialPage)
        }
        _navigationState.update { it.navigateTo(destination) }
    }

    fun navigateBack() {
        _navigationState.update { it.navigateBack() }
    }

    fun navigateToTab(screen: Screen) {
        _navigationState.update { it.navigateTo(screen) }
    }

    /** True when the current session contains pages that are not in the gallery yet. */
    fun hasUnsavedPages(): Boolean =
        _pages.value.isNotEmpty() && session.activeDocumentId.value == null

    fun hasPages(): Boolean = _pages.value.isNotEmpty()

    /**
     * Opens a gallery document. An unsaved scan is first saved to the
     * gallery so that switching documents never loses pages.
     */
    fun openDocument(id: String) {
        viewModelScope.launch {
            if (session.activeDocumentId.value == id) {
                navigateTo(Screen.Editor())
                return@launch
            }
            autoSaveUnsavedSession()
            session.openDocument(id)
            _activeDocument.value = documentRepository.get(id)
            _currentPageIndex.value = 0
            reloadPages()
            navigateTo(Screen.Editor())
        }
    }

    /** Starts a new scan. When [discardCurrent] is false, existing pages are kept. */
    fun startScan(discardCurrent: Boolean) {
        viewModelScope.launch {
            if (discardCurrent) {
                session.clearScratch()
                _activeDocument.value = null
            } else if (session.activeDocumentId.value != null) {
                session.syncActiveDocument()
                session.openScratch()
                _activeDocument.value = null
            }
            _currentPageIndex.value = 0
            reloadPages()
            navigateTo(Screen.Camera)
        }
    }

    /** Saves the current session to the gallery. Returns the saved document. */
    fun saveToGallery(name: String? = null): Job = viewModelScope.launch {
        if (_pages.value.isEmpty() && session.activeDocumentId.value == null) return@launch
        val document = session.saveActiveToGallery(
            name ?: _activeDocument.value?.name ?: defaultDocumentName()
        )
        _activeDocument.value = document
    }

    private suspend fun autoSaveUnsavedSession() {
        if (session.activeDocumentId.value == null && _pages.value.isNotEmpty()) {
            val document = session.saveActiveToGallery(defaultDocumentName())
            _activeDocument.value = document
        }
    }

    private fun defaultDocumentName(): String =
        DocumentRepository.defaultName(System.currentTimeMillis())

    fun refreshActiveDocument() {
        viewModelScope.launch {
            _activeDocument.value =
                session.activeDocumentId.value?.let { documentRepository.get(it) }
        }
    }

    fun syncActiveDocument() {
        viewModelScope.launch {
            session.syncActiveDocument()
            session.activeDocumentId.value?.let {
                _activeDocument.value = documentRepository.get(it)
            }
        }
    }

    fun discardCurrentSession() {
        viewModelScope.launch {
            session.clearScratch()
            _activeDocument.value = null
            _currentPageIndex.value = 0
            reloadPages()
            navigateToTab(Screen.Home)
        }
    }

    fun onFinalizePressed(externalMode: Boolean) {
        if (_pages.value.isEmpty()) return
        if (externalMode) {
            navigateTo(Screen.Export)
        } else {
            navigateTo(Screen.Editor(initialPage = _pages.value.size - 1))
        }
    }

    fun rotateCurrentPage(clockwise: Boolean) {
        viewModelScope.launch {
            val pages = withContext(Dispatchers.IO) {
                imageRepository.rotate(currentPage().id, clockwise)
                imageRepository.pages()
            }
            _pages.value = pages
            syncActiveDocumentNow()
        }
    }

    fun movePage(id: String, newIndex: Int) {
        viewModelScope.launch {
            val pages = withContext(Dispatchers.IO) {
                imageRepository.movePage(id, newIndex)
                imageRepository.pages()
            }
            _pages.value = pages
            syncActiveDocumentNow()
        }
    }

    fun deleteCurrentPage() {
        viewModelScope.launch {
            val pages = withContext(Dispatchers.IO) {
                imageRepository.delete(currentPage().id)
                imageRepository.pages()
            }
            if (pages.isEmpty()) {
                navigateTo(Screen.Camera)
                _currentPageIndex.value = 0
            } else if (_currentPageIndex.value >= pages.size) {
                _currentPageIndex.value = pages.size - 1
            }
            _pages.value = pages
            syncActiveDocumentNow()
        }
    }

    fun setCurrentPageColorMode(colorMode: ColorMode) {
        viewModelScope.launch {
            val currentPage = currentPage()
            if (currentPage.colorMode != colorMode) {
                _loadingPageId.value = currentPage.id
                val pages = withContext(Dispatchers.IO) {
                    imageRepository.setColorMode(currentPage.id, colorMode)
                    imageRepository.pages()
                }
                _pages.value = pages
                _loadingPageId.value = null
                syncActiveDocumentNow()
            }
        }
    }

    fun setCurrentPageUserQuad(userQuad: Quad) {
        viewModelScope.launch {
            val currentPage = currentPage()
            val totalRotation = currentPage.totalRotation()
            val rotateIterations = (4 - totalRotation.degrees / 90) % 4
            val newQuad = userQuad.rotate90(rotateIterations, ImageSize(1, 1))
            _loadingPageId.value = currentPage.id
            val pages = withContext(Dispatchers.IO) {
                imageRepository.setUserQuad(currentPage.id, newQuad)
                imageRepository.pages()
            }
            _pages.value = pages
            _loadingPageId.value = null
            syncActiveDocumentNow()
        }
    }

    private suspend fun syncActiveDocumentNow() {
        session.syncActiveDocument()
        session.activeDocumentId.value?.let {
            _activeDocument.value = documentRepository.get(it)
        }
    }

    private fun currentPage(): ScanPage {
        val index = _currentPageIndex.value
        val pages = _pages.value
        return pages.getOrNull(index) ?: throw IllegalStateException(
            "No current page for index $index (${pages.size} pages)"
        )
    }

    fun handleImageCaptured(capturedPage: CapturedPage) {
        viewModelScope.launch {
            val pages = withContext(Dispatchers.IO) {
                val sourceJpeg = capturedPage.sourceJpeg.await()
                imageRepository.add(
                    capturedPage.pageImage,
                    sourceJpeg,
                    capturedPage.metadata,
                    capturedPage.colorMode,
                )
                imageRepository.pages()
            }
            _pages.value = pages
        }
    }

    private val _cropInitState = MutableStateFlow<CropInitState>(CropInitState.Loading)
    val cropInitState: StateFlow<CropInitState> = _cropInitState

    private var cropInitialStateJob: Job? = null
    fun onClickOnCropButton() {
        cropInitialStateJob?.cancel()
        cropInitialStateJob = viewModelScope.launch {
            _cropInitState.value = CropInitState.Loading

            val page = currentPage()

            val metadata = page.metadata
            val rotation = page.totalRotation()

            val bitmap = withContext(Dispatchers.IO) {
                val source = imageRepository.source(page.id)
                val bytes = source?.bytes ?: return@withContext null

                val original = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                if (original != null && rotation != Rotation.R0) {
                    val matrix = Matrix().apply { postRotate(rotation.degrees.toFloat()) }
                    android.graphics.Bitmap.createBitmap(
                        original, 0, 0, original.width, original.height, matrix, true
                    )
                } else {
                    original
                }
            }

            val quad = metadata?.normalizedQuad?.rotate90(
                rotation.degrees / 90,
                ImageSize(1, 1)
            )

            _cropInitState.value = if (bitmap == null || quad == null)
                CropInitState.Error
            else
                CropInitState.Ready(page.id, bitmap, quad)
            navigateTo(Screen.Crop)
        }
    }

    /** Discards the empty session when the last page is gone. */
    fun ensureValidEditorState() {
        if (_pages.value.isEmpty() && currentScreen.value is Screen.Editor) {
            navigateTo(Screen.Camera)
        }
    }
}
