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
package app.astoscan.ui.screens.ocr

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.astoscan.AppContainer
import app.astoscan.data.DocumentRepository
import app.astoscan.data.ScanSession
import app.astoscan.imageprocessing.OcrTextBox
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class OcrPageText(val pageIndex: Int, val text: String)

data class OcrUiState(
    val isRunning: Boolean = false,
    val completedPages: Int = 0,
    val totalPages: Int = 0,
    val pages: List<OcrPageText> = emptyList(),
    val isAttached: Boolean = false,
    val error: String? = null,
) {
    val fullText: String get() = pages.joinToString("\n\n") { it.text }
    val hasText: Boolean get() = fullText.isNotBlank()
}

class OcrViewModel(
    container: AppContainer,
    private val session: ScanSession,
    private val documents: DocumentRepository,
) : ViewModel() {

    private val ocrService = container.ocrService
    private val logger = container.logger

    private val _uiState = MutableStateFlow(OcrUiState())
    val uiState: StateFlow<OcrUiState> = _uiState.asStateFlow()

    fun extract() {
        if (_uiState.value.isRunning) return
        viewModelScope.launch {
            val repository = session.currentRepository()
            val pages = withContext(Dispatchers.IO) { repository.pages() }
            _uiState.update {
                it.copy(
                    isRunning = true,
                    completedPages = 0,
                    totalPages = pages.size,
                    pages = emptyList(),
                    isAttached = false,
                    error = null,
                )
            }
            val results = mutableListOf<OcrPageText>()
            try {
                pages.forEachIndexed { index, page ->
                    val image = withContext(Dispatchers.IO) { repository.image(page.key()) }
                    if (image != null) {
                        val bitmap = withContext(Dispatchers.IO) { image.toBitmap() }
                        val boxes = withContext(Dispatchers.IO) { ocrService.runOcr(bitmap) }
                        bitmap.recycle()
                        val text = ocrBoxesToText(boxes)
                        if (text.isNotBlank()) results.add(OcrPageText(index, text))
                    }
                    _uiState.update {
                        it.copy(completedPages = index + 1, pages = results.toList())
                    }
                }
            } catch (e: Exception) {
                logger.e("OCR", "Text extraction failed", e)
                _uiState.update { it.copy(error = e.message ?: "OCR failed") }
            } finally {
                _uiState.update { it.copy(isRunning = false) }
            }
        }
    }

    fun attachToDocument() {
        val id = session.activeDocumentId.value ?: return
        val text = _uiState.value.fullText
        viewModelScope.launch {
            documents.setOcrText(id, text)
            _uiState.update { it.copy(isAttached = true) }
        }
    }
}

/**
 * Groups Tesseract word boxes into lines. Boxes are ordered by their
 * baseline then by horizontal position.
 */
fun ocrBoxesToText(boxes: List<OcrTextBox>): String {
    if (boxes.isEmpty()) return ""
    val lines = boxes.groupBy { box -> box.lineBottom / 10 }.toSortedMap()
    return lines.values.joinToString("\n") { lineBoxes ->
        lineBoxes.sortedBy { it.box.left }
            .joinToString(" ") { it.text.trim() }
            .replace(Regex("\\s+"), " ")
            .trim()
    }.trim()
}
