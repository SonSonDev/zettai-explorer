package com.sonson.zettaiexplorer.ui.browser

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.domain.StorageRoot
import com.sonson.zettaiexplorer.domain.breadcrumbs
import java.io.File

/**
 * The path as tappable steps, from the storage root to the current folder (the last step is the current folder and
 * does nothing). Scrolls to the end so the deepest steps stay visible on a narrow screen. Each step is a 48 dp target.
 */
@Composable
fun PathBar(root: File, dir: File, volumes: List<StorageRoot>, onNavigate: (File) -> Unit) {
    val crumbs = remember(root, dir) { breadcrumbs(root, dir) }
    val rootLabel = volumes.firstOrNull { it.path == root.path }?.label
    val several = volumes.size > 1
    var menuOpen by remember { mutableStateOf(false) }
    val scroll = rememberScrollState()
    LaunchedEffect(crumbs) { scroll.scrollTo(scroll.maxValue) }
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(scroll).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        crumbs.forEachIndexed { index, crumb ->
            val last = index == crumbs.lastIndex
            if (index > 0) {
                Text("›", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            }
            // With several volumes the first step is a menu to switch between them.
            val switcher = index == 0 && several
            Box(
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clickable(enabled = !last || switcher, role = Role.Button) {
                        if (switcher) menuOpen = true else onNavigate(File(crumb.path))
                    }
                    .padding(horizontal = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = (crumb.name ?: rootLabel ?: stringResource(R.string.storage_root)) + if (switcher) " ▾" else "",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (last && !switcher) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                )
                if (switcher) {
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        volumes.forEach { volume ->
                            DropdownMenuItem(
                                text = { Text(volume.label ?: stringResource(R.string.storage_root)) },
                                onClick = {
                                    menuOpen = false
                                    onNavigate(volume.dir)
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}
