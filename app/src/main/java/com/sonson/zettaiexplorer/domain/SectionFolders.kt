package com.sonson.zettaiexplorer.domain

import java.io.File

/** The views that can have their own folders: the three libraries and the six file types, as on the home page. */
enum class FolderSection(val typeFilter: TypeFilter? = null) {
    Gallery,
    Music,
    Comics,
    Images(TypeFilter.Images),
    Videos(TypeFilter.Videos),
    Audio(TypeFilter.Audio),
    Pdf(TypeFilter.Pdf),
    Html(TypeFilter.Html),
    Apk(TypeFilter.Apk),
}

fun TypeFilter.section(): FolderSection = FolderSection.entries.first { it.typeFilter == this }

/** The home entry's section, null for the entries that are not a list of files (Favourites, Downloads, Trash). */
fun HomeEntry.folderSection(): FolderSection? = FolderSection.entries.firstOrNull { it.name == name }

/** What the user chose for one section: the folders it reads (none means everywhere) and the folders it leaves out. */
data class FolderChoice(val included: List<String> = emptyList(), val excluded: List<String> = emptyList()) {
    val isEmpty: Boolean get() = included.isEmpty() && excluded.isEmpty()
}

/** The choices of every section, as stored. */
data class SectionFolders(val bySection: Map<FolderSection, FolderChoice> = emptyMap()) {
    operator fun get(section: FolderSection): FolderChoice = bySection[section] ?: FolderChoice()

    /** What applies to [section]: its own choice on top of the [global] exclusions, which apply everywhere. */
    fun scope(section: FolderSection, global: Collection<String>): FolderScope {
        val own = this[section]
        return FolderScope(own.included, (global + own.excluded).distinct())
    }
}

/**
 * The folders a view reads, once its exclusions and the global ones are put together. With no [included] folder it reads everywhere that
 * is not excluded; with some, only what lies inside them. An exclusion only prunes what lies strictly below an included folder (the same
 * rule as every scan, see [exclusionsFor]), so a folder chosen on purpose is never emptied by an exclusion above it.
 */
class FolderScope(val included: List<String>, val excluded: List<String>, private val always: Set<String> = emptySet()) {
    private val chosen = included.map(::File)
    private val exclusions = if (chosen.isEmpty()) excluded.toSet() else exclusionsFor(chosen, excluded)

    /** Whether the file at [path] is inside the scope. */
    fun allows(path: String): Boolean {
        if (path in always) return true
        val file = File(path)
        return (chosen.isEmpty() || chosen.any { file.startsWith(it) }) && !isExcluded(file, exclusions)
    }

    /**
     * Where a walk starts: the included folders, or [everywhere] (the volumes' roots) when none is chosen; and the exclusions that apply
     * to a walk from there.
     */
    fun walk(everywhere: List<File>): Pair<List<File>, Set<String>> {
        val roots = chosen.ifEmpty { everywhere }
        return roots to exclusionsFor(roots, excluded)
    }

    /** The same scope that also lets [paths] in: the vault files chosen for a library. */
    fun allowing(paths: Set<String>): FolderScope = FolderScope(included, excluded, paths)

    companion object {
        val Unrestricted = FolderScope(emptyList(), emptyList())
    }
}
