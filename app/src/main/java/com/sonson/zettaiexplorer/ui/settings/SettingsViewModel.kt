package com.sonson.zettaiexplorer.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sonson.zettaiexplorer.data.sections.SectionFolderStore
import com.sonson.zettaiexplorer.data.exclusions.ExclusionStore
import com.sonson.zettaiexplorer.data.files.FileSource
import com.sonson.zettaiexplorer.data.files.VolumeSource
import com.sonson.zettaiexplorer.data.settings.SettingsStore
import com.sonson.zettaiexplorer.data.settings.setDefaultReading
import com.sonson.zettaiexplorer.domain.Appearance
import com.sonson.zettaiexplorer.domain.ComicDefaults
import com.sonson.zettaiexplorer.domain.ComicFill
import com.sonson.zettaiexplorer.domain.ComicLandscape
import com.sonson.zettaiexplorer.domain.ComicLayout
import com.sonson.zettaiexplorer.domain.ComicPages
import com.sonson.zettaiexplorer.domain.ComicReading
import com.sonson.zettaiexplorer.domain.ComicScroll
import com.sonson.zettaiexplorer.domain.ComicTurn
import com.sonson.zettaiexplorer.domain.comicReading
import com.sonson.zettaiexplorer.domain.ExcludedFolderInput
import com.sonson.zettaiexplorer.domain.FolderSection
import com.sonson.zettaiexplorer.domain.SectionFolders
import com.sonson.zettaiexplorer.domain.FontChoice
import com.sonson.zettaiexplorer.domain.HomeEntry
import com.sonson.zettaiexplorer.domain.HomeLayout
import com.sonson.zettaiexplorer.domain.ThemeChoice
import com.sonson.zettaiexplorer.domain.resolveExcludedFolder
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** Why a typed folder was not excluded; null in [ExclusionForm] means nothing is wrong. */
enum class ExclusionProblem { Invalid, Outside, WholeVolume, NotAFolder }

/** What the folder picker is choosing folders for: the scans' exclusions, or the audio player's music folders. */
/** What the open folder picker chooses: the global exclusions, or the included or excluded folders of one section. */
sealed interface PickerPurpose {
    data object Global : PickerPurpose

    data class Section(val section: FolderSection, val included: Boolean) : PickerPurpose
}

/** The "add an excluded folder" field: what is typed, and the problem with the last attempt. */
data class ExclusionForm(val typed: String = "", val problem: ExclusionProblem? = null)

/**
 * The settings pages: the appearance, the folders excluded from every scan and the folders each section reads from or leaves out. [appearance] is null until the stored choice has been
 * read, so the first frame is never drawn in the wrong theme. Writes run on the application scope: a tap is never lost if the
 * screen goes away.
 */
