package com.sonson.zettaiexplorer.data.audio

import androidx.room3.Entity
import androidx.room3.PrimaryKey

/** A folder the audio player reads its music from. With none stored, the player reads everything that is not excluded. */
@Entity(tableName = "audio_folder")
data class AudioFolderEntity(@PrimaryKey val path: String)
