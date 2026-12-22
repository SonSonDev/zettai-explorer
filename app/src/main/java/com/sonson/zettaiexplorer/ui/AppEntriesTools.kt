package com.sonson.zettaiexplorer.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import com.sonson.zettaiexplorer.R
import com.sonson.zettaiexplorer.domain.FolderSection
import com.sonson.zettaiexplorer.ui.cleanup.CleanupScreen
import com.sonson.zettaiexplorer.ui.cleanup.CleanupViewModel
import com.sonson.zettaiexplorer.ui.duplicates.DuplicatesScreen
import com.sonson.zettaiexplorer.ui.duplicates.DuplicatesViewModel
import com.sonson.zettaiexplorer.ui.exports.ExportsScreen
import com.sonson.zettaiexplorer.ui.ftp.FtpScreen
import com.sonson.zettaiexplorer.ui.recents.RecentsScreen
import com.sonson.zettaiexplorer.ui.recents.RecentsViewModel
import com.sonson.zettaiexplorer.ui.tags.ManageTagsScreen
import com.sonson.zettaiexplorer.ui.tags.ManageTagsViewModel
import com.sonson.zettaiexplorer.ui.tags.TagsScreen
import com.sonson.zettaiexplorer.ui.tags.TagsViewModel
import com.sonson.zettaiexplorer.ui.receive.ReceiveScreen
import com.sonson.zettaiexplorer.ui.receive.ReceiveViewModel
import com.sonson.zettaiexplorer.ui.rules.RulesScreen
import com.sonson.zettaiexplorer.ui.settings.SettingsPageScreen
import com.sonson.zettaiexplorer.ui.settings.SettingsScreen
import com.sonson.zettaiexplorer.ui.settings.SettingsSectionScreen
import com.sonson.zettaiexplorer.ui.settings.VaultFolders
import com.sonson.zettaiexplorer.ui.terminal.TerminalScreen
import com.sonson.zettaiexplorer.ui.terminal.TerminalViewModel
import com.sonson.zettaiexplorer.ui.tidy.TidyFolder
import com.sonson.zettaiexplorer.ui.tidy.TidyScreen
import com.sonson.zettaiexplorer.ui.trash.TrashScreen
import com.sonson.zettaiexplorer.ui.vault.VaultOpeners
import com.sonson.zettaiexplorer.ui.vault.VaultScreen
import com.sonson.zettaiexplorer.work.FtpService
import java.io.File
import kotlinx.coroutines.launch

