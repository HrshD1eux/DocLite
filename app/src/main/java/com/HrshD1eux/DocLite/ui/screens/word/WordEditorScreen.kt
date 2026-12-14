package com.HrshD1eux.DocLite.ui.screens.word

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import java.io.File
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontFamily
import androidx.core.content.FileProvider
import androidx.core.graphics.ColorUtils
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.text.TextLayoutResult
import kotlin.math.abs

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.FormatAlignLeft
import androidx.compose.material.icons.automirrored.filled.FormatAlignRight
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FitScreen
import androidx.compose.material.icons.filled.FormatAlignCenter
import androidx.compose.material.icons.filled.FormatAlignJustify
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.FormatItalic
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.FormatUnderlined
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.SaveAs
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ParagraphStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.HrshD1eux.DocLite.core.utils.DocumentPrintHelper
import com.HrshD1eux.DocLite.models.Paragraph
import com.HrshD1eux.DocLite.models.TextAlignment
import com.HrshD1eux.DocLite.models.WordBodyElement
import com.HrshD1eux.DocLite.models.WordTable
import com.HrshD1eux.DocLite.office.word.WordPdfExporter
import kotlinx.coroutines.launch

private data class TableCellEditTarget(
    val elementIndex: Int,
    val rowIndex: Int,
    val colIndex: Int,
    val initialText: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WordEditorScreen(
    viewModel: WordViewModel,
    fileUri: Uri,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val clipboardManager = LocalClipboardManager.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var showRenameDialog by remember { mutableStateOf(false) }
    var showUnsavedDialog by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showSelectAllDialog by remember { mutableStateOf(false) }
    var fullDocSelectText by remember { mutableStateOf("") }
    var renameInput by remember { mutableStateOf("") }
    var editingCell by remember { mutableStateOf<TableCellEditTarget?>(null) }
    var cellEditText by remember { mutableStateOf("") }
    var a4PrintMode by rememberSaveable { mutableStateOf(true) }
    var zoomScale by rememberSaveable { mutableFloatStateOf(1f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }
    var isExportingPdf by remember { mutableStateOf(false) }
    val fitToScreen = !a4PrintMode

    val successState = state as? WordUiState.Success

    val saveAsDocxLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.wordprocessingml.document")
    ) { targetUri ->
        if (targetUri != null) {
            val chosenName = com.HrshD1eux.DocLite.core.utils.UriResolver.getDisplayName(context, targetUri)
            viewModel.saveDocumentAs(targetUri, chosenName)
        }
    }

    val exportPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { targetUri ->
        val doc = successState?.document
        if (targetUri != null && doc != null) {
            isExportingPdf = true
            scope.launch {
                val exporter = WordPdfExporter(context)
                val res = exporter.exportToPdfUri(doc, targetUri, successState.readerFontScale)
                isExportingPdf = false
                if (res.isSuccess) {
                    viewModel.setSaveStatusMessage("Exported as PDF successfully!")
                } else {
                    viewModel.setSaveStatusMessage("PDF export failed: ${res.exceptionOrNull()?.message ?: "Unknown error"}")
                }
            }
        }
    }

    LaunchedEffect(fileUri) {
        viewModel.loadDocument(fileUri)
    }

    LaunchedEffect(successState?.saveStatus) {
        val status = successState?.saveStatus
        if (status != null) {
            snackbarHostState.showSnackbar(status)
            viewModel.consumeSaveStatus()
        }
    }

    LaunchedEffect(successState?.needsSaveAsPrompt) {
        if (successState?.needsSaveAsPrompt == true) {
            viewModel.consumeSaveAsPrompt()
            val baseName = successState.document.title
                .replace(Regex("\\.doc$", RegexOption.IGNORE_CASE), ".docx")
                .let { if (it.endsWith(".docx", ignoreCase = true)) it else "$it.docx" }
            saveAsDocxLauncher.launch(baseName)
        }
    }

    val hasUnsavedChanges = successState?.isModified == true

    BackHandler {
        if (hasUnsavedChanges) {
            showUnsavedDialog = true
        } else {
            onBack()
        }
    }

    if (showUnsavedDialog) {
        AlertDialog(
            onDismissRequest = { showUnsavedDialog = false },
            title = { Text("Unsaved Changes") },
            text = { Text("You have unsaved changes in this document. Save before exiting?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showUnsavedDialog = false
                        onBack()
                    }
                ) {
                    Text("Discard & Exit", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        viewModel.saveDocument { saved ->
                            showUnsavedDialog = false
                            if (saved) {
                                onBack()
                            }
                        }
                    }
                ) {
                    Text("Save & Exit")
                }
            }
        )
    }

    if (showSelectAllDialog) {
        AlertDialog(
            onDismissRequest = { showSelectAllDialog = false },
            title = { Text("Full Document Text") },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 160.dp, max = 420.dp)
                        .background(MaterialTheme.colorScheme.surfaceContainerLow, RoundedCornerShape(8.dp))
                        .padding(12.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    SelectionContainer {
                        Text(
                            text = fullDocSelectText.ifEmpty { "(Empty document)" },
                            style = MaterialTheme.typography.bodySmall.copy(lineHeight = 19.sp),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        clipboardManager.setText(AnnotatedString(fullDocSelectText))
                        showSelectAllDialog = false
                        viewModel.setSaveStatusMessage("All document text copied to clipboard")
                    }
                ) {
                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Copy All")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSelectAllDialog = false }) {
                    Text("Close")
                }
            }
        )
    }

    if (showRenameDialog) {
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            title = { Text("Rename Document") },
            text = {
                OutlinedTextField(
                    value = renameInput,
                    onValueChange = { renameInput = it },
                    label = { Text("Document name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("rename_word_input")
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (renameInput.isNotBlank()) {
                            viewModel.renameDocument(renameInput.trim())
                        }
                        showRenameDialog = false
                    }
                ) {
                    Text("Rename")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (editingCell != null) {
        val target = editingCell!!
        AlertDialog(
            onDismissRequest = { editingCell = null },
            title = { Text("Edit Table Cell (Row ${target.rowIndex + 1}, Col ${target.colIndex + 1})") },
            text = {
                OutlinedTextField(
                    value = cellEditText,
                    onValueChange = { cellEditText = it },
                    label = { Text("Cell Text") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.updateTableCell(target.elementIndex, target.rowIndex, target.colIndex, cellEditText)
                        editingCell = null
                    }
                ) {
                    Text("Update")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingCell = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    val docTitle = successState?.document?.title ?: "Word Editor"
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clickable {
                                renameInput = docTitle.substringBeforeLast(".")
                                showRenameDialog = true
                            }
                            .padding(vertical = 4.dp)
                    ) {
                        Text(
                            text = docTitle,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Default.DriveFileRenameOutline,
                            contentDescription = "Rename Document",
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (hasUnsavedChanges) {
                            Text(
                                text = " •",
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Black,
                                fontSize = 18.sp
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            if (hasUnsavedChanges) showUnsavedDialog = true else onBack()
                        }
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (successState != null) {
                        IconButton(onClick = viewModel::toggleEditMode) {
                            Icon(
                                imageVector = if (successState.isEditing) Icons.Default.Visibility else Icons.Default.Edit,
                                contentDescription = if (successState.isEditing) "View Mode" else "Edit Mode"
                            )
                        }
                        IconButton(
                            onClick = { viewModel.saveDocument() },
                            enabled = !successState.isSaving
                        ) {
                            if (successState.isSaving || isExportingPdf) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(
                                    Icons.Default.Save,
                                    contentDescription = "Save Document",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        Box {
                            IconButton(onClick = { showOverflowMenu = true }) {
                                Icon(
                                    Icons.Default.MoreVert,
                                    contentDescription = "Document Options"
                                )
                            }
                            DropdownMenu(
                                expanded = showOverflowMenu,
                                onDismissRequest = { showOverflowMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Print Document") },
                                    leadingIcon = { Icon(Icons.Default.Print, contentDescription = null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        scope.launch {
                                            val res = DocumentPrintHelper.printWordDocument(
                                                context = context,
                                                document = successState.document,
                                                fontScale = successState.readerFontScale
                                            )
                                            if (res.isFailure) {
                                                viewModel.setSaveStatusMessage("Print failed: ${res.exceptionOrNull()?.message ?: "Error"}")
                                            }
                                        }
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Export as PDF") },
                                    leadingIcon = { Icon(Icons.Default.PictureAsPdf, contentDescription = null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        val pdfName = successState.document.title
                                            .substringBeforeLast(".")
                                            .ifBlank { "Document" } + ".pdf"
                                        exportPdfLauncher.launch(pdfName)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Share as PDF") },
                                    leadingIcon = { Icon(Icons.Default.Share, contentDescription = null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        isExportingPdf = true
                                        scope.launch {
                                            val safeTitle = successState.document.title
                                                .substringBeforeLast(".")
                                                .replace(Regex("[^a-zA-Z0-9._-]"), "_")
                                                .ifBlank { "document" }
                                            val outFile = File(context.cacheDir, "${safeTitle}_export.pdf")
                                            val exporter = WordPdfExporter(context)
                                            val ok = exporter.exportToPdfFile(successState.document, outFile, successState.readerFontScale)
                                            isExportingPdf = false
                                            if (ok) {
                                                shareWordPdfFile(context, outFile, "$safeTitle.pdf")
                                            } else {
                                                viewModel.setSaveStatusMessage("Failed to generate PDF for sharing")
                                            }
                                        }
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Save As (.docx)") },
                                    leadingIcon = { Icon(Icons.Default.SaveAs, contentDescription = null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        val docxName = successState.document.title
                                            .replace(Regex("\\.doc$", RegexOption.IGNORE_CASE), ".docx")
                                            .let { if (it.endsWith(".docx", ignoreCase = true)) it else "$it.docx" }
                                        saveAsDocxLauncher.launch(docxName)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Select All Text") },
                                    leadingIcon = { Icon(Icons.Default.SelectAll, contentDescription = null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        if (successState.isEditing) {
                                            viewModel.toggleSelectAllMode(true)
                                        } else {
                                            fullDocSelectText = viewModel.getFullDocumentPlainText()
                                            showSelectAllDialog = true
                                        }
                                    }
                                )
                            }
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        modifier = modifier
    ) { innerPadding ->
        when (val uiState = state) {
            is WordUiState.Loading -> {
                Box(
                    modifier = Modifier.fillMaxSize().padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }

            is WordUiState.Error -> {
                val isPermissionError = uiState.message.contains("Permission Denial", ignoreCase = true) ||
                    uiState.message.contains("grantUriPermission", ignoreCase = true) ||
                    uiState.message.contains("SecurityException", ignoreCase = true)
                AlertDialog(
                    onDismissRequest = onBack,
                    title = { Text(if (isPermissionError) "Storage Permission Required" else "Unsupported or corrupted file format") },
                    text = {
                        Text(
                            if (isPermissionError)
                                "Unable to read this file from the external app because it did not grant read permission.\n\nPlease open the file directly from DocLite's File Manager or Home screen, or ensure 'All files access' is granted to DocLite in Android Settings."
                            else uiState.message
                        )
                    },
                    confirmButton = {
                        TextButton(onClick = onBack) {
                            Text("Go Back")
                        }
                    }
                )
                Box(
                    modifier = Modifier.fillMaxSize().padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = uiState.message,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            }

            is WordUiState.Success -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .imePadding()
                        .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                ) {
                    // Paginated Document Canvas Pages
                    val pages = remember(uiState.document.bodyElements) {
                        paginateDocumentElements(uiState.document.bodyElements)
                    }

                    // Document Stats Ribbon
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        tonalElevation = 1.dp
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (a4PrintMode) "${pages.size} Pages" else "Flow View • ${pages.size} Pages",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                // Reader Font Size Controls (Available in View Mode without entering Edit)
                                if (!uiState.isEditing) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(16.dp))
                                            .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                                            .padding(horizontal = 4.dp)
                                    ) {
                                        IconButton(
                                            onClick = { viewModel.adjustReaderFontScale(-0.1f) },
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Icon(Icons.Default.Remove, contentDescription = "Decrease Text Size", modifier = Modifier.size(14.dp))
                                        }
                                        Text(
                                            text = "${(uiState.readerFontScale * 100).toInt()}%",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                            modifier = Modifier
                                                .clickable { viewModel.resetReaderFontScale() }
                                                .padding(horizontal = 3.dp)
                                        )
                                        IconButton(
                                            onClick = { viewModel.adjustReaderFontScale(0.1f) },
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Icon(Icons.Default.Add, contentDescription = "Increase Text Size", modifier = Modifier.size(14.dp))
                                        }
                                    }

                                    IconButton(
                                        onClick = {
                                            fullDocSelectText = viewModel.getFullDocumentPlainText()
                                            showSelectAllDialog = true
                                        },
                                        modifier = Modifier.size(30.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.SelectAll,
                                            contentDescription = "Select All Text",
                                            modifier = Modifier.size(18.dp),
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }

                                FilterChip(
                                    selected = a4PrintMode,
                                    onClick = {
                                        a4PrintMode = !a4PrintMode
                                        zoomScale = 1f
                                        panOffset = Offset.Zero
                                    },
                                    label = {
                                        Text(
                                            if (a4PrintMode) "A4 Mode" else "Flow Mode",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Medium
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = if (a4PrintMode) Icons.Default.AspectRatio else Icons.Default.FitScreen,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    ),
                                    modifier = Modifier.height(30.dp)
                                )
                            }
                        }
                    }

                    // Rich Formatting Toolbar (Visible in Edit Mode)
                    if (uiState.isEditing) {
                        WordFormattingRibbon(
                            uiState = uiState,
                            viewModel = viewModel
                        )

                        if (uiState.isSelectAllMode) {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "All document text selected — font size & formatting apply globally",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(
                                        onClick = {
                                            clipboardManager.setText(AnnotatedString(viewModel.getFullDocumentPlainText()))
                                            viewModel.setSaveStatusMessage("All document text copied")
                                        },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                                    ) {
                                        Text("Copy All", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
                                    }
                                    TextButton(
                                        onClick = { viewModel.toggleSelectAllMode(false) },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                                    ) {
                                        Text("Done", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
                                    }
                                }
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(if (a4PrintMode) Color(0xFFE2E8F0) else MaterialTheme.colorScheme.surface)
                            .pointerInput(Unit) {
                                detectTapGestures(
                                    onDoubleTap = { tapOffset ->
                                        if (zoomScale < 0.95f || zoomScale > 1.05f) {
                                            zoomScale = 1f
                                            panOffset = Offset.Zero
                                        } else {
                                            val newScale = 2.0f
                                            val maxX = (newScale - 1f) * size.width / 2f
                                            val maxY = (newScale - 1f) * size.height / 2f
                                            val targetX = ((size.width / 2f - tapOffset.x) * (newScale - 1f)).coerceIn(-maxX, maxX)
                                            val targetY = ((size.height / 2f - tapOffset.y) * (newScale - 1f)).coerceIn(-maxY, maxY)
                                            zoomScale = newScale
                                            panOffset = Offset(targetX, targetY)
                                        }
                                    }
                                )
                            }
                            .pointerInput(Unit) {
                                awaitEachGesture {
                                    awaitFirstDown(requireUnconsumed = false)
                                    do {
                                        val event = awaitPointerEvent()
                                        val touchCount = event.changes.size

                                        // Two-finger gesture: focal-point pinch zoom and two-finger 2D pan
                                        if (touchCount > 1) {
                                            val zoomChange = event.calculateZoom()
                                            val panChange = event.calculatePan()
                                            val centroid = event.calculateCentroid(useCurrent = false)

                                            if (zoomChange != 1f || panChange != Offset.Zero) {
                                                // Allow pinch out up to 4.0x and pinch inside down to 0.45x
                                                val oldScale = zoomScale
                                                val newScale = (oldScale * zoomChange).coerceIn(0.45f, 4.0f)
                                                val zoomRatio = if (oldScale > 0f) newScale / oldScale else 1f
                                                val maxX = ((newScale - 1f).coerceAtLeast(0f)) * size.width / 2f
                                                val maxY = ((newScale - 1f).coerceAtLeast(0f)) * size.height / 2f
                                                panOffset = if (newScale <= 1.02f) {
                                                    Offset.Zero
                                                } else {
                                                    val center = Offset(size.width / 2f, size.height / 2f)
                                                    val focalShift = if (centroid != Offset.Unspecified) {
                                                        (centroid - center) * (1f - zoomRatio)
                                                    } else Offset.Zero
                                                    Offset(
                                                        (panOffset.x * zoomRatio + focalShift.x + panChange.x).coerceIn(-maxX, maxX),
                                                        (panOffset.y * zoomRatio + focalShift.y + panChange.y).coerceIn(-maxY, maxY)
                                                    )
                                                }
                                                zoomScale = newScale

                                                event.changes.forEach {
                                                    if (it.positionChanged()) it.consume()
                                                }
                                            }
                                        } else if (zoomScale > 1.05f && touchCount == 1) {
                                            // Full 2D single-finger pan when zoomed in (X + top/bottom Y before handing vertical overflow to LazyColumn)
                                            val panChange = event.calculatePan()
                                            if (panChange != Offset.Zero) {
                                                val maxX = (zoomScale - 1f) * size.width / 2f
                                                val maxY = (zoomScale - 1f) * size.height / 2f
                                                val canPanX = (panChange.x > 0f && panOffset.x < maxX - 0.5f) ||
                                                    (panChange.x < 0f && panOffset.x > -maxX + 0.5f)
                                                val canPanY = (panChange.y > 0f && panOffset.y < maxY - 0.5f) ||
                                                    (panChange.y < 0f && panOffset.y > -maxY + 0.5f)
                                                val horizontalDominant = abs(panChange.x) > abs(panChange.y) * 1.15f

                                                if (canPanY || (horizontalDominant && canPanX)) {
                                                    panOffset = Offset(
                                                        x = (panOffset.x + panChange.x).coerceIn(-maxX, maxX),
                                                        y = if (canPanY) (panOffset.y + panChange.y).coerceIn(-maxY, maxY) else panOffset.y
                                                    )
                                                    event.changes.forEach {
                                                        if (it.positionChanged()) it.consume()
                                                    }
                                                } else if (canPanX) {
                                                    panOffset = Offset(
                                                        x = (panOffset.x + panChange.x).coerceIn(-maxX, maxX),
                                                        y = panOffset.y
                                                    )
                                                }
                                            }
                                        }
                                    } while (event.changes.any { it.pressed })

                                    if (zoomScale in 0.96f..1.04f) {
                                        zoomScale = 1f
                                        panOffset = Offset.Zero
                                    }
                                }
                            },
                        contentAlignment = Alignment.TopCenter
                    ) {
                        if (a4PrintMode) {
                            // A4 Print Layout (Desktop Page Sheets)
                            LazyColumn(
                                modifier = Modifier
                                    .widthIn(min = 340.dp, max = 560.dp)
                                    .fillMaxWidth()
                                    .graphicsLayer {
                                        scaleX = zoomScale
                                        scaleY = zoomScale
                                        translationX = panOffset.x
                                        translationY = panOffset.y
                                    }
                                    .padding(horizontal = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(18.dp),
                                contentPadding = PaddingValues(top = 16.dp, bottom = 120.dp)
                            ) {
                                items(
                                    items = pages,
                                    key = { page -> "a4_page_${page.pageNumber}" }
                                ) { page ->
                                    Card(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .defaultMinSize(minHeight = 540.dp),
                                        shape = RoundedCornerShape(2.dp),
                                        colors = CardDefaults.cardColors(containerColor = Color.White),
                                        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                                        border = BorderStroke(0.75.dp, Color(0xFFCBD5E1))
                                    ) {
                                        val pageContent: @Composable () -> Unit = {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 14.dp, vertical = 20.dp)
                                            ) {
                                                if (!uiState.document.headerText.isNullOrBlank()) {
                                                    Text(
                                                        text = uiState.document.headerText!!,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = Color.Gray.copy(alpha = 0.72f),
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(bottom = 6.dp)
                                                    )
                                                    HorizontalDivider(
                                                        modifier = Modifier.padding(bottom = 8.dp),
                                                        thickness = 0.5.dp,
                                                        color = Color.LightGray.copy(alpha = 0.3f)
                                                    )
                                                }
                                                val pageBlocks = remember(page.elements, uiState.isEditing) {
                                                    if (uiState.isEditing) groupElementsIntoEditableBlocks(page.elements)
                                                    else page.elements.map { DocRenderBlock.SingleElement(it) }
                                                }
                                                for (block in pageBlocks) {
                                                    when (block) {
                                                        is DocRenderBlock.ParagraphRunBlock -> {
                                                            ContinuousParagraphBlockEditor(
                                                                items = block.items,
                                                                fontScale = uiState.readerFontScale,
                                                                isSelectAllMode = uiState.isSelectAllMode,
                                                                activeElementIndex = uiState.activeElementIndex,
                                                                onUpdateBlock = { startIdx, endIdx, newText, cursorLine ->
                                                                    viewModel.updateParagraphBlock(startIdx, endIdx, newText, cursorLine)
                                                                },
                                                                onSetActiveElement = { elemIdx ->
                                                                    viewModel.setActiveElement(elemIdx)
                                                                }
                                                            )
                                                            Spacer(modifier = Modifier.height(2.dp))
                                                        }
                                                        is DocRenderBlock.SingleElement -> {
                                                            val indexedElem = block.item
                                                            DocumentElementView(
                                                                indexedElem = indexedElem,
                                                                pageNumber = page.pageNumber,
                                                                isEditing = uiState.isEditing,
                                                                fitToScreen = false,
                                                                fontScale = uiState.readerFontScale,
                                                                onCellClick = { rIdx, cIdx, text ->
                                                                    editingCell = TableCellEditTarget(indexedElem.globalIndex, rIdx, cIdx, text)
                                                                    cellEditText = text
                                                                },
                                                                onAddTableRow = { viewModel.addTableRow(indexedElem.globalIndex) },
                                                                onDeleteTableRow = { rIdx -> viewModel.deleteTableRow(indexedElem.globalIndex, rIdx) },
                                                                onDeletePageBreak = { viewModel.deletePageBreak(indexedElem.globalIndex) }
                                                            )
                                                            Spacer(modifier = Modifier.height(if (indexedElem.element is WordBodyElement.TableElement || indexedElem.element is WordBodyElement.ImageElement) 6.dp else 1.dp))
                                                        }
                                                    }
                                                }

                                                // A4 Page Footer (Subtle Centered Page Number)
                                                Spacer(modifier = Modifier.weight(1f, fill = false))
                                                Spacer(modifier = Modifier.height(16.dp))
                                                HorizontalDivider(
                                                    modifier = Modifier.padding(bottom = 6.dp),
                                                    thickness = 0.5.dp,
                                                    color = Color.LightGray.copy(alpha = 0.25f)
                                                )
                                                Box(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    val footerLabel = if (!uiState.document.footerText.isNullOrBlank()) {
                                                        "${uiState.document.footerText} • ${page.pageNumber}"
                                                    } else {
                                                        "${page.pageNumber}"
                                                    }
                                                    Text(
                                                        text = footerLabel,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = Color.Gray.copy(alpha = 0.6f)
                                                    )
                                                }
                                            }
                                        }

                                        if (!uiState.isEditing) {
                                            SelectionContainer { pageContent() }
                                        } else {
                                            pageContent()
                                        }
                                    }
                                }

                                if (uiState.isEditing) {
                                    item(key = "a4_add_para") {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(top = 16.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Button(
                                                onClick = viewModel::addParagraph,
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                                ),
                                                shape = RoundedCornerShape(20.dp)
                                            ) {
                                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Add Paragraph", style = MaterialTheme.typography.labelLarge)
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            // Flow Mode (Seamless Mobile Reading / PC Word Web Layout)
                            val flowContent: @Composable () -> Unit = {
                                LazyColumn(
                                    modifier = Modifier
                                        .widthIn(max = 680.dp)
                                        .fillMaxSize()
                                        .graphicsLayer {
                                            scaleX = zoomScale
                                            scaleY = zoomScale
                                            translationX = panOffset.x
                                            translationY = panOffset.y
                                        }
                                        .padding(horizontal = 16.dp),
                                    verticalArrangement = Arrangement.Top,
                                    contentPadding = PaddingValues(top = 12.dp, bottom = 120.dp)
                                ) {
                                    for (page in pages) {
                                        if (page.pageNumber > 1) {
                                            item(key = "flow_break_${page.pageNumber}") {
                                                FlowModePageBreak(pageNumber = page.pageNumber)
                                            }
                                        }
                                        val pageBlocks = if (uiState.isEditing) {
                                            groupElementsIntoEditableBlocks(page.elements)
                                        } else {
                                            page.elements.map { DocRenderBlock.SingleElement(it) }
                                        }
                                        items(
                                            items = pageBlocks,
                                            key = { block ->
                                                when (block) {
                                                    is DocRenderBlock.ParagraphRunBlock -> "flow_block_${block.items.first().globalIndex}_${block.items.last().globalIndex}"
                                                    is DocRenderBlock.SingleElement -> "flow_elem_${block.item.globalIndex}"
                                                }
                                            }
                                        ) { block ->
                                            when (block) {
                                                is DocRenderBlock.ParagraphRunBlock -> {
                                                    ContinuousParagraphBlockEditor(
                                                        items = block.items,
                                                        fontScale = uiState.readerFontScale,
                                                        isSelectAllMode = uiState.isSelectAllMode,
                                                        activeElementIndex = uiState.activeElementIndex,
                                                        onUpdateBlock = { startIdx, endIdx, newText, cursorLine ->
                                                            viewModel.updateParagraphBlock(startIdx, endIdx, newText, cursorLine)
                                                        },
                                                        onSetActiveElement = { elemIdx ->
                                                            viewModel.setActiveElement(elemIdx)
                                                        }
                                                    )
                                                    Spacer(modifier = Modifier.height(2.dp))
                                                }
                                                is DocRenderBlock.SingleElement -> {
                                                    val indexedElem = block.item
                                                    DocumentElementView(
                                                        indexedElem = indexedElem,
                                                        pageNumber = page.pageNumber,
                                                        isEditing = uiState.isEditing,
                                                        fitToScreen = true,
                                                        fontScale = uiState.readerFontScale,
                                                        onCellClick = { rIdx, cIdx, text ->
                                                            editingCell = TableCellEditTarget(indexedElem.globalIndex, rIdx, cIdx, text)
                                                            cellEditText = text
                                                        },
                                                        onAddTableRow = { viewModel.addTableRow(indexedElem.globalIndex) },
                                                        onDeleteTableRow = { rIdx -> viewModel.deleteTableRow(indexedElem.globalIndex, rIdx) },
                                                        onDeletePageBreak = { viewModel.deletePageBreak(indexedElem.globalIndex) }
                                                    )
                                                    Spacer(modifier = Modifier.height(if (indexedElem.element is WordBodyElement.TableElement || indexedElem.element is WordBodyElement.ImageElement) 8.dp else 2.dp))
                                                }
                                            }
                                        }
                                    }

                                    if (uiState.isEditing) {
                                        item(key = "flow_add_para") {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(top = 20.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Button(
                                                    onClick = viewModel::addParagraph,
                                                    colors = ButtonDefaults.buttonColors(
                                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                                    ),
                                                    shape = RoundedCornerShape(20.dp)
                                                ) {
                                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text("Add Paragraph", style = MaterialTheme.typography.labelLarge)
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            if (!uiState.isEditing) {
                                SelectionContainer { flowContent() }
                            } else {
                                flowContent()
                            }
                        }

                        // Floating Zoom Reset Badge (Visible in both A4 and Flow Mode when zoomed in or zoomed out)
                        if (zoomScale < 0.95f || zoomScale > 1.05f) {
                            Surface(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(end = 16.dp, bottom = 100.dp)
                                    .clickable {
                                        zoomScale = 1f
                                        panOffset = Offset.Zero
                                    },
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shadowElevation = 4.dp
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "${(zoomScale * 100).toInt()}%",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Reset Zoom",
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WordFormattingRibbon(
    uiState: WordUiState.Success,
    viewModel: WordViewModel
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 3.dp,
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            // Undo / Redo
            IconButton(
                onClick = viewModel::undo,
                enabled = uiState.canUndo,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.Undo,
                    contentDescription = "Undo",
                    modifier = Modifier.size(20.dp),
                    tint = if (uiState.canUndo) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                )
            }
            IconButton(
                onClick = viewModel::redo,
                enabled = uiState.canRedo,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.Redo,
                    contentDescription = "Redo",
                    modifier = Modifier.size(20.dp),
                    tint = if (uiState.canRedo) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                )
            }

            RibbonDivider()

            // Prominent Font Size Controls (A- / A+) immediately visible on first screen
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh, RoundedCornerShape(8.dp))
                    .padding(horizontal = 4.dp, vertical = 2.dp)
            ) {
                IconButton(
                    onClick = { viewModel.adjustFontSize(-2f) },
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(Icons.Default.Remove, contentDescription = "Decrease Font Size", modifier = Modifier.size(16.dp))
                }
                Text(
                    text = "${uiState.fontSizeSp.toInt()}sp",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
                IconButton(
                    onClick = { viewModel.adjustFontSize(2f) },
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Increase Font Size", modifier = Modifier.size(16.dp))
                }
            }

            // Select All Toggle Chip
            FilterChip(
                selected = uiState.isSelectAllMode,
                onClick = { viewModel.toggleSelectAllMode() },
                label = { Text("Select All", style = MaterialTheme.typography.labelMedium) },
                leadingIcon = {
                    Icon(
                        Icons.Default.SelectAll,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                ),
                modifier = Modifier.height(32.dp)
            )

            RibbonDivider()

            // Bold / Italic / Underline
            FormattingToggleButton(
                icon = Icons.Default.FormatBold,
                label = "Bold",
                isActive = uiState.isBold,
                onClick = viewModel::toggleBold
            )
            FormattingToggleButton(
                icon = Icons.Default.FormatItalic,
                label = "Italic",
                isActive = uiState.isItalic,
                onClick = viewModel::toggleItalic
            )
            FormattingToggleButton(
                icon = Icons.Default.FormatUnderlined,
                label = "Underline",
                isActive = uiState.isUnderline,
                onClick = viewModel::toggleUnderline
            )

            RibbonDivider()

            // Alignments
            FormattingToggleButton(
                icon = Icons.AutoMirrored.Filled.FormatAlignLeft,
                label = "Align Left",
                isActive = uiState.currentAlignment == TextAlignment.LEFT,
                onClick = { viewModel.setAlignment(TextAlignment.LEFT) }
            )
            FormattingToggleButton(
                icon = Icons.Default.FormatAlignCenter,
                label = "Align Center",
                isActive = uiState.currentAlignment == TextAlignment.CENTER,
                onClick = { viewModel.setAlignment(TextAlignment.CENTER) }
            )
            FormattingToggleButton(
                icon = Icons.AutoMirrored.Filled.FormatAlignRight,
                label = "Align Right",
                isActive = uiState.currentAlignment == TextAlignment.RIGHT,
                onClick = { viewModel.setAlignment(TextAlignment.RIGHT) }
            )
            FormattingToggleButton(
                icon = Icons.Default.FormatAlignJustify,
                label = "Justify",
                isActive = uiState.currentAlignment == TextAlignment.JUSTIFY,
                onClick = { viewModel.setAlignment(TextAlignment.JUSTIFY) }
            )

            RibbonDivider()

            // Heading & Bullet chips
            FilterChip(
                selected = uiState.isHeader && uiState.headerLevel == 1,
                onClick = { viewModel.toggleHeading(1) },
                label = { Text("H1", fontWeight = FontWeight.Bold) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                ),
                modifier = Modifier.height(32.dp)
            )
            FilterChip(
                selected = uiState.isHeader && uiState.headerLevel == 2,
                onClick = { viewModel.toggleHeading(2) },
                label = { Text("H2", fontWeight = FontWeight.Bold) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                ),
                modifier = Modifier.height(32.dp)
            )
            FormattingToggleButton(
                icon = Icons.AutoMirrored.Filled.FormatListBulleted,
                label = "Bullet List",
                isActive = uiState.isBullet,
                onClick = viewModel::toggleBullet
            )

            RibbonDivider()

            // Insert Table & Page Break Actions
            Button(
                onClick = { viewModel.insertTable(rows = 3, cols = 3) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                ),
                shape = RoundedCornerShape(8.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                modifier = Modifier.height(32.dp)
            ) {
                Icon(Icons.Default.TableChart, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Table", style = MaterialTheme.typography.labelMedium)
            }

            Button(
                onClick = { viewModel.insertPageBreak() },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                ),
                shape = RoundedCornerShape(8.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                modifier = Modifier.height(32.dp)
            ) {
                Icon(Icons.Default.ContentCut, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Break", style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
private fun RibbonDivider() {
    Spacer(modifier = Modifier.width(2.dp))
    Box(
        modifier = Modifier
            .width(1.dp)
            .height(24.dp)
            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    )
    Spacer(modifier = Modifier.width(2.dp))
}

@Composable
private fun FormattingToggleButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    isActive: Boolean,
    onClick: () -> Unit
) {
    IconButton(
        onClick = onClick,
        colors = IconButtonDefaults.iconButtonColors(
            containerColor = if (isActive) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
            contentColor = if (isActive) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
        ),
        modifier = Modifier.size(36.dp)
    ) {
        Icon(icon, contentDescription = label, modifier = Modifier.size(20.dp))
    }
}

private sealed interface DocRenderBlock {
    data class ParagraphRunBlock(val items: List<IndexedDocElement>) : DocRenderBlock
    data class SingleElement(val item: IndexedDocElement) : DocRenderBlock
}

private fun groupElementsIntoEditableBlocks(elements: List<IndexedDocElement>): List<DocRenderBlock> {
    val result = mutableListOf<DocRenderBlock>()
    val currentRun = mutableListOf<IndexedDocElement>()

    fun flushRun() {
        if (currentRun.isNotEmpty()) {
            result.add(DocRenderBlock.ParagraphRunBlock(currentRun.toList()))
            currentRun.clear()
        }
    }

    for (item in elements) {
        val elem = item.element
        if (elem is WordBodyElement.ParagraphElement) {
            if (elem.paragraph.hasPageBreakBefore) {
                flushRun()
                result.add(DocRenderBlock.SingleElement(item))
            } else {
                currentRun.add(item)
            }
        } else {
            flushRun()
            result.add(DocRenderBlock.SingleElement(item))
        }
    }
    flushRun()
    return result
}

private class StyledParagraphBlockVisualTransformation(
    private val paragraphs: List<Paragraph>,
    private val fontScale: Float
) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val rawText = text.text
        val styled = buildAnnotatedString {
            append(rawText)
            var lineStart = 0
            var lineIndex = 0
            while (lineStart <= rawText.length) {
                val nextNl = rawText.indexOf('\n', lineStart)
                val lineEnd = if (nextNl == -1) rawText.length else nextNl
                val paraSpanEnd = if (nextNl == -1) lineEnd else nextNl + 1

                val p = paragraphs.getOrNull(lineIndex) ?: paragraphs.lastOrNull() ?: Paragraph()
                val primaryRun = p.runs.firstOrNull()
                val maxFontSize = p.runs.maxOfOrNull { it.style.fontSizeSp } ?: 12f
                val isTitleOrHeading = p.isHeader || p.headerLevel > 0 ||
                    (maxFontSize >= 20f && p.alignment == TextAlignment.CENTER)

                val effectiveSp = ((primaryRun?.style?.fontSizeSp?.takeIf { it > 0f }
                    ?: if (p.isHeader) {
                        when (p.headerLevel) {
                            1 -> 24f
                            2 -> 20f
                            else -> 18f
                        }
                    } else 16f) * fontScale).coerceIn(8f, 72f)

                if (lineStart < paraSpanEnd) {
                    val lineHeightSp = when {
                        p.isHeader -> (effectiveSp * 1.25f).sp
                        maxFontSize >= 18f -> (effectiveSp * 1.3f).sp
                        lineEnd == lineStart -> 12.sp
                        else -> (effectiveSp * 1.35f).coerceAtLeast(18f).sp
                    }
                    addStyle(
                        ParagraphStyle(
                            textAlign = p.alignment.toComposeTextAlign(),
                            lineHeight = lineHeightSp
                        ),
                        lineStart,
                        paraSpanEnd
                    )
                }

                if (lineStart < lineEnd) {
                    val rawColor = primaryRun?.style?.getComposeColor() ?: Color(0xFF1C1B1F)
                    val runColor = if (isTitleOrHeading && (rawColor == Color(0xFF1C1B1F) || rawColor == Color.Black || rawColor == Color(0xFF1E293B))) {
                        Color(0xFF1F497D)
                    } else {
                        rawColor
                    }
                    val isBold = p.runs.any { it.style.isBold } || p.isHeader || isTitleOrHeading
                    val isItalic = p.runs.any { it.style.isItalic }
                    val isUnderline = p.runs.any { it.style.isUnderline }
                    addStyle(
                        SpanStyle(
                            color = runColor,
                            fontSize = effectiveSp.sp,
                            fontWeight = if (isBold) FontWeight.Bold else FontWeight.Normal,
                            fontStyle = if (isItalic) FontStyle.Italic else FontStyle.Normal,
                            textDecoration = if (isUnderline) TextDecoration.Underline else TextDecoration.None
                        ),
                        lineStart,
                        lineEnd
                    )
                }

                if (nextNl == -1) break
                lineStart = nextNl + 1
                lineIndex++
            }
        }
        return TransformedText(styled, OffsetMapping.Identity)
    }
}

/**
 * Seamless borderless document block editor for consecutive paragraphs.
 * Eliminates isolated text boxes so typing, selection handles, Enter/Backspace merging,
 * and Select All behave naturally like a real document.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ContinuousParagraphBlockEditor(
    items: List<IndexedDocElement>,
    fontScale: Float,
    isSelectAllMode: Boolean,
    activeElementIndex: Int,
    onUpdateBlock: (startBodyIndex: Int, endBodyIndex: Int, newBlockText: String, cursorLine: Int) -> Unit,
    onSetActiveElement: (elemIndex: Int) -> Unit
) {
    if (items.isEmpty()) return
    val startBodyIdx = items.first().globalIndex
    val endBodyIdx = items.last().globalIndex
    val paragraphs = remember(items) {
        items.mapNotNull { (it.element as? WordBodyElement.ParagraphElement)?.paragraph }
    }
    val joinedText = remember(paragraphs) {
        paragraphs.joinToString("\n") { it.getPlainText() }
    }

    var textFieldValue by remember(startBodyIdx, endBodyIdx) {
        mutableStateOf(TextFieldValue(joinedText))
    }
    var isFocusedBlock by remember { mutableStateOf(false) }

    LaunchedEffect(joinedText) {
        if (textFieldValue.text != joinedText) {
            val selStart = textFieldValue.selection.start.coerceIn(0, joinedText.length)
            val selEnd = textFieldValue.selection.end.coerceIn(0, joinedText.length)
            textFieldValue = textFieldValue.copy(text = joinedText, selection = TextRange(selStart, selEnd))
        }
    }

    LaunchedEffect(isSelectAllMode, isFocusedBlock, activeElementIndex) {
        val blockContainsActive = activeElementIndex in startBodyIdx..endBodyIdx
        if (isSelectAllMode && (isFocusedBlock || blockContainsActive)) {
            textFieldValue = textFieldValue.copy(selection = TextRange(0, textFieldValue.text.length))
        }
    }

    val visualTransformation = remember(paragraphs, fontScale) {
        StyledParagraphBlockVisualTransformation(paragraphs, fontScale)
    }

    val firstParaIdx = items.first().paragraphIndex
    val bringIntoViewRequester = remember { BringIntoViewRequester() }
    var textLayoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }

    LaunchedEffect(textFieldValue.selection, isFocusedBlock, textLayoutResult) {
        if (isFocusedBlock) {
            val layout = textLayoutResult
            if (layout != null && layout.layoutInput.text.isNotEmpty()) {
                val offset = textFieldValue.selection.end.coerceIn(0, layout.layoutInput.text.length)
                val rect = try {
                    val raw = layout.getCursorRect(offset)
                    raw.copy(top = (raw.top - 40f).coerceAtLeast(0f), bottom = raw.bottom + 80f)
                } catch (_: Exception) {
                    null
                }
                bringIntoViewRequester.bringIntoView(rect)
            }
        }
    }

    BasicTextField(
        value = textFieldValue,
        onValueChange = { updated ->
            textFieldValue = updated
            val cursorPos = updated.selection.start.coerceIn(0, updated.text.length)
            val cursorLine = updated.text.substring(0, cursorPos).count { it == '\n' }
            if (updated.text != joinedText) {
                onUpdateBlock(startBodyIdx, endBodyIdx, updated.text, cursorLine)
            } else {
                val targetGlobal = (startBodyIdx + cursorLine).coerceIn(startBodyIdx, endBodyIdx)
                onSetActiveElement(targetGlobal)
            }
        },
        visualTransformation = visualTransformation,
        onTextLayout = { textLayoutResult = it },
        modifier = Modifier
            .fillMaxWidth()
            .bringIntoViewRequester(bringIntoViewRequester)
            .testTag("word_p_input_$firstParaIdx")
            .onFocusChanged { focusState ->
                isFocusedBlock = focusState.isFocused
                if (focusState.isFocused) {
                    val cursorPos = textFieldValue.selection.start.coerceIn(0, textFieldValue.text.length)
                    val cursorLine = textFieldValue.text.substring(0, cursorPos).count { it == '\n' }
                    onSetActiveElement((startBodyIdx + cursorLine).coerceIn(startBodyIdx, endBodyIdx))
                }
            },
        textStyle = TextStyle(
            color = Color(0xFF1C1B1F),
            fontSize = (14f * fontScale).sp
        ),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary)
    )
}

private fun shareWordPdfFile(context: Context, pdfFile: File, displayTitle: String) {
    try {
        val shareUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            pdfFile
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, shareUri)
            putExtra(Intent.EXTRA_SUBJECT, displayTitle)
            clipData = ClipData.newRawUri("pdf", shareUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share PDF"))
    } catch (e: Exception) {
        e.printStackTrace()
    }
}

@Composable
private fun PageBreakCutDivider(
    pageNumber: Int,
    isEditing: Boolean = false,
    onDelete: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            HorizontalDivider(
                modifier = Modifier.weight(1f),
                color = Color(0xFF90A4AE),
                thickness = 1.dp
            )
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFFECEFF1),
                border = BorderStroke(1.dp, Color(0xFFB0BEC5)),
                modifier = Modifier.padding(horizontal = 8.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.ContentCut,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = Color(0xFF455A64)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (pageNumber > 0) "✂ Page Break • Page $pageNumber" else "✂ Page Break",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color(0xFF37474F)
                    )
                    if (isEditing && onDelete != null) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            Icons.Default.Close,
                            contentDescription = "Delete Page Break",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier
                                .size(14.dp)
                                .clickable { onDelete() }
                        )
                    }
                }
            }
            HorizontalDivider(
                modifier = Modifier.weight(1f),
                color = Color(0xFF90A4AE),
                thickness = 1.dp
            )
        }
    }
}

@Composable
private fun FlowModePageBreak(pageNumber: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        HorizontalDivider(
            modifier = Modifier.weight(1f),
            color = Color(0xFFCBD5E1),
            thickness = 0.75.dp
        )
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = Color(0xFFF1F5F9),
            border = BorderStroke(0.5.dp, Color(0xFFCBD5E1)),
            modifier = Modifier.padding(horizontal = 8.dp)
        ) {
            Text(
                text = if (pageNumber > 0) "Page $pageNumber" else "Page Break",
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFF64748B),
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
            )
        }
        HorizontalDivider(
            modifier = Modifier.weight(1f),
            color = Color(0xFFCBD5E1),
            thickness = 0.75.dp
        )
    }
}

@Composable
private fun DocumentElementView(
    indexedElem: IndexedDocElement,
    pageNumber: Int,
    isEditing: Boolean,
    fitToScreen: Boolean,
    fontScale: Float = 1.0f,
    onCellClick: (rIdx: Int, cIdx: Int, text: String) -> Unit,
    onAddTableRow: () -> Unit,
    onDeleteTableRow: (rIdx: Int) -> Unit,
    onDeletePageBreak: () -> Unit
) {
    val element = indexedElem.element

    when (element) {
        is WordBodyElement.PageBreakElement -> {
            PageBreakCutDivider(
                pageNumber = pageNumber,
                isEditing = isEditing,
                onDelete = if (isEditing) onDeletePageBreak else null
            )
        }
        is WordBodyElement.ParagraphElement -> {
            if (element.paragraph.hasPageBreakBefore) {
                PageBreakCutDivider(pageNumber = 0, isEditing = isEditing)
            }
            ViewModeParagraph(paragraph = element.paragraph, fontScale = fontScale)
        }
        is WordBodyElement.TableElement -> {
            InteractiveTableCard(
                table = element.table,
                isEditing = isEditing,
                fitToScreen = fitToScreen,
                fontScale = fontScale,
                onCellClick = if (isEditing) onCellClick else null,
                onAddRow = if (isEditing) onAddTableRow else null,
                onDeleteRow = if (isEditing) onDeleteTableRow else null
            )
        }
        is WordBodyElement.ImageElement -> {
            DocumentImageItem(element = element, fitToScreen = fitToScreen)
        }
    }
}

@Composable
private fun ViewModeParagraph(paragraph: Paragraph, fontScale: Float = 1.0f) {
    val maxFontSize = paragraph.runs.maxOfOrNull { it.style.fontSizeSp } ?: 12f
    val isTitleOrHeading = paragraph.isHeader || paragraph.headerLevel > 0 ||
        (maxFontSize >= 20f && paragraph.alignment == TextAlignment.CENTER)
    val isBlankPara = paragraph.getPlainText().isBlank()

    val annotatedText = buildAnnotatedString {
        if (!paragraph.bulletPrefix.isNullOrEmpty()) {
            withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)) {
                append(paragraph.bulletPrefix)
            }
        }
        paragraph.runs.forEach { run ->
            val rawColor = run.style.getComposeColor()
            val runColor = if (isTitleOrHeading && (rawColor == Color(0xFF1C1B1F) || rawColor == Color.Black || rawColor == Color(0xFF1E293B))) {
                Color(0xFF1F497D)
            } else {
                rawColor
            }
            val effectiveBaseSp = run.style.fontSizeSp.takeIf { it > 0f }
                ?: if (paragraph.isHeader) {
                    when (paragraph.headerLevel) {
                        1 -> 24f
                        2 -> 20f
                        else -> 18f
                    }
                } else 14f
            val spanStyle = SpanStyle(
                fontWeight = if (run.style.isBold || paragraph.isHeader || isTitleOrHeading) FontWeight.Bold else FontWeight.Normal,
                fontStyle = if (run.style.isItalic) FontStyle.Italic else FontStyle.Normal,
                textDecoration = if (run.style.isUnderline) TextDecoration.Underline else TextDecoration.None,
                fontSize = (effectiveBaseSp * fontScale).coerceIn(8f, 72f).sp,
                color = runColor
            )
            withStyle(spanStyle) {
                append(run.text)
            }
        }
    }

    Text(
        text = annotatedText,
        textAlign = paragraph.alignment.toComposeTextAlign(),
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = (paragraph.indentLevel * 18).dp,
                top = paragraph.spacingBeforeDp?.dp ?: when {
                    paragraph.isHeader -> 6.dp
                    isBlankPara -> 2.dp
                    else -> 1.5.dp
                },
                bottom = paragraph.spacingAfterDp?.dp ?: when {
                    paragraph.isHeader -> 6.dp
                    isBlankPara -> 2.dp
                    else -> 1.5.dp
                }
            ),
        lineHeight = when {
            paragraph.isHeader -> (28f * fontScale).sp
            maxFontSize >= 18f -> (maxFontSize * 1.3f * fontScale).sp
            isBlankPara -> 8.sp
            else -> (18f * fontScale).sp
        }
    )
}

internal fun computeColumnWeights(table: WordTable): List<Float> {
    val numCols = table.rows.maxOfOrNull { r -> r.cells.sumOf { it.colSpan.coerceAtLeast(1) } } ?: 0
    if (numCols == 0) return emptyList()

    if (numCols == 2) {
        return listOf(1f, 1f)
    }

    val maxLens = IntArray(numCols) { 0 }
    for (row in table.rows) {
        var gridCol = 0
        for (cell in row.cells) {
            val span = cell.colSpan.coerceAtLeast(1)
            if (gridCol < numCols) {
                val perColLen = (cell.text.trim().length / span).coerceAtLeast(1)
                if (perColLen > maxLens[gridCol]) {
                    maxLens[gridCol] = perColLen
                }
            }
            gridCol += span
        }
    }

    return List(numCols) { cIdx ->
        val maxLen = maxLens[cIdx]
        when {
            numCols == 5 -> {
                when (cIdx) {
                    0 -> 0.75f // S.No.
                    1 -> 4.3f  // Practical Title
                    2 -> 1.9f  // Date (ample space for 11/08/26 without wrapping)
                    3 -> 1.1f  // Page No.
                    4 -> 0.95f // Teacher's Sign
                    else -> 1.0f
                }
            }
            numCols == 4 -> {
                when (cIdx) {
                    0 -> 1.05f // S.No.
                    1 -> 4.5f  // Practical Title
                    2 -> 1.6f  // Date
                    3 -> 1.3f  // Page
                    else -> 1.0f
                }
            }
            numCols == 3 -> {
                when (cIdx) {
                    0 -> 1.05f // S.No.
                    1 -> 5.2f  // Title
                    2 -> 1.35f // Page No.
                    else -> 1.0f
                }
            }
            cIdx == 0 && maxLen <= 6 -> 1.0f
            maxLen <= 5 -> 1.1f
            maxLen <= 12 -> 1.5f
            maxLen <= 20 -> 1.8f
            else -> 4.0f
        }
    }
}

@Composable
private fun InteractiveTableCard(
    table: WordTable,
    isEditing: Boolean,
    fitToScreen: Boolean = true,
    fontScale: Float = 1.0f,
    onCellClick: ((rowIndex: Int, colIndex: Int, text: String) -> Unit)? = null,
    onAddRow: (() -> Unit)? = null,
    onDeleteRow: ((rowIndex: Int) -> Unit)? = null
) {
    if (table.rows.isEmpty()) return

    val numCols = table.rows.maxOfOrNull { r -> r.cells.sumOf { it.colSpan.coerceAtLeast(1) } } ?: 0

    // Render single-cell code tables (like C source code in practicals) as code container
    if (table.isCodeBlock || (table.rows.size == 1 && table.rows[0].cells.size == 1 && (table.rows[0].cells[0].text.contains("#include") || table.rows[0].cells[0].text.lines().size > 3))) {
        val codeText = table.rows[0].cells[0].text
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp)
                .background(Color(0xFFF6F8FA), RoundedCornerShape(4.dp))
                .border(BorderStroke(0.5.dp, Color(0xFFD0D7DE)), RoundedCornerShape(4.dp))
                .then(
                    if (isEditing && onCellClick != null) {
                        Modifier.clickable { onCellClick(0, 0, codeText) }
                    } else Modifier
                )
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 10.dp, vertical = 8.dp)
            ) {
                Text(
                    text = codeText,
                    fontFamily = FontFamily.Monospace,
                    fontSize = (10.5f * fontScale).coerceIn(7f, 22f).sp,
                    lineHeight = (15f * fontScale).coerceIn(10f, 30f).sp,
                    color = Color(0xFF1F2328)
                )
            }
        }
        return
    }

    val needsHorizontalScroll = !fitToScreen && numCols > 6
    val colWeights = remember(table) {
        if (numCols == 5) {
            // Respect responsive column distribution on mobile screen so Date 11/08/26 never wraps
            computeColumnWeights(table)
        } else if (table.columnWidthsDxa.isNotEmpty() && table.columnWidthsDxa.size == numCols) {
            val totalDxa = table.columnWidthsDxa.sum().toFloat().coerceAtLeast(1f)
            table.columnWidthsDxa.map { (it.toFloat() / totalDxa) * numCols.toFloat() }
        } else {
            computeColumnWeights(table)
        }
    }

    val tableCardModifier = if (table.hasBorders) {
        Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .border(0.5.dp, Color(0xFFCBD5E1), RoundedCornerShape(2.dp))
    } else {
        Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    }

    Box(
        modifier = tableCardModifier
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            val tableContentModifier = if (needsHorizontalScroll) {
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
            } else {
                Modifier.fillMaxWidth()
            }

            Column(modifier = tableContentModifier) {
                table.rows.forEachIndexed { rIdx, row ->
                    Row(
                        modifier = Modifier
                            .then(
                                if (needsHorizontalScroll) Modifier.widthIn(min = (numCols * 95).dp)
                                else Modifier.fillMaxWidth()
                            )
                            .height(IntrinsicSize.Min),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        var gridColIdx = 0
                        row.cells.forEachIndexed { cIdx, cell ->
                            val span = cell.colSpan.coerceAtLeast(1)
                            val colWeight = (0 until span).sumOf { offset ->
                                colWeights.getOrElse(gridColIdx + offset) { 1f }.toDouble()
                            }.toFloat().coerceAtLeast(0.5f)
                            val cellStartCol = gridColIdx
                            gridColIdx += span
                            val isHeaderCell = cell.isHeader || (rIdx == 0 && cell.backgroundColorHex != null && !cell.backgroundColorHex.equals("#FFFFFF", ignoreCase = true))

                            // Exact background color from Word XML; transparent if not specified
                            val cellBg = when {
                                cell.backgroundColorHex != null -> {
                                    try { Color(android.graphics.Color.parseColor(cell.backgroundColorHex)) }
                                    catch (e: Exception) { Color.Transparent }
                                }
                                else -> Color.Transparent
                            }

                            val declaredColor = cell.textColorHex?.let {
                                try { Color(android.graphics.Color.parseColor(it)) } catch (e: Exception) { null }
                            }

                            // Precise contrast calculation: dark background ALWAYS gets white text, never dark on dark
                            val cellFg = when {
                                cellBg != Color.Transparent -> {
                                    val bgLum = ColorUtils.calculateLuminance(cellBg.toArgb())
                                    if (declaredColor != null) {
                                        val textLum = ColorUtils.calculateLuminance(declaredColor.toArgb())
                                        if (bgLum < 0.45 && textLum < 0.45) Color.White
                                        else if (bgLum >= 0.45 && textLum >= 0.45) Color(0xFF1E293B)
                                        else declaredColor
                                    } else {
                                        if (bgLum < 0.45) Color.White else Color(0xFF1E293B)
                                    }
                                }
                                declaredColor != null -> declaredColor
                                isHeaderCell -> Color.White
                                else -> Color(0xFF1E293B)
                            }

                            val cellAlignment = when {
                                cell.alignment != TextAlignment.LEFT -> cell.alignment.toComposeTextAlign()
                                !table.hasBorders && numCols == 2 && cellStartCol == 0 && span == 1 -> TextAlign.Start
                                !table.hasBorders && numCols == 2 && cellStartCol == 1 -> TextAlign.End
                                isHeaderCell -> TextAlign.Center
                                cellStartCol == 0 && span == 1 && table.hasBorders -> TextAlign.Center
                                cellStartCol >= 2 && numCols >= 4 && table.hasBorders -> TextAlign.Center
                                else -> TextAlign.Start
                            }

                            val cellWeight = when {
                                isHeaderCell || cell.isBold || (cellStartCol == 0 && table.hasBorders) -> FontWeight.Bold
                                cellStartCol == 3 && numCols >= 4 -> FontWeight.SemiBold
                                else -> FontWeight.Normal
                            }

                            val isVMergeContinue = cell.vMerge == com.HrshD1eux.DocLite.models.VerticalMergeState.CONTINUE
                            val cellBorderModifier = if (table.hasBorders && !isVMergeContinue) {
                                Modifier.border(0.5.dp, Color(0xFFD0D7DE))
                            } else {
                                Modifier
                            }

                            val cellModifier = if (needsHorizontalScroll) {
                                val minW = when {
                                    colWeight <= 1.0f -> 45.dp
                                    colWeight <= 2.0f -> 75.dp
                                    else -> 180.dp
                                }
                                Modifier
                                    .widthIn(min = minW, max = 260.dp)
                                    .fillMaxHeight()
                                    .then(cellBorderModifier)
                                    .background(cellBg)
                            } else {
                                Modifier
                                    .weight(colWeight)
                                    .fillMaxHeight()
                                    .then(cellBorderModifier)
                                    .background(cellBg)
                            }

                            val cellPadding = if (!table.hasBorders) {
                                PaddingValues(horizontal = 6.dp, vertical = 6.dp)
                            } else if (numCols >= 5) {
                                PaddingValues(horizontal = 1.dp, vertical = if (isHeaderCell) 5.dp else 3.5.dp)
                            } else if (numCols >= 4) {
                                PaddingValues(horizontal = 2.dp, vertical = if (isHeaderCell) 6.dp else 4.dp)
                            } else {
                                PaddingValues(horizontal = 4.dp, vertical = if (isHeaderCell) 8.dp else 5.dp)
                            }

                            val cellFontSize = ((if (numCols >= 5) 9.5f else if (numCols >= 4) 10.5f else 11.5f) * fontScale).coerceIn(7f, 22f).sp
                            val cellLineHeight = ((if (numCols >= 5) 12f else if (numCols >= 4) 14f else 15f) * fontScale).coerceIn(9f, 28f).sp

                            Box(
                                modifier = cellModifier
                                    .then(
                                        if (isEditing && onCellClick != null) {
                                            Modifier.clickable { onCellClick(rIdx, cIdx, cell.text) }
                                        } else Modifier
                                    )
                                    .padding(cellPadding),
                                contentAlignment = when (cellAlignment) {
                                    TextAlign.Center -> Alignment.Center
                                    TextAlign.Right, TextAlign.End -> Alignment.CenterEnd
                                    else -> Alignment.CenterStart
                                }
                            ) {
                                if (cell.text.contains("\n") && !table.hasBorders) {
                                    val lines = cell.text.split("\n")
                                    val annotatedCellText = buildAnnotatedString {
                                        lines.forEachIndexed { lineIdx, line ->
                                            if (lineIdx > 0) append("\n")
                                            val isSubmittedLabel = line.trim().startsWith("SUBMITTED", ignoreCase = true)
                                            val isPersonName = lineIdx == 1 && lines[0].trim().startsWith("SUBMITTED", ignoreCase = true)
                                            val lineStyle = SpanStyle(
                                                fontWeight = if (isSubmittedLabel || isPersonName) FontWeight.Bold else FontWeight.Normal,
                                                color = if (isSubmittedLabel) Color(0xFF1F497D) else Color(0xFF1E293B),
                                                fontSize = if (isSubmittedLabel) 11.5.sp else 11.sp
                                            )
                                            withStyle(lineStyle) {
                                                append(line)
                                            }
                                        }
                                    }
                                    Text(
                                        text = annotatedCellText,
                                        modifier = Modifier.fillMaxWidth(),
                                        lineHeight = 15.sp,
                                        textAlign = cellAlignment
                                    )
                                } else {
                                    val isDateCol = numCols == 5 && cIdx == 2
                                    Text(
                                        text = cell.text.ifEmpty { if (isEditing) "—" else "" },
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontWeight = cellWeight,
                                            fontSize = if (isHeaderCell) (cellFontSize.value + 0.5f).sp else (if (isDateCol) 8.5.sp else cellFontSize),
                                            lineHeight = cellLineHeight
                                        ),
                                        softWrap = !isDateCol,
                                        maxLines = if (isDateCol) 1 else Int.MAX_VALUE,
                                        color = if (cell.text.isEmpty() && isEditing) {
                                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                                        } else {
                                            cellFg
                                        },
                                        textAlign = cellAlignment,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }

                        if (isEditing && onDeleteRow != null && table.rows.size > 1 && rIdx > 0) {
                            IconButton(
                                onClick = { onDeleteRow(rIdx) },
                                modifier = Modifier.size(24.dp).padding(2.dp)
                            ) {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = "Delete Row",
                                    modifier = Modifier.size(12.dp),
                                    tint = MaterialTheme.colorScheme.error.copy(alpha = 0.7f)
                                )
                            }
                        }
                    }
                }
            }

            if (needsHorizontalScroll) {
                Text(
                    text = "◀ Swipe table horizontally to see all $numCols columns ▶",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }

            if (isEditing && onAddRow != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .clickable(onClick = onAddRow)
                        .padding(vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Add Row", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }
}

@Composable
private fun DocumentImageItem(
    element: WordBodyElement.ImageElement,
    fitToScreen: Boolean = true
) {
    val context = LocalContext.current
    var isImageError by remember { mutableStateOf(false) }

    val fileModel = remember(element.imageUri) {
        try {
            val uri = Uri.parse(element.imageUri)
            if (uri.scheme == "file") {
                val f = File(uri.path ?: "")
                if (f.exists()) f else uri
            } else {
                uri
            }
        } catch (t: Throwable) {
            element.imageUri
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        contentAlignment = when (element.alignment) {
            TextAlignment.LEFT -> Alignment.CenterStart
            TextAlignment.RIGHT -> Alignment.CenterEnd
            else -> Alignment.Center
        }
    ) {
        if (isImageError) {
            Column(
                modifier = Modifier
                    .fillMaxWidth(0.65f)
                    .height(130.dp)
                    .background(Color(0xFFF1F5F9), RoundedCornerShape(8.dp))
                    .padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Image,
                    contentDescription = "Image Placeholder",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.size(36.dp)
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Embedded Image",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            val maxW = (element.widthDp.takeIf { it in 60..380 } ?: 260).dp
            val maxH = (element.heightDp.takeIf { it in 40..420 } ?: 260).dp
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(fileModel)
                    .crossfade(true)
                    .build(),
                contentDescription = element.caption ?: "Embedded Document Image",
                onError = { isImageError = true },
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .sizeIn(maxWidth = maxW, maxHeight = maxH),
                contentScale = ContentScale.Fit
            )
        }
    }
}

data class DocumentPage(
    val pageNumber: Int,
    val elements: List<IndexedDocElement>
)

data class IndexedDocElement(
    val globalIndex: Int,
    val paragraphIndex: Int,
    val element: WordBodyElement
)

internal fun paginateDocumentElements(bodyElements: List<WordBodyElement>): List<DocumentPage> {
    if (bodyElements.isEmpty()) {
        return listOf(
            DocumentPage(
                pageNumber = 1,
                elements = listOf(
                    IndexedDocElement(
                        globalIndex = 0,
                        paragraphIndex = 0,
                        element = WordBodyElement.ParagraphElement(Paragraph())
                    )
                )
            )
        )
    }

    val pages = mutableListOf<DocumentPage>()
    val currentElements = mutableListOf<IndexedDocElement>()
    var pIndex = 0
    var pageCounter = 1

    var firstHardBreakSeen = false
    var secondHardBreakSeen = false

    fun commitCurrentPageIfMeaningful() {
        val hasMeaningful = currentElements.any { item ->
            when (val elem = item.element) {
                is WordBodyElement.TableElement -> true
                is WordBodyElement.ImageElement -> true
                is WordBodyElement.ParagraphElement -> elem.paragraph.getPlainText().isNotBlank()
                else -> false
            }
        }
        if (hasMeaningful) {
            pages.add(DocumentPage(pageCounter++, currentElements.toList()))
        }
        currentElements.clear()
    }

    for (elemIndex in bodyElements.indices) {
        val element = bodyElements[elemIndex]
        val currentPIndex = if (element is WordBodyElement.ParagraphElement) pIndex++ else -1

        // Explicit Page Break element: ends current page and begins next page
        if (element is WordBodyElement.PageBreakElement) {
            commitCurrentPageIfMeaningful()
            if (!firstHardBreakSeen) firstHardBreakSeen = true
            else if (!secondHardBreakSeen) secondHardBreakSeen = true
            continue
        }

        // Section 1: Cover Page - Elements before first hard page break never split!
        if (!firstHardBreakSeen) {
            currentElements.add(IndexedDocElement(elemIndex, currentPIndex, element))
            continue
        }

        // Section 2: Index Page - Elements before second hard page break never split!
        if (!secondHardBreakSeen) {
            currentElements.add(IndexedDocElement(elemIndex, currentPIndex, element))
            continue
        }

        // Section 3: Practicals
        val paraTxt = (element as? WordBodyElement.ParagraphElement)?.paragraph?.getPlainText()?.trim() ?: ""
        val tableFirstText = (element as? WordBodyElement.TableElement)?.table?.rows?.firstOrNull()?.cells?.firstOrNull()?.text?.trim() ?: ""
        val isCodeBlock = (element as? WordBodyElement.TableElement)?.table?.isCodeBlock == true ||
            (element is WordBodyElement.TableElement && (tableFirstText.contains("#include") || tableFirstText.contains("int main") || tableFirstText.contains("void ")))

        val isPracticalTitle = !isCodeBlock && (
            (element is WordBodyElement.TableElement && tableFirstText.startsWith("PRACTICAL ", ignoreCase = true)) ||
            (element is WordBodyElement.ParagraphElement && (
                paraTxt.startsWith("Program ", ignoreCase = true) ||
                paraTxt.startsWith("Practical ", ignoreCase = true) ||
                paraTxt.startsWith("PRACTICAL ", ignoreCase = true)
            ))
        )

        if (isPracticalTitle) {
            commitCurrentPageIfMeaningful()
        }

        // Table with hasPageBreakBefore
        if (element is WordBodyElement.TableElement && element.table.hasPageBreakBefore) {
            commitCurrentPageIfMeaningful()
        }

        // Paragraph with hasPageBreakBefore
        if (element is WordBodyElement.ParagraphElement && element.paragraph.hasPageBreakBefore) {
            commitCurrentPageIfMeaningful()
        }

        // Large Code Block split: if code has >= 73 lines, Word flows it to a separate page so it doesn't cram with Title & Algo!
        if (isCodeBlock) {
            val tblElem = element as? WordBodyElement.TableElement
            val codeLines = tblElem?.table?.rows?.firstOrNull()?.cells?.firstOrNull()?.text?.lines()?.size ?: 1
            if (codeLines >= 73) {
                val hasContentBefore = currentElements.any { item ->
                    item.element is WordBodyElement.TableElement || (item.element is WordBodyElement.ParagraphElement && item.element.paragraph.getPlainText().isNotBlank())
                }
                if (hasContentBefore) {
                    commitCurrentPageIfMeaningful()
                }
            }
        }

        // Break before Output/Image if the current practical page already contains Aim or Code
        val isOutputSection = (element is WordBodyElement.ParagraphElement && element.paragraph.getPlainText().trim().startsWith("Output:", ignoreCase = true)) ||
            (element is WordBodyElement.ImageElement)
        if (isOutputSection) {
            val hasCodeOrAim = currentElements.any { item ->
                when (val e = item.element) {
                    is WordBodyElement.TableElement -> e.table.isCodeBlock || e.table.rows.size > 0
                    is WordBodyElement.ParagraphElement -> {
                        val t = e.paragraph.getPlainText().trim()
                        t.startsWith("AIM", ignoreCase = true) || t.startsWith("ALGORITHM", ignoreCase = true) || t.startsWith("Step", ignoreCase = true)
                    }
                    else -> false
                }
            }
            if (hasCodeOrAim) {
                commitCurrentPageIfMeaningful()
            }
        }

        currentElements.add(IndexedDocElement(elemIndex, currentPIndex, element))
    }

    commitCurrentPageIfMeaningful()

    if (pages.isEmpty()) {
        pages.add(DocumentPage(1, currentElements.toList()))
    }

    return pages
}
