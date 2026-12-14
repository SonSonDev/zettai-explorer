package com.sonson.zettaiexplorer.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.ui.theme.SecondaryButton
import com.sonson.zettaiexplorer.domain.Appearance
import com.sonson.zettaiexplorer.domain.FontChoice
import com.sonson.zettaiexplorer.domain.ThemeChoice
import com.sonson.zettaiexplorer.ui.theme.Glyphs
import com.sonson.zettaiexplorer.ui.theme.LocalTypeTints

// The rows and headings the settings pages are made of.

/** A label with a switch, the whole row being the target. */
@Composable
internal fun SwitchRow(label: Int, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(value = checked, role = Role.Switch, onValueChange = onChange).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(label), modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
internal fun Divider() = HorizontalDivider(Modifier.padding(vertical = 8.dp))

@Composable
internal fun Heading(text: Int, icon: ImageVector) {
    Row(
        Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        Text(
            stringResource(text),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
internal fun AppearanceSection(
    appearance: Appearance,
    onTheme: (ThemeChoice) -> Unit,
    onFont: (FontChoice) -> Unit,
    tabsAtBottom: Boolean,
    onTabsAtBottom: (Boolean) -> Unit,
) {
    Column {
        Subheading(R.string.appearance_theme)
        Column(Modifier.selectableGroup()) {
            Choice(stringResource(R.string.theme_ma), appearance.theme == ThemeChoice.Ma) { onTheme(ThemeChoice.Ma) }
            Choice(stringResource(R.string.theme_ink), appearance.theme == ThemeChoice.Ink) { onTheme(ThemeChoice.Ink) }
            Choice(stringResource(R.string.theme_sober), appearance.theme == ThemeChoice.Sober) { onTheme(ThemeChoice.Sober) }
        }
        Subheading(R.string.appearance_font)
        Column(Modifier.selectableGroup()) {
            Choice(stringResource(R.string.font_zen), appearance.font == FontChoice.ZenKaku) { onFont(FontChoice.ZenKaku) }
            Choice(stringResource(R.string.font_system), appearance.font == FontChoice.System) { onFont(FontChoice.System) }
        }
        Subheading(R.string.appearance_tabs)
        Column(Modifier.selectableGroup()) {
            Choice(stringResource(R.string.appearance_tabs_panel), !tabsAtBottom) { onTabsAtBottom(false) }
            Choice(stringResource(R.string.appearance_tabs_bottom), tabsAtBottom) { onTabsAtBottom(true) }
        }
        Text(
            stringResource(R.string.appearance_note),
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
internal fun Subheading(text: Int) {
    Text(stringResource(text), modifier = Modifier.padding(start = 16.dp, top = 8.dp), style = MaterialTheme.typography.bodyMedium)
}

@Composable
internal fun Choice(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(label, modifier = Modifier.padding(start = 12.dp), style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
internal fun ExclusionAdd(form: ExclusionForm, onType: (String) -> Unit, onAdd: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OutlinedTextField(
            value = form.typed,
            onValueChange = onType,
            label = { Text(stringResource(R.string.excluded_path_hint)) },
            singleLine = true,
            isError = form.problem != null,
            supportingText = { form.problem?.let { Text(stringResource(it.message())) } },
            modifier = Modifier.weight(1f),
        )
        SecondaryButton(onClick = onAdd, enabled = form.typed.isNotBlank(), modifier = Modifier.padding(top = 8.dp)) {
            Text(stringResource(R.string.excluded_add))
        }
    }
}

internal fun ExclusionProblem.message(): Int = when (this) {
    ExclusionProblem.Invalid -> R.string.excluded_err_invalid
    ExclusionProblem.Outside -> R.string.excluded_err_outside
    ExclusionProblem.WholeVolume -> R.string.excluded_err_volume
    ExclusionProblem.NotAFolder -> R.string.excluded_err_missing
}

@Composable
internal fun FolderRow(path: String, removeLabel: Int, onRemove: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(start = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Glyphs.Folder, contentDescription = null, tint = LocalTypeTints.current.folder, modifier = Modifier.size(20.dp))
        Text(path, modifier = Modifier.weight(1f).padding(start = 12.dp), style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
        IconButton(onClick = onRemove) {
            Icon(Icons.Default.Close, contentDescription = stringResource(removeLabel, path))
        }
    }
}

@Composable
internal fun ActionRow(label: Int, icon: ImageVector, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(24.dp))
        Text(stringResource(label), style = MaterialTheme.typography.bodyLarge)
    }
}
