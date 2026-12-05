package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [WallpaperProjectEntity::class, FavoriteEffectEntity::class],
    version = 1,
    exportSchema = false
)
abstract class BlurWallDatabase : RoomDatabase() {
    abstract fun blurWallDao(): BlurWallDao

    companion object {
        @Volatile
        private var INSTANCE: BlurWallDatabase? = null

        fun getInstance(context: Context): BlurWallDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    BlurWallDatabase::class.java,
                    "blurwall_local.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
