package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "plot_presets")
data class PlotPresetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val label: String,
    val district: String = "",
    val tehsil: String = "",
    val village: String = "",
    val khewatNumber: String = "",
    val khasraNumber: String = "",
    val ownerName: String = "",
    val createdAtMillis: Long = System.currentTimeMillis()
) {
    fun primaryCopyToken(): String = when {
        khewatNumber.isNotBlank() -> khewatNumber
        khasraNumber.isNotBlank() -> khasraNumber
        ownerName.isNotBlank() -> ownerName
        village.isNotBlank() -> village
        else -> label
    }
}
