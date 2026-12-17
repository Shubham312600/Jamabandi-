package com.example.data.repository

import com.example.data.local.JamabandiDao
import com.example.data.local.PlotPresetEntity
import com.example.data.local.SavedRecordEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File

class JamabandiRepository(private val dao: JamabandiDao) {

    val allRecords: Flow<List<SavedRecordEntity>> = dao.observeAllRecords()
    val allPresets: Flow<List<PlotPresetEntity>> = dao.observeAllPresets()

    suspend fun saveRecord(record: SavedRecordEntity): Long = dao.insertRecord(record)

    suspend fun deleteRecord(record: SavedRecordEntity) {
        dao.deleteRecordById(record.id)
        withContext(Dispatchers.IO) {
            val file = File(record.localFilePath)
            if (file.exists()) {
                file.delete()
            }
        }
    }

    suspend fun savePreset(preset: PlotPresetEntity): Long = dao.insertPreset(preset)

    suspend fun deletePreset(id: Long) = dao.deletePresetById(id)
}
