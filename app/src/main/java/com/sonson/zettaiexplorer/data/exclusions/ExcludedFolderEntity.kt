package com.sonson.zettaiexplorer.data.exclusions

import androidx.room3.Entity
import androidx.room3.PrimaryKey

/** A folder the scans skip (type shortcuts, search, rules). The path is the key; the folder itself is never touched. */
@Entity(tableName = "excluded_folder")
data class ExcludedFolderEntity(@PrimaryKey val path: String)
