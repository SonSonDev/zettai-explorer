package com.sonson.zettaiexplorer.ui.viewer.media

import com.sonson.zettaiexplorer.domain.FileEntry

/**
 * The files the viewer swipes through when it is opened on [path]: the [shown] list (a folder, a view, the Gallery) when it holds that file, otherwise
 * the file alone ([alone] reads it, null when it is gone). A file missing from a list (it appeared, or was made again, after the list was read) must
 * never open the first page of that list instead: that is how a copy once opened as the original.
 */
fun viewerList(shown: List<FileEntry>, path: String, alone: () -> FileEntry?): List<FileEntry> =
    if (shown.any { it.path == path }) shown else listOfNotNull(alone())
