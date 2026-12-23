package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "saved_records")
data class SavedRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val recordType: String,
    val district: String = "",
    val tehsil: String = "",
    val village: String = "",
    val khewatNumber: String = "",
    val khasraNumber: String = "",
    val ownerName: String = "",
    val sourceUrl: String,
    val localFilePath: String,
    val fileSizeBytes: Long,
    val savedAtMillis: Long = System.currentTimeMillis(),
    val folder: String = "General",
    val isFavorite: Boolean = false,
    val notes: String = "",
    val tags: String = "",
    val trashedAtMillis: Long? = null,
    val updatedAtMillis: Long = savedAtMillis
)
