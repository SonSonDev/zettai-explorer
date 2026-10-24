package com.sonson.zettaiexplorer.data.files

import android.content.Context
import android.os.Environment
import android.os.storage.StorageManager
import com.sonson.zettaiexplorer.domain.StorageRoot

/** Volumes from the platform's `StorageManager`: internal storage plus every mounted SD card or USB drive. */
class AndroidVolumeSource(private val context: Context) : VolumeSource {
    override fun roots(): List<StorageRoot> {
        val manager = context.getSystemService(StorageManager::class.java)
        return manager.storageVolumes
            .filter { it.state == Environment.MEDIA_MOUNTED }
            .mapNotNull { volume ->
                val dir = volume.directory ?: return@mapNotNull null
                StorageRoot(dir.path, if (volume.isPrimary) null else volume.getDescription(context), volume.isPrimary)
            }
            .sortedByDescending { it.primary }
    }
}
