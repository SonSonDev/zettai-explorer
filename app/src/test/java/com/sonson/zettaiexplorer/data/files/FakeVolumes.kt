package com.sonson.zettaiexplorer.data.files

import com.sonson.zettaiexplorer.domain.StorageRoot
import java.io.File

/** Test volumes: change [roots] to plug or unplug a card. */
class FakeVolumes(var roots: List<StorageRoot>) : VolumeSource {
    constructor(primary: File) : this(listOf(StorageRoot(primary.path, null, primary = true)))

    override fun roots(): List<StorageRoot> = roots
}
