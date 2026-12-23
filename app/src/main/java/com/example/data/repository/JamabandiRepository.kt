package com.example.data.repository

import com.example.data.local.DropdownCacheEntity
import com.example.data.local.DropdownCacheSerializer
import com.example.data.local.JamabandiDao
import com.example.data.local.PlotPresetEntity
import com.example.data.local.SavedRecordEntity
import com.example.data.portal.FormSelectField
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

    suspend fun cachePageDropdowns(
        sectionId: String,
        selectFields: List<FormSelectField>,
        selectedValues: Map<String, String>
    ) {
        if (selectFields.isEmpty()) return
        val now = System.currentTimeMillis()
        val entries = mutableListOf<DropdownCacheEntity>()

        for (index in selectFields.indices) {
            val field = selectFields[index]
            if (field.options.size <= 1) continue

            val parentSig = buildParentSignature(selectFields, index, selectedValues) ?: continue
            val key = DropdownCacheSerializer.buildCacheKey(sectionId, field.name, parentSig)
            entries.add(
                DropdownCacheEntity(
                    cacheKey = key,
                    sectionId = sectionId,
                    fieldName = field.name,
                    fieldLabel = field.label,
                    parentSignature = parentSig,
                    optionsJson = DropdownCacheSerializer.serializeOptions(field.options),
                    selectedDefault = field.selectedValue,
                    triggersPostBack = field.triggersPostBack,
                    cachedAtMillis = now
                )
            )
        }

        if (entries.isNotEmpty()) {
            dao.upsertDropdownCache(entries)
        }
    }

    /**
     * Merges cached child options into parsed selectFields whenever the server returns empty/single
     * placeholder lists or when updating selections optimistically from local cache.
     * Returns pair of (updatedFields, cacheHitCount).
     */
    suspend fun hydrateSelectFieldsFromCache(
        sectionId: String,
        selectFields: List<FormSelectField>,
        selectedValues: Map<String, String>,
        preferCacheWhenLarger: Boolean = false
    ): Pair<List<FormSelectField>, Int> {
        val (fields, hits, _) = hydrateSelectFieldsFromCacheWithMeta(
            sectionId = sectionId,
            selectFields = selectFields,
            selectedValues = selectedValues,
            preferCacheWhenLarger = preferCacheWhenLarger
        )
        return fields to hits
    }

    suspend fun hydrateSelectFieldsFromCacheWithMeta(
        sectionId: String,
        selectFields: List<FormSelectField>,
        selectedValues: Map<String, String>,
        preferCacheWhenLarger: Boolean = false
    ): Triple<List<FormSelectField>, Int, Long?> {
        if (selectFields.isEmpty()) return Triple(selectFields, 0, null)
        val now = System.currentTimeMillis()
        var hits = 0
        var oldestTs: Long? = null

        val updated = selectFields.mapIndexed { index, field ->
            val parentSig = buildParentSignature(selectFields, index, selectedValues)
                ?: return@mapIndexed field
            val key = DropdownCacheSerializer.buildCacheKey(sectionId, field.name, parentSig)
            val cached = dao.getDropdownCache(key)
            if (cached != null && (now - cached.cachedAtMillis) <= CACHE_TTL_MS) {
                val cachedOptions = DropdownCacheSerializer.deserializeOptions(cached.optionsJson)
                val shouldUseCache = cachedOptions.size > 1 &&
                    (field.options.size <= 1 || (preferCacheWhenLarger && cachedOptions.size > field.options.size))
                if (shouldUseCache) {
                    hits++
                    oldestTs = oldestTs?.let { minOf(it, cached.cachedAtMillis) } ?: cached.cachedAtMillis
                    val preservedSelection = selectedValues[field.name]
                        ?.takeIf { sel -> cachedOptions.any { it.value == sel } }
                        ?: cached.selectedDefault
                    return@mapIndexed field.copy(
                        options = cachedOptions,
                        selectedValue = preservedSelection
                    )
                }
            }
            field
        }
        return Triple(updated, hits, oldestTs)
    }

    suspend fun getCachedBootstrapFields(sectionId: String): List<FormSelectField> {
        return getCachedBootstrapFieldsWithMeta(sectionId).first
    }

    suspend fun getCachedBootstrapFieldsWithMeta(sectionId: String): Pair<List<FormSelectField>, Long?> {
        val now = System.currentTimeMillis()
        val cached = dao.getSectionDropdownCaches(sectionId)
            .filter { (now - it.cachedAtMillis) <= CACHE_TTL_MS && it.parentSignature.isBlank() }
        fun rankForField(name: String, label: String): Int {
            val s = "$name $label".lowercase()
            return when {
                s.contains("dist") -> 0
                s.contains("teh") -> 1
                s.contains("vill") || s.contains("hadbast") -> 2
                s.contains("year") || s.contains("jamabandi") -> 3
                else -> 4
            }
        }
        var oldestTs: Long? = null
        val fields = cached
            .sortedBy { rankForField(it.fieldName, it.fieldLabel) }
            .mapNotNull { entity ->
                val opts = DropdownCacheSerializer.deserializeOptions(entity.optionsJson)
                if (opts.size <= 1) return@mapNotNull null
                oldestTs = oldestTs?.let { minOf(it, entity.cachedAtMillis) } ?: entity.cachedAtMillis
                FormSelectField(
                    name = entity.fieldName,
                    id = entity.fieldName,
                    label = entity.fieldLabel,
                    options = opts,
                    selectedValue = entity.selectedDefault,
                    triggersPostBack = entity.triggersPostBack
                )
            }
        return fields to oldestTs
    }

    suspend fun clearDropdownCache(sectionId: String? = null) {
        if (sectionId.isNullOrBlank()) {
            dao.clearAllDropdownCache()
        } else {
            dao.clearSectionDropdownCache(sectionId)
        }
    }

    private fun buildParentSignature(
        selectFields: List<FormSelectField>,
        targetIndex: Int,
        selectedValues: Map<String, String>
    ): String? {
        if (targetIndex == 0) return ""
        val parts = mutableListOf<String>()
        for (i in 0 until targetIndex) {
            val parent = selectFields[i]
            val value = selectedValues[parent.name] ?: parent.selectedValue
            val label = parent.options.firstOrNull { it.value == value }?.label.orEmpty()
            if (DropdownCacheSerializer.isPlaceholderValue(value, label)) {
                return null
            }
            parts.add("${parent.name}=$value")
        }
        return parts.joinToString("|")
    }

    companion object {
        const val CACHE_TTL_MS: Long = 7L * 24 * 60 * 60 * 1000L
    }
}