/** The screens of one family, added to the navigation (moved out of `AppRoot` to keep it short; the code is unchanged). */
internal fun EntryProviderScope<NavKey>.toolEntries(nav: AppNav) = with(nav) {
        entry<Screen.Vault> {
            VaultScreen(
                viewModel = vault,
                moving = browserState.progress != null,
                openers = VaultOpeners(
                    media = { path -> backStack.add(Screen.Media(path, session = System.nanoTime())) },
                    comic = { path, following -> backStack.add(Screen.Comic(path, System.nanoTime(), following)) },
                    pdf = { path -> backStack.add(Screen.PdfViewer(path)) },
                ),
                onMove = browser::moveEach,
                onBack = pop,
            )
        }
        entry<Screen.Tidy> {
            val vaultName = stringResource(R.string.vault_title)
            TidyScreen(
                viewModel = tidy,
                busy = browserState.progress != null,
                // The explorer shows the progress and the result, like any paste.
                onMove = { moves, needsUnlock ->
                    val move = {
                        pop()
                        browser.moveEach(moves)
                    }
                    if (needsUnlock) whenUnlocked(move) else move()
                },
                // While the vault is locked the lines that go into it wait; the others run without it.
                waiting = { destination -> !vaultOpen && vaultSession.holds(destination) },
                onBack = pop,
                folderName = { path ->
                    when {
                        !vaultSession.holds(path) -> File(path).name
                        // Its folders are only named while it is open.
                        !vaultOpen -> vaultName
                        else -> vaultName + path.removePrefix(vaultSession.root.path)
                    }
                },
                onPickVault = { whenUnlocked { tidy.pick(TidyFolder.Vault) } },
            )
        }
        entry<Screen.Rules> {
            // Confirming a run goes back to the explorer, where the paste shows its banner and asks about clashes.
            RulesScreen(
                viewModel = rules,
                onRun = { paths, destination ->
                    pop()
                    browser.moveInto(paths, destination)
                },
                onBack = pop,
            )
        }
        entry<Screen.Settings> { SettingsScreen(onOpen = { backStack.add(Screen.SettingsSection(it)) }, onBack = pop) }
        entry<Screen.SettingsSection> { key ->
            SettingsPageScreen(
                page = key.page,
                viewModel = settings,
                transfer = transfer,
                onOpenSection = { backStack.add(Screen.SectionFolders(it.name)) },
                onBack = pop,
            )
        }
        entry<Screen.SectionFolders> { key ->
            FolderSection.entries.firstOrNull { it.name == key.section }?.let { section ->
                val chosen by vault.libraryFolders.collectAsStateWithLifecycle()
                // Only the three libraries can show vault files; the file types list the storages.
                val isLibrary = section == FolderSection.Gallery || section == FolderSection.Music || section == FolderSection.Comics
                val vaultTitle = stringResource(R.string.vault_title)
                SettingsSectionScreen(
                    section,
                    settings,
                    onBack = pop,
                    vault = if (!isLibrary) null else VaultFolders(
                        open = vaultOpen,
                        folders = chosen[section].orEmpty(),
                        label = { path -> vaultTitle + path.removePrefix(vaultSession.root.path) },
                        onAdd = { vault.addLibraryFolder(section) },
                        onUnlock = { whenUnlocked {} },
                        onRemove = { path -> vault.removeLibraryFolder(section, path) },
                    ),
                )
            }
        }
        entry<Screen.Exports> {
            ExportsScreen(
                viewModel = exports,
                onBack = pop,
                onOpenFile = { path -> follow(AppLink.OpenFile(path)) },
                onOpenFolder = { path -> follow(AppLink.OpenFolder(path)) },
            )
        }
        entry<Screen.Ftp> {
            val context = LocalContext.current
            val scope = rememberCoroutineScope()
            FtpScreen(
                state = ftp.state,
                keepScreenOn = keepLit,
                onKeepScreenOn = onFtpKeepScreenOn,
                login = ftpLogin.login,
                onStart = { readOnly, login ->
                    scope.launch {
                        // Saved first: the server reads it from there.
                        if (login != null) ftpLogin.save(login)
                        FtpService.start(context, readOnly)
                    }
                },
                onStop = { scope.launch { ftp.stop() } },
                onBack = {
                    // Files may have come in or gone meanwhile.
                    browser.refresh()
                    pop()
                },
            )
        }
        entry<Screen.Terminal> { key ->
            val terminal: TerminalViewModel = viewModel(
                key = "terminal:${key.session}",
                factory = viewModelFactory { initializer { newTerminal(key.path) } },
            )
            TerminalScreen(viewModel = terminal, onBack = pop)
        }
        entry<Screen.Duplicates> { key ->
            val duplicates: DuplicatesViewModel = viewModel(
                key = "duplicates:${key.path}:${key.session}",
                factory = viewModelFactory { initializer { newDuplicates(key.path) } },
            )
            // What went to the trash leaves the explorer's folder and the Gallery out of date: they are read again once the screen has closed.
            DisposableEffect(duplicates) {
                onDispose {
                    if (duplicates.state.value.changed) {
                        browser.refresh()
                        gallery.refresh()
                    }
                }
            }
            DuplicatesScreen(viewModel = duplicates, onBack = pop)
        }
        entry<Screen.Cleanup> {
            val cleanup: CleanupViewModel = viewModel(factory = viewModelFactory { initializer { newCleanup() } })
            // What went to the trash leaves the explorer's folder and the Gallery out of date: they are read again once the screen has closed.
            DisposableEffect(cleanup) {
                onDispose {
                    if (cleanup.state.value.changed) {
                        browser.refresh()
                        gallery.refresh()
                    }
                }
            }
            CleanupScreen(viewModel = cleanup, onBack = pop)
        }
        entry<Screen.Receive> { key ->
        val receive: ReceiveViewModel = viewModel(key = "receive:${key.session}", factory = viewModelFactory { initializer { newReceive(key.uris) } })
        ReceiveScreen(
            viewModel = receive,
            onBack = pop,
            // The explorer opens on the destination and moves the files in: clashes asked, a background job, a cancel.
            onChoose = { paths, destination ->
                pop()
                browser.open(destination)
                browser.moveInto(paths, destination)
            },
            onVault = { paths -> whenUnlocked { vault.moveIn(paths) } },
        )
    }
    entry<Screen.Trash> { TrashScreen(viewModel = trash, onBack = pop) }
    entry<Screen.ManageTags> {
        val manageModel: ManageTagsViewModel = viewModel(factory = viewModelFactory { initializer { newManageTags() } })
        ManageTagsScreen(viewModel = manageModel, onBack = pop)
    }
    entry<Screen.Tags> {
        val tagsModel: TagsViewModel = viewModel(factory = viewModelFactory { initializer { newTags() } })
        TagsScreen(
            viewModel = tagsModel,
            onBack = pop,
            onOpen = { path -> follow(if (File(path).isDirectory) AppLink.OpenFolder(path) else AppLink.View(path)) },
            onManage = { follow(AppLink.ManageTags) },
        )
    }
    entry<Screen.Recents> {
        val recentsModel: RecentsViewModel = viewModel(factory = viewModelFactory { initializer { newRecents() } })
        RecentsScreen(viewModel = recentsModel, onBack = pop, onOpen = { path -> follow(AppLink.View(path)) })
    }
}
