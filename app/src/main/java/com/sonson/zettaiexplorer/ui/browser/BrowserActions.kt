package com.sonson.zettaiexplorer.ui.browser

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import com.sonson.zettaiexplorer.data.files.ConflictDecision
import com.sonson.zettaiexplorer.domain.FileEntry
import com.sonson.zettaiexplorer.domain.HomeEntry
import com.sonson.zettaiexplorer.domain.SortOrder
import com.sonson.zettaiexplorer.domain.TypeFilter
import java.io.File

// What the explorer screen can ask for, in one bundle.

/** Everything the explorer UI can ask for, so previews and tests can pass no-ops. */
data class BrowserActions(
    val onOpen: (FileEntry) -> Unit = {},
    val onUp: () -> Unit = {},
    val onSort: (SortOrder) -> Unit = {},
    val onToggleHidden: () -> Unit = {},
    val onToggleViewMode: () -> Unit = {},
    val onNavigate: (File) -> Unit = {},
    val onFavourite: () -> Unit = {},
    val onTags: () -> Unit = {},
    val onToggleTag: (String) -> Unit = {},
    val onCreateTag: (String) -> Unit = {},
    val onCloseTags: () -> Unit = {},
    val onToggleTree: (String) -> Unit = {},
    val onOpenSearch: () -> Unit = {},
    val onQueryChange: (String) -> Unit = {},
    val onRetry: () -> Unit = {},
    val onToggleSelect: (String) -> Unit = {},
    val onClearSelection: () -> Unit = {},
    val onSelectAll: () -> Unit = {},
    val onCut: () -> Unit = {},
    val onCopy: () -> Unit = {},
    val onRename: () -> Unit = {},
    val onShowFolder: () -> Unit = {},
    val onRevealed: () -> Unit = {},
    val onRenameText: (String) -> Unit = {},
    val onConfirmRename: () -> Unit = {},
    val onDismissRename: () -> Unit = {},
    val onGoToPath: () -> Unit = {},
    val onNewTab: () -> Unit = {},
    val onSelectTab: (Int) -> Unit = {},
    val onCloseTab: (Int) -> Unit = {},
    val onGoToPathText: (String) -> Unit = {},
    val onConfirmGoToPath: () -> Unit = {},
    val onDismissGoToPath: () -> Unit = {},
    val onCopyPath: () -> Unit = {},
    /** Asks the launcher to pin a shortcut to the one item selected. */
    val onPin: () -> Unit = {},
    /** Whether the item selected is one a shortcut is offered for. */
    val canPin: Boolean = false,
    val onProperties: () -> Unit = {},
    val onDismissProperties: () -> Unit = {},
    val onNewFolder: () -> Unit = {},
    val onNewFile: () -> Unit = {},
    val onEditText: () -> Unit = {},
    val onNewFolderText: (String) -> Unit = {},
    val onConfirmNewFolder: () -> Unit = {},
    val onDismissNewFolder: () -> Unit = {},
    val onShare: () -> Unit = {},
    val onDelete: () -> Unit = {},
    val onPaste: () -> Unit = {},
    val onCancelPaste: () -> Unit = {},
    val onCancelOperation: () -> Unit = {},
    val onZip: () -> Unit = {},
    /** Copies the selected pictures with the batch options chosen in the dialog (see [ImageBatchDialog]). */
    val onProcessImages: (com.sonson.zettaiexplorer.domain.ImageBatchOptions) -> Unit = {},
    val onConfirmDelete: () -> Unit = {},
    val onDismissDelete: () -> Unit = {},
    val onResolveConflict: (ConflictDecision) -> Unit = {},
    val onOpenTrash: () -> Unit = {},
    val onOpenRules: () -> Unit = {},
    val onOpenTidy: () -> Unit = {},
    val onOpenVault: () -> Unit = {},
    val onMoveToVault: () -> Unit = {},
    val onMoveTo: () -> Unit = {},
    val onCopyTo: () -> Unit = {},
    val onTransferConfirm: () -> Unit = {},
    val onTransferCancel: () -> Unit = {},
    val onPickerOpen: (File) -> Unit = {},
    val onPickerStorages: () -> Unit = {},
    val onPickerCreateFolder: (String) -> Unit = {},
    val onPickerCreateEdited: () -> Unit = {},
    val onRefresh: () -> Unit = {},
    val onOpenExports: () -> Unit = {},
    val onOpenDuplicates: () -> Unit = {},
    val onOpenCleanup: () -> Unit = {},
    val onOpenTerminal: () -> Unit = {},
    val onOpenFtp: () -> Unit = {},
    val onOpenSettings: () -> Unit = {},
    val onSaveRule: () -> Unit = {},
    val onRuleName: (String) -> Unit = {},
    val onRuleDestination: (String) -> Unit = {},
    val onConfirmRule: () -> Unit = {},
    val onDismissRule: () -> Unit = {},
)
