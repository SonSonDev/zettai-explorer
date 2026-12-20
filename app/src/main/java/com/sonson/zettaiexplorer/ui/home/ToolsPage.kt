package com.sonson.zettaiexplorer.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.ui.theme.Glyphs

/** The tools of the app, one row each: what the "Tools" tile of the home page opens (before, a fold of the home's overflow menu). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ToolsPage(menu: HomeMenuActions, onBack: () -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.menu_tools)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_up))
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(Modifier.padding(padding)) {
            toolRow(Glyphs.Drive, R.string.cleanup_title, menu.onOpenCleanup)
            toolRow(Icons.Default.Lock, R.string.vault_title, menu.onOpenVault)
            toolRow(Glyphs.Stack, R.string.tidy_title, menu.onOpenTidy)
            toolRow(Glyphs.Funnel, R.string.rules_title, menu.onOpenRules)
            toolRow(Glyphs.Terminal, R.string.terminal_title, menu.onOpenTerminal)
            toolRow(Glyphs.Transfer, R.string.ftp_title, menu.onOpenFtp)
            toolRow(Glyphs.Video, R.string.exports_title, menu.onOpenExports)
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.toolRow(icon: ImageVector, label: Int, onClick: () -> Unit) {
    item(key = label) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 64.dp).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(stringResource(label), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(start = 16.dp))
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}