class SettingsViewModel(
    private val store: SettingsStore,
    private val exclusions: ExclusionStore,
    private val sectionFolders: SectionFolderStore,
    private val volumes: VolumeSource,
    private val source: FileSource,
    private val operationScope: CoroutineScope,
    private val io: CoroutineDispatcher,
) : ViewModel() {
    val appearance: StateFlow<Appearance?> = store.appearance.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Whether the pages of the HTML viewer may use the network; null while it is being read. */
    val htmlNetwork: StateFlow<Boolean?> = store.htmlNetwork.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Whether the section tabs sit at the bottom of the screen; null while it is being read. */
    val tabsAtBottom: StateFlow<Boolean?> = store.tabsAtBottom.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** The excluded folders, sorted; null while they are being read. */
    val excluded: StateFlow<List<String>?> = exclusions.paths.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** The folders each section reads from or leaves out; null while they are being read. */
    val sections: StateFlow<SectionFolders?> = sectionFolders.folders.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Which entries the home page shows and in what order; null while it is being read. */
    val homeLayout: StateFlow<HomeLayout?> = store.homeLayout.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** The reading defaults of the comics; null while they are being read. */
    val comicDefaults: StateFlow<ComicDefaults?> = combine(
        store.comicDirection,
        store.comicScroll,
        store.comicPages,
        store.comicTurn,
        store.comicFirstAlone,
    ) { direction, scroll, pages, turn, firstAlone ->
        ComicDefaults(
            reading = comicReading(if (scroll == ComicScroll.Vertical) ComicLayout.Vertical else ComicLayout.Paged, direction),
            pages = pages,
            turn = turn,
            firstAlone = firstAlone,
        )
    }.combine(store.comicLandscape) { defaults, landscape -> defaults.copy(landscape = landscape) }
        .combine(store.comicFill) { defaults, fill -> defaults.copy(fill = fill) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun setComicReading(reading: ComicReading) {
        operationScope.launch { store.setDefaultReading(reading) }
    }

    fun setComicPages(pages: ComicPages) {
        operationScope.launch { store.setComicPages(pages) }
    }

    fun setComicTurn(turn: ComicTurn) {
        operationScope.launch { store.setComicTurn(turn) }
    }

    fun setComicFirstAlone(alone: Boolean) {
        operationScope.launch { store.setComicFirstAlone(alone) }
    }

    fun setComicLandscape(choice: ComicLandscape) {
        operationScope.launch { store.setComicLandscape(choice) }
    }

    fun setComicFill(fill: ComicFill) {
        operationScope.launch { store.setComicFill(fill) }
    }

    private val _form = MutableStateFlow(ExclusionForm())
    val form: StateFlow<ExclusionForm> = _form.asStateFlow()

    fun setTheme(choice: ThemeChoice) {
        operationScope.launch { store.setTheme(choice) }
    }

    fun setHtmlNetwork(allowed: Boolean) {
        operationScope.launch { store.setHtmlNetwork(allowed) }
    }

    fun setTabsAtBottom(atBottom: Boolean) {
        operationScope.launch { store.setTabsAtBottom(atBottom) }
    }

    fun setFont(choice: FontChoice) {
        operationScope.launch { store.setFont(choice) }
    }

    /** Puts [entry] at [index] among the entries of its own section. */
    fun moveHomeEntry(entry: HomeEntry, index: Int) {
        val layout = homeLayout.value ?: return
        operationScope.launch { store.setHomeLayout(layout.moved(entry, index)) }
    }

    fun showHomeEntry(entry: HomeEntry, shown: Boolean) {
        val layout = homeLayout.value ?: return
        operationScope.launch { store.setHomeLayout(layout.shown(entry, shown)) }
    }

    fun resetHomeLayout() {
        operationScope.launch { store.setHomeLayout(HomeLayout.Default) }
    }

    fun typeExcluded(text: String) = _form.update { it.copy(typed = text, problem = null) }

    /** Checks the typed folder against the mounted storages and excludes it, or says what is wrong and changes nothing. */
    fun addExcluded() {
        val typed = _form.value.typed
        viewModelScope.launch {
            val roots = withContext(io) { volumes.roots() }.map { it.dir }
            val input = withContext(io) { resolveExcludedFolder(typed, roots) }
            when (input) {
                is ExcludedFolderInput.Ok -> {
                    operationScope.launch { exclusions.add(input.folder.path) }
                    _form.value = ExclusionForm()
                }
                ExcludedFolderInput.Empty -> Unit
                ExcludedFolderInput.Invalid -> _form.update { it.copy(problem = ExclusionProblem.Invalid) }
                ExcludedFolderInput.Outside -> _form.update { it.copy(problem = ExclusionProblem.Outside) }
                ExcludedFolderInput.WholeVolume -> _form.update { it.copy(problem = ExclusionProblem.WholeVolume) }
                ExcludedFolderInput.NotAFolder -> _form.update { it.copy(problem = ExclusionProblem.NotAFolder) }
            }
        }
    }

    fun removeExcluded(path: String) {
        operationScope.launch { exclusions.remove(path) }
    }

    // --- folder picker (browsing is shared with the Gallery, see FolderPickerModel)

    private val pickerModel = FolderPickerModel(volumes, source, viewModelScope, io)
    val picker: StateFlow<PickerState?> = pickerModel.state

    private val _purpose = MutableStateFlow<PickerPurpose>(PickerPurpose.Global)

    /** What the open picker is for; only meaningful while [picker] is not null. */
    val pickerPurpose: StateFlow<PickerPurpose> = _purpose.asStateFlow()

    /** Opens the picker on the list of mounted storages, to choose folders to exclude. */
    fun openPicker() = openPicker(PickerPurpose.Global)

    /** The same, to choose the folders [section] reads from ([included]) or leaves out. */
    fun openSectionPicker(section: FolderSection, included: Boolean) = openPicker(PickerPurpose.Section(section, included))

    private fun openPicker(purpose: PickerPurpose) {
        _purpose.value = purpose
        pickerModel.open()
    }

    fun closePicker() = pickerModel.close()

    fun removeSectionFolder(section: FolderSection, path: String) {
        operationScope.launch { sectionFolders.remove(section, path) }
    }

    /** Shows the sub-folders of [folder]. */
    fun pickerOpen(folder: File) = pickerModel.openFolder(folder)

    /** One level up, or back to the list of storages from a storage root. */

    /** Back to the list of storages (several volumes only). */
    fun pickerStorages() = pickerModel.open()

    /** Adds the folder being shown to what the picker chooses, or takes it out when it already is. Nothing from the list of storages. */
    fun pickerToggleCurrent() {
        val dir = picker.value?.dir ?: return
        val purpose = _purpose.value
        operationScope.launch {
            when (purpose) {
                PickerPurpose.Global ->
                    if (dir.path in exclusions.paths.first()) exclusions.remove(dir.path) else exclusions.add(dir.path)
                is PickerPurpose.Section -> {
                    val choice = sectionFolders.folders.first()[purpose.section]
                    val chosen = if (purpose.included) choice.included else choice.excluded
                    if (dir.path in chosen) sectionFolders.remove(purpose.section, dir.path) else sectionFolders.set(purpose.section, dir.path, purpose.included)
                }
            }
        }
    }
}
