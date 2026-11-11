package com.sonson.zettaiexplorer.ui.permission

import android.content.Context
import android.content.Intent
import android.os.Environment
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.ui.theme.PrimaryButton
import com.sonson.zettaiexplorer.ui.theme.ZettaiExplorerTheme

/**
 * Shows [content] once all-files access is granted; otherwise explains why it is needed.
 * The permission is granted on a system settings screen, so we re-check every time the app resumes.
 */
@Composable
fun PermissionGate(content: @Composable () -> Unit) {
    val context = LocalContext.current
    var granted by remember { mutableStateOf(Environment.isExternalStorageManager()) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        granted = Environment.isExternalStorageManager()
    }
    if (granted) {
        content()
    } else {
        PermissionContent(onGrant = { openAllFilesSettings(context) })
    }
}

private fun openAllFilesSettings(context: Context) {
    val intent = Intent(
        Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
        "package:${context.packageName}".toUri(),
    )
    context.startActivity(intent)
}

@Composable
fun PermissionContent(onGrant: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.Start,
    ) {
        Text(stringResource(R.string.permission_title), style = MaterialTheme.typography.headlineSmall)
        Text(stringResource(R.string.permission_body), style = MaterialTheme.typography.bodyLarge)
        PrimaryButton(onClick = onGrant) { Text(stringResource(R.string.permission_grant)) }
    }
}

@Preview(showBackground = true)
@Composable
private fun PermissionContentPreview() {
    ZettaiExplorerTheme(darkTheme = false) { PermissionContent(onGrant = {}) }
}

@Preview(showBackground = true, backgroundColor = 0xFF121212)
@Composable
private fun PermissionContentDarkPreview() {
    ZettaiExplorerTheme(darkTheme = true) { PermissionContent(onGrant = {}) }
}
