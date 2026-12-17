package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [SavedRecordEntity::class, PlotPresetEntity::class],
    version = 1,
    exportSchema = false
)
abstract class JamabandiDatabase : RoomDatabase() {
    abstract fun jamabandiDao(): JamabandiDao

    companion object {
        @Volatile
        private var instance: JamabandiDatabase? = null

        fun getInstance(context: Context): JamabandiDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    JamabandiDatabase::class.java,
                    "jamabandi_vault.db"
                ).build().also { instance = it }
            }
        }
    }
}
