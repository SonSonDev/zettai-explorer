package com.sonson.zettaiexplorer.ui.viewer.pdf

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.data.pdf.PdfDocument
import com.sonson.zettaiexplorer.domain.pdfRenderWidth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

private sealed interface PdfLoad {
    data object Loading : PdfLoad
    data class Ready(val document: PdfDocument, val firstPageAspect: Float) : PdfLoad
    data object Empty : PdfLoad
    data object Failed : PdfLoad
}

/**
 * PDF reader: pages in a vertical list, each rendered on demand at the screen width (no zoom, search or forms yet).
 * The document is opened off the main thread and closed when the screen leaves the composition.
 */
@Composable
fun PdfViewerScreen(path: String, onBack: () -> Unit) {
    val load by produceState<PdfLoad>(PdfLoad.Loading, path) {
        value = withContext(Dispatchers.IO) {
            try {
                val document = PdfDocument.open(File(path))
                val aspect = if (document.pageCount > 0) document.aspectRatio(0) else null
                if (aspect == null) {
                    document.close()
                    PdfLoad.Empty
                } else {
                    PdfLoad.Ready(document, aspect)
                }
            } catch (_: IOException) {
                PdfLoad.Failed
            } catch (_: SecurityException) {
                PdfLoad.Failed // password-protected
            }
        }
    }

    // Capture the value: `load` is a delegated property, and onDispose would otherwise read the *new* state and close
    // the document we have just opened when Loading becomes Ready.
    val current = load
    DisposableEffect(current) {
        onDispose { (current as? PdfLoad.Ready)?.document?.close() }
    }

    val listState = rememberLazyListState()
    val pageCount = (load as? PdfLoad.Ready)?.document?.pageCount ?: 0
    // The index changes on every scroll step; read it through derivedStateOf so only a page change recomposes the bar.
    val currentPage by remember { derivedStateOf { listState.firstVisibleItemIndex + 1 } }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainerHigh)) {
        TopBar(
            name = File(path).name,
            position = if (pageCount > 0) {
                stringResource(R.string.pdf_position, currentPage, pageCount)
            } else {
                null
            },
            onBack = onBack,
        )
        Box(Modifier.fillMaxSize()) {
            when (val state = load) {
                PdfLoad.Loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                PdfLoad.Empty -> Message(stringResource(R.string.pdf_empty))
                PdfLoad.Failed -> Message(stringResource(R.string.error_pdf))
                is PdfLoad.Ready -> Pages(state, listState)
            }
        }
    }
}

@Composable
private fun TopBar(name: String, position: String?, onBack: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .statusBarsPadding()
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_up))
        }
        Text(
            text = name,
            maxLines = 1,
            overflow = TextOverflow.MiddleEllipsis,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.weight(1f),
        )
        if (position != null) {
            Text(position, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(end = 12.dp))
        }
    }
}

@Composable
private fun Pages(state: PdfLoad.Ready, listState: LazyListState) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val widthPx = pdfRenderWidth(with(LocalDensity.current) { maxWidth.roundToPx() })
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(count = state.document.pageCount, key = { it }) { page ->
                PdfPage(state.document, page, widthPx, state.firstPageAspect)
            }
            item { Box(Modifier.navigationBarsPadding()) }
        }
    }
}

@Composable
private fun PdfPage(document: PdfDocument, index: Int, widthPx: Int, placeholderAspect: Float) {
    val bitmap by produceState<Bitmap?>(null, document, index, widthPx) {
        value = withContext(Dispatchers.IO) { runCatching { document.render(index, widthPx) }.getOrNull() }
    }
    val rendered = bitmap
    if (rendered == null) {
        // Until the page is rendered, reserve the first page's shape so the list does not jump too much.
        Box(
            Modifier.fillMaxWidth().aspectRatio(placeholderAspect).background(Color.White),
            contentAlignment = Alignment.Center,
        ) { CircularProgressIndicator() }
    } else {
        Image(
            bitmap = rendered.asImageBitmap(),
            contentDescription = stringResource(R.string.pdf_page_description, index + 1),
            contentScale = ContentScale.FillWidth,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun Message(text: String) {
    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        Text(text, style = MaterialTheme.typography.bodyLarge)
    }
}
