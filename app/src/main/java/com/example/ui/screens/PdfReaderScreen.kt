package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.NavigateBefore
import androidx.compose.material.icons.automirrored.filled.NavigateNext
import androidx.compose.material.icons.filled.BrokenImage
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.SavedRecordEntity
import com.example.data.portal.PortalPdfEngine
import com.example.i18n.AppStrings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private sealed interface PdfLoadState {
    data object Loading : PdfLoadState
    data class Ready(val pageCount: Int, val isImage: Boolean, val currentBitmap: Bitmap) : PdfLoadState
    data class Error(val message: String, val allowExternalOpen: Boolean) : PdfLoadState
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfReaderScreen(
    record: SavedRecordEntity,
    strings: AppStrings,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    var currentPageIndex by remember(record.localFilePath) { mutableIntStateOf(0) }
    var totalPageCount by remember(record.localFilePath) { mutableIntStateOf(0) }
    var loadState by remember(record.localFilePath) { mutableStateOf<PdfLoadState>(PdfLoadState.Loading) }
    var actionNotice by remember { mutableStateOf<String?>(null) }
    var zoomScale by remember { mutableFloatStateOf(1f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }

    // Keep only the currently displayed bitmap in memory so huge/multi-page PDFs never OOM
    val activeBitmap = (loadState as? PdfLoadState.Ready)?.currentBitmap
    DisposableEffect(activeBitmap) {
        val toRecycle = activeBitmap
        onDispose {
            if (toRecycle != null && !toRecycle.isRecycled) {
                toRecycle.recycle()
            }
        }
    }

    BackHandler {
        onClose()
    }

    LaunchedEffect(record.localFilePath, currentPageIndex) {
        loadState = PdfLoadState.Loading
        val nextState = withContext(Dispatchers.IO) {
            val file = PortalPdfEngine.safeResolveRecordFile(context, record.localFilePath)
                ?: return@withContext PdfLoadState.Error(
                    message = "Blocked unsafe or invalid file path.",
                    allowExternalOpen = false
                )
            if (!file.exists() || !file.isFile) {
                return@withContext PdfLoadState.Error(
                    message = "This file is missing from device storage (it may have been moved or deleted externally).",
                    allowExternalOpen = false
                )
            }
            if (file.length() <= 0L) {
                return@withContext PdfLoadState.Error(
                    message = "This file is empty (0 bytes) and cannot be rendered.",
                    allowExternalOpen = false
                )
            }

            val ext = file.extension.lowercase()
            if (ext in setOf("png", "jpg", "jpeg")) {
                return@withContext try {
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeFile(file.absolutePath, bounds)
                    var sample = 1
                    val maxDim = 2048
                    while (bounds.outWidth / sample > maxDim || bounds.outHeight / sample > maxDim) {
                        sample *= 2
                    }
                    val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                    val bmp = BitmapFactory.decodeFile(file.absolutePath, opts)
                    if (bmp != null) {
                        PdfLoadState.Ready(pageCount = 1, isImage = true, currentBitmap = bmp)
                    } else {
                        PdfLoadState.Error("Image file is corrupt or unsupported.", allowExternalOpen = true)
                    }
                } catch (_: OutOfMemoryError) {
                    PdfLoadState.Error("Low memory while decoding image. Open in an external viewer.", allowExternalOpen = true)
                }
            }

            try {
                ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
                    PdfRenderer(descriptor).use { renderer ->
                        val count = renderer.pageCount
                        if (count <= 0) {
                            return@withContext PdfLoadState.Error(
                                message = "This PDF contains no pages.",
                                allowExternalOpen = true
                            )
                        }
                        val safeIndex = currentPageIndex.coerceIn(0, count - 1)
                        renderer.openPage(safeIndex).use { page ->
                            val targetWidth = 1240
                            val safePageWidth = page.width.coerceAtLeast(1)
                            val targetHeight = ((page.height.toFloat() / safePageWidth.toFloat()) * targetWidth)
                                .toInt()
                                .coerceIn(1, 3600)
                            val bitmap = Bitmap.createBitmap(
                                targetWidth,
                                targetHeight,
                                Bitmap.Config.ARGB_8888
                            )
                            bitmap.eraseColor(android.graphics.Color.WHITE)
                            page.render(
                                bitmap,
                                null,
                                null,
                                PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY
                            )
                            PdfLoadState.Ready(pageCount = count, isImage = false, currentBitmap = bitmap)
                        }
                    }
                }
            } catch (_: SecurityException) {
                PdfLoadState.Error(
                    message = "This PDF is password-protected. Open it in an external PDF viewer to enter the password.",
                    allowExternalOpen = true
                )
            } catch (_: OutOfMemoryError) {
                PdfLoadState.Error(
                    message = "Low memory while rendering PDF page. Try printing or opening externally.",
                    allowExternalOpen = true
                )
            } catch (_: Throwable) {
                PdfLoadState.Error(
                    message = "${strings.pdfViewerError} (file may be corrupt or non-PDF).",
                    allowExternalOpen = true
                )
            }
        }
        if (nextState is PdfLoadState.Ready) {
            totalPageCount = nextState.pageCount
        }
        loadState = nextState
    }

    val transformState = rememberTransformableState { zoomChange, offsetChange, _ ->
        val nextScale = (zoomScale * zoomChange).coerceIn(1f, 2.8f)
        zoomScale = nextScale
        panOffset = if (nextScale <= 1.01f) {
            Offset.Zero
        } else {
            Offset(
                x = (panOffset.x + offsetChange.x).coerceIn(-600f, 600f),
                y = (panOffset.y + offsetChange.y).coerceIn(-400f, 400f)
            )
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                modifier = Modifier.statusBarsPadding(),
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                navigationIcon = {
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.testTag("pdf_viewer_close")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = strings.pdfViewerBack
                        )
                    }
                },
                title = {
                    Column {
                        Text(
                            text = record.title,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (totalPageCount > 0) {
                            Text(
                                text = strings.pdfViewerPageFormat.format(
                                    (currentPageIndex + 1).coerceIn(1, totalPageCount),
                                    totalPageCount
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            val next = (zoomScale - 0.35f).coerceAtLeast(1f)
                            zoomScale = next
                            if (next <= 1.01f) panOffset = Offset.Zero
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ZoomOut,
                            contentDescription = strings.zoomOutDesc
                        )
                    }
                    IconButton(
                        onClick = { zoomScale = (zoomScale + 0.35f).coerceAtMost(2.8f) }
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ZoomIn,
                            contentDescription = strings.zoomInDesc
                        )
                    }
                    IconButton(
                        onClick = {
                            val ok = PortalPdfEngine.openSavedFileExternally(
                                context = context,
                                filePath = record.localFilePath,
                                title = record.title
                            )
                            actionNotice = if (ok) null else "No external viewer available or file missing."
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Filled.OpenInNew,
                            contentDescription = "Open externally"
                        )
                    }
                    IconButton(
                        onClick = {
                            val ok = PortalPdfEngine.printSavedPdf(
                                context = context,
                                filePath = record.localFilePath,
                                jobName = record.title
                            )
                            actionNotice = if (ok) null else "Unable to start print job (file missing or print service unavailable)."
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Print,
                            contentDescription = strings.printAction
                        )
                    }
                    IconButton(
                        onClick = {
                            val ok = PortalPdfEngine.shareSavedFile(
                                context = context,
                                filePath = record.localFilePath,
                                title = record.title
                            )
                            actionNotice = if (ok) null else "Unable to share file (missing or invalid path)."
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Share,
                            contentDescription = strings.sharePdfAction
                        )
                    }
                }
            )
        },
        bottomBar = {
            if (totalPageCount > 1) {
                Surface(
                    tonalElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            enabled = currentPageIndex > 0,
                            onClick = {
                                currentPageIndex = (currentPageIndex - 1).coerceAtLeast(0)
                                zoomScale = 1f
                                panOffset = Offset.Zero
                            }
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.NavigateBefore,
                                contentDescription = "Previous page"
                            )
                        }
                        Text(
                            text = strings.pdfViewerPageFormat.format(currentPageIndex + 1, totalPageCount),
                            style = MaterialTheme.typography.labelLarge
                        )
                        IconButton(
                            enabled = currentPageIndex < totalPageCount - 1,
                            onClick = {
                                currentPageIndex = (currentPageIndex + 1).coerceAtMost(totalPageCount - 1)
                                zoomScale = 1f
                                panOffset = Offset.Zero
                            }
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.NavigateNext,
                                contentDescription = "Next page"
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .transformable(state = transformState),
            contentAlignment = Alignment.Center
        ) {
            when (val state = loadState) {
                is PdfLoadState.Loading -> {
                    CircularProgressIndicator()
                }
                is PdfLoadState.Error -> {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.BrokenImage,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(48.dp)
                        )
                        Text(
                            text = state.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        if (state.allowExternalOpen) {
                            Button(
                                onClick = {
                                    PortalPdfEngine.openSavedFileExternally(
                                        context = context,
                                        filePath = record.localFilePath,
                                        title = record.title
                                    )
                                }
                            ) {
                                Text("Open in External Viewer")
                            }
                        }
                    }
                }
                is PdfLoadState.Ready -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(14.dp)
                            .graphicsLayer(
                                scaleX = zoomScale,
                                scaleY = zoomScale,
                                translationX = panOffset.x,
                                translationY = panOffset.y
                            ),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        if (!actionNotice.isNullOrBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 10.dp)
                            ) {
                                Text(
                                    text = actionNotice.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                            colors = CardDefaults.cardColors(containerColor = Color.White)
                        ) {
                            Image(
                                bitmap = state.currentBitmap.asImageBitmap(),
                                contentDescription = strings.pdfViewerPageFormat.format(currentPageIndex + 1, state.pageCount),
                                contentScale = ContentScale.FillWidth,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                    }
                }
            }
        }
    }
}
