package com.sonson.zettaiexplorer.ui.text

import android.text.format.Formatter
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.data.text.MaxPreviewBytes
import com.sonson.zettaiexplorer.data.text.TextPreview
import com.sonson.zettaiexplorer.data.text.readTextPreview
import com.sonson.zettaiexplorer.ui.theme.Glyphs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * A plain text file, read-only (the pencil opens [TextEditScreen] when the file is whole): the start of the file (see [readTextPreview]) in a monospace face that follows the phone's font scale and
 * light or dark mode, lines wrapped, text selectable so it can be copied.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TextViewerScreen(path: String, onEdit: () -> Unit, onBack: () -> Unit) {
    // Null while the file is being read (off the main thread: it can be a megabyte).
    val preview by produceState<TextPreview?>(initialValue = null, path) {
        value = withContext(Dispatchers.IO) { readTextPreview(File(path)) }
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(File(path).name, maxLines = 1, overflow = TextOverflow.MiddleEllipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_up))
                    }
                },
                actions = {
                    // Only a file read to its end can be edited: rewriting a cut text would lose the rest.
                    val shown = preview
                    if (shown is TextPreview.Lines && !shown.truncated) {
                        IconButton(onClick = onEdit) {
                            Icon(Glyphs.Pencil, contentDescription = stringResource(R.string.text_edit_action))
                        }
                    }
                },
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (val shown = preview) {
                null -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                TextPreview.Binary -> Notice(R.string.text_viewer_binary)
                TextPreview.Unreadable -> Notice(R.string.text_viewer_unreadable)
                is TextPreview.Lines -> if (shown.lines.isEmpty()) Notice(R.string.text_viewer_empty) else TextLines(shown)
            }
        }
    }
}

@Composable
private fun TextLines(preview: TextPreview.Lines) {
    val context = LocalContext.current
    SelectionContainer {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
            if (preview.truncated) {
                item(key = "truncated") {
                    Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = MaterialTheme.shapes.small, modifier = Modifier.padding(bottom = 8.dp)) {
                        Text(
                            stringResource(
                                R.string.text_viewer_truncated,
                                Formatter.formatFileSize(context, MaxPreviewBytes),
                                Formatter.formatFileSize(context, preview.totalBytes),
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        )
                    }
                }
            }
            items(preview.lines) { line ->
                // An empty line keeps its height: a blank Text would collapse to nothing.
                Text(line.ifEmpty { " " }, style = MaterialTheme.typography.bodyMedium, fontFamily = FontFamily.Monospace)
            }
        }
    }
}

@Composable
private fun Notice(message: Int) {
    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        Text(stringResource(message), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
