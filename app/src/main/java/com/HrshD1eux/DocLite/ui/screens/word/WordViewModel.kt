package com.HrshD1eux.DocLite.ui.screens.word

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.HrshD1eux.DocLite.models.DocumentFile
import com.HrshD1eux.DocLite.models.DocumentFormat
import com.HrshD1eux.DocLite.models.Paragraph
import com.HrshD1eux.DocLite.models.TextAlignment
import com.HrshD1eux.DocLite.models.TextRun
import com.HrshD1eux.DocLite.models.TextStyle
import com.HrshD1eux.DocLite.models.WordBodyElement
import com.HrshD1eux.DocLite.models.WordDocument
import com.HrshD1eux.DocLite.models.WordTable
import com.HrshD1eux.DocLite.models.WordTableCell
import com.HrshD1eux.DocLite.models.WordTableRow
import com.HrshD1eux.DocLite.repository.DocumentRepository
import com.HrshD1eux.DocLite.repository.FileRepository
import com.HrshD1eux.DocLite.repository.SettingsRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

sealed interface WordUiState {
    data object Loading : WordUiState
    data class Success(
        val document: WordDocument,
        val isEditing: Boolean = false,
        val activeElementIndex: Int = 0,
        val currentAlignment: TextAlignment = TextAlignment.LEFT,
        val isBold: Boolean = false,
        val isItalic: Boolean = false,
        val isUnderline: Boolean = false,
        val isHeader: Boolean = false,
        val headerLevel: Int = 0,
        val isBullet: Boolean = false,
        val fontSizeSp: Float = 16f,
        val fontColorHex: String = "#1C1B1F",
        val canUndo: Boolean = false,
        val canRedo: Boolean = false,
        val isModified: Boolean = false,
        val isSaving: Boolean = false,
        val isSelectAllMode: Boolean = false,
        val readerFontScale: Float = 1.0f,
        val needsSaveAsPrompt: Boolean = false,
        val saveStatus: String? = null
    ) : WordUiState
    data class Error(val message: String) : WordUiState
}

