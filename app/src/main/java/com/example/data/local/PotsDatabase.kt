package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [PotsLogEntity::class, StandTestEntity::class],
    version = 1,
    exportSchema = false
)
abstract class PotsDatabase : RoomDatabase() {
    abstract fun potsLogDao(): PotsLogDao

    companion object {
        @Volatile
        private var INSTANCE: PotsDatabase? = null

        fun getInstance(context: Context): PotsDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    PotsDatabase::class.java,
                    "potspod_lab.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
