package com.HrshD1eux.DocLite.ui.screens.excel

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.Dp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Functions
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.SaveAs
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.TextButton
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.HrshD1eux.DocLite.core.utils.DocumentPrintHelper
import com.HrshD1eux.DocLite.models.Sheet
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExcelEditorScreen(
    viewModel: ExcelViewModel,
    fileUri: Uri,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var showOverflowMenu by remember { mutableStateOf(false) }

    val saveAsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    ) { targetUri ->
        if (targetUri != null) {
            viewModel.saveSpreadsheetAs(targetUri)
        }
    }

    LaunchedEffect(fileUri) {
        viewModel.loadSpreadsheet(fileUri)
    }

    LaunchedEffect((state as? ExcelUiState.Success)?.saveStatus) {
        val status = (state as? ExcelUiState.Success)?.saveStatus
        if (status != null) {
            snackbarHostState.showSnackbar(status)
            viewModel.consumeSaveStatus()
        }
    }

    LaunchedEffect((state as? ExcelUiState.Success)?.needsSaveAsPrompt) {
        val success = state as? ExcelUiState.Success
        if (success?.needsSaveAsPrompt == true) {
            viewModel.consumeSaveAsPrompt()
            val baseName = success.document.title.substringBeforeLast(".").ifBlank { "Spreadsheet" } + ".xlsx"
            saveAsLauncher.launch(baseName)
        }
    }

    val passwordState = state as? ExcelUiState.PasswordRequired
    if (passwordState != null) {
        val dummyFile = remember(passwordState.uri) {
            com.HrshD1eux.DocLite.models.DocumentFile(
                id = passwordState.uri.toString(),
                name = passwordState.uri.lastPathSegment ?: "Protected Spreadsheet",
                path = passwordState.uri.path ?: "",
                uriString = passwordState.uri.toString(),
                sizeBytes = 0,
                lastModified = System.currentTimeMillis(),
                format = com.HrshD1eux.DocLite.models.DocumentFormat.EXCEL,
                isPasswordProtected = true
            )
        }
        com.HrshD1eux.DocLite.ui.components.PasswordPromptDialog(
            file = dummyFile,
            onDismiss = onBack,
            onUnlock = { password ->
                viewModel.loadSpreadsheet(passwordState.uri, password)
            },
            errorMessage = passwordState.errorMessage
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    val title = (state as? ExcelUiState.Success)?.document?.title ?: "Excel Editor"
                    Text(
                        text = title,
                        maxLines = 1,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    val successState = state as? ExcelUiState.Success
                    if (successState != null) {
                        val canSave = !successState.document.hasUnrecognizedElements
                        IconButton(
                            onClick = viewModel::saveSpreadsheet,
                            enabled = canSave
                        ) {
                            Icon(
                                Icons.Default.Save,
                                contentDescription = "Save Spreadsheet",
                                tint = if (canSave) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                            )
                        }
                        Box {
                            IconButton(onClick = { showOverflowMenu = true }) {
                                Icon(Icons.Default.MoreVert, contentDescription = "More Options")
                            }
                            DropdownMenu(
                                expanded = showOverflowMenu,
                                onDismissRequest = { showOverflowMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Print Sheet") },
                                    leadingIcon = { Icon(Icons.Default.Print, contentDescription = null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        scope.launch {
                                            DocumentPrintHelper.printSpreadsheet(
                                                context = context,
                                                document = successState.document,
                                                activeSheetIndex = successState.activeSheetIndex
                                            )
                                        }
                                    }
                                )
                                if (canSave) {
                                    DropdownMenuItem(
                                        text = { Text("Save As (.xlsx)") },
                                        leadingIcon = { Icon(Icons.Default.SaveAs, contentDescription = null) },
                                        onClick = {
                                            showOverflowMenu = false
                                            val baseName = successState.document.title.substringBeforeLast(".").ifBlank { "Spreadsheet" } + ".xlsx"
                                            saveAsLauncher.launch(baseName)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        modifier = modifier
    ) { innerPadding ->
        when (val uiState = state) {
            is ExcelUiState.Loading, is ExcelUiState.PasswordRequired -> {
                Box(
                    modifier = Modifier.fillMaxSize().padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }

            is ExcelUiState.Error -> {
                AlertDialog(
                    onDismissRequest = onBack,
                    title = { Text("Unsupported or corrupted file format") },
                    text = { Text(uiState.message) },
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
                    Text(text = uiState.message, color = MaterialTheme.colorScheme.error)
                }
            }

            is ExcelUiState.Success -> {
                val activeSheet = uiState.document.sheets.getOrNull(uiState.activeSheetIndex)
                    ?: Sheet("Sheet1")

                val colScrollState = rememberScrollState()
                
                // State for resizing columns and rows, and for clean grid zoom + formula focus
                val colWidths = remember { mutableStateMapOf<Int, Dp>() }
                val rowHeights = remember { mutableStateMapOf<Int, Dp>() }
                var scale by remember { mutableFloatStateOf(1f) }
                val formulaFocusRequester = remember { FocusRequester() }
                var showRenameDialog by remember { mutableStateOf(false) }
                var targetSheetForRename by remember { mutableStateOf(0) }
                var renameSheetInput by remember { mutableStateOf("") }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .imePadding()
                ) {
                    if (uiState.document.hasUnrecognizedElements) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            color = MaterialTheme.colorScheme.errorContainer
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Default.Info,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Read-Only: Spreadsheet contains unsupported visual elements (charts, drawing objects). Saving is disabled to prevent data loss.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    }
                    // Formula Bar Component
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        tonalElevation = 2.dp
                    ) {
                        Column(modifier = Modifier.padding(8.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                val cellName = "${Sheet.colIndexToName(uiState.selectedCol)}${uiState.selectedRow + 1}"
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    modifier = Modifier.padding(end = 8.dp)
                                ) {
                                    Text(
                                        text = cellName,
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }

                                OutlinedTextField(
                                    value = uiState.formulaInput,
                                    onValueChange = viewModel::updateFormulaInput,
                                    placeholder = { Text("Enter text or formula (=SUM...)") },
                                    singleLine = true,
                                    trailingIcon = {
                                        IconButton(onClick = viewModel::applyCellEdit) {
                                            Icon(Icons.Default.Check, contentDescription = "Apply")
                                        }
                                    },
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                    keyboardActions = KeyboardActions(onDone = { viewModel.applyCellEdit() }),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                                        unfocusedContainerColor = MaterialTheme.colorScheme.surface
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .focusRequester(formulaFocusRequester)
                                        .testTag("excel_formula_input")
                                )
                            }

                            // Quick Formula Helper Bar
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                            ) {
                                listOf("SUM", "AVERAGE", "MIN", "MAX", "COUNT", "IF", "VLOOKUP", "INDEX", "MATCH", "ROUND", "CONCAT", "TODAY").forEach { fn ->
                                    AssistChip(
                                        onClick = { viewModel.insertFormulaSnippet(fn) },
                                        label = { Text("=$fn") },
                                        leadingIcon = { Icon(Icons.Default.Functions, contentDescription = fn, modifier = Modifier.size(16.dp)) }
                                    )
                                }
                            }
                        }
                    }

                    // Row & Column Controls
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Rows: ${activeSheet.rowCount} | Cols: ${activeSheet.colCount}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = { scale = (scale * 1.15f).coerceIn(0.65f, 2.2f) }) {
                                Icon(Icons.Default.ZoomIn, contentDescription = "Zoom In", tint = MaterialTheme.colorScheme.primary)
                            }
                            Text(
                                text = "${(scale * 100).toInt()}%",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .clickable { scale = 1f }
                                    .padding(horizontal = 4.dp)
                            )
                            IconButton(onClick = { scale = (scale / 1.15f).coerceIn(0.65f, 2.2f) }) {
                                Icon(Icons.Default.ZoomOut, contentDescription = "Zoom Out", tint = MaterialTheme.colorScheme.primary)
                            }
                            IconButton(onClick = { viewModel.insertRow() }) {
                                Icon(Icons.Default.Add, contentDescription = "Add Row", tint = MaterialTheme.colorScheme.primary)
                            }
                            IconButton(onClick = { viewModel.deleteRow() }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete Row", tint = MaterialTheme.colorScheme.error)
                            }
                            IconButton(onClick = { viewModel.insertColumn() }) {
                                Icon(Icons.Default.Add, contentDescription = "Add Column", tint = MaterialTheme.colorScheme.secondary)
                            }
                            IconButton(onClick = { viewModel.deleteColumn() }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete Column", tint = MaterialTheme.colorScheme.error.copy(alpha = 0.7f))
                            }
                        }
                    }

                    // Grid View Sheet Canvas (zooms true cell dimensions so 2D scroll & headers stay crisp and bounded)
                    Card(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(8.dp)
                            .pointerInput(Unit) {
                                awaitEachGesture {
                                    awaitFirstDown(requireUnconsumed = false)
                                    do {
                                        val event = awaitPointerEvent()
                                        if (event.changes.size > 1) {
                                            val zoomChange = event.calculateZoom()
                                            if (zoomChange != 1f) {
                                                scale = (scale * zoomChange).coerceIn(0.65f, 2.2f)
                                                event.changes.forEach { if (it.positionChanged()) it.consume() }
                                            }
                                        }
                                    } while (event.changes.any { it.pressed })
                                }
                            },
                        shape = RoundedCornerShape(8.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                            val density = androidx.compose.ui.platform.LocalDensity.current
                            val viewportWidthDp = maxWidth
                            val rowHeaderWidth = (44f * scale).dp
                            val colHeaderHeight = (32f * scale).dp
                            val resizeHandleWidth = 10.dp

                            val colWidthList = remember(activeSheet.colCount, colWidths.size, scale) {
                                (0 until activeSheet.colCount).map { c ->
                                    ((colWidths[c] ?: 100.dp) * scale) + resizeHandleWidth
                                }
                            }

                            val scrollOffsetDp = with(density) { colScrollState.value.toDp() }

                            var accumulatedWidth = 0.dp
                            var startCol = 0
                            var endCol = (activeSheet.colCount - 1).coerceAtLeast(0)

                            for (c in 0 until activeSheet.colCount) {
                                val w = colWidthList[c]
                                if (accumulatedWidth + w < scrollOffsetDp) {
                                    startCol = c + 1
                                }
                                if (accumulatedWidth > scrollOffsetDp + viewportWidthDp) {
                                    endCol = c
                                    break
                                }
                                accumulatedWidth += w
                            }

                            val safeStartCol = (startCol - 2).coerceAtLeast(0)
                            val safeEndCol = (endCol + 2).coerceAtMost(activeSheet.colCount - 1)

                            val leadingWidth = (0 until safeStartCol).fold(0.dp) { acc, c -> acc + colWidthList[c] }
                            val trailingWidth = ((safeEndCol + 1) until activeSheet.colCount).fold(0.dp) { acc, c -> acc + colWidthList[c] }

                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .horizontalScroll(colScrollState)
                            ) {
                                @OptIn(ExperimentalFoundationApi::class)
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    // Sticky Column Headers Row (A, B, C...)
                                    stickyHeader {
                                        Row(
                                            modifier = Modifier
                                                .background(MaterialTheme.colorScheme.primaryContainer)
                                                .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .width(rowHeaderWidth)
                                                    .height(colHeaderHeight)
                                                    .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(" ", style = MaterialTheme.typography.labelSmall)
                                            }

                                            if (leadingWidth > 0.dp) {
                                                Spacer(modifier = Modifier.width(leadingWidth))
                                            }

                                            for (c in safeStartCol..safeEndCol) {
                                                val baseColWidth = colWidths[c] ?: 100.dp
                                                val scaledColWidth = baseColWidth * scale
                                                Row(
                                                    modifier = Modifier
                                                        .height(colHeaderHeight)
                                                        .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant)
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .width(scaledColWidth)
                                                            .height(colHeaderHeight),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Text(
                                                            text = Sheet.colIndexToName(c),
                                                            style = MaterialTheme.typography.labelMedium.copy(
                                                                fontWeight = FontWeight.Bold,
                                                                fontSize = (12f * scale).coerceIn(9f, 20f).sp
                                                            ),
                                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                                        )
                                                    }
                                                    Box(
                                                        modifier = Modifier
                                                            .width(resizeHandleWidth)
                                                            .height(colHeaderHeight)
                                                            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                                            .pointerInput(c, scale) {
                                                                detectDragGestures { change, dragAmount ->
                                                                    change.consume()
                                                                    val deltaDp = (dragAmount.x / density.density / scale).dp
                                                                    colWidths[c] = (baseColWidth + deltaDp).coerceAtLeast(40.dp)
                                                                }
                                                            }
                                                    )
                                                }
                                            }

                                            if (trailingWidth > 0.dp) {
                                                Spacer(modifier = Modifier.width(trailingWidth))
                                            }
                                        }
                                    }

                                    // Data Rows (1, 2, 3...)
                                    items(activeSheet.rowCount) { r ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            val baseHeight = rowHeights[r] ?: 38.dp
                                            val currentHeight = baseHeight * scale
                                            Column(
                                                modifier = Modifier
                                                    .width(rowHeaderWidth)
                                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                                    .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .width(rowHeaderWidth)
                                                        .height(currentHeight),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(
                                                        text = "${r + 1}",
                                                        style = MaterialTheme.typography.labelSmall.copy(
                                                            fontWeight = FontWeight.Bold,
                                                            fontSize = (11f * scale).coerceIn(8f, 18f).sp
                                                        ),
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                Box(
                                                    modifier = Modifier
                                                        .width(rowHeaderWidth)
                                                        .height(6.dp)
                                                        .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                                        .pointerInput(r, scale) {
                                                            detectDragGestures { change, dragAmount ->
                                                                change.consume()
                                                                val deltaDp = (dragAmount.y / density.density / scale).dp
                                                                rowHeights[r] = (baseHeight + deltaDp).coerceAtLeast(24.dp)
                                                            }
                                                        }
                                                )
                                            }

                                            if (leadingWidth > 0.dp) {
                                                Spacer(modifier = Modifier.width(leadingWidth))
                                            }

                                            for (c in safeStartCol..safeEndCol) {
                                                val isSelected = r == uiState.selectedRow && c == uiState.selectedCol
                                                val cell = activeSheet.getCell(r, c)
                                                val currentWidth = ((colWidths[c] ?: 100.dp) * scale) + resizeHandleWidth

                                                @OptIn(ExperimentalFoundationApi::class)
                                                Box(
                                                    modifier = Modifier
                                                        .width(currentWidth)
                                                        .height(currentHeight + 6.dp)
                                                        .background(
                                                            if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                                                            else cell.format.getBgColor()
                                                        )
                                                        .border(
                                                            width = if (isSelected) 2.dp else 0.5.dp,
                                                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                                        )
                                                        .combinedClickable(
                                                            onClick = {
                                                                if (isSelected) {
                                                                    formulaFocusRequester.requestFocus()
                                                                } else {
                                                                    viewModel.selectCell(r, c)
                                                                }
                                                            },
                                                            onDoubleClick = {
                                                                viewModel.selectCell(r, c)
                                                                formulaFocusRequester.requestFocus()
                                                            }
                                                        )
                                                        .padding(horizontal = 6.dp),
                                                    contentAlignment = Alignment.CenterStart
                                                ) {
                                                    Text(
                                                        text = cell.displayValue,
                                                        style = MaterialTheme.typography.bodyMedium.copy(
                                                            fontWeight = if (cell.format.isBold) FontWeight.Bold else FontWeight.Normal,
                                                            fontSize = (13f * scale).coerceIn(9f, 24f).sp
                                                        ),
                                                        color = cell.format.getTextColor(),
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }

                                            if (trailingWidth > 0.dp) {
                                                Spacer(modifier = Modifier.width(trailingWidth))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Multi-Sheet Tabs Bar
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        tonalElevation = 3.dp,
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            uiState.document.sheets.forEachIndexed { index, sheet ->
                                val isActive = index == uiState.activeSheetIndex
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (isActive) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                                    modifier = Modifier.clickable { viewModel.switchSheet(index) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = sheet.name,
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal
                                            ),
                                            color = if (isActive) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                                        )
                                        if (isActive) {
                                            IconButton(
                                                onClick = {
                                                    targetSheetForRename = index
                                                    renameSheetInput = sheet.name
                                                    showRenameDialog = true
                                                },
                                                modifier = Modifier.size(24.dp).padding(start = 4.dp)
                                            ) {
                                                Icon(Icons.Default.Edit, contentDescription = "Rename Sheet", modifier = Modifier.size(13.dp))
                                            }
                                            if (uiState.document.sheets.size > 1) {
                                                IconButton(
                                                    onClick = { viewModel.deleteSheet(index) },
                                                    modifier = Modifier.size(24.dp).padding(start = 2.dp)
                                                ) {
                                                    Icon(Icons.Default.Close, contentDescription = "Delete Sheet", modifier = Modifier.size(13.dp))
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            IconButton(
                                onClick = { viewModel.addSheet() },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(Icons.Default.Add, contentDescription = "Add Sheet", tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }

                    if (showRenameDialog) {
                        AlertDialog(
                            onDismissRequest = { showRenameDialog = false },
                            title = { Text("Rename Sheet") },
                            text = {
                                OutlinedTextField(
                                    value = renameSheetInput,
                                    onValueChange = { renameSheetInput = it },
                                    label = { Text("Sheet Name") },
                                    singleLine = true
                                )
                            },
                            confirmButton = {
                                TextButton(
                                    onClick = {
                                        viewModel.renameSheet(targetSheetForRename, renameSheetInput)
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
                }
            }
        }
    }
}

