package com.HrshD1eux.DocLite.ui.screens.pdf

import android.graphics.Bitmap
import android.net.Uri
import android.util.LruCache
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.HrshD1eux.DocLite.models.AnnotationType
import com.HrshD1eux.DocLite.models.DocumentFile
import com.HrshD1eux.DocLite.models.DocumentFormat
import com.HrshD1eux.DocLite.models.DrawingPoint
import com.HrshD1eux.DocLite.models.PdfAnnotation
import com.HrshD1eux.DocLite.models.PdfRenderedTile
import com.HrshD1eux.DocLite.models.PdfSearchResult
import com.HrshD1eux.DocLite.models.PdfTextSelection
import com.HrshD1eux.DocLite.office.pdf.PasswordRequiredException
import com.HrshD1eux.DocLite.repository.DocumentRepository
import com.HrshD1eux.DocLite.repository.FileRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PdfTileRequest(
    val pageIndex: Int,
    val leftRatio: Float,
    val topRatio: Float,
    val rightRatio: Float,
    val bottomRatio: Float,
    val fullPageTargetWidthPx: Int
)

sealed interface PdfUiState {
    data object Loading : PdfUiState
    data class PasswordRequired(
        val uri: Uri,
        val errorMessage: String? = null
    ) : PdfUiState
    data class Success(
        val uri: Uri,
        val pageCount: Int,
        val currentPageIndex: Int = 0,
        val annotations: List<PdfAnnotation> = emptyList(),
        val selectedAnnotationTool: AnnotationType? = null,
        val isAnnotationMode: Boolean = false,
        val isEraserMode: Boolean = false,
        val activeAnnotationColorHex: String = "#FFEB3B",
        val isTextSelectionMode: Boolean = false,
        val activeTextSelection: PdfTextSelection? = null,
        val activeTiles: Map<Int, PdfRenderedTile> = emptyMap(),
        val isSearchActive: Boolean = false,
        val searchQuery: String = "",
        val searchResults: List<PdfSearchResult> = emptyList(),
        val currentMatchIndex: Int = 0,
        val isSearching: Boolean = false,
        val statusMessage: String? = null
    ) : PdfUiState
    data class Error(val message: String) : PdfUiState
}

