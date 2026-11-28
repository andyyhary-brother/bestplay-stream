package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
  entities = [SavedSourceEntity::class, ChannelItemEntity::class],
  version = 1,
  exportSchema = false,
)
abstract class OttDatabase : RoomDatabase() {
  abstract fun ottDao(): OttDao

  companion object {
    @Volatile private var instance: OttDatabase? = null

    fun getInstance(context: Context): OttDatabase {
      return instance
        ?: synchronized(this) {
          instance
            ?: Room.databaseBuilder(
                context.applicationContext,
                OttDatabase::class.java,
                "playlink_ott.db",
              )
              .build()
              .also { instance = it }
        }
    }
  }
}
