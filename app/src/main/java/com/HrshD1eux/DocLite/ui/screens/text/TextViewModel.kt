package com.HrshD1eux.DocLite.ui.screens.text

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import com.HrshD1eux.DocLite.core.utils.UriResolver
import androidx.lifecycle.viewModelScope
import com.HrshD1eux.DocLite.models.DocumentFile
import com.HrshD1eux.DocLite.models.DocumentFormat
import com.HrshD1eux.DocLite.repository.FileRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

sealed interface TextUiState {
    data object Loading : TextUiState
    data class Success(
        val fileUri: Uri,
        val fileName: String,
        val text: String,
        val isModified: Boolean = false,
        val wordCount: Int = 0,
        val charCount: Int = 0,
        val canUndo: Boolean = false,
        val canRedo: Boolean = false,
        val statusMessage: String? = null,
        val needsSaveAsPrompt: Boolean = false
    ) : TextUiState
    data class Error(val message: String) : TextUiState
}

class TextViewModel(
    private val context: Context,
    private val fileRepository: FileRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow<TextUiState>(TextUiState.Loading)
    val uiState: StateFlow<TextUiState> = _uiState.asStateFlow()

    private var originalText: String = ""
    private val undoStack = mutableListOf<String>()
    private val redoStack = mutableListOf<String>()

    fun loadTextFile(uri: Uri) {
        viewModelScope.launch {
            _uiState.value = TextUiState.Loading
            try {
                val content = withContext(Dispatchers.IO) {
                    (UriResolver.openInputStream(context, uri) ?: throw java.io.FileNotFoundException("Could not open text file"))
                        .bufferedReader(Charsets.UTF_8).use {
                            it.readText()
                        }
                }
                originalText = content
                undoStack.clear()
                redoStack.clear()

                val fileName = getFileName(uri)
                val words = calculateWords(content)
                val chars = content.length

                _uiState.value = TextUiState.Success(
                    fileUri = uri,
                    fileName = fileName,
                    text = content,
                    isModified = false,
                    wordCount = words,
                    charCount = chars,
                    canUndo = false,
                    canRedo = false
                )

                // Record in recent files
                fileRepository.recordRecentFile(
                    DocumentFile(
                        id = uri.toString(),
                        name = fileName,
                        path = uri.path ?: "",
                        uriString = uri.toString(),
                        sizeBytes = content.toByteArray(Charsets.UTF_8).size.toLong(),
                        lastModified = System.currentTimeMillis(),
                        format = DocumentFormat.TXT
                    )
                )
            } catch (e: Exception) {
                _uiState.value = TextUiState.Error("Failed to load text file: ${e.localizedMessage ?: "Unknown error"}")
            }
        }
    }

    fun updateText(newText: String) {
        val currentState = _uiState.value as? TextUiState.Success ?: return
        if (currentState.text == newText) return

        if (undoStack.isEmpty() || undoStack.last() != currentState.text) {
            undoStack.add(currentState.text)
            if (undoStack.size > 50) undoStack.removeAt(0)
        }
        redoStack.clear()

        _uiState.value = currentState.copy(
            text = newText,
            isModified = newText != originalText,
            wordCount = calculateWords(newText),
            charCount = newText.length,
            canUndo = undoStack.isNotEmpty(),
            canRedo = false
        )
    }

    fun undo() {
        val currentState = _uiState.value as? TextUiState.Success ?: return
        if (undoStack.isNotEmpty()) {
            val prev = undoStack.removeAt(undoStack.lastIndex)
            redoStack.add(currentState.text)

            _uiState.value = currentState.copy(
                text = prev,
                isModified = prev != originalText,
                wordCount = calculateWords(prev),
                charCount = prev.length,
                canUndo = undoStack.isNotEmpty(),
                canRedo = true
            )
        }
    }

    fun redo() {
        val currentState = _uiState.value as? TextUiState.Success ?: return
        if (redoStack.isNotEmpty()) {
            val next = redoStack.removeAt(redoStack.lastIndex)
            undoStack.add(currentState.text)

            _uiState.value = currentState.copy(
                text = next,
                isModified = next != originalText,
                wordCount = calculateWords(next),
                charCount = next.length,
                canUndo = true,
                canRedo = redoStack.isNotEmpty()
            )
        }
    }

    fun consumeStatusMessage() {
        val currentState = _uiState.value as? TextUiState.Success ?: return
        _uiState.value = currentState.copy(statusMessage = null)
    }

    fun consumeSaveAsPrompt() {
        val currentState = _uiState.value as? TextUiState.Success ?: return
        _uiState.value = currentState.copy(needsSaveAsPrompt = false)
    }

    fun saveText(onComplete: ((Boolean) -> Unit)? = null) {
        val currentState = _uiState.value as? TextUiState.Success ?: run {
            onComplete?.invoke(false)
            return
        }
        if (currentState.fileUri.toString().contains("/opened_external_files/")) {
            _uiState.value = currentState.copy(
                needsSaveAsPrompt = true,
                statusMessage = "Choose where to save a copy"
            )
            onComplete?.invoke(false)
            return
        }
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val uri = currentState.fileUri
                    val out = UriResolver.openOutputStream(context, uri)
                        ?: throw java.io.IOException("Cannot open output stream for $uri")
                    out.bufferedWriter(Charsets.UTF_8).use { writer ->
                        writer.write(currentState.text)
                    }
                }
                originalText = currentState.text
                val latest = _uiState.value as? TextUiState.Success ?: currentState
                _uiState.value = latest.copy(
                    isModified = false,
                    statusMessage = "File saved successfully"
                )
                onComplete?.invoke(true)
            } catch (e: Exception) {
                val latest = _uiState.value as? TextUiState.Success ?: currentState
                _uiState.value = latest.copy(
                    needsSaveAsPrompt = true,
                    statusMessage = "Choose destination to Save As: ${e.localizedMessage ?: "Permission denied"}"
                )
                onComplete?.invoke(false)
            }
        }
    }

    fun saveTextAs(targetUri: Uri, onComplete: ((Boolean) -> Unit)? = null) {
        val currentState = _uiState.value as? TextUiState.Success ?: run {
            onComplete?.invoke(false)
            return
        }
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val out = UriResolver.openOutputStream(context, targetUri)
                        ?: throw java.io.IOException("Cannot open destination stream")
                    out.bufferedWriter(Charsets.UTF_8).use { writer ->
                        writer.write(currentState.text)
                    }
                }
                originalText = currentState.text
                val finalName = UriResolver.getDisplayName(context, targetUri, currentState.fileName)
                val latest = _uiState.value as? TextUiState.Success ?: currentState
                _uiState.value = latest.copy(
                    fileUri = targetUri,
                    fileName = finalName,
                    isModified = false,
                    needsSaveAsPrompt = false,
                    statusMessage = "Saved as $finalName"
                )
                onComplete?.invoke(true)
            } catch (e: Exception) {
                val latest = _uiState.value as? TextUiState.Success ?: currentState
                _uiState.value = latest.copy(
                    needsSaveAsPrompt = false,
                    statusMessage = "Error saving file: ${e.localizedMessage}"
                )
                onComplete?.invoke(false)
            }
        }
    }

    fun renameDocument(newName: String) {
        val currentState = _uiState.value as? TextUiState.Success ?: return
        viewModelScope.launch {
            val formattedName = if (newName.endsWith(".txt", ignoreCase = true)) newName else "$newName.txt"
            val targetFile = DocumentFile(
                id = currentState.fileUri.toString(),
                name = currentState.fileName,
                path = currentState.fileUri.path ?: "",
                uriString = currentState.fileUri.toString(),
                sizeBytes = 0,
                lastModified = System.currentTimeMillis(),
                format = DocumentFormat.TXT
            )
            val success = fileRepository.renameFile(targetFile, formattedName)
            if (success) {
                val newFile = File(File(currentState.fileUri.path ?: "").parentFile, formattedName)
                val newUri = Uri.fromFile(newFile)
                _uiState.value = currentState.copy(
                    fileUri = newUri,
                    fileName = formattedName,
                    statusMessage = "Renamed to $formattedName"
                )
            } else {
                _uiState.value = currentState.copy(statusMessage = "Failed to rename file")
            }
        }
    }

    private fun calculateWords(text: String): Int {
        if (text.isBlank()) return 0
        return text.split("\\s+".toRegex()).count { it.isNotBlank() }
    }

    private fun getFileName(uri: Uri): String {
        return UriResolver.getDisplayName(context, uri, "document.txt")
    }
}
