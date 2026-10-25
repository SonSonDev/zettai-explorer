package com.sonson.zettaiexplorer.domain

import java.io.File

/**
 * Where "up" leads in the folder picker of the settings page: the parent folder, or null from a storage root (the picker then shows the
 * list of storages). A parent that would leave every storage is not offered either.
 */
fun parentInPicker(dir: File, volumes: List<File>): File? {
    if (volumes.any { it == dir }) return null
    val parent = dir.parentFile ?: return null
    return parent.takeIf { candidate -> volumes.any { candidate == it || candidate.startsWith(it) } }
}
