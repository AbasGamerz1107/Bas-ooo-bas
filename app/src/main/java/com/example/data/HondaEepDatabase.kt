package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [ReadLogEntity::class], version = 1, exportSchema = false)
abstract class HondaEepDatabase : RoomDatabase() {
    abstract fun readLogDao(): ReadLogDao

    companion object {
        @Volatile
        private var INSTANCE: HondaEepDatabase? = null

        fun getInstance(context: Context): HondaEepDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    HondaEepDatabase::class.java,
                    "honda_eep_local.db",
                ).build().also { INSTANCE = it }
            }
    }
}
