package com.HrshD1eux.DocLite.ui.screens.pdf

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Note
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AutoFixNormal
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.FormatUnderlined
import androidx.compose.material.icons.filled.Highlight
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.TextFields
import android.content.ClipboardManager
import android.content.ClipData
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.SaveAs
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.HrshD1eux.DocLite.models.AnnotationType
import com.HrshD1eux.DocLite.models.DocumentFile
import com.HrshD1eux.DocLite.models.DocumentFormat
import com.HrshD1eux.DocLite.models.DrawingPoint
import com.HrshD1eux.DocLite.models.PdfAnnotation
import com.HrshD1eux.DocLite.ui.components.PasswordPromptDialog
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfAnnotatorScreen(
    viewModel: PdfViewModel,
    fileUri: Uri,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    // Chrome & Navigation Controls
    var controlsVisible by remember { mutableStateOf(true) }
    var showStickyNoteDialog by remember { mutableStateOf(false) }
    var showJumpToPageDialog by remember { mutableStateOf(false) }
    var noteText by remember { mutableStateOf("") }
    var selectedNoteForInspection by remember { mutableStateOf<PdfAnnotation?>(null) }
    var selectedMarkupForDelete by remember { mutableStateOf<PdfAnnotation?>(null) }
    var stickyNoteTarget by remember { mutableStateOf<Pair<Int, Pair<Float, Float>>?>(null) }

    // Lazy list and current page detection
    val listState = rememberLazyListState()
    var textInspectionPageIndex by remember { mutableStateOf<Int?>(null) }
    var inspectingPageText by remember { mutableStateOf<String?>(null) }
    var isLoadingPageText by remember { mutableStateOf(false) }

    val openTextInspection: (Int) -> Unit = { pageIndex ->
        textInspectionPageIndex = pageIndex
        isLoadingPageText = true
        inspectingPageText = null
        scope.launch {
            inspectingPageText = viewModel.getPageText(pageIndex)
            isLoadingPageText = false
        }
    }
    val visiblePageIndex by remember {
        derivedStateOf { listState.firstVisibleItemIndex }
    }

    // Floating Page Pill auto-hide timer
    var isPillVisible by remember { mutableStateOf(false) }
    val isScrolling = listState.isScrollInProgress

    LaunchedEffect(isScrolling, visiblePageIndex, controlsVisible) {
        if (isScrolling || controlsVisible) {
            isPillVisible = true
        } else {
            delay(1800)
            isPillVisible = false
        }
    }

    // Zoom & Pan state
    var scale by remember { mutableFloatStateOf(1f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }

    // Document loading
    LaunchedEffect(fileUri) {
        viewModel.openPdf(fileUri)
    }

    // Snackbar notifications
    LaunchedEffect((state as? PdfUiState.Success)?.statusMessage) {
        val msg = (state as? PdfUiState.Success)?.statusMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    var showPdfMenu by remember { mutableStateOf(false) }
    val savePdfAsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { targetUri ->
        if (targetUri != null) {
            viewModel.saveAnnotatedPdfAs(targetUri)
        }
    }

    // Sync currentPageIndex in ViewModel as user scrolls
    LaunchedEffect(visiblePageIndex) {
        viewModel.goToPage(visiblePageIndex)
    }

    // Viewer Canvas Theme
    val isDark = isSystemInDarkTheme()
    val canvasBgColor = if (isDark) Color(0xFF1E1F22) else Color(0xFFE9ECF0)

    // Password Required Prompt Dialog
    val passwordState = state as? PdfUiState.PasswordRequired
    if (passwordState != null) {
        val dummyFile = remember(passwordState.uri) {
            DocumentFile(
                id = passwordState.uri.toString(),
                name = passwordState.uri.lastPathSegment ?: "Protected Document",
                path = passwordState.uri.path ?: "",
                uriString = passwordState.uri.toString(),
                sizeBytes = 0,
                lastModified = System.currentTimeMillis(),
                format = DocumentFormat.PDF,
                isPasswordProtected = true
            )
        }
        PasswordPromptDialog(
            file = dummyFile,
            onDismiss = onBack,
            onUnlock = { password ->
                viewModel.openPdf(passwordState.uri, password)
            },
            errorMessage = passwordState.errorMessage
        )
    }

    // Inspect / Delete Sticky Note Dialog
    if (selectedNoteForInspection != null) {
        val note = selectedNoteForInspection!!
        AlertDialog(
            onDismissRequest = { selectedNoteForInspection = null },
            title = { Text("Sticky Note") },
            text = { Text(note.noteText) },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteAnnotation(note.id)
                        selectedNoteForInspection = null
                    }
                ) {
                    Text("Delete Note", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { selectedNoteForInspection = null }) {
                    Text("Close")
                }
            }
        )
    }

    // Delete Highlight / Underline Confirmation Dialog
    if (selectedMarkupForDelete != null) {
        val target = selectedMarkupForDelete!!
        val label = if (target.type == AnnotationType.UNDERLINE) "Underline" else "Highlight"
        AlertDialog(
            onDismissRequest = { selectedMarkupForDelete = null },
            title = { Text("Remove $label") },
            text = { Text("Delete this $label from page ${target.pageIndex + 1}?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteAnnotation(target.id)
                        selectedMarkupForDelete = null
                    }
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { selectedMarkupForDelete = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Add Sticky Note Dialog
    if (showStickyNoteDialog) {
        val targetPage = stickyNoteTarget?.first ?: visiblePageIndex
        val targetCoords = stickyNoteTarget?.second ?: (0.65f to 0.12f)
        AlertDialog(
            onDismissRequest = {
                showStickyNoteDialog = false
                stickyNoteTarget = null
            },
            title = { Text("Add Sticky Note to Page ${targetPage + 1}") },
            text = {
                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    label = { Text("Note content") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sticky_note_input")
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (noteText.isNotBlank()) {
                            viewModel.addStickyNoteAnnotation(
                                pageIndex = targetPage,
                                text = noteText,
                                boundsLeftRatio = targetCoords.first,
                                boundsTopRatio = targetCoords.second
                            )
                        }
                        showStickyNoteDialog = false
                        stickyNoteTarget = null
                        noteText = ""
                    }
                ) {
                    Text("Save Note")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showStickyNoteDialog = false
                        stickyNoteTarget = null
                    }
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    // Jump to Page Dialog
    if (showJumpToPageDialog && state is PdfUiState.Success) {
        val totalPages = (state as PdfUiState.Success).pageCount
        var targetPageText by remember { mutableStateOf((visiblePageIndex + 1).toString()) }
        var sliderValue by remember { mutableFloatStateOf((visiblePageIndex + 1).toFloat()) }

        AlertDialog(
            onDismissRequest = { showJumpToPageDialog = false },
            title = { Text("Jump to Page") },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "Page ${sliderValue.toInt()} of $totalPages",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Slider(
                        value = sliderValue,
                        onValueChange = {
                            sliderValue = it
                            targetPageText = it.toInt().toString()
                        },
                        valueRange = 1f..totalPages.toFloat().coerceAtLeast(1f),
                        steps = (totalPages - 2).coerceAtLeast(0)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = targetPageText,
                        onValueChange = { input ->
                            targetPageText = input.filter { it.isDigit() }
                            targetPageText.toIntOrNull()?.let { p ->
                                sliderValue = p.coerceIn(1, totalPages).toFloat()
                            }
                        },
                        label = { Text("Page Number (1 - $totalPages)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val p = targetPageText.toIntOrNull()?.coerceIn(1, totalPages) ?: (visiblePageIndex + 1)
                        scope.launch {
                            listState.animateScrollToItem((p - 1).coerceAtLeast(0))
                        }
                        showJumpToPageDialog = false
                    }
                ) {
                    Text("Jump")
                }
            },
            dismissButton = {
                TextButton(onClick = { showJumpToPageDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(canvasBgColor)
    ) {
        when (val uiState = state) {
            is PdfUiState.Loading -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            }

            is PdfUiState.PasswordRequired -> {
                // Password prompt is active in dialog above
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            }

            is PdfUiState.Error -> {
                Box(
                    modifier = Modifier.fillMaxSize().padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = uiState.message,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyLarge
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        TextButton(onClick = onBack) {
                            Text("Go Back")
                        }
                    }
                }
            }

            is PdfUiState.Success -> {
                val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
                val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                var viewportWidthPx by remember { mutableIntStateOf(1080) }
                var viewportWindowBounds by remember { mutableStateOf<Rect?>(null) }
                val pageWindowBounds = remember(uiState.uri) { mutableStateMapOf<Int, Rect>() }
                val tilePaint = remember {
                    android.graphics.Paint(
                        android.graphics.Paint.ANTI_ALIAS_FLAG or android.graphics.Paint.FILTER_BITMAP_FLAG
                    )
                }
                var isDraggingTextSelection by remember { mutableStateOf(false) }
                val isSingleFingerDragBlocked by rememberUpdatedState(
                    uiState.isEraserMode ||
                        (uiState.isAnnotationMode && (
                            uiState.selectedAnnotationTool == AnnotationType.FREE_DRAW ||
                                uiState.selectedAnnotationTool == AnnotationType.HIGHLIGHT ||
                                uiState.selectedAnnotationTool == AnnotationType.UNDERLINE
                            )) ||
                        uiState.isTextSelectionMode ||
                        isDraggingTextSelection
                )

                val targetRenderWidthPx = remember(viewportWidthPx) {
                    (viewportWidthPx.coerceAtLeast(1080) * 1.35f).toInt().coerceIn(1350, 1950)
                }

                // Reactive tiled PDFium vector rendering across pinch zoom (115%-2000%), pan, and vertical scroll
                LaunchedEffect(uiState.uri) {
                    snapshotFlow {
                        val visibleIndices = listState.layoutInfo.visibleItemsInfo.mapTo(HashSet()) { it.index }
                        @Suppress("UNUSED_VARIABLE")
                        val scrollTracker = listState.firstVisibleItemScrollOffset
                        @Suppress("UNUSED_VARIABLE")
                        val panTracker = panOffset
                        buildVisibleTileRequests(
                            scale = scale,
                            viewportWidthPx = viewportWidthPx,
                            viewportBounds = viewportWindowBounds,
                            visibleIndices = visibleIndices,
                            pageBounds = pageWindowBounds
                        )
                    }
                        .distinctUntilChanged()
                        .conflate()
                        .collect { requests ->
                            if (requests.isEmpty()) {
                                viewModel.clearActiveTiles()
                            } else {
                                viewModel.renderVisibleTiles(requests)
                            }
                        }
                }

                // Untransformed viewport host handles bounds measurement & multi-touch gestures up to 2000%
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .onGloballyPositioned { coords ->
                            viewportWindowBounds = coords.boundsInWindow()
                        }
                        .onSizeChanged { newSize ->
                            if (newSize.width > 0) {
                                viewportWidthPx = newSize.width
                            }
                        }
                        // Double-tap zoom and single-tap controls toggle
                        .pointerInput(uiState.isAnnotationMode, uiState.isSearchActive, uiState.isTextSelectionMode) {
                            detectTapGestures(
                                onTap = {
                                    if (uiState.activeTextSelection != null) {
                                        viewModel.clearTextSelection()
                                    } else if (!uiState.isAnnotationMode && !uiState.isSearchActive && !uiState.isTextSelectionMode) {
                                        controlsVisible = !controlsVisible
                                    }
                                },
                                onDoubleTap = { tapOffset ->
                                    if (scale < 0.95f || scale > 1.05f) {
                                        scale = 1f
                                        panOffset = Offset.Zero
                                    } else {
                                        val newScale = 2.4f
                                        val maxX = (newScale - 1f) * size.width / 2f
                                        val maxY = (newScale - 1f) * size.height / 2f
                                        val targetX = ((size.width / 2f - tapOffset.x) * (newScale - 1f)).coerceIn(-maxX, maxX)
                                        val targetY = ((size.height / 2f - tapOffset.y) * (newScale - 1f)).coerceIn(-maxY, maxY)
                                        scale = newScale
                                        panOffset = Offset(targetX, targetY)
                                    }
                                }
                            )
                        }
                        // Multi-touch pinch zoom (45%..2000%) & full 2D pan (top, bottom, left, right)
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
                                            // Allow zooming out down to 45% and deep crisp PDFium tiled vector zoom up to 2000%
                                            val oldScale = scale
                                            val newScale = (oldScale * zoomChange).coerceIn(0.45f, 20.0f)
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
                                                val nextX = (panOffset.x * zoomRatio + focalShift.x + panChange.x).coerceIn(-maxX, maxX)
                                                val nextY = (panOffset.y * zoomRatio + focalShift.y + panChange.y).coerceIn(-maxY, maxY)
                                                Offset(nextX, nextY)
                                            }
                                            scale = newScale

                                            event.changes.forEach {
                                                if (it.positionChanged()) it.consume()
                                            }
                                        }
                                    } else if (scale > 1.05f && touchCount == 1 && !isSingleFingerDragBlocked) {
                                        // Single finger 2D pan when zoomed in: pan X and Y smoothly inside bounds
                                        // before handing vertical overflow cleanly to LazyColumn page scrolling
                                        val panChange = event.calculatePan()
                                        if (panChange != Offset.Zero) {
                                            val maxX = (scale - 1f) * size.width / 2f
                                            val maxY = (scale - 1f) * size.height / 2f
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

                                if (scale in 0.96f..1.04f) {
                                    scale = 1f
                                    panOffset = Offset.Zero
                                }
                            }
                        }
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                                translationX = panOffset.x
                                translationY = panOffset.y
                            }
                    ) {
                        LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 6.dp),
                        contentPadding = PaddingValues(
                            top = statusBarTop + if (controlsVisible) 60.dp else 8.dp,
                            bottom = navBarBottom + if (controlsVisible) 76.dp else 16.dp
                        )
                    ) {
                        items(uiState.pageCount) { pageIndex ->
                            val aspectRatioState = produceState(initialValue = 595f / 842f, pageIndex) {
                                value = viewModel.getPageAspectRatio(pageIndex)
                            }
                            val bitmapState = produceState<Bitmap?>(
                                initialValue = viewModel.getCachedPage(pageIndex, targetRenderWidthPx),
                                pageIndex,
                                targetRenderWidthPx
                            ) {
                                val cached = viewModel.getCachedPage(pageIndex, targetRenderWidthPx)
                                if (cached != null) {
                                    value = cached
                                }
                                val rendered = viewModel.getPage(pageIndex, targetRenderWidthPx)
                                if (rendered != null) {
                                    value = rendered
                                }
                            }
                            val bmp = bitmapState.value
                            val effectiveRatio = bmp?.let { it.width.toFloat() / it.height.toFloat() } ?: aspectRatioState.value

                            // Active freehand live stroke points for this page
                            val activeLiveStroke = remember { mutableStateListOf<DrawingPoint>() }

                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                                    .shadow(elevation = 2.dp, shape = RoundedCornerShape(2.dp)),
                                shape = RoundedCornerShape(2.dp),
                                colors = CardDefaults.cardColors(containerColor = Color.White)
                            ) {
                                BoxWithConstraints(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(effectiveRatio)
                                        .onGloballyPositioned { coords ->
                                            val bounds = coords.boundsInWindow()
                                            val prev = pageWindowBounds[pageIndex]
                                            if (prev == null ||
                                                abs(prev.left - bounds.left) > 1f ||
                                                abs(prev.top - bounds.top) > 1f ||
                                                abs(prev.width - bounds.width) > 1f ||
                                                abs(prev.height - bounds.height) > 1f
                                            ) {
                                                pageWindowBounds[pageIndex] = bounds
                                            }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    val containerWidth = maxWidth
                                    val containerHeight = maxHeight

                                    // Floating Select Text badge on top right of page
                                    if (!uiState.isAnnotationMode) {
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f),
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(6.dp)
                                                .clickable { openTextInspection(pageIndex) }
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(Icons.Default.TextFields, contentDescription = null, modifier = Modifier.size(12.dp), tint = MaterialTheme.colorScheme.primary)
                                                Spacer(modifier = Modifier.width(3.dp))
                                                Text("Text", style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = MaterialTheme.colorScheme.primary)
                                            }
                                        }
                                    }

                                    if (bmp != null) {
                                        // Remember ImageBitmap to prevent continuous object allocations
                                        val imageBitmap = remember(bmp) { bmp.asImageBitmap() }
                                        Image(
                                            bitmap = imageBitmap,
                                            contentDescription = "PDF Page ${pageIndex + 1}",
                                            contentScale = ContentScale.FillBounds,
                                            filterQuality = FilterQuality.High,
                                            modifier = Modifier.fillMaxSize()
                                        )

                                        // Subpixel-aligned High-DPI Vector Tile Overlay when zoomed in (>115%..2000%)
                                        val activeTile = uiState.activeTiles[pageIndex]
                                        if (scale > 1.15f && activeTile != null && !activeTile.bitmap.isRecycled) {
                                            Canvas(modifier = Modifier.fillMaxSize()) {
                                                val dstRect = android.graphics.RectF(
                                                    activeTile.leftRatio * size.width,
                                                    activeTile.topRatio * size.height,
                                                    activeTile.rightRatio * size.width,
                                                    activeTile.bottomRatio * size.height
                                                )
                                                drawIntoCanvas { canvas ->
                                                    canvas.nativeCanvas.drawBitmap(activeTile.bitmap, null, dstRect, tilePaint)
                                                }
                                            }
                                        }

                                        // Inline PDFium Character Selection Highlights
                                        val activeSel = uiState.activeTextSelection
                                        if (activeSel != null && activeSel.pageIndex == pageIndex && activeSel.rects.isNotEmpty()) {
                                            Canvas(modifier = Modifier.fillMaxSize()) {
                                                for (r in activeSel.rects) {
                                                    val leftPx = r.leftRatio * size.width
                                                    val topPx = r.topRatio * size.height
                                                    val wPx = ((r.rightRatio - r.leftRatio) * size.width).coerceAtLeast(2f)
                                                    val hPx = ((r.bottomRatio - r.topRatio) * size.height).coerceAtLeast(4f)
                                                    drawRect(
                                                        color = Color(0xFF1A73E8).copy(alpha = 0.28f),
                                                        topLeft = Offset(leftPx, topPx),
                                                        size = Size(wPx, hPx)
                                                    )
                                                }
                                                val firstRect = activeSel.rects.first()
                                                val lastRect = activeSel.rects.last()
                                                drawCircle(
                                                    color = Color(0xFF1A73E8),
                                                    radius = 5.dp.toPx(),
                                                    center = Offset(firstRect.leftRatio * size.width, firstRect.bottomRatio * size.height)
                                                )
                                                drawCircle(
                                                    color = Color(0xFF1A73E8),
                                                    radius = 5.dp.toPx(),
                                                    center = Offset(lastRect.rightRatio * size.width, lastRect.bottomRatio * size.height)
                                                )
                                            }
                                        }

                                        // Render Persisted Annotations for this page
                                        val pageAnnotations = uiState.annotations.filter { it.pageIndex == pageIndex }

                                        // 1. Highlighting (clickable in annotation mode to remove)
                                        pageAnnotations.filter { it.type == AnnotationType.HIGHLIGHT }.forEach { ann ->
                                            val leftOffset = containerWidth * ann.boundsLeftRatio
                                            val topOffset = containerHeight * ann.boundsTopRatio
                                            val highlightWidth = containerWidth * ann.boundsWidthRatio
                                            val highlightHeight = containerHeight * ann.boundsHeightRatio

                                            Box(
                                                modifier = Modifier
                                                    .offset(x = leftOffset, y = topOffset)
                                                    .size(width = highlightWidth, height = highlightHeight)
                                                    .background(
                                                        ann.getComposeColor().copy(alpha = 0.38f),
                                                        RoundedCornerShape(2.dp)
                                                    )
                                                    .then(
                                                        if (uiState.isAnnotationMode && !uiState.isEraserMode && uiState.selectedAnnotationTool == null) {
                                                            Modifier.clickable { selectedMarkupForDelete = ann }
                                                        } else Modifier
                                                    )
                                            )
                                        }

                                        // 1b. Underlines (clickable in annotation mode to remove)
                                        pageAnnotations.filter { it.type == AnnotationType.UNDERLINE }.forEach { ann ->
                                            val leftOffset = containerWidth * ann.boundsLeftRatio
                                            val topOffset = containerHeight * ann.boundsTopRatio
                                            val underlineWidth = containerWidth * ann.boundsWidthRatio
                                            val underlineHeight = (containerHeight * ann.boundsHeightRatio).coerceAtLeast(8.dp)

                                            Box(
                                                modifier = Modifier
                                                    .offset(x = leftOffset, y = topOffset)
                                                    .size(width = underlineWidth, height = underlineHeight)
                                                    .then(
                                                        if (uiState.isAnnotationMode && !uiState.isEraserMode && uiState.selectedAnnotationTool == null) {
                                                            Modifier.clickable { selectedMarkupForDelete = ann }
                                                        } else Modifier
                                                    ),
                                                contentAlignment = Alignment.BottomStart
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(2.dp)
                                                        .background(ann.getComposeColor())
                                                )
                                            }
                                        }

                                        // 2. Free Draw Paths
                                        val freeDrawAnnotations = pageAnnotations.filter { it.type == AnnotationType.FREE_DRAW && it.points.size >= 2 }
                                        if (freeDrawAnnotations.isNotEmpty() || activeLiveStroke.size >= 2) {
                                            Canvas(modifier = Modifier.fillMaxSize()) {
                                                // Draw saved strokes
                                                for (ann in freeDrawAnnotations) {
                                                    val path = Path()
                                                    val first = ann.points.first()
                                                    path.moveTo(first.xRatio * size.width, first.yRatio * size.height)
                                                    for (pt in ann.points.drop(1)) {
                                                        path.lineTo(pt.xRatio * size.width, pt.yRatio * size.height)
                                                    }
                                                    drawPath(
                                                        path = path,
                                                        color = ann.getComposeColor(),
                                                        style = Stroke(
                                                            width = ann.strokeWidthDp.dp.toPx(),
                                                            cap = StrokeCap.Round,
                                                            join = StrokeJoin.Round
                                                        )
                                                    )
                                                }

                                                // Draw live in-progress stroke using active swatch color
                                                if (activeLiveStroke.size >= 2) {
                                                    val liveColor = try {
                                                        Color(android.graphics.Color.parseColor(uiState.activeAnnotationColorHex))
                                                    } catch (_: Exception) {
                                                        Color(0xFFF44336)
                                                    }
                                                    val livePath = Path()
                                                    val first = activeLiveStroke.first()
                                                    livePath.moveTo(first.xRatio * size.width, first.yRatio * size.height)
                                                    for (pt in activeLiveStroke.drop(1)) {
                                                        livePath.lineTo(pt.xRatio * size.width, pt.yRatio * size.height)
                                                    }
                                                    drawPath(
                                                        path = livePath,
                                                        color = if (uiState.activeAnnotationColorHex.equals("#FFEB3B", true)) Color(0xFFF44336) else liveColor,
                                                        style = Stroke(
                                                            width = 3.dp.toPx(),
                                                            cap = StrokeCap.Round,
                                                            join = StrokeJoin.Round
                                                        )
                                                    )
                                                }
                                            }
                                        }

                                        // 3. Sticky Notes
                                        pageAnnotations.filter { it.type == AnnotationType.STICKY_NOTE }.forEach { ann ->
                                            val leftOffset = containerWidth * ann.boundsLeftRatio
                                            val topOffset = containerHeight * ann.boundsTopRatio

                                            Surface(
                                                modifier = Modifier
                                                    .offset(x = leftOffset, y = topOffset)
                                                    .clickable { selectedNoteForInspection = ann },
                                                shape = RoundedCornerShape(6.dp),
                                                color = MaterialTheme.colorScheme.tertiaryContainer,
                                                shadowElevation = 4.dp
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                ) {
                                                    Icon(
                                                        Icons.AutoMirrored.Filled.Note,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                    Spacer(modifier = Modifier.size(4.dp))
                                                    Text(
                                                        text = ann.noteText,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onTertiaryContainer
                                                    )
                                                }
                                            }
                                        }

                                        // 4. Interactive Annotation Tools Overlay
                                        if (uiState.isAnnotationMode && uiState.isEraserMode) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .pointerInput(pageIndex, "eraser") {
                                                        detectTapGestures { offset ->
                                                            viewModel.eraseAnnotationNearPoint(
                                                                pageIndex = pageIndex,
                                                                normX = (offset.x / size.width).coerceIn(0f, 1f),
                                                                normY = (offset.y / size.height).coerceIn(0f, 1f)
                                                            )
                                                        }
                                                    }
                                                    .pointerInput(pageIndex, "eraser_drag") {
                                                        detectDragGestures { change, _ ->
                                                            change.consume()
                                                            viewModel.eraseAnnotationNearPoint(
                                                                pageIndex = pageIndex,
                                                                normX = (change.position.x / size.width).coerceIn(0f, 1f),
                                                                normY = (change.position.y / size.height).coerceIn(0f, 1f)
                                                            )
                                                        }
                                                    }
                                            )
                                        } else if (uiState.isAnnotationMode && uiState.selectedAnnotationTool == AnnotationType.FREE_DRAW) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .pointerInput(pageIndex, "free_draw") {
                                                        detectDragGestures(
                                                            onDragStart = { offset ->
                                                                activeLiveStroke.clear()
                                                                activeLiveStroke.add(
                                                                    DrawingPoint(
                                                                        xRatio = (offset.x / size.width).coerceIn(0f, 1f),
                                                                        yRatio = (offset.y / size.height).coerceIn(0f, 1f)
                                                                    )
                                                                )
                                                            },
                                                            onDrag = { change, _ ->
                                                                change.consume()
                                                                val pos = change.position
                                                                activeLiveStroke.add(
                                                                    DrawingPoint(
                                                                        xRatio = (pos.x / size.width).coerceIn(0f, 1f),
                                                                        yRatio = (pos.y / size.height).coerceIn(0f, 1f)
                                                                    )
                                                                )
                                                            },
                                                            onDragEnd = {
                                                                if (activeLiveStroke.size >= 2) {
                                                                    viewModel.addFreeDrawAnnotation(
                                                                        pageIndex = pageIndex,
                                                                        points = activeLiveStroke.toList()
                                                                    )
                                                                }
                                                                activeLiveStroke.clear()
                                                            },
                                                            onDragCancel = {
                                                                activeLiveStroke.clear()
                                                            }
                                                        )
                                                    }
                                            )
                                        } else if (uiState.isAnnotationMode &&
                                            (uiState.selectedAnnotationTool == AnnotationType.HIGHLIGHT ||
                                                uiState.selectedAnnotationTool == AnnotationType.UNDERLINE)
                                        ) {
                                            val toolType = uiState.selectedAnnotationTool!!
                                            var markupDragStart by remember { mutableStateOf<DrawingPoint?>(null) }
                                            var markupDragEnd by remember { mutableStateOf<DrawingPoint?>(null) }
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .pointerInput(pageIndex, toolType) {
                                                        detectDragGestures(
                                                            onDragStart = { offset ->
                                                                val nx = (offset.x / size.width).coerceIn(0f, 1f)
                                                                val ny = (offset.y / size.height).coerceIn(0f, 1f)
                                                                markupDragStart = DrawingPoint(nx, ny)
                                                                markupDragEnd = DrawingPoint(nx, ny)
                                                                viewModel.startTextSelection(pageIndex, nx, ny)
                                                            },
                                                            onDrag = { change, _ ->
                                                                change.consume()
                                                                val nx = (change.position.x / size.width).coerceIn(0f, 1f)
                                                                val ny = (change.position.y / size.height).coerceIn(0f, 1f)
                                                                markupDragEnd = DrawingPoint(nx, ny)
                                                                viewModel.updateTextSelection(pageIndex, nx, ny)
                                                            },
                                                            onDragEnd = {
                                                                val s = markupDragStart
                                                                val e = markupDragEnd
                                                                if (s != null && e != null) {
                                                                    viewModel.commitDraggedMarkupAnnotation(
                                                                        pageIndex = pageIndex,
                                                                        type = toolType,
                                                                        startNormX = s.xRatio,
                                                                        startNormY = s.yRatio,
                                                                        endNormX = e.xRatio,
                                                                        endNormY = e.yRatio
                                                                    )
                                                                } else {
                                                                    viewModel.clearTextSelection()
                                                                }
                                                                markupDragStart = null
                                                                markupDragEnd = null
                                                            },
                                                            onDragCancel = {
                                                                markupDragStart = null
                                                                markupDragEnd = null
                                                                viewModel.clearTextSelection()
                                                            }
                                                        )
                                                    }
                                            ) {
                                                // Live area fallback preview when dragging across non-text / scanned region
                                                val s = markupDragStart
                                                val e = markupDragEnd
                                                if (s != null && e != null && (uiState.activeTextSelection?.rects.isNullOrEmpty())) {
                                                    Canvas(modifier = Modifier.fillMaxSize()) {
                                                        val leftPx = minOf(s.xRatio, e.xRatio) * size.width
                                                        val topPx = minOf(s.yRatio, e.yRatio) * size.height
                                                        val wPx = (kotlin.math.abs(e.xRatio - s.xRatio) * size.width).coerceAtLeast(8f)
                                                        val hPx = (kotlin.math.abs(e.yRatio - s.yRatio) * size.height).coerceAtLeast(8f)
                                                        if (toolType == AnnotationType.HIGHLIGHT) {
                                                            drawRect(
                                                                color = Color(0xFFFFEB3B).copy(alpha = 0.35f),
                                                                topLeft = Offset(leftPx, topPx),
                                                                size = Size(wPx, hPx)
                                                            )
                                                        } else {
                                                            val yLine = maxOf(s.yRatio, e.yRatio) * size.height
                                                            drawLine(
                                                                color = Color(0xFF1A73E8),
                                                                start = Offset(leftPx, yLine),
                                                                end = Offset(leftPx + wPx, yLine),
                                                                strokeWidth = 2.dp.toPx()
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        } else if (uiState.isAnnotationMode && uiState.selectedAnnotationTool == AnnotationType.STICKY_NOTE) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .pointerInput(pageIndex, "sticky_tap") {
                                                        detectTapGestures { offset ->
                                                            val nx = (offset.x / size.width).coerceIn(0.05f, 0.72f)
                                                            val ny = (offset.y / size.height).coerceIn(0.04f, 0.90f)
                                                            stickyNoteTarget = pageIndex to (nx to ny)
                                                            showStickyNoteDialog = true
                                                        }
                                                    }
                                            )
                                        } else if (!uiState.isAnnotationMode) {
                                            // 5. Real Inline PDF Text Selection Gesture Layer
                                            val selectionMod = if (uiState.isTextSelectionMode) {
                                                Modifier
                                                    .fillMaxSize()
                                                    .pointerInput(pageIndex, true) {
                                                        detectDragGestures(
                                                            onDragStart = { offset ->
                                                                viewModel.startTextSelection(
                                                                    pageIndex = pageIndex,
                                                                    normX = (offset.x / size.width).coerceIn(0f, 1f),
                                                                    normY = (offset.y / size.height).coerceIn(0f, 1f)
                                                                )
                                                            },
                                                            onDrag = { change, _ ->
                                                                change.consume()
                                                                val pos = change.position
                                                                viewModel.updateTextSelection(
                                                                    pageIndex = pageIndex,
                                                                    normX = (pos.x / size.width).coerceIn(0f, 1f),
                                                                    normY = (pos.y / size.height).coerceIn(0f, 1f)
                                                                )
                                                            }
                                                        )
                                                    }
                                            } else {
                                                Modifier
                                                    .fillMaxSize()
                                                    .pointerInput(pageIndex, false) {
                                                        detectDragGesturesAfterLongPress(
                                                            onDragStart = { offset ->
                                                                isDraggingTextSelection = true
                                                                viewModel.startTextSelection(
                                                                    pageIndex = pageIndex,
                                                                    normX = (offset.x / size.width).coerceIn(0f, 1f),
                                                                    normY = (offset.y / size.height).coerceIn(0f, 1f)
                                                                )
                                                            },
                                                            onDrag = { change, _ ->
                                                                change.consume()
                                                                val pos = change.position
                                                                viewModel.updateTextSelection(
                                                                    pageIndex = pageIndex,
                                                                    normX = (pos.x / size.width).coerceIn(0f, 1f),
                                                                    normY = (pos.y / size.height).coerceIn(0f, 1f)
                                                                )
                                                            },
                                                            onDragEnd = { isDraggingTextSelection = false },
                                                            onDragCancel = { isDraggingTextSelection = false }
                                                        )
                                                    }
                                            }
                                            Box(modifier = selectionMod)
                                        }
                                    } else {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(32.dp),
                                            strokeWidth = 2.5.dp,
                                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                    }
                }

                // Reset Zoom Floating Button (Visible when zoomed in or zoomed out)
                if (scale < 0.95f || scale > 1.05f) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(bottom = navBarBottom + if (uiState.isAnnotationMode) 80.dp else 24.dp, end = 16.dp)
                            .clip(CircleShape)
                            .clickable {
                                scale = 1f
                                panOffset = Offset.Zero
                            },
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = CircleShape,
                        shadowElevation = 6.dp
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Icon(
                                Icons.Default.ZoomOut,
                                contentDescription = "Reset Zoom",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.size(4.dp))
                            Text(
                                text = "${(scale * 100).toInt()}%",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }

                // Floating Google Drive Page Pill ("3 / 15")
                AnimatedVisibility(
                    visible = isPillVisible && uiState.pageCount > 0 && !uiState.isSearchActive,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = statusBarTop + 68.dp)
                ) {
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { showJumpToPageDialog = true },
                        color = Color(0xDD202124),
                        shape = RoundedCornerShape(16.dp),
                        shadowElevation = 4.dp
                    ) {
                        Text(
                            text = "${visiblePageIndex + 1} / ${uiState.pageCount}",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White
                            ),
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                        )
                    }
                }

                // Top Chrome: Google Drive Top App Bar (Reading Mode or Search Mode)
                AnimatedVisibility(
                    visible = controlsVisible || uiState.isSearchActive,
                    enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
                    exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut(),
                    modifier = Modifier.align(Alignment.TopCenter)
                ) {
                    if (uiState.isSearchActive) {
                        // In-Document Search Top Bar
                        Surface(
                            modifier = Modifier.fillMaxWidth().statusBarsPadding(),
                            color = MaterialTheme.colorScheme.surface,
                            shadowElevation = 4.dp
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 4.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(onClick = { viewModel.toggleSearch(false) }) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = "Close search"
                                    )
                                }

                                OutlinedTextField(
                                    value = uiState.searchQuery,
                                    onValueChange = { viewModel.performSearch(it) },
                                    placeholder = { Text("Find in document...") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                    keyboardActions = KeyboardActions(onSearch = {
                                        viewModel.performSearch(uiState.searchQuery)
                                    }),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        unfocusedBorderColor = Color.Transparent,
                                        focusedBorderColor = Color.Transparent
                                    ),
                                    modifier = Modifier.weight(1f)
                                )

                                if (uiState.isSearching) {
                                    CircularProgressIndicator(
                                        modifier = Modifier
                                            .size(24.dp)
                                            .padding(4.dp),
                                        strokeWidth = 2.dp
                                    )
                                } else if (uiState.searchQuery.isNotEmpty()) {
                                    Text(
                                        text = if (uiState.searchResults.isNotEmpty()) {
                                            "${uiState.currentMatchIndex + 1}/${uiState.searchResults.size}"
                                        } else {
                                            "0/0"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.padding(horizontal = 4.dp)
                                    )

                                    IconButton(
                                        onClick = {
                                            val targetPage = viewModel.previousSearchMatch()
                                            if (targetPage != null) {
                                                scope.launch { listState.animateScrollToItem(targetPage) }
                                            }
                                        },
                                        enabled = uiState.searchResults.isNotEmpty()
                                    ) {
                                        Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Previous match")
                                    }

                                    IconButton(
                                        onClick = {
                                            val targetPage = viewModel.nextSearchMatch()
                                            if (targetPage != null) {
                                                scope.launch { listState.animateScrollToItem(targetPage) }
                                            }
                                        },
                                        enabled = uiState.searchResults.isNotEmpty()
                                    ) {
                                        Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Next match")
                                    }

                                    IconButton(onClick = { viewModel.clearSearch() }) {
                                        Icon(Icons.Default.Close, contentDescription = "Clear search")
                                    }
                                }
                            }
                        }
                    } else {
                        // Standard Reading Top App Bar
                        TopAppBar(
                            title = {
                                val title = fileUri.lastPathSegment ?: "PDF Document"
                                Text(
                                    text = title,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                )
                            },
                            navigationIcon = {
                                IconButton(onClick = onBack) {
                                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                                }
                            },
                            actions = {
                                // Inline Text Selection Mode Toggle
                                IconButton(
                                    onClick = { viewModel.toggleTextSelectionMode() },
                                    colors = IconButtonDefaults.iconButtonColors(
                                        containerColor = if (uiState.isTextSelectionMode) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
                                    )
                                ) {
                                    Icon(
                                        Icons.Default.TextFields,
                                        contentDescription = "Select Text on PDF",
                                        tint = if (uiState.isTextSelectionMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                    )
                                }

                                // Search
                                IconButton(onClick = { viewModel.toggleSearch(true) }) {
                                    Icon(Icons.Default.Search, contentDescription = "Search document")
                                }

                                // Annotate Toggle
                                IconButton(
                                    onClick = { viewModel.toggleAnnotationMode() },
                                    colors = IconButtonDefaults.iconButtonColors(
                                        containerColor = if (uiState.isAnnotationMode) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
                                    )
                                ) {
                                    Icon(
                                        Icons.Default.Draw,
                                        contentDescription = "Annotate",
                                        tint = if (uiState.isAnnotationMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                    )
                                }

                                // Print / Save / Share Overflow
                                Box {
                                    IconButton(onClick = { showPdfMenu = true }) {
                                        Icon(Icons.Default.MoreVert, contentDescription = "PDF Options")
                                    }
                                    DropdownMenu(
                                        expanded = showPdfMenu,
                                        onDismissRequest = { showPdfMenu = false }
                                    ) {
                                        DropdownMenuItem(
                                            text = { Text("Print PDF") },
                                            leadingIcon = { Icon(Icons.Default.Print, contentDescription = null) },
                                            onClick = {
                                                showPdfMenu = false
                                                val docTitle = fileUri.lastPathSegment ?: "PDF Document"
                                                viewModel.prepareSharePdf { exportUri ->
                                                    com.HrshD1eux.DocLite.core.utils.DocumentPrintHelper.printPdfUri(
                                                        context = context,
                                                        pdfUri = exportUri,
                                                        jobName = docTitle
                                                    )
                                                }
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Save Copy (.pdf)") },
                                            leadingIcon = { Icon(Icons.Default.SaveAs, contentDescription = null) },
                                            onClick = {
                                                showPdfMenu = false
                                                val rawName = fileUri.lastPathSegment?.substringAfterLast('/') ?: "document.pdf"
                                                val defaultName = if (rawName.endsWith(".pdf", ignoreCase = true)) rawName else "$rawName.pdf"
                                                savePdfAsLauncher.launch(defaultName)
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Share PDF") },
                                            leadingIcon = { Icon(Icons.Default.Share, contentDescription = null) },
                                            onClick = {
                                                showPdfMenu = false
                                                viewModel.prepareSharePdf { exportUri ->
                                                    sharePdf(context, exportUri)
                                                }
                                            }
                                        )
                                    }
                                }
                            },
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f)
                            )
                        )
                    }
                }

                // Floating Inline PDF Text Selection Action Bar (only shown outside Annotation Mode)
                val activeSelection = uiState.activeTextSelection
                AnimatedVisibility(
                    visible = !uiState.isAnnotationMode && activeSelection != null && activeSelection.selectedText.isNotBlank(),
                    enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                    exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = navBarBottom + 20.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        shadowElevation = 6.dp
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            TextButton(
                                onClick = {
                                    val txt = activeSelection?.selectedText ?: ""
                                    if (txt.isNotBlank()) {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                        cm?.setPrimaryClip(ClipData.newPlainText("PDF Text", txt))
                                        viewModel.clearTextSelection()
                                        scope.launch { snackbarHostState.showSnackbar("Copied selected PDF text") }
                                    }
                                }
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Copy")
                            }
                            TextButton(onClick = { viewModel.highlightSelectedText() }) {
                                Icon(Icons.Default.Highlight, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Highlight")
                            }
                            TextButton(onClick = { viewModel.underlineSelectedText() }) {
                                Icon(Icons.Default.FormatUnderlined, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Underline")
                            }
                            IconButton(
                                onClick = { viewModel.clearTextSelection() },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Clear selection", modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }

                // Bottom Chrome: Functional Annotation Panel (Highlight, Underline, Free Draw, Sticky Note, Eraser, Undo, Color Swatches)
                AnimatedVisibility(
                    visible = uiState.isAnnotationMode && controlsVisible,
                    enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                    exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
                    modifier = Modifier.align(Alignment.BottomCenter)
                ) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
                        tonalElevation = 6.dp,
                        shadowElevation = 8.dp,
                        color = MaterialTheme.colorScheme.surface
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            // Row 1: Color Swatches & Undo
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    listOf("#FFEB3B", "#A5D6A7", "#4FC3F7", "#F48FB1", "#F44336", "#1A73E8").forEach { hex ->
                                        val selectedSwatch = uiState.activeAnnotationColorHex.equals(hex, ignoreCase = true)
                                        val swatchColor = Color(android.graphics.Color.parseColor(hex))
                                        Box(
                                            modifier = Modifier
                                                .size(if (selectedSwatch) 24.dp else 20.dp)
                                                .clip(CircleShape)
                                                .background(swatchColor)
                                                .border(
                                                    BorderStroke(
                                                        width = if (selectedSwatch) 2.dp else 1.dp,
                                                        color = if (selectedSwatch) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outlineVariant
                                                    ),
                                                    CircleShape
                                                )
                                                .clickable { viewModel.setAnnotationColor(hex) }
                                        )
                                    }
                                }

                                IconButton(
                                    onClick = viewModel::undoLastAnnotation,
                                    enabled = uiState.annotations.isNotEmpty(),
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.Undo,
                                        contentDescription = "Undo Annotation",
                                        tint = if (uiState.annotations.isNotEmpty()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f)
                                    )
                                }
                            }

                            // Row 2: Active Markup Tools
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = { viewModel.selectTool(AnnotationType.HIGHLIGHT) },
                                    colors = IconButtonDefaults.iconButtonColors(
                                        containerColor = if (!uiState.isEraserMode && uiState.selectedAnnotationTool == AnnotationType.HIGHLIGHT) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
                                    )
                                ) {
                                    Icon(Icons.Default.Highlight, contentDescription = "Highlight (Drag on text)", tint = MaterialTheme.colorScheme.primary)
                                }

                                IconButton(
                                    onClick = { viewModel.selectTool(AnnotationType.UNDERLINE) },
                                    colors = IconButtonDefaults.iconButtonColors(
                                        containerColor = if (!uiState.isEraserMode && uiState.selectedAnnotationTool == AnnotationType.UNDERLINE) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
                                    )
                                ) {
                                    Icon(Icons.Default.FormatUnderlined, contentDescription = "Underline (Drag on text)", tint = MaterialTheme.colorScheme.primary)
                                }

                                IconButton(
                                    onClick = { viewModel.selectTool(AnnotationType.FREE_DRAW) },
                                    colors = IconButtonDefaults.iconButtonColors(
                                        containerColor = if (!uiState.isEraserMode && uiState.selectedAnnotationTool == AnnotationType.FREE_DRAW) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
                                    )
                                ) {
                                    Icon(Icons.Default.Create, contentDescription = "Free Draw", tint = MaterialTheme.colorScheme.primary)
                                }

                                IconButton(
                                    onClick = {
                                        viewModel.selectTool(AnnotationType.STICKY_NOTE)
                                        stickyNoteTarget = visiblePageIndex to (0.65f to 0.12f)
                                        showStickyNoteDialog = true
                                    },
                                    colors = IconButtonDefaults.iconButtonColors(
                                        containerColor = if (!uiState.isEraserMode && uiState.selectedAnnotationTool == AnnotationType.STICKY_NOTE) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
                                    )
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.Note, contentDescription = "Sticky Note", tint = MaterialTheme.colorScheme.primary)
                                }

                                IconButton(
                                    onClick = viewModel::toggleEraserMode,
                                    colors = IconButtonDefaults.iconButtonColors(
                                        containerColor = if (uiState.isEraserMode) MaterialTheme.colorScheme.errorContainer else Color.Transparent
                                    )
                                ) {
                                    Icon(
                                        Icons.Default.AutoFixNormal,
                                        contentDescription = "Erase Annotation",
                                        tint = if (uiState.isEraserMode) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                                    )
                                }

                                IconButton(onClick = { viewModel.toggleAnnotationMode(false) }) {
                                    Icon(Icons.Default.Close, contentDescription = "Done Annotating")
                                }
                            }
                        }
                    }
                }
            }
        }

        // Floating Snackbar Host
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 16.dp)
        )
    }
}

