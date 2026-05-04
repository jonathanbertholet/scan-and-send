package com.example.myapplication.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ScanEntity::class,
        RecipientEntity::class,
        TagEntity::class,
        ScanTagCrossRef::class,
        ScanRecipientCrossRef::class
    ],
    version = 6,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun scanDao(): ScanDao
    abstract fun recipientDao(): RecipientDao
    abstract fun tagDao(): TagDao
    abstract fun scanTagDao(): ScanTagDao
    abstract fun scanRecipientDao(): ScanRecipientDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "scan_mailer_db"
                )
                    // Safe during early development — wipes DB on schema change
                    .fallbackToDestructiveMigration(true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
