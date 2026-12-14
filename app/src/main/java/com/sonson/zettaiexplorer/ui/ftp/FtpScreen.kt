package com.sonson.zettaiexplorer.ui.ftp

import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.data.ftp.FtpFailure
import com.sonson.zettaiexplorer.data.ftp.FtpState
import com.sonson.zettaiexplorer.data.ftp.FtpUser
import kotlinx.coroutines.flow.StateFlow

/** The screen holds no state of its own: the server's is the truth, and the notification can stop it too. */
@Composable
fun FtpScreen(
    state: StateFlow<FtpState>,
    keepScreenOn: Boolean,
    onKeepScreenOn: (Boolean) -> Unit,
    onStart: (readOnly: Boolean) -> Unit,
    onStop: () -> Unit,
    onBack: () -> Unit,
) {
    val current by state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var asked by rememberSaveable { mutableStateOf(false) }
    // The notification is what stops the server from outside the app: ask for it first, start either way.
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { onStart(asked) }
    val start = { readOnly: Boolean ->
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) {
            onStart(readOnly)
        } else {
            asked = readOnly
            permission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    FtpContent(current, keepScreenOn, onKeepScreenOn, start, onStop, onBack)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FtpContent(
    state: FtpState,
    keepScreenOn: Boolean,
    onKeepScreenOn: (Boolean) -> Unit,
    onStart: (Boolean) -> Unit,
    onStop: () -> Unit,
    onBack: () -> Unit,
) {
    var readOnly by rememberSaveable { mutableStateOf(false) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.ftp_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_up))
                    }
                },
            )
        },
    ) { padding ->
        Column(
            // A readable width on a wide window, not the whole of it.
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).wrapContentWidth().widthIn(max = 640.dp).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            when (state) {
                is FtpState.Off -> {
                    Text(stringResource(R.string.ftp_explanation))
                    Text(stringResource(R.string.ftp_warning), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    SwitchRow(R.string.ftp_read_only, readOnly) { readOnly = it }
                    SwitchRow(R.string.ftp_keep_screen_on, keepScreenOn, onKeepScreenOn)
                    state.failure?.let {
                        val message = if (it == FtpFailure.NoNetwork) R.string.ftp_no_network else R.string.ftp_could_not_start
                        Text(stringResource(message), color = MaterialTheme.colorScheme.error)
                    }
                    Button(onClick = { onStart(readOnly) }, modifier = Modifier.align(Alignment.CenterHorizontally).widthIn(min = 160.dp)) { Text(stringResource(R.string.ftp_start)) }
                }
                is FtpState.On -> {
                    SelectionContainer {
                        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            Value(R.string.ftp_address, "ftp://${state.address}:${state.port}")
                            Value(R.string.ftp_user, FtpUser)
                            Value(R.string.ftp_password, state.password)
                        }
                    }
                    if (state.readOnly) Text(stringResource(R.string.ftp_read_only_on))
                    Text(stringResource(R.string.ftp_how), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    SwitchRow(R.string.ftp_keep_screen_on, keepScreenOn, onKeepScreenOn)
                    Button(onClick = onStop, modifier = Modifier.align(Alignment.CenterHorizontally).widthIn(min = 160.dp)) { Text(stringResource(R.string.ftp_stop)) }
                }
            }
        }
    }
}

@Composable
private fun SwitchRow(label: Int, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(value = checked, role = Role.Switch, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(stringResource(label), Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
private fun Value(label: Int, value: String) {
    Column {
        Text(stringResource(label), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.headlineSmall, fontFamily = FontFamily.Monospace)
    }
}

@Preview
@Composable
private fun FtpOffPreview() {
    FtpContent(FtpState.Off(FtpFailure.NoNetwork), false, {}, {}, {}, {})
}

@Preview(uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun FtpOnPreview() {
    FtpContent(FtpState.On("192.0.2.10", 2121, "k7m3xq2p", readOnly = false), true, {}, {}, {}, {})
}
