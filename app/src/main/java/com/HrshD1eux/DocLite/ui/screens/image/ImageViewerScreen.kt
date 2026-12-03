package com.HrshD1eux.DocLite.ui.screens.image

import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.HrshD1eux.DocLite.core.utils.DocumentPrintHelper
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImageViewerScreen(
    viewModel: ImageViewModel,
    fileUri: Uri,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    LaunchedEffect(fileUri) {
        viewModel.loadImage(fileUri)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    val name = (state as? ImageUiState.Success)?.fileName ?: "Image Viewer"
                    Text(
                        text = name,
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
                    val uiSuccess = state as? ImageUiState.Success
                    if (uiSuccess != null) {
                        IconButton(onClick = viewModel::rotateRight) {
                            Icon(Icons.AutoMirrored.Filled.RotateRight, contentDescription = "Rotate")
                        }
                        IconButton(
                            onClick = {
                                scope.launch {
                                    DocumentPrintHelper.printImage(
                                        context = context,
                                        imageUri = uiSuccess.uri,
                                        title = uiSuccess.fileName,
                                        rotationDegrees = uiSuccess.rotationDegrees
                                    )
                                }
                            }
                        ) {
                            Icon(Icons.Default.Print, contentDescription = "Print Image")
                        }
                        IconButton(
                            onClick = {
                                val shareUri = if (uiSuccess.uri.scheme == "file" || uiSuccess.uri.scheme == null) {
                                    val file = File(uiSuccess.uri.path ?: "")
                                    if (file.exists()) {
                                        try {
                                            FileProvider.getUriForFile(
                                                context,
                                                "${context.packageName}.fileprovider",
                                                file
                                            )
                                        } catch (e: Exception) {
                                            uiSuccess.uri
                                        }
                                    } else {
                                        uiSuccess.uri
                                    }
                                } else {
                                    uiSuccess.uri
                                }

                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "image/*"
                                    putExtra(Intent.EXTRA_STREAM, shareUri)
                                    clipData = android.content.ClipData.newRawUri("image", shareUri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(Intent.createChooser(shareIntent, "Share Image"))
                            }
                        ) {
                            Icon(Icons.Default.Share, contentDescription = "Share")
                        }
                    }
                }
            )
        },
        modifier = modifier
    ) { innerPadding ->
        when (val uiState = state) {
            is ImageUiState.Loading -> {
                Box(
                    modifier = Modifier.fillMaxSize().padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }

            is ImageUiState.Success -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    AsyncImage(
                        model = uiState.uri,
                        contentDescription = uiState.fileName,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .rotate(uiState.rotationDegrees)
                    )
                }
            }
        }
    }
}

