package com.sonson.zettaiexplorer.domain

enum class SortKey { Name, Modified, Size, Type }

data class SortOrder(val key: SortKey = SortKey.Name, val descending: Boolean = false)

/** Folders always come first; [order] applies inside each group. Ties fall back to the name. */
fun List<FileEntry>.sortedWith(order: SortOrder): List<FileEntry> {
    val byName = compareBy<FileEntry, String>(String.CASE_INSENSITIVE_ORDER) { it.name }
    val primary: Comparator<FileEntry> = when (order.key) {
        SortKey.Name -> byName
        SortKey.Modified -> compareBy<FileEntry> { it.modifiedMillis }.then(byName)
        SortKey.Size -> compareBy<FileEntry> { it.sizeBytes }.then(byName)
        SortKey.Type -> compareBy<FileEntry> { it.type.ordinal }.then(byName)
    }
    val directed = if (order.descending) primary.reversed() else primary
    return sortedWith(compareBy<FileEntry> { !it.isDirectory }.then(directed))
}
