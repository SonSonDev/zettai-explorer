package com.sonson.zettaiexplorer.data.files

import com.sonson.zettaiexplorer.domain.StorageRoot

/** The storage volumes that are mounted right now. */
interface VolumeSource {
    /** Mounted volumes, primary first. Asks the system, so call it off the main thread. */
    fun roots(): List<StorageRoot>
}
