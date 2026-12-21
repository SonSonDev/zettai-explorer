package com.sonson.zettaiexplorer.data.backup

import com.sonson.zettaiexplorer.data.tidy.TidyRuleEntity
import com.sonson.zettaiexplorer.domain.parseExtensions
import com.sonson.zettaiexplorer.data.comic.ComicProgressEntity
import com.sonson.zettaiexplorer.data.exclusions.ExcludedFolderEntity
import com.sonson.zettaiexplorer.data.favourites.FavouriteEntity
import com.sonson.zettaiexplorer.data.rules.SortRuleEntity
import com.sonson.zettaiexplorer.data.sections.SectionFolderEntity
import com.sonson.zettaiexplorer.data.tags.ItemTagEntity
import com.sonson.zettaiexplorer.domain.FolderSection
import com.sonson.zettaiexplorer.domain.TypeFilter
import com.sonson.zettaiexplorer.domain.cleanCollectionName
import kotlinx.serialization.json.Json

/**
 * Export and import of the organisation data (favourites, tags, sort rules) as one JSON text. The import checks the whole
 * file before it writes anything, then merges in a single transaction: a damaged or too-new file changes nothing.
 */
class BackupStore(
    private val dao: BackupDao,
    /** Paths left out of an export: the vault's, which has its own. */
    private val hidden: (String) -> Boolean = { false },
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true; encodeDefaults = true }

    suspend fun export(): String = json.encodeToString(
        BackupFile.serializer(),
        BackupFile(
            version = BackupVersion,
            exportedAt = clock(),
            favourites = dao.favourites().filterNot { hidden(it.path) }.map { BackupFavourite(it.path, it.addedAt) },
            tags = dao.tags().filterNot { hidden(it.path) }.map { BackupTag(it.path, it.name) },
            rules = dao.rules().map { BackupRule(it.name, it.query, it.type, it.scope, it.destination) },
            excluded = dao.excluded().map { it.path },
            tidyRules = dao.tidyRules().filterNot { hidden(it.destination) }.map { BackupTidyRule(it.extensions.split(','), it.source, it.destination) },
            comics = dao.comics().filterNot { hidden(it.path) }.map { BackupComic(it.path, it.page, it.pageCount, it.finished, it.readAt) },
            sectionFolders = dao.sectionFolders().filterNot { hidden(it.path) }.map { BackupSectionFolder(it.section, it.path, it.included) },
            comicCollections = dao.comicCollectionRows().let { rows ->
                val byId = rows.associateBy { it.id }
                val items = dao.comicCollectionItemRows().groupBy { it.collectionId }
                fun pathOf(row: com.sonson.zettaiexplorer.data.comic.ComicCollectionEntity): List<String> =
                    (row.parentId?.let(byId::get)?.let(::pathOf) ?: emptyList()) + row.name
                rows.map { row ->
                    val mine = items[row.id].orEmpty().sortedWith(compareBy({ it.position ?: Int.MAX_VALUE }, { it.path }))
                    BackupComicCollection(pathOf(row), mine.map { it.path }.filterNot(hidden), row.position, comicsOrdered = mine.any { it.position != null })
                }
            },
            collections = dao.collectionFolderRows().groupBy({ it.collectionId }, { it.path }).let { folders ->
                dao.collectionRows().map { BackupCollection(it.name, folders[it.id].orEmpty()) }
            },
        ),
    )

    suspend fun import(text: String): ImportResult {
        val file = try {
            json.decodeFromString(BackupFile.serializer(), text)
        } catch (_: Exception) {
            return ImportResult.Invalid // not JSON, wrong shape, missing fields
        }
        if (file.version > BackupVersion) return ImportResult.TooNew
        if (file.version < 1 || !file.isSound()) return ImportResult.Invalid
        return dao.merge(
            favourites = file.favourites.map { FavouriteEntity(it.path, it.addedAt) },
            tags = file.tags.map { ItemTagEntity(it.path, it.name) },
            rules = file.rules.map {
                SortRuleEntity(name = it.name, query = it.query, type = it.type, scope = it.scope, destination = it.destination)
            },
            excluded = file.excluded.map { ExcludedFolderEntity(it) },
            collections = file.collections,
            comicCollections = file.comicCollections,
            // The player's folders of an older file are the Music section's included folders.
            sectionFolders = file.audioFolders.map { SectionFolderEntity(FolderSection.Music.name, it, true) } +
                file.sectionFolders.map { SectionFolderEntity(it.section, it.path, it.included) },
            comics = file.comics.map { ComicProgressEntity(it.path, it.page, it.pageCount, it.finished, it.readAt) },
            tidyRules = file.tidyRules.map {
                TidyRuleEntity(extensions = parseExtensions(it.extensions.joinToString(",")).joinToString(","), source = it.source, destination = it.destination)
            },
        )
    }

    /**
     * Nothing blank where a path, a tag or a rule field is needed, and no rule type this app does not know (a rule that lost
     * its type would match more than the user meant, so the whole file is refused instead).
     */
    private fun BackupFile.isSound(): Boolean {
        val types = TypeFilter.entries.map { it.name }.toSet()
        val sections = FolderSection.entries.map { it.name }.toSet()
        return favourites.all { it.path.isNotBlank() } && excluded.all { it.isNotBlank() } && audioFolders.all { it.isNotBlank() } &&
            sectionFolders.all { it.path.isNotBlank() && it.section in sections } &&
            collections.all { collection -> cleanCollectionName(collection.name) != null && collection.folders.all { it.isNotBlank() } } &&
            comicCollections.all { c -> c.path.isNotEmpty() && c.path.all { cleanCollectionName(it) != null } && c.comics.all { it.isNotBlank() } } &&
            comics.all { it.path.isNotBlank() && it.page >= 0 && it.pageCount > 0 } &&
            tidyRules.all {
                it.source.isNotBlank() && it.destination.isNotBlank() && parseExtensions(it.extensions.joinToString(",")).isNotEmpty()
            } &&
            tags.all { it.path.isNotBlank() && it.name.isNotBlank() } &&
            rules.all {
                it.name.isNotBlank() && it.query.isNotBlank() && it.destination.isNotBlank() &&
                    (it.type == null || it.type in types) && (it.scope == null || it.scope.isNotBlank())
            }
    }
}
