package com.sonson.zettaiexplorer.data.favourites

import androidx.room3.Database
import androidx.room3.RoomDatabase

@Database(entities = [FavouriteEntity::class], version = 1)
abstract class AppDatabase : RoomDatabase() {
    abstract fun favourites(): FavouriteDao
}
