package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.data.model.PalmScan

@Database(entities = [PalmScan::class], version = 3, exportSchema = false)
abstract class PalmScanDatabase : RoomDatabase() {
    abstract fun palmScanDao(): PalmScanDao

    companion object {
        @Volatile
        private var INSTANCE: PalmScanDatabase? = null

        fun getDatabase(context: Context): PalmScanDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    PalmScanDatabase::class.java,
                    "palm_scan_database"
                )
                .fallbackToDestructiveMigration()
                .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
