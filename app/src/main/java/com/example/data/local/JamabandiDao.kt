package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface JamabandiDao {
    @Query("SELECT * FROM saved_records ORDER BY savedAtMillis DESC")
    fun observeAllRecords(): Flow<List<SavedRecordEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecord(record: SavedRecordEntity): Long

    @Query("DELETE FROM saved_records WHERE id = :id")
    suspend fun deleteRecordById(id: Long)

    @Query("SELECT * FROM saved_records WHERE id = :id LIMIT 1")
    suspend fun getRecordById(id: Long): SavedRecordEntity?

    @Query("SELECT * FROM plot_presets ORDER BY createdAtMillis DESC")
    fun observeAllPresets(): Flow<List<PlotPresetEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPreset(preset: PlotPresetEntity): Long

    @Query("DELETE FROM plot_presets WHERE id = :id")
    suspend fun deletePresetById(id: Long)
}
