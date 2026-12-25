package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [SwapRecordEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class FaceVaultDatabase : RoomDatabase() {
    abstract fun swapRecordDao(): SwapRecordDao

    companion object {
        @Volatile
        private var instance: FaceVaultDatabase? = null

        fun getInstance(context: Context): FaceVaultDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    FaceVaultDatabase::class.java,
                    "facevault_local.db",
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
