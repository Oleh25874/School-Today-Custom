package com.schooltoday.app.ui.screens

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.schooltoday.app.R
import com.schooltoday.app.data.local.ClassroomFileCache
import com.schooltoday.app.data.local.PdfLoadResult
import com.schooltoday.app.ui.components.AppCard
import com.schooltoday.app.ui.components.ChipTone
import com.schooltoday.app.ui.components.DetailTopBar
import com.schooltoday.app.ui.components.LoadingState
import com.schooltoday.app.ui.components.StatusChip
import com.schooltoday.app.ui.theme.AppSpacing
import com.schooltoday.app.ui.theme.LocalAppDesignSpec
import com.schooltoday.app.ui.theme.Spacing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Нативний переглядач PDF / Google Docs / Google Slides на базі Android [PdfRenderer]
 * із локальним офлайн-кешем у [ClassroomFileCache], зумом та кнопкою «Поділитись».
 */
@Composable
fun ClassroomPdfViewerScreen(
    url: String,
    title: String,
    onBack: () -> Unit,
    onOpenWebFallback: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val spec = LocalAppDesignSpec.current
    val downloadUrl = remember(url) { ClassroomUrlUtils.resolvePdfDownloadUrl(url) ?: url }

    var reloadTick by remember(url) { mutableIntStateOf(0) }
    var forceRefresh by remember(url) { mutableStateOf(false) }
    var loadState by remember(url) { mutableStateOf<PdfLoadResult?>(null) }

    LaunchedEffect(url, reloadTick) {
        loadState = null
        val result = ClassroomFileCache.downloadOrGetPdf(
            context = context,
            originalUrl = url,
            downloadUrl = downloadUrl,
            forceRefresh = forceRefresh,
        )
        forceRefresh = false
        if (result is PdfLoadResult.NotPdf) {
            onOpenWebFallback()
        } else {
            loadState = result
        }
    }

    val readyFile = (loadState as? PdfLoadResult.Ready)?.file

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DetailTopBar(
                title = title.ifBlank { stringResource(R.string.classroom_pdf_title) },
                onBack = onBack,
                modifier = Modifier.weight(1f),
            )
            if (readyFile != null) {
                IconButton(
                    onClick = {
                        ClassroomFileCache.sharePdf(
                            context = context,
                            file = readyFile,
                            title = title.ifBlank { "document.pdf" },
                        )
                    },
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Share,
                        contentDescription = stringResource(R.string.classroom_pdf_share),
                    )
                }
            }
            IconButton(
                onClick = {
                    forceRefresh = true
                    reloadTick++
                },
            ) {
                Icon(
                    imageVector = Icons.Outlined.Refresh,
                    contentDescription = stringResource(R.string.classroom_refresh),
                )
            }
            IconButton(onClick = onOpenWebFallback) {
                Icon(
                    imageVector = Icons.Outlined.OpenInBrowser,
                    contentDescription = stringResource(R.string.classroom_open_web),
                )
            }
        }

        when (val current = loadState) {
            null -> LoadingState()

            is PdfLoadResult.Error -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Spacing.screenHorizontal, vertical = AppSpacing.lg),
                    verticalArrangement = Arrangement.spacedBy(AppSpacing.md),
                ) {
                    AppCard(
                        contentPadding = PaddingValues(AppSpacing.lg),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
                            Text(
                                text = stringResource(R.string.classroom_pdf_error_title),
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                text = stringResource(R.string.classroom_pdf_error_body),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                            ) {
                                Button(
                                    onClick = {
                                        forceRefresh = true
                                        reloadTick++
                                    },
                                    shape = RoundedCornerShape(spec.controlRadius),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text(stringResource(R.string.action_retry))
                                }
                                OutlinedButton(
                                    onClick = onOpenWebFallback,
                                    shape = RoundedCornerShape(spec.controlRadius),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text(stringResource(R.string.classroom_open_web))
                                }
                            }
                        }
                    }
                }
            }

            is PdfLoadResult.Ready -> {
                NativePdfPagesView(
                    file = current.file,
                    fromCache = current.fromCache,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                )
            }

            PdfLoadResult.NotPdf -> LoadingState()
        }
    }
}

