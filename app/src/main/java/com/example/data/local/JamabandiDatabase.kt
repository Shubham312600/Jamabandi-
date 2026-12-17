package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [SavedRecordEntity::class, PlotPresetEntity::class, DropdownCacheEntity::class],
    version = 2,
    exportSchema = false
)
abstract class JamabandiDatabase : RoomDatabase() {
    abstract fun jamabandiDao(): JamabandiDao

    companion object {
        @Volatile
        private var instance: JamabandiDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `dropdown_cache` (
                        `cacheKey` TEXT NOT NULL,
                        `sectionId` TEXT NOT NULL,
                        `fieldName` TEXT NOT NULL,
                        `fieldLabel` TEXT NOT NULL,
                        `parentSignature` TEXT NOT NULL,
                        `optionsJson` TEXT NOT NULL,
                        `selectedDefault` TEXT NOT NULL,
                        `triggersPostBack` INTEGER NOT NULL,
                        `cachedAtMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`cacheKey`)
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): JamabandiDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    JamabandiDatabase::class.java,
                    "jamabandi_vault.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