class WordViewModel(
    private val documentRepository: DocumentRepository,
    private val fileRepository: FileRepository,
    private val settingsRepository: SettingsRepository? = null
) : ViewModel() {

    private val _uiState = MutableStateFlow<WordUiState>(WordUiState.Loading)
    val uiState: StateFlow<WordUiState> = _uiState.asStateFlow()

    private var undoStack = mutableListOf<List<WordBodyElement>>()
    private var redoStack = mutableListOf<List<WordBodyElement>>()
    private var lastSavedElements: List<WordBodyElement>? = null

    private var undoDebounceJob: Job? = null
    private var pendingUndoSnapshot: List<WordBodyElement>? = null
    private var currentLoadingJob: Job? = null
    private var currentLoadingUri: Uri? = null

    fun loadDocument(uri: Uri) {
        if (currentLoadingUri == uri && _uiState.value is WordUiState.Success) {
            return
        }
        currentLoadingJob?.cancel()
        currentLoadingUri = uri

        currentLoadingJob = viewModelScope.launch {
            _uiState.value = WordUiState.Loading
            val scaleFactor = try {
                withTimeoutOrNull(250L) {
                    settingsRepository?.appSettingsFlow?.first()
                }?.fontSizeMode?.scaleFactor ?: 1.0f
            } catch (e: Exception) { 1.0f }
            val baseFontSizeSp = 16f * scaleFactor

            val result = documentRepository.loadWordDocument(uri)
            result.onSuccess { doc ->
                undoStack.clear()
                redoStack.clear()
                pendingUndoSnapshot = null
                lastSavedElements = doc.bodyElements
                val isNewDoc = doc.paragraphs.size <= 1 && (
                    doc.paragraphs.firstOrNull()?.getPlainText()?.contains("Welcome to your new DocLite document") == true ||
                    doc.paragraphs.firstOrNull()?.getPlainText()?.isBlank() == true
                )
                val firstPara = doc.paragraphs.firstOrNull()
                _uiState.value = WordUiState.Success(
                    document = doc,
                    fontSizeSp = firstPara?.runs?.firstOrNull()?.style?.fontSizeSp ?: baseFontSizeSp,
                    currentAlignment = firstPara?.alignment ?: TextAlignment.LEFT,
                    isBold = firstPara?.runs?.any { it.style.isBold } == true,
                    isItalic = firstPara?.runs?.any { it.style.isItalic } == true,
                    isUnderline = firstPara?.runs?.any { it.style.isUnderline } == true,
                    isHeader = firstPara?.isHeader == true,
                    headerLevel = firstPara?.headerLevel ?: 0,
                    isBullet = firstPara?.bulletPrefix != null,
                    isEditing = isNewDoc,
                    isModified = false
                )
                try {
                    fileRepository.recordRecentFile(
                        DocumentFile(
                            id = uri.toString(),
                            name = doc.title,
                            path = uri.path ?: "",
                            uriString = uri.toString(),
                            sizeBytes = 1024,
                            lastModified = System.currentTimeMillis(),
                            format = DocumentFormat.WORD
                        )
                    )
                } catch (t: Throwable) {
                    // Ignored: recording recent file must not fail document opening
                }
            }.onFailure { err ->
                _uiState.value = WordUiState.Error(err.message ?: "Failed to open Word document")
            }
        }
    }

    fun toggleEditMode() {
        val currentState = _uiState.value as? WordUiState.Success ?: return
        _uiState.value = currentState.copy(
            isEditing = !currentState.isEditing,
            isSelectAllMode = false
        )
    }

    fun toggleSelectAllMode(enabled: Boolean? = null) {
        val currentState = _uiState.value as? WordUiState.Success ?: return
        val next = enabled ?: !currentState.isSelectAllMode
        _uiState.value = currentState.copy(isSelectAllMode = next)
    }

    fun adjustReaderFontScale(delta: Float) {
        val currentState = _uiState.value as? WordUiState.Success ?: return
        val nextScale = (currentState.readerFontScale + delta).coerceIn(0.7f, 2.0f)
        _uiState.value = currentState.copy(readerFontScale = nextScale)
    }

    fun resetReaderFontScale() {
        val currentState = _uiState.value as? WordUiState.Success ?: return
        _uiState.value = currentState.copy(readerFontScale = 1.0f)
    }

    fun getFullDocumentPlainText(): String {
        val currentState = _uiState.value as? WordUiState.Success ?: return ""
        val sb = StringBuilder()
        currentState.document.bodyElements.forEach { elem ->
            when (elem) {
                is WordBodyElement.ParagraphElement -> {
                    val txt = elem.paragraph.getPlainText()
                    if (sb.isNotEmpty()) sb.append("\n")
                    sb.append(txt)
                }
                is WordBodyElement.TableElement -> {
                    if (sb.isNotEmpty()) sb.append("\n")
                    elem.table.rows.forEach { row ->
                        sb.append(row.cells.joinToString("\t") { it.text }).append("\n")
                    }
                }
                is WordBodyElement.PageBreakElement -> {
                    if (sb.isNotEmpty()) sb.append("\n")
                }
                is WordBodyElement.ImageElement -> {
                    elem.caption?.takeIf { it.isNotBlank() }?.let { cap ->
                        if (sb.isNotEmpty()) sb.append("\n")
                        sb.append(cap)
                    }
                }
            }
        }
        return sb.toString().trim()
    }

    fun setActiveElement(index: Int) {
        val currentState = _uiState.value as? WordUiState.Success ?: return
        val elements = currentState.document.bodyElements
        val clampedIndex = index.coerceIn(0, (elements.size - 1).coerceAtLeast(0))
        val elem = elements.getOrNull(clampedIndex)

        if (elem is WordBodyElement.ParagraphElement) {
            val p = elem.paragraph
            val run = p.runs.firstOrNull()
            _uiState.value = currentState.copy(
                activeElementIndex = clampedIndex,
                currentAlignment = p.alignment,
                isBold = p.runs.any { it.style.isBold },
                isItalic = p.runs.any { it.style.isItalic },
                isUnderline = p.runs.any { it.style.isUnderline },
                isHeader = p.isHeader,
                headerLevel = p.headerLevel,
                isBullet = p.bulletPrefix != null,
                fontSizeSp = run?.style?.fontSizeSp ?: 16f,
                fontColorHex = run?.style?.fontColorHex ?: "#1C1B1F"
            )
        } else {
            _uiState.value = currentState.copy(activeElementIndex = clampedIndex)
        }
    }

    fun updateParagraphText(paragraphIndex: Int, text: String) {
        val currentState = _uiState.value as? WordUiState.Success ?: return
        val currentElements = currentState.document.bodyElements

        // Map paragraphIndex to bodyElements index
        var paraCount = 0
        var bodyIndex = -1
        for (i in currentElements.indices) {
            if (currentElements[i] is WordBodyElement.ParagraphElement) {
                if (paraCount == paragraphIndex) {
                    bodyIndex = i
                    break
                }
                paraCount++
            }
        }
        if (bodyIndex == -1) return

        val paraElement = currentElements[bodyIndex] as WordBodyElement.ParagraphElement
        val p = paraElement.paragraph
        val oldText = p.getPlainText()
        if (oldText == text) return

        val runText = if (p.bulletPrefix != null && text.startsWith(p.bulletPrefix)) {
            text.removePrefix(p.bulletPrefix)
        } else {
            text
        }
        val effectiveBullet = if (p.bulletPrefix != null && text.startsWith(p.bulletPrefix)) p.bulletPrefix else null

        if (pendingUndoSnapshot == null) {
            pendingUndoSnapshot = currentElements.toList()
        }
        undoDebounceJob?.cancel()
        undoDebounceJob = viewModelScope.launch {
            delay(800)
            pendingUndoSnapshot?.let { snapshot ->
                commitUndo(snapshot)
                pendingUndoSnapshot = null
            }
        }

        val existingRuns = p.runs
        val updatedRuns = if (existingRuns.size == 1) {
            listOf(existingRuns[0].copy(text = runText, rawXml = null))
        } else if (existingRuns.isEmpty()) {
            listOf(TextRun(text = runText))
        } else {
            // Preserve first run style for edited paragraph
            listOf(TextRun(text = runText, style = existingRuns.first().style))
        }

        val updatedParagraph = p.copy(runs = updatedRuns, bulletPrefix = effectiveBullet, rawXml = null)
        val updatedElements = currentElements.toMutableList()
        updatedElements[bodyIndex] = WordBodyElement.ParagraphElement(updatedParagraph)

        val oldWords = if (oldText.isBlank()) 0 else oldText.trim().split("\\s+".toRegex()).count { it.isNotEmpty() }
        val newWords = if (text.isBlank()) 0 else text.trim().split("\\s+".toRegex()).count { it.isNotEmpty() }
        val wordDelta = newWords - oldWords
        val charDelta = text.length - oldText.length

        val updatedDoc = currentState.document.copy(
            bodyElements = updatedElements,
            wordCount = (currentState.document.wordCount + wordDelta).coerceAtLeast(0),
            characterCount = (currentState.document.characterCount + charDelta).coerceAtLeast(0)
        )

        _uiState.value = currentState.copy(
            document = updatedDoc,
            activeElementIndex = bodyIndex,
            canUndo = undoStack.isNotEmpty() || pendingUndoSnapshot != null,
            canRedo = redoStack.isNotEmpty(),
            isModified = updatedElements != lastSavedElements
        )
    }

    /**
     * Updates a contiguous range of ParagraphElements `[startBodyIndex..endBodyIndex]` from a unified
     * continuous text editor block without isolated paragraph text boxes.
     * Unchanged paragraphs keep their exact `rawXml` and multi-run styling untouched.
     */
    fun updateParagraphBlock(
        startBodyIndex: Int,
        endBodyIndex: Int,
        newBlockText: String,
        cursorLineOffset: Int = 0
    ) {
        val currentState = _uiState.value as? WordUiState.Success ?: return
        val currentElements = currentState.document.bodyElements
        if (startBodyIndex !in currentElements.indices || endBodyIndex !in currentElements.indices || startBodyIndex > endBodyIndex) {
            return
        }

        val oldSlice = (startBodyIndex..endBodyIndex).mapNotNull { idx ->
            (currentElements[idx] as? WordBodyElement.ParagraphElement)?.paragraph
        }
        if (oldSlice.size != (endBodyIndex - startBodyIndex + 1)) return

        val oldLines = oldSlice.map { it.getPlainText() }
        val newLines = newBlockText.split("\n")
        if (oldLines == newLines) return

        if (pendingUndoSnapshot == null) {
            pendingUndoSnapshot = currentElements.toList()
        }
        undoDebounceJob?.cancel()
        undoDebounceJob = viewModelScope.launch {
            delay(800)
            pendingUndoSnapshot?.let { snapshot ->
                commitUndo(snapshot)
                pendingUndoSnapshot = null
            }
        }

        val newParagraphs = mutableListOf<Paragraph>()
        if (newLines.size == oldSlice.size) {
            for (i in newLines.indices) {
                val orig = oldSlice[i]
                val lineTxt = newLines[i]
                if (lineTxt == oldLines[i]) {
                    newParagraphs.add(orig)
                } else {
                    newParagraphs.add(buildUpdatedParagraph(orig, lineTxt))
                }
            }
        } else {
            // Preserve unchanged prefix and suffix paragraphs byte-for-byte
            var prefix = 0
            val minSize = minOf(oldSlice.size, newLines.size)
            while (prefix < minSize && oldLines[prefix] == newLines[prefix]) {
                prefix++
            }
            var suffix = 0
            while (suffix < (minSize - prefix) &&
                oldLines[oldSlice.size - 1 - suffix] == newLines[newLines.size - 1 - suffix]
            ) {
                suffix++
            }

            for (i in 0 until prefix) {
                newParagraphs.add(oldSlice[i])
            }
            val midNewEnd = newLines.size - suffix
            val midOldEnd = oldSlice.size - suffix
            for (i in prefix until midNewEnd) {
                val templateIndex = (prefix + (i - prefix)).coerceAtMost((midOldEnd - 1).coerceAtLeast(0))
                val template = oldSlice.getOrElse(templateIndex) { oldSlice.lastOrNull() ?: Paragraph() }
                val lineTxt = newLines[i]
                if (i < midOldEnd) {
                    newParagraphs.add(buildUpdatedParagraph(template, lineTxt))
                } else {
                    val baseStyle = template.runs.firstOrNull()?.style ?: com.HrshD1eux.DocLite.models.TextStyle()
                    val cleanBodyStyle = if (template.isHeader) baseStyle.copy(isBold = false, fontSizeSp = 16f) else baseStyle
                    val runText = if (template.bulletPrefix != null && lineTxt.startsWith(template.bulletPrefix)) {
                        lineTxt.removePrefix(template.bulletPrefix)
                    } else lineTxt
                    val bullet = if (template.bulletPrefix != null && lineTxt.startsWith(template.bulletPrefix)) template.bulletPrefix else null
                    newParagraphs.add(
                        Paragraph(
                            runs = listOf(TextRun(text = runText, style = cleanBodyStyle)),
                            alignment = template.alignment,
                            bulletPrefix = bullet,
                            spacingBeforeDp = template.spacingBeforeDp,
                            spacingAfterDp = template.spacingAfterDp
                        )
                    )
                }
            }
            for (i in (newLines.size - suffix) until newLines.size) {
                val origIdx = oldSlice.size - (newLines.size - i)
                newParagraphs.add(oldSlice[origIdx])
            }
        }

        val updatedElements = mutableListOf<WordBodyElement>()
        updatedElements.addAll(currentElements.subList(0, startBodyIndex))
        updatedElements.addAll(newParagraphs.map { WordBodyElement.ParagraphElement(it) })
        if (endBodyIndex + 1 < currentElements.size) {
            updatedElements.addAll(currentElements.subList(endBodyIndex + 1, currentElements.size))
        }

        val (totalWords, totalChars) = recalculateCounts(updatedElements)
        val activeIdx = (startBodyIndex + cursorLineOffset.coerceIn(0, (newParagraphs.size - 1).coerceAtLeast(0)))
            .coerceIn(0, (updatedElements.size - 1).coerceAtLeast(0))

        _uiState.value = currentState.copy(
            document = currentState.document.copy(
                bodyElements = updatedElements,
                wordCount = totalWords,
                characterCount = totalChars
            ),
            activeElementIndex = activeIdx,
            canUndo = undoStack.isNotEmpty() || pendingUndoSnapshot != null,
            canRedo = redoStack.isNotEmpty(),
            isModified = updatedElements != lastSavedElements
        )
    }

    private fun buildUpdatedParagraph(orig: Paragraph, lineText: String): Paragraph {
        val hadBullet = orig.bulletPrefix != null
        val keepsBullet = hadBullet && lineText.startsWith(orig.bulletPrefix!!)
        val runText = if (keepsBullet) lineText.removePrefix(orig.bulletPrefix!!) else lineText
        val existingRuns = orig.runs
        val updatedRuns = if (existingRuns.size == 1) {
            listOf(existingRuns[0].copy(text = runText, rawXml = null))
        } else if (existingRuns.isEmpty()) {
            listOf(TextRun(text = runText))
        } else {
            listOf(TextRun(text = runText, style = existingRuns.first().style))
        }
        return orig.copy(
            runs = updatedRuns,
            bulletPrefix = if (keepsBullet) orig.bulletPrefix else null,
            rawXml = null
        )
    }

    private fun recalculateCounts(elements: List<WordBodyElement>): Pair<Int, Int> {
        var words = 0
        var chars = 0
        elements.forEach { elem ->
            if (elem is WordBodyElement.ParagraphElement) {
                val txt = elem.paragraph.getPlainText()
                chars += txt.length
                if (txt.isNotBlank()) {
                    words += txt.trim().split("\\s+".toRegex()).count { it.isNotEmpty() }
                }
            }
        }
        return words to chars
    }

    fun addParagraph() {
        val currentState = _uiState.value as? WordUiState.Success ?: return
        commitUndoImmediate(currentState.document.bodyElements)

        val newElement = WordBodyElement.ParagraphElement(Paragraph(runs = listOf(TextRun(""))))
        val updatedElements = currentState.document.bodyElements + newElement
        _uiState.value = currentState.copy(
            document = currentState.document.copy(bodyElements = updatedElements),
            activeElementIndex = updatedElements.lastIndex,
            canUndo = undoStack.isNotEmpty(),
            isModified = updatedElements != lastSavedElements
        )
    }

    fun insertParagraphAt(paragraphIndex: Int) {
        val currentState = _uiState.value as? WordUiState.Success ?: return
        commitUndoImmediate(currentState.document.bodyElements)

        val currentElements = currentState.document.bodyElements.toMutableList()
        var paraCount = 0
        var insertAfterIndex = currentElements.size
        for (i in currentElements.indices) {
            if (currentElements[i] is WordBodyElement.ParagraphElement) {
                if (paraCount == paragraphIndex) {
                    insertAfterIndex = i
                    break
                }
                paraCount++
            }
        }

        val newElement = WordBodyElement.ParagraphElement(Paragraph(runs = listOf(TextRun(""))))
        currentElements.add(insertAfterIndex, newElement)

        _uiState.value = currentState.copy(
            document = currentState.document.copy(bodyElements = currentElements),
            activeElementIndex = insertAfterIndex,
            canUndo = undoStack.isNotEmpty(),
            isModified = currentElements != lastSavedElements
        )
    }

    fun deleteParagraph(paragraphIndex: Int) {
        val currentState = _uiState.value as? WordUiState.Success ?: return
        if (currentState.document.paragraphs.size <= 1) return

        commitUndoImmediate(currentState.document.bodyElements)
        val currentElements = currentState.document.bodyElements.toMutableList()

        var paraCount = 0
        var removeIndex = -1
        for (i in currentElements.indices) {
            if (currentElements[i] is WordBodyElement.ParagraphElement) {
                if (paraCount == paragraphIndex) {
                    removeIndex = i
                    break
                }
                paraCount++
            }
        }
        if (removeIndex == -1) return

        val removedParagraph = (currentElements[removeIndex] as WordBodyElement.ParagraphElement).paragraph
        val removedText = removedParagraph.getPlainText()
        val removedWords = if (removedText.isBlank()) 0 else removedText.trim().split("\\s+".toRegex()).count { it.isNotEmpty() }
        val removedChars = removedText.length

        currentElements.removeAt(removeIndex)
        val nextActive = removeIndex.coerceAtMost(currentElements.lastIndex)

        _uiState.value = currentState.copy(
            document = currentState.document.copy(
                bodyElements = currentElements,
                wordCount = (currentState.document.wordCount - removedWords).coerceAtLeast(0),
                characterCount = (currentState.document.characterCount - removedChars).coerceAtLeast(0)
            ),
            activeElementIndex = nextActive,
            canUndo = undoStack.isNotEmpty(),
            isModified = currentElements != lastSavedElements
        )
    }

    fun duplicateParagraph(index: Int = -1) {
        val currentState = _uiState.value as? WordUiState.Success ?: return
        val targetIndex = if (index >= 0) index else currentState.activeElementIndex
        val elem = currentState.document.bodyElements.getOrNull(targetIndex) ?: return

        commitUndoImmediate(currentState.document.bodyElements)
        val currentElements = currentState.document.bodyElements.toMutableList()

        val duplicated = when (elem) {
            is WordBodyElement.ParagraphElement -> {
                val p = elem.paragraph
                WordBodyElement.ParagraphElement(
                    p.copy(id = java.util.UUID.randomUUID().toString(), rawXml = null)
                )
            }
            is WordBodyElement.TableElement -> {
                WordBodyElement.TableElement(
                    elem.table.copy(id = java.util.UUID.randomUUID().toString(), rawXml = null)
                )
            }
            is WordBodyElement.ImageElement -> {
                elem.copy(id = java.util.UUID.randomUUID().toString())
            }
            is WordBodyElement.PageBreakElement -> {
                elem.copy(id = java.util.UUID.randomUUID().toString())
            }
        }

        currentElements.add(targetIndex + 1, duplicated)
        _uiState.value = currentState.copy(
            document = currentState.document.copy(bodyElements = currentElements),
            activeElementIndex = targetIndex + 1,
            canUndo = undoStack.isNotEmpty(),
            isModified = currentElements != lastSavedElements
        )
    }

    fun insertPageBreak(afterIndex: Int = -1) {
        val currentState = _uiState.value as? WordUiState.Success ?: return
        val targetIdx = if (afterIndex >= 0) afterIndex else currentState.activeElementIndex
        commitUndoImmediate(currentState.document.bodyElements)

        val currentElements = currentState.document.bodyElements.toMutableList()
        val insertAt = (targetIdx + 1).coerceIn(0, currentElements.size)
        currentElements.add(insertAt, WordBodyElement.PageBreakElement())

        _uiState.value = currentState.copy(
            document = currentState.document.copy(bodyElements = currentElements),
            activeElementIndex = insertAt,
            canUndo = undoStack.isNotEmpty(),
            isModified = currentElements != lastSavedElements
        )
    }

    fun deletePageBreak(elementIndex: Int) {
        val currentState = _uiState.value as? WordUiState.Success ?: return
        if (elementIndex !in currentState.document.bodyElements.indices) return
        commitUndoImmediate(currentState.document.bodyElements)

        val currentElements = currentState.document.bodyElements.toMutableList()
        currentElements.removeAt(elementIndex)
        _uiState.value = currentState.copy(
            document = currentState.document.copy(bodyElements = currentElements),
            activeElementIndex = (elementIndex - 1).coerceAtLeast(0),
            canUndo = undoStack.isNotEmpty(),
            isModified = currentElements != lastSavedElements
        )
    }

    fun toggleBold() {
        val currentState = _uiState.value as? WordUiState.Success ?: return
        val newBold = !currentState.isBold
        applyFormattingToTargetParagraphs { p ->
            val updatedRuns = p.runs.map { run ->
                run.copy(style = run.style.copy(isBold = newBold), rawXml = null)
            }
            p.copy(runs = updatedRuns)
        }
        _uiState.update { state ->
            (state as? WordUiState.Success)?.copy(isBold = newBold) ?: state
        }
    }

    fun toggleItalic() {
        val currentState = _uiState.value as? WordUiState.Success ?: return
        val newItalic = !currentState.isItalic
        applyFormattingToTargetParagraphs { p ->
            val updatedRuns = p.runs.map { run ->
                run.copy(style = run.style.copy(isItalic = newItalic), rawXml = null)
            }
            p.copy(runs = updatedRuns)
        }
        _uiState.update { state ->
            (state as? WordUiState.Success)?.copy(isItalic = newItalic) ?: state
        }
    }

    fun toggleUnderline() {
        val currentState = _uiState.value as? WordUiState.Success ?: return
        val newUnderline = !currentState.isUnderline
        applyFormattingToTargetParagraphs { p ->
            val updatedRuns = p.runs.map { run ->
                run.copy(style = run.style.copy(isUnderline = newUnderline), rawXml = null)
            }
            p.copy(runs = updatedRuns)
        }
        _uiState.update { state ->
            (state as? WordUiState.Success)?.copy(isUnderline = newUnderline) ?: state
        }
    }

    fun setAlignment(alignment: TextAlignment) {
        val currentState = _uiState.value as? WordUiState.Success ?: return
        applyFormattingToTargetParagraphs { p ->
            p.copy(alignment = alignment)
        }
        _uiState.update { state ->
            (state as? WordUiState.Success)?.copy(currentAlignment = alignment) ?: state
        }
    }

    fun toggleHeading(level: Int = 1) {
        val currentState = _uiState.value as? WordUiState.Success ?: return
        val isCurrentlyThisHeading = currentState.isHeader && currentState.headerLevel == level
        val newHeader = !isCurrentlyThisHeading
        val newLevel = if (newHeader) level else 0
        val targetSizeSp = if (newHeader) {
            when (newLevel) {
                1 -> 24f
                2 -> 20f
                else -> 18f
            }
        } else 16f

        applyFormattingToTargetParagraphs { p ->
            val updatedRuns = p.runs.map { run ->
                run.copy(style = run.style.copy(fontSizeSp = targetSizeSp, isBold = newHeader || run.style.isBold), rawXml = null)
            }
            p.copy(
                runs = updatedRuns,
                isHeader = newHeader,
                headerLevel = newLevel
            )
        }
        _uiState.update { state ->
            (state as? WordUiState.Success)?.copy(
                isHeader = newHeader,
                headerLevel = newLevel,
                fontSizeSp = targetSizeSp
            ) ?: state
        }
    }

    fun toggleBullet() {
        val currentState = _uiState.value as? WordUiState.Success ?: return
        val newBullet = !currentState.isBullet
        applyFormattingToTargetParagraphs { p ->
            p.copy(bulletPrefix = if (newBullet) "• " else null)
        }
        _uiState.update { state ->
            (state as? WordUiState.Success)?.copy(isBullet = newBullet) ?: state
        }
    }

    fun setFontSize(sp: Float) {
        val clampedSp = sp.coerceIn(8f, 72f)
        applyFormattingToTargetParagraphs { p ->
            val updatedRuns = p.runs.map { run ->
                run.copy(style = run.style.copy(fontSizeSp = clampedSp), rawXml = null)
            }
            p.copy(runs = updatedRuns)
        }
        _uiState.update { state ->
            (state as? WordUiState.Success)?.copy(fontSizeSp = clampedSp) ?: state
        }
    }

    fun adjustFontSize(deltaSp: Float) {
        val currentState = _uiState.value as? WordUiState.Success ?: return
        if (currentState.isSelectAllMode) {
            applyFormattingToTargetParagraphs { p ->
                val updatedRuns = p.runs.map { run ->
                    val currentRunSize = run.style.fontSizeSp.takeIf { it > 0f } ?: 16f
                    val nextRunSize = (currentRunSize + deltaSp).coerceIn(8f, 72f)
                    run.copy(style = run.style.copy(fontSizeSp = nextRunSize), rawXml = null)
                }
                p.copy(runs = updatedRuns)
            }
            val nextBadgeSize = (currentState.fontSizeSp + deltaSp).coerceIn(8f, 72f)
            _uiState.update { state ->
                (state as? WordUiState.Success)?.copy(fontSizeSp = nextBadgeSize) ?: state
            }
        } else {
            val activeElem = currentState.document.bodyElements.getOrNull(currentState.activeElementIndex)
            val baseSize = (activeElem as? WordBodyElement.ParagraphElement)
                ?.paragraph?.runs?.firstOrNull()?.style?.fontSizeSp
                ?: currentState.fontSizeSp
            setFontSize(baseSize + deltaSp)
        }
    }

    fun insertTable(rows: Int = 3, cols: Int = 3, afterIndex: Int = -1) {
        val currentState = _uiState.value as? WordUiState.Success ?: return
        commitUndoImmediate(currentState.document.bodyElements)

        val targetIndex = if (afterIndex >= 0) afterIndex else currentState.activeElementIndex
        val currentElements = currentState.document.bodyElements.toMutableList()

        val tableRows = (0 until rows).map { rIdx ->
            val cells = (0 until cols).map { cIdx ->
                WordTableCell(
                    text = if (rIdx == 0) "Header ${cIdx + 1}" else "Cell ${rIdx},${cIdx + 1}",
                    isHeader = rIdx == 0
                )
            }
            WordTableRow(cells = cells)
        }
        val newTableElem = WordBodyElement.TableElement(WordTable(rows = tableRows))
        val insertPos = (targetIndex + 1).coerceIn(0, currentElements.size)
        currentElements.add(insertPos, newTableElem)

        _uiState.value = currentState.copy(
            document = currentState.document.copy(bodyElements = currentElements),
            activeElementIndex = insertPos,
            canUndo = undoStack.isNotEmpty(),
            isModified = currentElements != lastSavedElements
        )
    }

    fun updateTableCell(elementIndex: Int, rowIndex: Int, colIndex: Int, text: String) {
        val currentState = _uiState.value as? WordUiState.Success ?: return
        val elem = currentState.document.bodyElements.getOrNull(elementIndex) as? WordBodyElement.TableElement ?: return
        val table = elem.table

        if (rowIndex !in table.rows.indices) return
        val row = table.rows[rowIndex]
        if (colIndex !in row.cells.indices) return

        commitUndoImmediate(currentState.document.bodyElements)
        val updatedCells = row.cells.toMutableList()
        updatedCells[colIndex] = updatedCells[colIndex].copy(text = text)

        val updatedRows = table.rows.toMutableList()
        updatedRows[rowIndex] = row.copy(cells = updatedCells)

        val updatedElements = currentState.document.bodyElements.toMutableList()
        updatedElements[elementIndex] = WordBodyElement.TableElement(table.copy(rows = updatedRows, rawXml = null))

        _uiState.value = currentState.copy(
            document = currentState.document.copy(bodyElements = updatedElements),
            canUndo = undoStack.isNotEmpty(),
            isModified = updatedElements != lastSavedElements
        )
    }

    fun addTableRow(elementIndex: Int) {
        val currentState = _uiState.value as? WordUiState.Success ?: return
        val elem = currentState.document.bodyElements.getOrNull(elementIndex) as? WordBodyElement.TableElement ?: return
        val table = elem.table
        val colCount = table.rows.firstOrNull()?.cells?.size ?: 2

        commitUndoImmediate(currentState.document.bodyElements)
        val newRow = WordTableRow(cells = (0 until colCount).map { WordTableCell(text = "") })
        val updatedRows = table.rows + newRow

        val updatedElements = currentState.document.bodyElements.toMutableList()
        updatedElements[elementIndex] = WordBodyElement.TableElement(table.copy(rows = updatedRows, rawXml = null))

        _uiState.value = currentState.copy(
            document = currentState.document.copy(bodyElements = updatedElements),
            canUndo = undoStack.isNotEmpty(),
            isModified = updatedElements != lastSavedElements
        )
    }

    fun deleteTableRow(elementIndex: Int, rowIndex: Int) {
        val currentState = _uiState.value as? WordUiState.Success ?: return
        val elem = currentState.document.bodyElements.getOrNull(elementIndex) as? WordBodyElement.TableElement ?: return
        val table = elem.table
        if (table.rows.size <= 1 || rowIndex !in table.rows.indices) return

        commitUndoImmediate(currentState.document.bodyElements)
        val updatedRows = table.rows.toMutableList().apply { removeAt(rowIndex) }

        val updatedElements = currentState.document.bodyElements.toMutableList()
        updatedElements[elementIndex] = WordBodyElement.TableElement(table.copy(rows = updatedRows, rawXml = null))

        _uiState.value = currentState.copy(
            document = currentState.document.copy(bodyElements = updatedElements),
            canUndo = undoStack.isNotEmpty(),
            isModified = updatedElements != lastSavedElements
        )
    }

    private fun applyFormattingToTargetParagraphs(transform: (Paragraph) -> Paragraph) {
        val currentState = _uiState.value as? WordUiState.Success ?: return
        val elements = currentState.document.bodyElements

        if (currentState.isSelectAllMode) {
            val hasParagraphs = elements.any { it is WordBodyElement.ParagraphElement }
            if (!hasParagraphs) return
            commitUndoImmediate(elements)
            val updatedElements = elements.map { elem ->
                if (elem is WordBodyElement.ParagraphElement) {
                    WordBodyElement.ParagraphElement(transform(elem.paragraph).copy(rawXml = null))
                } else elem
            }
            _uiState.value = currentState.copy(
                document = currentState.document.copy(bodyElements = updatedElements),
                canUndo = undoStack.isNotEmpty(),
                isModified = updatedElements != lastSavedElements
            )
        } else {
            val activeIdx = currentState.activeElementIndex
            val elem = elements.getOrNull(activeIdx) as? WordBodyElement.ParagraphElement ?: return
            commitUndoImmediate(elements)

            val updatedParagraph = transform(elem.paragraph).copy(rawXml = null)
            val updatedElements = elements.toMutableList()
            updatedElements[activeIdx] = WordBodyElement.ParagraphElement(updatedParagraph)

            _uiState.value = currentState.copy(
                document = currentState.document.copy(bodyElements = updatedElements),
                canUndo = undoStack.isNotEmpty(),
                isModified = updatedElements != lastSavedElements
            )
        }
    }

    fun undo() {
        val currentState = _uiState.value as? WordUiState.Success ?: return
        flushPendingUndo(currentState.document.bodyElements)

        if (undoStack.isNotEmpty()) {
            val previous = undoStack.removeAt(undoStack.lastIndex)
            redoStack.add(currentState.document.bodyElements)

            val nextActive = currentState.activeElementIndex.coerceIn(0, (previous.size - 1).coerceAtLeast(0))
            _uiState.value = currentState.copy(
                document = currentState.document.copy(bodyElements = previous),
                activeElementIndex = nextActive,
                canUndo = undoStack.isNotEmpty(),
                canRedo = true,
                isModified = previous != lastSavedElements
            )
            setActiveElement(nextActive)
        }
    }

    fun redo() {
        val currentState = _uiState.value as? WordUiState.Success ?: return
        if (redoStack.isNotEmpty()) {
            val next = redoStack.removeAt(redoStack.lastIndex)
            undoStack.add(currentState.document.bodyElements)

            val nextActive = currentState.activeElementIndex.coerceIn(0, (next.size - 1).coerceAtLeast(0))
            _uiState.value = currentState.copy(
                document = currentState.document.copy(bodyElements = next),
                activeElementIndex = nextActive,
                canUndo = true,
                canRedo = redoStack.isNotEmpty(),
                isModified = next != lastSavedElements
            )
            setActiveElement(nextActive)
        }
    }

    private fun commitUndoImmediate(elements: List<WordBodyElement>) {
        flushPendingUndo(elements)
        commitUndo(elements)
    }

    private fun flushPendingUndo(currentElements: List<WordBodyElement>) {
        undoDebounceJob?.cancel()
        undoDebounceJob = null
        pendingUndoSnapshot?.let { snapshot ->
            if (snapshot !== currentElements) {
                commitUndo(snapshot)
            }
            pendingUndoSnapshot = null
        }
    }

    private fun commitUndo(elements: List<WordBodyElement>) {
        if (undoStack.size >= 50) {
            undoStack.removeAt(0)
        }
        undoStack.add(elements.toList())
        redoStack.clear()
    }

    fun consumeSaveStatus() {
        _uiState.update { state ->
            (state as? WordUiState.Success)?.copy(saveStatus = null) ?: state
        }
    }

    fun consumeSaveAsPrompt() {
        _uiState.update { state ->
            (state as? WordUiState.Success)?.copy(needsSaveAsPrompt = false) ?: state
        }
    }

    fun setSaveStatusMessage(message: String) {
        _uiState.update { state ->
            (state as? WordUiState.Success)?.copy(saveStatus = message) ?: state
        }
    }

    fun saveDocument(onComplete: ((Boolean) -> Unit)? = null) {
        val currentState = _uiState.value as? WordUiState.Success ?: run {
            onComplete?.invoke(false)
            return
        }
        flushPendingUndo(currentState.document.bodyElements)
        val latestState = _uiState.value as? WordUiState.Success ?: return
        val uriStr = latestState.document.fileUri

        // Files opened from external read-only apps (e.g. WhatsApp) live in temp cacheDir,
        // and legacy binary .doc files cannot be overwritten in-place as OOXML .docx.
        val isExternalCache = uriStr.contains("/opened_external_files/")
        val isLegacyDoc = latestState.document.title.endsWith(".doc", ignoreCase = true) ||
            uriStr.endsWith(".doc", ignoreCase = true)
        if (isExternalCache || isLegacyDoc) {
            _uiState.update { state ->
                (state as? WordUiState.Success)?.copy(
                    needsSaveAsPrompt = true,
                    saveStatus = "Choose where to save a .docx copy"
                ) ?: state
            }
            onComplete?.invoke(false)
            return
        }

        _uiState.update { state ->
            (state as? WordUiState.Success)?.copy(isSaving = true) ?: state
        }
        viewModelScope.launch {
            val result = documentRepository.saveWordDocument(
                Uri.parse(uriStr),
                latestState.document
            )
            if (result.isSuccess) {
                lastSavedElements = latestState.document.bodyElements
                _uiState.update { state ->
                    (state as? WordUiState.Success)?.copy(
                        isSaving = false,
                        isModified = false,
                        canUndo = undoStack.isNotEmpty(),
                        saveStatus = "Document Saved!"
                    ) ?: state
                }
                onComplete?.invoke(true)
            } else {
                _uiState.update { state ->
                    (state as? WordUiState.Success)?.copy(
                        isSaving = false,
                        needsSaveAsPrompt = true,
                        saveStatus = "Direct write blocked — choose destination to Save As"
                    ) ?: state
                }
                onComplete?.invoke(false)
            }
        }
    }

    fun saveDocumentAs(
        targetUri: Uri,
        newTitle: String? = null,
        onComplete: ((Boolean) -> Unit)? = null
    ) {
        val currentState = _uiState.value as? WordUiState.Success ?: run {
            onComplete?.invoke(false)
            return
        }
        flushPendingUndo(currentState.document.bodyElements)
        val latestState = _uiState.value as? WordUiState.Success ?: return

        _uiState.update { state ->
            (state as? WordUiState.Success)?.copy(isSaving = true, needsSaveAsPrompt = false) ?: state
        }
        viewModelScope.launch {
            val result = documentRepository.saveWordDocument(targetUri, latestState.document)
            if (result.isSuccess) {
                val baseTitle = (newTitle ?: latestState.document.title)
                    .replace(Regex("\\.doc$", RegexOption.IGNORE_CASE), ".docx")
                val finalTitle = if (baseTitle.endsWith(".docx", ignoreCase = true)) baseTitle else "$baseTitle.docx"
                val newUriStr = targetUri.toString()
                currentLoadingUri = targetUri
                lastSavedElements = latestState.document.bodyElements

                _uiState.update { state ->
                    (state as? WordUiState.Success)?.copy(
                        document = state.document.copy(title = finalTitle, fileUri = newUriStr),
                        isSaving = false,
                        isModified = false,
                        canUndo = undoStack.isNotEmpty(),
                        needsSaveAsPrompt = false,
                        saveStatus = "Saved as $finalTitle"
                    ) ?: state
                }
                try {
                    fileRepository.recordRecentFile(
                        DocumentFile(
                            id = newUriStr,
                            name = finalTitle,
                            path = targetUri.path ?: "",
                            uriString = newUriStr,
                            sizeBytes = 2048,
                            lastModified = System.currentTimeMillis(),
                            format = DocumentFormat.WORD
                        )
                    )
                } catch (_: Throwable) {}
                onComplete?.invoke(true)
            } else {
                _uiState.update { state ->
                    (state as? WordUiState.Success)?.copy(
                        isSaving = false,
                        saveStatus = "Failed to Save: ${result.exceptionOrNull()?.message ?: "Unknown error"}"
                    ) ?: state
                }
                onComplete?.invoke(false)
            }
        }
    }

    fun renameDocument(newName: String) {
        val currentState = _uiState.value as? WordUiState.Success ?: return
        viewModelScope.launch {
            val formattedName = if (newName.endsWith(".docx", ignoreCase = true)) newName else "$newName.docx"
            val uri = Uri.parse(currentState.document.fileUri)

            val isLocalFile = uri.scheme == "file"
            if (isLocalFile) {
                val targetFile = DocumentFile(
                    id = currentState.document.fileUri,
                    name = currentState.document.title,
                    path = uri.path ?: "",
                    uriString = currentState.document.fileUri,
                    sizeBytes = 0,
                    lastModified = System.currentTimeMillis(),
                    format = DocumentFormat.WORD
                )
                val success = fileRepository.renameFile(targetFile, formattedName)
                if (success) {
                    val oldFile = java.io.File(uri.path!!)
                    val newFile = java.io.File(oldFile.parentFile, formattedName)
                    val newUri = Uri.fromFile(newFile).toString()
                    _uiState.update { state ->
                        (state as? WordUiState.Success)?.copy(
                            document = currentState.document.copy(title = formattedName, fileUri = newUri),
                            saveStatus = "Renamed to $formattedName"
                        ) ?: state
                    }
                } else {
                    _uiState.update { state ->
                        (state as? WordUiState.Success)?.copy(saveStatus = "Failed to rename document") ?: state
                    }
                }
            } else {
                _uiState.update { state ->
                    (state as? WordUiState.Success)?.copy(
                        document = currentState.document.copy(title = formattedName),
                        saveStatus = "Renamed to $formattedName"
                    ) ?: state
                }
            }
        }
    }
}