private fun buildVisibleTileRequests(
    scale: Float,
    viewportWidthPx: Int,
    viewportBounds: Rect?,
    visibleIndices: Set<Int>,
    pageBounds: Map<Int, Rect>
): List<PdfTileRequest> {
    if (scale <= 1.15f) return emptyList()
    val vpRect = viewportBounds ?: return emptyList()
    val fullPageW = (viewportWidthPx * scale * 1.10f).roundToInt().coerceIn(2200, 38_000)

    return visibleIndices
        .mapNotNull { pageIdx ->
            val pRect = pageBounds[pageIdx] ?: return@mapNotNull null
            if (pRect.width <= 1f || pRect.height <= 1f) return@mapNotNull null
            val overlap = pRect.intersect(vpRect)
            if (overlap.isEmpty) return@mapNotNull null
            val area = overlap.width * overlap.height
            if (area <= 0f) return@mapNotNull null

            val rawL = ((overlap.left - pRect.left) / pRect.width).coerceIn(0f, 1f)
            val rawT = ((overlap.top - pRect.top) / pRect.height).coerceIn(0f, 1f)
            val rawR = ((overlap.right - pRect.left) / pRect.width).coerceIn(0f, 1f)
            val rawB = ((overlap.bottom - pRect.top) / pRect.height).coerceIn(0f, 1f)
            val visW = (rawR - rawL).coerceAtLeast(0.004f)
            val visH = (rawB - rawT).coerceAtLeast(0.004f)
            val padX = (visW * 0.08f).coerceIn(0.001f, 0.05f)
            val padY = (visH * 0.08f).coerceIn(0.001f, 0.05f)

            val leftR = (rawL - padX).coerceIn(0f, 0.996f)
            val topR = (rawT - padY).coerceIn(0f, 0.996f)
            val rightR = (rawR + padX).coerceIn((leftR + 0.004f).coerceAtMost(1f), 1f)
            val bottomR = (rawB + padY).coerceIn((topR + 0.004f).coerceAtMost(1f), 1f)

            area to PdfTileRequest(
                pageIndex = pageIdx,
                leftRatio = leftR,
                topRatio = topR,
                rightRatio = rightR,
                bottomRatio = bottomR,
                fullPageTargetWidthPx = fullPageW
            )
        }
        .sortedByDescending { it.first }
        .take(2)
        .map { it.second }
}

private fun sharePdf(context: Context, fileUri: Uri) {
    try {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, fileUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, "Share PDF"))
    } catch (e: Exception) {
        e.printStackTrace()
    }
}
