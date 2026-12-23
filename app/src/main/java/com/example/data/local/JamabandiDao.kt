package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface JamabandiDao {
    @Query("SELECT * FROM saved_records WHERE trashedAtMillis IS NULL ORDER BY savedAtMillis DESC")
    fun observeAllRecords(): Flow<List<SavedRecordEntity>>

    @Query("SELECT * FROM saved_records WHERE trashedAtMillis IS NOT NULL ORDER BY trashedAtMillis DESC")
    fun observeTrashedRecords(): Flow<List<SavedRecordEntity>>

    @Query("SELECT * FROM saved_records ORDER BY savedAtMillis DESC")
    suspend fun getAllRecordsIncludingTrash(): List<SavedRecordEntity>

    @Query("SELECT localFilePath FROM saved_records")
    suspend fun getAllReferencedFilePaths(): List<String>

    @Query("SELECT COUNT(*) FROM saved_records WHERE localFilePath = :filePath")
    suspend fun countReferencesToFile(filePath: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecord(record: SavedRecordEntity): Long

    @Query("UPDATE saved_records SET title = :title, updatedAtMillis = :updatedAtMillis WHERE id = :id")
    suspend fun renameRecordById(id: Long, title: String, updatedAtMillis: Long)

    @Query("UPDATE saved_records SET folder = :folder, updatedAtMillis = :updatedAtMillis WHERE id = :id")
    suspend fun moveRecordToFolder(id: Long, folder: String, updatedAtMillis: Long)

    @Query("UPDATE saved_records SET folder = :folder, updatedAtMillis = :updatedAtMillis WHERE id IN (:ids)")
    suspend fun moveRecordsToFolder(ids: List<Long>, folder: String, updatedAtMillis: Long)

    @Query("UPDATE saved_records SET isFavorite = :isFavorite, updatedAtMillis = :updatedAtMillis WHERE id = :id")
    suspend fun setRecordFavorite(id: Long, isFavorite: Boolean, updatedAtMillis: Long)

    @Query("UPDATE saved_records SET notes = :notes, tags = :tags, updatedAtMillis = :updatedAtMillis WHERE id = :id")
    suspend fun updateRecordNotesAndTags(id: Long, notes: String, tags: String, updatedAtMillis: Long)

    @Query("UPDATE saved_records SET trashedAtMillis = :trashedAtMillis, updatedAtMillis = :trashedAtMillis WHERE id = :id")
    suspend fun trashRecordById(id: Long, trashedAtMillis: Long)

    @Query("UPDATE saved_records SET trashedAtMillis = :trashedAtMillis, updatedAtMillis = :trashedAtMillis WHERE id IN (:ids)")
    suspend fun trashRecordsByIds(ids: List<Long>, trashedAtMillis: Long)

    @Query("UPDATE saved_records SET trashedAtMillis = NULL, updatedAtMillis = :updatedAtMillis WHERE id = :id")
    suspend fun restoreRecordById(id: Long, updatedAtMillis: Long)

    @Query("UPDATE saved_records SET trashedAtMillis = NULL, updatedAtMillis = :updatedAtMillis WHERE id IN (:ids)")
    suspend fun restoreRecordsByIds(ids: List<Long>, updatedAtMillis: Long)

    @Query("DELETE FROM saved_records WHERE id = :id")
    suspend fun deleteRecordById(id: Long)

    @Query("DELETE FROM saved_records WHERE id IN (:ids)")
    suspend fun deleteRecordsByIds(ids: List<Long>)

    @Query("SELECT * FROM saved_records WHERE id = :id LIMIT 1")
    suspend fun getRecordById(id: Long): SavedRecordEntity?

    @Query("SELECT * FROM plot_presets ORDER BY createdAtMillis DESC")
    fun observeAllPresets(): Flow<List<PlotPresetEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPreset(preset: PlotPresetEntity): Long

    @Query("DELETE FROM plot_presets WHERE id = :id")
    suspend fun deletePresetById(id: Long)

    @Query("SELECT * FROM dropdown_cache WHERE cacheKey = :cacheKey LIMIT 1")
    suspend fun getDropdownCache(cacheKey: String): DropdownCacheEntity?

    @Query("SELECT * FROM dropdown_cache WHERE sectionId = :sectionId ORDER BY cachedAtMillis DESC")
    suspend fun getSectionDropdownCaches(sectionId: String): List<DropdownCacheEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDropdownCache(items: List<DropdownCacheEntity>)

    @Query("DELETE FROM dropdown_cache WHERE sectionId = :sectionId")
    suspend fun clearSectionDropdownCache(sectionId: String)

    @Query("DELETE FROM dropdown_cache")
    suspend fun clearAllDropdownCache()
}