@Composable
private fun NativePdfPagesView(
    file: File,
    fromCache: Boolean,
    modifier: Modifier = Modifier,
) {
    val renderMutex = remember(file) { Mutex() }
    val holder = remember(file) {
        runCatching {
            val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            val renderer = PdfRenderer(pfd)
            PdfRendererHolder(pfd, renderer)
        }.getOrNull()
    }

    DisposableEffect(holder) {
        onDispose {
            runCatching { holder?.renderer?.close() }
            runCatching { holder?.pfd?.close() }
        }
    }

    if (holder == null || holder.renderer.pageCount == 0) {
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            Text(
                text = stringResource(R.string.classroom_pdf_error_title),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }

    val pageCount = holder.renderer.pageCount
    var scale by remember(file) { mutableFloatStateOf(1f) }
    val animatedScale by animateFloatAsState(
        targetValue = scale,
        animationSpec = tween(durationMillis = 160),
        label = "pdf_zoom",
    )
    var panOffset by remember(file) { mutableStateOf(Offset.Zero) }

    Column(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.screenHorizontal, vertical = AppSpacing.xs),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StatusChip(
                text = if (fromCache) {
                    stringResource(R.string.classroom_pdf_offline_saved)
                } else {
                    stringResource(R.string.classroom_pdf_saved_now)
                },
                tone = ChipTone.Success,
            )
            Text(
                text = stringResource(R.string.classroom_pdf_pages_count, pageCount),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .pointerInput(file) {
                    detectTapGestures(
                        onDoubleTap = {
                            if (scale > 1.2f) {
                                scale = 1f
                                panOffset = Offset.Zero
                            } else {
                                scale = 2.2f
                            }
                        },
                    )
                }
                .pointerInput(file) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        val next = (scale * zoom).coerceIn(1f, 3.5f)
                        scale = next
                        panOffset = if (next > 1f) {
                            val maxX = size.width * (next - 1f) / 2f
                            Offset(
                                x = (panOffset.x + pan.x).coerceIn(-maxX, maxX),
                                y = 0f,
                            )
                        } else {
                            Offset.Zero
                        }
                    }
                },
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = animatedScale
                        scaleY = animatedScale
                        translationX = panOffset.x
                    },
                contentPadding = PaddingValues(
                    start = Spacing.screenHorizontal,
                    end = Spacing.screenHorizontal,
                    top = AppSpacing.sm,
                    bottom = Spacing.screenBottom,
                ),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.md),
            ) {
                items(count = pageCount, key = { it }) { pageIndex ->
                    PdfPageCard(
                        renderer = holder.renderer,
                        renderMutex = renderMutex,
                        pageIndex = pageIndex,
                        pageCount = pageCount,
                    )
                }
            }
        }
    }
}

@Composable
private fun PdfPageCard(
    renderer: PdfRenderer,
    renderMutex: Mutex,
    pageIndex: Int,
    pageCount: Int,
) {
    val spec = LocalAppDesignSpec.current
    var pageBitmap by remember(renderer, pageIndex) { mutableStateOf<ImageBitmap?>(null) }
    var aspect by remember(renderer, pageIndex) { mutableFloatStateOf(0.707f) }

    LaunchedEffect(renderer, pageIndex) {
        val rendered = withContext(Dispatchers.IO) {
            renderMutex.withLock {
                runCatching {
                    renderer.openPage(pageIndex).use { page ->
                        val targetWidth = 1240
                        val ratio = if (page.width > 0) page.height.toFloat() / page.width.toFloat() else 1.414f
                        val targetHeight = (targetWidth * ratio).toInt().coerceIn(200, 2600)
                        val bmp = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
                        Canvas(bmp).drawColor(AndroidColor.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        val pageAspect = if (page.height > 0) page.width.toFloat() / page.height.toFloat() else 0.707f
                        bmp.asImageBitmap() to pageAspect
                    }
                }.getOrNull()
            }
        }
        if (rendered != null) {
            pageBitmap = rendered.first
            aspect = rendered.second
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.xs)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(aspect.coerceIn(0.4f, 2.2f))
                .clip(RoundedCornerShape(spec.controlRadius))
                .background(Color.White),
            contentAlignment = Alignment.Center,
        ) {
            val bmp = pageBitmap
            if (bmp != null) {
                Image(
                    bitmap = bmp,
                    contentDescription = stringResource(R.string.classroom_pdf_page_label, pageIndex + 1, pageCount),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                CircularProgressIndicator(strokeWidth = 2.dp)
            }
        }
        Text(
            text = stringResource(R.string.classroom_pdf_page_label, pageIndex + 1, pageCount),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.align(Alignment.End),
        )
    }
}

private data class PdfRendererHolder(
    val pfd: ParcelFileDescriptor,
    val renderer: PdfRenderer,
)
