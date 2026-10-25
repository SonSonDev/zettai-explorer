package com.sonson.zettaiexplorer.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.domain.Appearance
import com.sonson.zettaiexplorer.domain.FontChoice
import com.sonson.zettaiexplorer.domain.ThemeChoice

/** Theme and typeface of the interface; a choice applies at once. Dark or light follows the phone. */
@Composable
fun AppearanceDialog(
    appearance: Appearance,
    onTheme: (ThemeChoice) -> Unit,
    onFont: (FontChoice) -> Unit,
    onDone: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDone,
        title = { Text(stringResource(R.string.appearance_title)) },
        text = {
            Column {
                Heading(R.string.appearance_theme)
                Column(Modifier.selectableGroup()) {
                    Choice(stringResource(R.string.theme_ma), appearance.theme == ThemeChoice.Ma) { onTheme(ThemeChoice.Ma) }
                    Choice(stringResource(R.string.theme_sober), appearance.theme == ThemeChoice.Sober) { onTheme(ThemeChoice.Sober) }
                }
                Heading(R.string.appearance_font)
                Column(Modifier.selectableGroup()) {
                    Choice(stringResource(R.string.font_zen), appearance.font == FontChoice.ZenKaku) { onFont(FontChoice.ZenKaku) }
                    Choice(stringResource(R.string.font_system), appearance.font == FontChoice.System) { onFont(FontChoice.System) }
                }
                Text(
                    stringResource(R.string.appearance_note),
                    modifier = Modifier.padding(top = 12.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = { TextButton(onClick = onDone) { Text(stringResource(R.string.tags_done)) } },
    )
}

@Composable
private fun Heading(text: Int) {
    Text(
        stringResource(text),
        modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun Choice(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(label, modifier = Modifier.padding(start = 12.dp), style = MaterialTheme.typography.bodyLarge)
    }
}
