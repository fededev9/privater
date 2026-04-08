package dev.privater.nitterdroid.core.cache

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [HttpCacheEntry::class], version = 1, exportSchema = false)
abstract class NitterDatabase : RoomDatabase() {
    abstract fun httpCacheDao(): HttpCacheDao

    companion object {
        fun build(context: Context): NitterDatabase =
            Room.databaseBuilder(context.applicationContext, NitterDatabase::class.java, "nitterdroid.db")
                .fallbackToDestructiveMigration(dropAllTables = true)
                .build()
    }
}