class PdfViewModel(
    private val documentRepository: DocumentRepository,
    private val fileRepository: FileRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow<PdfUiState>(PdfUiState.Loading)
    val uiState: StateFlow<PdfUiState> = _uiState.asStateFlow()

    private val maxMemoryKb = (Runtime.getRuntime().maxMemory() / 1024).toInt()
    private val cacheSizeKb = (maxMemoryKb / 6).coerceAtLeast(32 * 1024)

    // Base fit-screen cache for smooth multi-page scrolling (deep zoom uses cropped PDFium activeTile)
    private val pageCache = object : LruCache<Int, Bitmap>(cacheSizeKb) {
        override fun sizeOf(key: Int, bitmap: Bitmap): Int {
            return bitmap.byteCount / 1024
        }
    }

    private var searchJob: Job? = null
    private var tileJob: Job? = null
    private var selectionJob: Job? = null

    fun openPdf(uri: Uri, password: String? = null) {
        tileJob?.cancel()
        selectionJob?.cancel()
        viewModelScope.launch {
            pageCache.evictAll()
            if (password == null) {
                _uiState.value = PdfUiState.Loading
            }

            try {
                val pageCount = documentRepository.pdfEngine.openPdf(uri, password)
                if (pageCount > 0) {
                    _uiState.value = PdfUiState.Success(
                        uri = uri,
                        pageCount = pageCount
                    )

                    fileRepository.recordRecentFile(
                        DocumentFile(
                            id = uri.toString(),
                            name = getFileName(uri),
                            path = uri.path ?: "",
                            uriString = uri.toString(),
                            sizeBytes = 10240,
                            lastModified = System.currentTimeMillis(),
                            format = DocumentFormat.PDF,
                            pageCount = pageCount
                        )
                    )

                    observeAnnotations(uri.toString())
                } else {
                    _uiState.value = PdfUiState.Error("Unable to load PDF document.")
                }
            } catch (e: PasswordRequiredException) {
                _uiState.value = PdfUiState.PasswordRequired(
                    uri = uri,
                    errorMessage = if (password != null) "Invalid password. Please try again." else null
                )
            } catch (t: Throwable) {
                _uiState.value = PdfUiState.Error(t.localizedMessage ?: "Failed to open PDF document.")
            }
        }
    }

    suspend fun getPageAspectRatio(pageIndex: Int): Float {
        return documentRepository.pdfEngine.getPageAspectRatio(pageIndex)
    }

    fun getCachedPage(pageIndex: Int, targetWidthPx: Int = 1500): Bitmap? {
        val base = pageCache.get(pageIndex)
        if (base != null && !base.isRecycled) return base
        return null
    }

    suspend fun getPage(pageIndex: Int, targetWidthPx: Int = 1500): Bitmap? {
        val cached = pageCache.get(pageIndex)
        if (cached != null && !cached.isRecycled) {
            return cached
        }
        val currentState = _uiState.value as? PdfUiState.Success ?: return null
        if (pageIndex in 0 until currentState.pageCount) {
            return try {
                val bitmap = documentRepository.pdfEngine.renderPage(pageIndex, targetWidthPx)
                if (bitmap != null) {
                    pageCache.put(pageIndex, bitmap)
                }
                bitmap
            } catch (e: Exception) {
                e.printStackTrace()
                null
            }
        }
        return null
    }

    private fun observeAnnotations(fileUri: String) {
        viewModelScope.launch {
            documentRepository.getPdfAnnotationsFlow(fileUri).collect { annotations ->
                _uiState.update { state ->
                    (state as? PdfUiState.Success)?.copy(annotations = annotations) ?: state
                }
            }
        }
    }

    suspend fun getPageText(pageIndex: Int): String {
        return documentRepository.pdfEngine.getPageText(pageIndex)
    }

    fun goToPage(pageIndex: Int) {
        val currentState = _uiState.value as? PdfUiState.Success ?: return
        if (pageIndex in 0 until currentState.pageCount) {
            _uiState.value = currentState.copy(currentPageIndex = pageIndex)
        }
    }

    fun jumpToPage(pageIndex: Int) {
        val currentState = _uiState.value as? PdfUiState.Success ?: return
        val clamped = pageIndex.coerceIn(0, (currentState.pageCount - 1).coerceAtLeast(0))
        _uiState.value = currentState.copy(currentPageIndex = clamped)
    }

    fun toggleAnnotationMode(enabled: Boolean? = null) {
        val currentState = _uiState.value as? PdfUiState.Success ?: return
        val newMode = enabled ?: !currentState.isAnnotationMode
        _uiState.value = currentState.copy(
            isAnnotationMode = newMode,
            isEraserMode = false,
            isTextSelectionMode = if (newMode) false else currentState.isTextSelectionMode,
            activeTextSelection = if (newMode) null else currentState.activeTextSelection,
            selectedAnnotationTool = if (!newMode) null else (currentState.selectedAnnotationTool ?: AnnotationType.HIGHLIGHT)
        )
    }

    fun toggleTextSelectionMode(enabled: Boolean? = null) {
        val currentState = _uiState.value as? PdfUiState.Success ?: return
        val newMode = enabled ?: !currentState.isTextSelectionMode
        _uiState.value = currentState.copy(
            isTextSelectionMode = newMode,
            isAnnotationMode = if (newMode) false else currentState.isAnnotationMode,
            isEraserMode = if (newMode) false else currentState.isEraserMode,
            selectedAnnotationTool = if (newMode) null else currentState.selectedAnnotationTool,
            activeTextSelection = if (!newMode) null else currentState.activeTextSelection
        )
    }

    fun toggleEraserMode() {
        val currentState = _uiState.value as? PdfUiState.Success ?: return
        val next = !currentState.isEraserMode
        _uiState.value = currentState.copy(
            isEraserMode = next,
            selectedAnnotationTool = if (next) null else currentState.selectedAnnotationTool,
            activeTextSelection = null
        )
    }

    fun setAnnotationColor(colorHex: String) {
        val currentState = _uiState.value as? PdfUiState.Success ?: return
        _uiState.value = currentState.copy(activeAnnotationColorHex = colorHex)
    }

    fun startTextSelection(pageIndex: Int, normX: Float, normY: Float) {
        selectionJob?.cancel()
        selectionJob = viewModelScope.launch {
            val sel = documentRepository.pdfEngine.startTextSelectionAtNormPos(pageIndex, normX, normY)
            _uiState.update { state ->
                if (state is PdfUiState.Success) state.copy(activeTextSelection = sel) else state
            }
        }
    }

    fun updateTextSelection(pageIndex: Int, normX: Float, normY: Float) {
        val current = (_uiState.value as? PdfUiState.Success)?.activeTextSelection
        if (current == null || current.pageIndex != pageIndex) {
            startTextSelection(pageIndex, normX, normY)
            return
        }
        val anchor = current.anchorCharIndex
        selectionJob?.cancel()
        selectionJob = viewModelScope.launch {
            val updated = documentRepository.pdfEngine.updateTextSelectionToNormPos(
                pageIndex = pageIndex,
                anchorCharIndex = anchor,
                normX = normX,
                normY = normY
            )
            if (updated != null) {
                _uiState.update { state ->
                    if (state is PdfUiState.Success) state.copy(activeTextSelection = updated) else state
                }
            }
        }
    }

    fun clearTextSelection() {
        selectionJob?.cancel()
        _uiState.update { state ->
            (state as? PdfUiState.Success)?.copy(activeTextSelection = null) ?: state
        }
    }

    fun highlightSelectedText() {
        commitTextSelectionAsAnnotation(AnnotationType.HIGHLIGHT)
    }

    fun underlineSelectedText() {
        commitTextSelectionAsAnnotation(AnnotationType.UNDERLINE)
    }

    fun commitTextSelectionAsAnnotation(type: AnnotationType) {
        val currentState = _uiState.value as? PdfUiState.Success ?: return
        val sel = currentState.activeTextSelection ?: return
        if (sel.rects.isEmpty()) return
        val colorHex = resolveColorForType(type, currentState.activeAnnotationColorHex)
        viewModelScope.launch {
            val baseTs = System.currentTimeMillis()
            sel.rects.forEachIndexed { idx, r ->
                val annotation = PdfAnnotation(
                    fileUri = currentState.uri.toString(),
                    pageIndex = sel.pageIndex,
                    type = type,
                    colorHex = colorHex,
                    boundsLeftRatio = r.leftRatio,
                    boundsTopRatio = r.topRatio,
                    boundsWidthRatio = (r.rightRatio - r.leftRatio).coerceAtLeast(0.01f),
                    boundsHeightRatio = (r.bottomRatio - r.topRatio).coerceAtLeast(0.01f),
                    timestamp = baseTs + idx
                )
                documentRepository.savePdfAnnotation(annotation)
            }
            _uiState.update { state ->
                (state as? PdfUiState.Success)?.copy(
                    activeTextSelection = null,
                    statusMessage = if (type == AnnotationType.UNDERLINE) "Underlined selection" else "Highlighted selection"
                ) ?: state
            }
        }
    }

    fun commitDraggedMarkupAnnotation(
        pageIndex: Int,
        type: AnnotationType,
        startNormX: Float,
        startNormY: Float,
        endNormX: Float,
        endNormY: Float
    ) {
        val currentState = _uiState.value as? PdfUiState.Success ?: return
        val sel = currentState.activeTextSelection
        if (sel != null && sel.pageIndex == pageIndex && sel.rects.isNotEmpty()) {
            commitTextSelectionAsAnnotation(type)
            return
        }
        clearTextSelection()
        // Scanned / non-text PDF region fallback: use exact dragged normalized rectangle
        val left = minOf(startNormX, endNormX).coerceIn(0f, 0.98f)
        val top = minOf(startNormY, endNormY).coerceIn(0f, 0.98f)
        val right = maxOf(startNormX, endNormX).coerceIn(left + 0.02f, 1f)
        val bottom = maxOf(startNormY, endNormY).coerceIn(top + 0.015f, 1f)
        val colorHex = resolveColorForType(type, currentState.activeAnnotationColorHex)
        viewModelScope.launch {
            val annotation = PdfAnnotation(
                fileUri = currentState.uri.toString(),
                pageIndex = pageIndex,
                type = type,
                colorHex = colorHex,
                boundsLeftRatio = left,
                boundsTopRatio = top,
                boundsWidthRatio = right - left,
                boundsHeightRatio = bottom - top
            )
            documentRepository.savePdfAnnotation(annotation)
            _uiState.update { state ->
                (state as? PdfUiState.Success)?.copy(
                    statusMessage = if (type == AnnotationType.UNDERLINE) "Underline added" else "Highlight added"
                ) ?: state
            }
        }
    }

    private fun resolveColorForType(type: AnnotationType, chosenHex: String): String {
        return when {
            type == AnnotationType.UNDERLINE && chosenHex.equals("#FFEB3B", ignoreCase = true) -> "#1A73E8"
            type == AnnotationType.FREE_DRAW && chosenHex.equals("#FFEB3B", ignoreCase = true) -> "#F44336"
            else -> chosenHex
        }
    }

    suspend fun renderVisibleTiles(requests: List<PdfTileRequest>) {
        if (requests.isEmpty()) {
            clearActiveTiles()
            return
        }
        val currentSuccess = _uiState.value as? PdfUiState.Success ?: return
        val existingTiles = currentSuccess.activeTiles
        val nextTiles = HashMap<Int, PdfRenderedTile>(requests.size)

        for (req in requests) {
            val existing = existingTiles[req.pageIndex]
            if (existing != null &&
                !existing.bitmap.isRecycled &&
                existing.leftRatio <= req.leftRatio + 0.001f &&
                existing.rightRatio >= req.rightRatio - 0.001f &&
                existing.topRatio <= req.topRatio + 0.001f &&
                existing.bottomRatio >= req.bottomRatio - 0.001f &&
                existing.effectiveWidthPx >= (req.fullPageTargetWidthPx * 0.90f)
            ) {
                nextTiles[req.pageIndex] = existing
                continue
            }

            val tile = documentRepository.pdfEngine.renderPageRegion(
                pageIndex = req.pageIndex,
                leftRatio = req.leftRatio,
                topRatio = req.topRatio,
                rightRatio = req.rightRatio,
                bottomRatio = req.bottomRatio,
                fullPageTargetWidthPx = req.fullPageTargetWidthPx
            )
            if (tile != null) {
                nextTiles[req.pageIndex] = tile
            } else if (existing != null && !existing.bitmap.isRecycled) {
                nextTiles[req.pageIndex] = existing
            }
        }

        _uiState.update { state ->
            (state as? PdfUiState.Success)?.copy(activeTiles = nextTiles) ?: state
        }
    }

    fun clearActiveTiles() {
        tileJob?.cancel()
        _uiState.update { state ->
            val current = state as? PdfUiState.Success ?: return@update state
            if (current.activeTiles.isEmpty()) state else current.copy(activeTiles = emptyMap())
        }
    }

    fun selectTool(tool: AnnotationType?) {
        val currentState = _uiState.value as? PdfUiState.Success ?: return
        val nextTool = if (currentState.selectedAnnotationTool == tool) null else tool
        val suggestedColor = when (nextTool) {
            AnnotationType.UNDERLINE -> if (currentState.activeAnnotationColorHex == "#FFEB3B") "#1A73E8" else currentState.activeAnnotationColorHex
            AnnotationType.FREE_DRAW -> if (currentState.activeAnnotationColorHex == "#FFEB3B") "#F44336" else currentState.activeAnnotationColorHex
            AnnotationType.HIGHLIGHT -> if (currentState.activeAnnotationColorHex == "#F44336" || currentState.activeAnnotationColorHex == "#1A73E8") "#FFEB3B" else currentState.activeAnnotationColorHex
            else -> currentState.activeAnnotationColorHex
        }
        _uiState.value = currentState.copy(
            isEraserMode = false,
            selectedAnnotationTool = nextTool,
            activeAnnotationColorHex = suggestedColor,
            activeTextSelection = null
        )
    }

    fun undoLastAnnotation() {
        val currentState = _uiState.value as? PdfUiState.Success ?: return
        val latest = currentState.annotations.maxByOrNull { it.timestamp } ?: return
        deleteAnnotation(latest.id)
    }

    fun eraseAnnotationNearPoint(pageIndex: Int, normX: Float, normY: Float) {
        val currentState = _uiState.value as? PdfUiState.Success ?: return
        val slop = 0.025f
        val hit = currentState.annotations
            .filter { it.pageIndex == pageIndex }
            .sortedByDescending { it.timestamp }
            .firstOrNull { ann ->
                when (ann.type) {
                    AnnotationType.HIGHLIGHT, AnnotationType.UNDERLINE -> {
                        normX in (ann.boundsLeftRatio - slop)..(ann.boundsLeftRatio + ann.boundsWidthRatio + slop) &&
                            normY in (ann.boundsTopRatio - slop)..(ann.boundsTopRatio + ann.boundsHeightRatio + slop)
                    }
                    AnnotationType.STICKY_NOTE -> {
                        normX in (ann.boundsLeftRatio - slop)..(ann.boundsLeftRatio + ann.boundsWidthRatio + slop) &&
                            normY in (ann.boundsTopRatio - slop)..(ann.boundsTopRatio + ann.boundsHeightRatio + slop)
                    }
                    AnnotationType.FREE_DRAW -> {
                        ann.points.size >= 2 && ann.points.zipWithNext().any { (a, b) ->
                            pointToSegmentDistance(normX, normY, a.xRatio, a.yRatio, b.xRatio, b.yRatio) <= 0.035f
                        }
                    }
                }
            }
        if (hit != null) {
            deleteAnnotation(hit.id)
        }
    }

    private fun pointToSegmentDistance(px: Float, py: Float, ax: Float, ay: Float, bx: Float, by: Float): Float {
        val dx = bx - ax
        val dy = by - ay
        val lenSq = dx * dx + dy * dy
        if (lenSq <= 1e-8f) {
            return kotlin.math.hypot(px - ax, py - ay)
        }
        val t = (((px - ax) * dx + (py - ay) * dy) / lenSq).coerceIn(0f, 1f)
        val projX = ax + t * dx
        val projY = ay + t * dy
        return kotlin.math.hypot(px - projX, py - projY)
    }

    fun addHighlightAnnotation(
        pageIndex: Int,
        boundsLeftRatio: Float = 0.08f,
        boundsTopRatio: Float = 0.15f,
        boundsWidthRatio: Float = 0.84f,
        boundsHeightRatio: Float = 0.04f,
        colorHex: String = "#FFEB3B"
    ) {
        val currentState = _uiState.value as? PdfUiState.Success ?: return
        viewModelScope.launch {
            val annotation = PdfAnnotation(
                fileUri = currentState.uri.toString(),
                pageIndex = pageIndex,
                type = AnnotationType.HIGHLIGHT,
                colorHex = colorHex,
                boundsLeftRatio = boundsLeftRatio,
                boundsTopRatio = boundsTopRatio,
                boundsWidthRatio = boundsWidthRatio,
                boundsHeightRatio = boundsHeightRatio
            )
            documentRepository.savePdfAnnotation(annotation)
            _uiState.update { state ->
                (state as? PdfUiState.Success)?.copy(statusMessage = "Highlight added") ?: state
            }
        }
    }

    fun addStickyNoteAnnotation(
        pageIndex: Int,
        text: String,
        boundsLeftRatio: Float = 0.7f,
        boundsTopRatio: Float = 0.1f
    ) {
        val currentState = _uiState.value as? PdfUiState.Success ?: return
        viewModelScope.launch {
            val annotation = PdfAnnotation(
                fileUri = currentState.uri.toString(),
                pageIndex = pageIndex,
                type = AnnotationType.STICKY_NOTE,
                colorHex = "#2196F3",
                noteText = text,
                boundsLeftRatio = boundsLeftRatio,
                boundsTopRatio = boundsTopRatio,
                boundsWidthRatio = 0.25f,
                boundsHeightRatio = 0.08f
            )
            documentRepository.savePdfAnnotation(annotation)
            _uiState.update { state ->
                (state as? PdfUiState.Success)?.copy(statusMessage = "Sticky Note added") ?: state
            }
        }
    }

    fun addFreeDrawAnnotation(
        pageIndex: Int,
        points: List<DrawingPoint>,
        colorHex: String? = null,
        strokeWidthDp: Float = 3f
    ) {
        if (points.size < 2) return
        val currentState = _uiState.value as? PdfUiState.Success ?: return
        val effectiveColor = colorHex ?: resolveColorForType(AnnotationType.FREE_DRAW, currentState.activeAnnotationColorHex)
        viewModelScope.launch {
            val annotation = PdfAnnotation(
                fileUri = currentState.uri.toString(),
                pageIndex = pageIndex,
                type = AnnotationType.FREE_DRAW,
                colorHex = effectiveColor,
                strokeWidthDp = strokeWidthDp,
                points = points
            )
            documentRepository.savePdfAnnotation(annotation)
            _uiState.update { state ->
                (state as? PdfUiState.Success)?.copy(statusMessage = "Drawing saved") ?: state
            }
        }
    }

    fun deleteAnnotation(id: String) {
        viewModelScope.launch {
            documentRepository.deletePdfAnnotation(id)
            _uiState.update { state ->
                (state as? PdfUiState.Success)?.copy(statusMessage = "Annotation deleted") ?: state
            }
        }
    }

    fun prepareSharePdf(onReady: (Uri) -> Unit) {
        val currentState = _uiState.value as? PdfUiState.Success ?: return
        viewModelScope.launch {
            val exportUri = documentRepository.pdfEngine.exportAnnotatedPdf(
                currentState.uri,
                currentState.annotations
            )
            onReady(exportUri)
        }
    }

    fun clearStatusMessage() {
        _uiState.update { state ->
            (state as? PdfUiState.Success)?.copy(statusMessage = null) ?: state
        }
    }

    fun saveAnnotatedPdfAs(targetUri: Uri, onComplete: ((Boolean) -> Unit)? = null) {
        val currentState = _uiState.value as? PdfUiState.Success ?: run {
            onComplete?.invoke(false)
            return
        }
        viewModelScope.launch {
            val result = documentRepository.saveAnnotatedPdfAs(
                sourceUri = currentState.uri,
                targetUri = targetUri,
                annotations = currentState.annotations
            )
            _uiState.update { state ->
                (state as? PdfUiState.Success)?.copy(
                    statusMessage = if (result.isSuccess) "PDF Saved!" else "Failed to save PDF: ${result.exceptionOrNull()?.message ?: "Unknown error"}"
                ) ?: state
            }
            onComplete?.invoke(result.isSuccess)
        }
    }

    fun toggleSearch(active: Boolean? = null) {
        val currentState = _uiState.value as? PdfUiState.Success ?: return
        val newActive = active ?: !currentState.isSearchActive
        if (!newActive) {
            clearSearch()
            _uiState.value = currentState.copy(isSearchActive = false)
        } else {
            _uiState.value = currentState.copy(isSearchActive = true)
        }
    }

    fun clearSearch() {
        searchJob?.cancel()
        _uiState.update { state ->
            (state as? PdfUiState.Success)?.copy(
                searchQuery = "",
                searchResults = emptyList(),
                currentMatchIndex = 0,
                isSearching = false
            ) ?: state
        }
    }

    fun performSearch(query: String) {
        searchJob?.cancel()
        val currentState = _uiState.value as? PdfUiState.Success ?: return

        if (query.isBlank()) {
            clearSearch()
            return
        }

        _uiState.value = currentState.copy(searchQuery = query, isSearching = true)

        // Debounce keystrokes by 350ms to prevent ANR and OOM on large PDFs
        searchJob = viewModelScope.launch {
            delay(350)
            val results = documentRepository.pdfEngine.searchInPdf(query)
            _uiState.update { state ->
                if (state is PdfUiState.Success && state.searchQuery == query) {
                    state.copy(
                        searchResults = results,
                        currentMatchIndex = 0,
                        isSearching = false
                    )
                } else state
            }
        }
    }

    fun nextSearchMatch(): Int? {
        val currentState = _uiState.value as? PdfUiState.Success ?: return null
        if (currentState.searchResults.isEmpty()) return null
        val nextIndex = (currentState.currentMatchIndex + 1) % currentState.searchResults.size
        _uiState.value = currentState.copy(currentMatchIndex = nextIndex)
        return currentState.searchResults[nextIndex].pageIndex
    }

    fun previousSearchMatch(): Int? {
        val currentState = _uiState.value as? PdfUiState.Success ?: return null
        if (currentState.searchResults.isEmpty()) return null
        val prevIndex = if (currentState.currentMatchIndex - 1 < 0) {
            currentState.searchResults.size - 1
        } else {
            currentState.currentMatchIndex - 1
        }
        _uiState.value = currentState.copy(currentMatchIndex = prevIndex)
        return currentState.searchResults[prevIndex].pageIndex
    }

    private fun getFileName(uri: Uri): String {
        return uri.lastPathSegment ?: "document.pdf"
    }

    override fun onCleared() {
        super.onCleared()
        searchJob?.cancel()
        tileJob?.cancel()
        selectionJob?.cancel()
        pageCache.evictAll()
        documentRepository.pdfEngine.close()
    }
}
