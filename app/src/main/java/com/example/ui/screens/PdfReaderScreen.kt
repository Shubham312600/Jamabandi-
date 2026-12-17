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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BrokenImage
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.SavedRecordEntity
import com.example.data.portal.PortalPdfEngine
import com.example.i18n.AppStrings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfReaderScreen(
    record: SavedRecordEntity,
    strings: AppStrings,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    var pages by remember(record.localFilePath) { mutableStateOf<List<Bitmap>>(emptyList()) }
    var isLoading by remember(record.localFilePath) { mutableStateOf(true) }
    var loadError by remember(record.localFilePath) { mutableStateOf(false) }
    var zoomScale by remember { mutableFloatStateOf(1f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }

    DisposableEffect(pages) {
        val currentPages = pages
        onDispose {
            currentPages.forEach { bmp ->
                if (!bmp.isRecycled) bmp.recycle()
            }
        }
    }

    BackHandler {
        onClose()
    }

    LaunchedEffect(record.localFilePath) {
        isLoading = true
        loadError = false
        val rendered = withContext(Dispatchers.IO) {
            val file = File(record.localFilePath)
            if (!file.exists()) return@withContext null

            val ext = file.extension.lowercase()
            if (ext in setOf("png", "jpg", "jpeg")) {
                val bmp = BitmapFactory.decodeFile(file.absolutePath)
                return@withContext if (bmp != null) listOf(bmp) else null
            }

            runCatching {
                val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
                pfd.use { descriptor ->
                    PdfRenderer(descriptor).use { renderer ->
                        val result = mutableListOf<Bitmap>()
                        val total = renderer.pageCount.coerceAtMost(30)
                        for (index in 0 until total) {
                            renderer.openPage(index).use { page ->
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
                                result.add(bitmap)
                            }
                        }
                        result
                    }
                }
            }.getOrNull()
        }

        if (rendered.isNullOrEmpty()) {
            loadError = true
            pages = emptyList()
        } else {
            pages = rendered
        }
        isLoading = false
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
                        if (pages.isNotEmpty()) {
                            Text(
                                text = "${pages.size} PDF page(s)",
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
                            PortalPdfEngine.printSavedPdf(
                                context = context,
                                filePath = record.localFilePath,
                                jobName = record.title
                            )
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Print,
                            contentDescription = strings.printAction
                        )
                    }
                    IconButton(
                        onClick = {
                            PortalPdfEngine.shareSavedFile(
                                context = context,
                                filePath = record.localFilePath,
                                title = record.title
                            )
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Share,
                            contentDescription = strings.sharePdfAction
                        )
                    }
                }
            )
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
            when {
                isLoading -> {
                    CircularProgressIndicator()
                }
                loadError -> {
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
                            text = strings.pdfViewerError,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer(
                                scaleX = zoomScale,
                                scaleY = zoomScale,
                                translationX = panOffset.x,
                                translationY = panOffset.y
                            ),
                        contentPadding = PaddingValues(14.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        itemsIndexed(pages) { idx, bitmap ->
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                                colors = CardDefaults.cardColors(containerColor = Color.White)
                            ) {
                                Column {
                                    Image(
                                        bitmap = bitmap.asImageBitmap(),
                                        contentDescription = strings.pdfViewerPageFormat.format(idx + 1, pages.size),
                                        contentScale = ContentScale.FillWidth,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                            horizontalArrangement = Arrangement.End
                                        ) {
                                            Text(
                                                text = strings.pdfViewerPageFormat.format(idx + 1, pages.size),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        item { Spacer(modifier = Modifier.height(16.dp)) }
                    }
                }
            }
        }
    }
}
