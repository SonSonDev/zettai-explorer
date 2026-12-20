package com.sonson.zettaiexplorer.domain

/** The libraries a library's panel lists, in the home page's order; [current] stays even when the home page hides it. */
fun HomeLayout.libraries(current: HomeEntry?): List<HomeEntry> = entries(HomeSection.Libraries)
    .filter { it != HomeEntry.Favourites && it != HomeEntry.Recents && it != HomeEntry.Tags && (it !in hidden || it == current) }

/** The three titled blocks of the home page. */
enum class HomeSection { Libraries, FileTypes, Storage }

/**
 * An entry of the home page, the drawer and the tablet pane: a screen of its own (Gallery, Music), a view of the explorer (Favourites, a
 * file type, Downloads, Trash). The mounted volumes are not here: they follow what is plugged in and are always listed under Storage.
 * [typeFilter] is the explorer's type view an entry opens, when it is one.
 */
enum class HomeEntry(val section: HomeSection, val typeFilter: TypeFilter? = null) {
    Gallery(HomeSection.Libraries),
    Music(HomeSection.Libraries),
    Comics(HomeSection.Libraries),
    Favourites(HomeSection.Libraries),
    Recents(HomeSection.Libraries),
    Tags(HomeSection.Libraries),
    Images(HomeSection.FileTypes, TypeFilter.Images),
    Videos(HomeSection.FileTypes, TypeFilter.Videos),
    Audio(HomeSection.FileTypes, TypeFilter.Audio),
    Pdf(HomeSection.FileTypes, TypeFilter.Pdf),
    Html(HomeSection.FileTypes, TypeFilter.Html),
    Apk(HomeSection.FileTypes, TypeFilter.Apk),
    Downloads(HomeSection.Storage),
    Trash(HomeSection.Storage),

    /** The page of tools (clean-up, vault, tidy, rules, terminal, FTP, exports); no count. */
    Tools(HomeSection.Storage),
}

/**
 * Which entries the user shows and in what order. The order is kept inside each section (an entry never changes section) and always holds
 * every entry once: [of] and [decode] drop what is unknown or repeated and add what is missing (an entry a newer version brings) at the end
 * of its section. Sections follow the order of [HomeSection].
 */
class HomeLayout private constructor(val order: List<HomeEntry>, val hidden: Set<HomeEntry>) {
    /** Every entry of [section], shown or not, in the user's order. */
    fun entries(section: HomeSection): List<HomeEntry> = order.filter { it.section == section }

    /** The entries of [section] that are shown. */
    fun visible(section: HomeSection): List<HomeEntry> = entries(section).filter { it !in hidden }

    /** Every shown entry, section after section: what the drawer and the tablet pane list. */
    fun visibleAll(): List<HomeEntry> = HomeSection.entries.flatMap(::visible)

    /** [entry] put at [index] among the entries of its own section (clamped to the section). */
    fun moved(entry: HomeEntry, index: Int): HomeLayout {
        val section = entries(entry.section).toMutableList()
        section.remove(entry)
        section.add(index.coerceIn(0, section.size), entry)
        return of(HomeSection.entries.flatMap { if (it == entry.section) section else entries(it) }, hidden)
    }

    fun shown(entry: HomeEntry, shown: Boolean): HomeLayout = of(order, if (shown) hidden - entry else hidden + entry)

    /** The order and the hidden entries as two comma-separated lists of names, for the settings file. */
    fun encode(): Pair<String, String> = order.joinToString(",") { it.name } to hidden.joinToString(",") { it.name }

    override fun equals(other: Any?) = other is HomeLayout && order == other.order && hidden == other.hidden

    override fun hashCode() = order.hashCode() * 31 + hidden.hashCode()

    override fun toString() = "HomeLayout(order=$order, hidden=$hidden)"

    companion object {
        val Default = of(emptyList(), emptySet())

        fun of(order: List<HomeEntry>, hidden: Set<HomeEntry>): HomeLayout {
            val given = order.distinct()
            val grouped = HomeSection.entries.flatMap { section ->
                val own = HomeEntry.entries.filter { it.section == section }
                given.filter { it.section == section } + own.filter { it !in given }
            }
            return HomeLayout(grouped, hidden)
        }

        /** Reads what [encode] wrote; a missing or damaged value gives the default, an unknown name is skipped. */
        fun decode(order: String?, hidden: String?): HomeLayout {
            fun names(text: String?) = text.orEmpty().split(',').mapNotNull { name -> HomeEntry.entries.firstOrNull { it.name == name.trim() } }
            return of(names(order), names(hidden).toSet())
        }
    }
}

/** A file of the media index: where it is and how big. */
data class IndexedFile(val path: String, val sizeBytes: Long)

/** The room on a volume: how much it holds and how much is still free. */
data class VolumeSpace(val totalBytes: Long, val freeBytes: Long) {
    /** The part that is used, from 0 to 1 (0 when the size is not known). */
    val usedFraction: Float get() = if (totalBytes <= 0L) 0f else ((totalBytes - freeBytes).toFloat() / totalBytes).coerceIn(0f, 1f)
}

