package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        VideoEntity::class,
        FolderEntity::class,
        PlaylistEntity::class,
        PlaylistVideoCrossRef::class,
        ChapterEntity::class,
        WatchHistoryEntity::class,
        VideoNoteEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class SvideoDatabase : RoomDatabase() {
    abstract fun svideoDao(): SvideoDao

    companion object {
        @Volatile
        private var INSTANCE: SvideoDatabase? = null

        fun getInstance(context: Context): SvideoDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    SvideoDatabase::class.java,
                    "svideo_local.db"
                )
                    .fallbackToDestructiveMigration(true)
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
