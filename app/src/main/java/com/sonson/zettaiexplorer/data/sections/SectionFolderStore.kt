package com.sonson.zettaiexplorer.data.sections

import com.sonson.zettaiexplorer.domain.FolderChoice
import com.sonson.zettaiexplorer.domain.FolderSection
import com.sonson.zettaiexplorer.domain.SectionFolders
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * The folders each section reads from or leaves out (see [SectionFolders]). `FileOperations` tells the store when it moved or renamed
 * something so a folder is followed. A folder that no longer exists is kept (a card may come back).
 */
class SectionFolderStore(
    private val dao: SectionFolderDao,
    /** Whether a path is in the vault: those folders are listed apart, in [vaultFolders]. */
    private val inVault: (String) -> Boolean = { false },
) {
    /** The vault folders each library shows while the vault is open. */
    val vaultFolders: Flow<Map<FolderSection, List<String>>> = dao.observeAll().map { rows ->
        FolderSection.entries.associateWith { section -> rows.filter { it.section == section.name && inVault(it.path) }.map { it.path }.sorted() }
    }

    val folders: Flow<SectionFolders> = dao.observeAll().map { rows ->
        SectionFolders(
            rows.filterNot { inVault(it.path) }.mapNotNull { row -> FolderSection.entries.firstOrNull { it.name == row.section }?.let { it to row } }
                .groupBy({ it.first }, { it.second })
                .mapValues { (_, list) ->
                    FolderChoice(
                        included = list.filter { it.included }.map { it.path }.sorted(),
                        excluded = list.filter { !it.included }.map { it.path }.sorted(),
                    )
                },
        )
    }

    /** Puts [path] in the included or the excluded list of [section]; it leaves the other one if it was there. */
    suspend fun set(section: FolderSection, path: String, included: Boolean) = dao.set(SectionFolderEntity(section.name, path, included))

    suspend fun remove(section: FolderSection, path: String) = dao.remove(section.name, path)

    suspend fun moved(from: String, to: String) = dao.move(from, to)
}