/**
 * What the tiles of the home page show besides their name: how many items each entry holds, how many bytes they weigh (for the entries where
 * that is known) and the room left on each volume (by its path). An entry that is not there has nothing to show.
 */
class HomeCounts(
    private val byEntry: Map<HomeEntry, Int> = emptyMap(),
    private val bytes: Map<HomeEntry, Long> = emptyMap(),
    private val spaces: Map<String, VolumeSpace> = emptyMap(),
) {
    operator fun get(entry: HomeEntry): Int? = byEntry[entry]

    fun bytesOf(entry: HomeEntry): Long? = bytes[entry]

    fun spaceOf(volumePath: String): VolumeSpace? = spaces[volumePath]

    operator fun plus(other: HomeCounts) = HomeCounts(byEntry + other.byEntry, bytes + other.bytes, spaces + other.spaces)

    override fun equals(other: Any?) = other is HomeCounts && byEntry == other.byEntry && bytes == other.bytes && spaces == other.spaces

    override fun hashCode() = (byEntry.hashCode() * 31 + bytes.hashCode()) * 31 + spaces.hashCode()
}

/**
 * The file types and the downloads counted (and weighed) from the files of the media index, with the rules of the explorer's type views:
 * nothing hidden (a dot-prefixed step, which covers the trash), nothing inside an [excluded] folder. [downloadsDir] is the internal
 * storage's Download folder; every file under it is a download, whatever its type. Images and videos here are the files of that type; the
 * Gallery's own count is made from its own list (see `galleryEntries`).
 */
fun countFileTypes(
    files: Iterable<IndexedFile>,
    excluded: Collection<String>,
    downloadsDir: String?,
    sections: SectionFolders = SectionFolders(),
): HomeCounts {
    val skipped = excluded.map { it.trimEnd('/') }
    // Each type reads where its section reads: its own folders on top of the global exclusions.
    val scopes = HomeEntry.entries.mapNotNull { entry -> entry.folderSection()?.let { entry to sections.scope(it, excluded) } }.toMap()
    val downloads = downloadsDir?.trimEnd('/')?.plus('/')
    val counts = HashMap<HomeEntry, Int>()
    val bytes = HashMap<HomeEntry, Long>()
    fun add(entry: HomeEntry, size: Long) {
        counts.merge(entry, 1, Int::plus)
        bytes.merge(entry, size.coerceAtLeast(0L), Long::plus)
    }
    for (file in files) {
        val path = file.path
        if (inHiddenPath(path)) continue
        val type = fileTypeOf(path.substringAfterLast('/'), false)
        HomeEntry.entries.firstOrNull { it.typeFilter?.matches(type) == true }?.let { if (scopes.getValue(it).allows(path)) add(it, file.sizeBytes) }
        if (skipped.any { path == it || path.startsWith("$it/") }) continue
        if (downloads != null && path.startsWith(downloads)) add(HomeEntry.Downloads, file.sizeBytes)
    }
    // A type with no file still shows 0, not nothing.
    for (entry in HomeEntry.entries) if (entry.typeFilter != null) {
        counts.putIfAbsent(entry, 0)
        bytes.putIfAbsent(entry, 0L)
    }
    if (downloads != null) {
        counts.putIfAbsent(HomeEntry.Downloads, 0)
        bytes.putIfAbsent(HomeEntry.Downloads, 0L)
    }
    return HomeCounts(counts, bytes)
}

/** "1 234" in the phone's language for a count shown on a tile. */
fun formatCount(count: Int): String = java.text.NumberFormat.getIntegerInstance().format(count)

/**
 * Where a row dropped after being dragged by [offsetPx] lands: [startIndex] moved by as many places as the finger covered ([rowPx] is the
 * height of a row), never outside the list of [count] rows.
 */
fun dragTarget(startIndex: Int, offsetPx: Float, rowPx: Float, count: Int): Int =
    (startIndex + Math.round(offsetPx / rowPx)).coerceIn(0, (count - 1).coerceAtLeast(0))

/** The list with the item at [from] taken out and put back at [to]. */
fun <T> List<T>.movedTo(from: Int, to: Int): List<T> {
    if (from !in indices) return this
    val moved = toMutableList()
    val item = moved.removeAt(from)
    moved.add(to.coerceIn(0, moved.size), item)
    return moved
}

/** The grid is 60 columns wide so that any of these counts of tiles per row divides it exactly. */
const val HomeGridColumns = 60

private val RowSizes = listOf(12, 10, 6, 5, 4, 3, 2, 1)

/**
 * How many tiles a section of [count] tiles puts on a row when at most [maxAcross] fit: the widest row that leaves no orphan tile on the
 * last line (six file types are three by two, not five and one), unless that would leave the tiles at less than half the width they could have.
 */
fun homeRowSize(count: Int, maxAcross: Int): Int {
    val fits = RowSizes.filter { it <= maxAcross.coerceAtLeast(1) }
    val widest = fits.first()
    val even = fits.firstOrNull { count % it == 0 } ?: return widest
    return if (even * 2 > widest) even else widest
}
