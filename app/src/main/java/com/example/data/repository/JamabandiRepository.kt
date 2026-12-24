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
    val trashedRecords: Flow<List<SavedRecordEntity>> = dao.observeTrashedRecords()
    val allPresets: Flow<List<PlotPresetEntity>> = dao.observeAllPresets()

    suspend fun saveRecord(record: SavedRecordEntity): Long = dao.insertRecord(record)

    suspend fun renameRecord(id: Long, newTitle: String): Boolean {
        val trimmed = newTitle.trim().take(120)
        if (trimmed.isBlank()) return false
        dao.renameRecordById(id, trimmed, System.currentTimeMillis())
        return true
    }

    suspend fun moveRecordToFolder(id: Long, folder: String) {
        val safeFolder = sanitizeFolderName(folder)
        dao.moveRecordToFolder(id, safeFolder, System.currentTimeMillis())
    }

    suspend fun moveRecordsToFolder(ids: List<Long>, folder: String) {
        if (ids.isEmpty()) return
        dao.moveRecordsToFolder(ids, sanitizeFolderName(folder), System.currentTimeMillis())
    }

    suspend fun toggleFavorite(record: SavedRecordEntity) {
        dao.setRecordFavorite(record.id, !record.isFavorite, System.currentTimeMillis())
    }

    suspend fun updateNotesAndTags(id: Long, notes: String, tags: String) {
        val cleanNotes = notes.trim().take(2000)
        val cleanTags = tags.split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .take(20)
            .joinToString(", ")
        dao.updateRecordNotesAndTags(id, cleanNotes, cleanTags, System.currentTimeMillis())
    }

    suspend fun moveRecordToTrash(id: Long) {
        dao.trashRecordById(id, System.currentTimeMillis())
    }

    suspend fun moveRecordsToTrash(ids: List<Long>) {
        if (ids.isEmpty()) return
        dao.trashRecordsByIds(ids, System.currentTimeMillis())
    }

    suspend fun restoreRecord(id: Long) {
        dao.restoreRecordById(id, System.currentTimeMillis())
    }

    suspend fun restoreRecords(ids: List<Long>) {
        if (ids.isEmpty()) return
        dao.restoreRecordsByIds(ids, System.currentTimeMillis())
    }

    /**
     * Permanently removes the DB row and only deletes the physical file if NO other
     * database row references it and the path resides safely inside [allowedDir].
     */
    suspend fun deleteRecord(record: SavedRecordEntity, allowedDir: File? = null) {
        val path = record.localFilePath
        dao.deleteRecordById(record.id)
        deleteFileIfUnreferenced(path, allowedDir)
    }

    suspend fun deleteRecordsPermanently(records: List<SavedRecordEntity>, allowedDir: File? = null) {
        if (records.isEmpty()) return
        val ids = records.map { it.id }
        val uniquePaths = records.map { it.localFilePath }.distinct()
        dao.deleteRecordsByIds(ids)
        for (path in uniquePaths) {
            deleteFileIfUnreferenced(path, allowedDir)
        }
    }

    private suspend fun deleteFileIfUnreferenced(path: String, allowedDir: File?) {
        if (path.isBlank()) return
        val remainingRefs = dao.countReferencesToFile(path)
        if (remainingRefs > 0) return
        withContext(Dispatchers.IO) {
            val file = File(path)
            if (allowedDir != null) {
                val canonicalDir = runCatching { allowedDir.canonicalPath }.getOrNull() ?: return@withContext
                val canonicalFile = runCatching { file.canonicalPath }.getOrNull() ?: return@withContext
                if (!canonicalFile.startsWith(canonicalDir + File.separator)) return@withContext
            }
            if (file.exists() && file.isFile) {
                file.delete()
            }
        }
    }

    suspend fun auditVaultStorage(recordsDir: File): VaultStorageAudit = withContext(Dispatchers.IO) {
        val allRecords = dao.getAllRecordsIncludingTrash()
        val referencedCanonical = hashSetOf<String>()
        val missing = mutableListOf<SavedRecordEntity>()
        var referencedBytes = 0L

        for (record in allRecords) {
            val f = File(record.localFilePath)
            val canon = runCatching { f.canonicalPath }.getOrNull()
            val isNewReference = if (canon != null) referencedCanonical.add(canon) else true
            if (!f.exists() || !f.isFile) {
                missing.add(record)
            } else if (isNewReference) {
                referencedBytes += f.length()
            }
        }

        val orphans = mutableListOf<File>()
        var orphanBytes = 0L
        val dirFiles = recordsDir.listFiles().orEmpty()
        for (file in dirFiles) {
            if (!file.isFile) continue
            val canon = runCatching { file.canonicalPath }.getOrNull() ?: continue
            if (canon !in referencedCanonical) {
                orphans.add(file)
                orphanBytes += file.length()
            }
        }

        VaultStorageAudit(
            missingRecords = missing,
            orphanFiles = orphans,
            totalReferencedBytes = referencedBytes,
            totalOrphanBytes = orphanBytes
        )
    }

    suspend fun removeOrphanFiles(recordsDir: File): Int = withContext(Dispatchers.IO) {
        val audit = auditVaultStorage(recordsDir)
        val canonicalDir = runCatching { recordsDir.canonicalPath }.getOrNull() ?: return@withContext 0
        var deleted = 0
        for (file in audit.orphanFiles) {
            val canon = runCatching { file.canonicalPath }.getOrNull() ?: continue
            if (canon.startsWith(canonicalDir + File.separator) && file.delete()) {
                deleted++
            }
        }
        deleted
    }

    private fun sanitizeFolderName(raw: String): String {
        val cleaned = raw.trim().replace(Regex("[\\\\/]+"), " ").take(48)
        return cleaned.ifBlank { "General" }
    }

    suspend fun savePreset(preset: PlotPresetEntity): Long = dao.insertPreset(preset)

    suspend fun deletePreset(id: Long) = dao.deletePresetById(id)

    data class VaultStorageAudit(
        val missingRecords: List<SavedRecordEntity>,
        val orphanFiles: List<File>,
        val totalReferencedBytes: Long,
        val totalOrphanBytes: Long
    )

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
            // Avoid blowing past Android SQLite's 2MB CursorWindow limit on massive villages
            // (e.g., Palwal with 13,806+ Khasra numbers and 6,000+ Khewat/Khatoni options).
            if (field.options.size <= 1 || field.options.size > MAX_CACHED_OPTIONS) continue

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
        const val MAX_CACHED_OPTIONS: Int = 2500
    }
}
