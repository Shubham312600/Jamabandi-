package com.example.ui.screens

import android.text.format.Formatter
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DriveFileMove
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.RestoreFromTrash
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarOutline
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.RecordType
import com.example.data.local.SavedRecordEntity
import com.example.data.portal.PortalPdfEngine
import com.example.i18n.AppStrings
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class VaultSortOrder(val label: String) {
    NEWEST("Newest"),
    OLDEST("Oldest"),
    TITLE("Title A–Z"),
    LARGEST("Largest")
}

@Composable
fun VaultScreen(
    strings: AppStrings,
    records: List<SavedRecordEntity>,
    searchQuery: String,
    selectedFilter: RecordType?,
    onSearchQueryChange: (String) -> Unit,
    onSelectFilter: (RecordType?) -> Unit,
    onOpenRecord: (SavedRecordEntity) -> Unit,
    onDeleteRecord: (SavedRecordEntity) -> Unit,
    onGoToPortal: () -> Unit,
    trashedRecords: List<SavedRecordEntity> = emptyList(),
    onRenameRecord: (SavedRecordEntity, String) -> Unit = { _, _ -> },
    onMoveRecords: (List<SavedRecordEntity>, String) -> Unit = { _, _ -> },
    onToggleFavorite: (SavedRecordEntity) -> Unit = {},
    onUpdateNotesAndTags: (SavedRecordEntity, String, String) -> Unit = { _, _, _ -> },
    onTrashRecords: (List<SavedRecordEntity>) -> Unit = { list -> list.forEach(onDeleteRecord) },
    onRestoreRecords: (List<SavedRecordEntity>) -> Unit = {},
    onActionMessage: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showTrash by remember { mutableStateOf(false) }
    var favoritesOnly by remember { mutableStateOf(false) }
    var sortOrder by remember { mutableStateOf(VaultSortOrder.NEWEST) }
    var selectionMode by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf(setOf<Long>()) }

    var pendingDeleteList by remember { mutableStateOf<List<SavedRecordEntity>>(emptyList()) }
    var renameTarget by remember { mutableStateOf<SavedRecordEntity?>(null) }
    var renameDraft by remember { mutableStateOf("") }
    var moveTargets by remember { mutableStateOf<List<SavedRecordEntity>>(emptyList()) }
    var moveFolderDraft by remember { mutableStateOf("General") }
    var notesTarget by remember { mutableStateOf<SavedRecordEntity?>(null) }
    var notesDraft by remember { mutableStateOf("") }
    var tagsDraft by remember { mutableStateOf("") }

    val sourceList = if (showTrash) trashedRecords else records
    val displayedRecords = remember(sourceList, searchQuery, selectedFilter, favoritesOnly, sortOrder) {
        val q = searchQuery.trim().lowercase()
        val filtered = sourceList.filter { rec ->
            if (selectedFilter != null && rec.recordType != selectedFilter.name) return@filter false
            if (favoritesOnly && !rec.isFavorite) return@filter false
            if (q.isNotEmpty()) {
                val hay = "${rec.title} ${rec.district} ${rec.tehsil} ${rec.village} ${rec.khewatNumber} ${rec.khasraNumber} ${rec.ownerName} ${rec.folder} ${rec.notes} ${rec.tags}".lowercase()
                if (!hay.contains(q)) return@filter false
            }
            true
        }
        when (sortOrder) {
            VaultSortOrder.NEWEST -> filtered.sortedByDescending { it.savedAtMillis }
            VaultSortOrder.OLDEST -> filtered.sortedBy { it.savedAtMillis }
            VaultSortOrder.TITLE -> filtered.sortedBy { it.title.lowercase() }
            VaultSortOrder.LARGEST -> filtered.sortedByDescending { it.fileSizeBytes }
        }
    }

    if (pendingDeleteList.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { pendingDeleteList = emptyList() },
            title = { Text(if (showTrash) "Delete permanently?" else strings.deleteRecordConfirmTitle) },
            text = {
                Text(
                    if (showTrash) {
                        "Permanently delete ${pendingDeleteList.size} record(s)? Physical files are removed only if unreferenced elsewhere."
                    } else {
                        "${strings.deleteRecordConfirmBody} (${pendingDeleteList.size} record(s))"
                    }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (showTrash) {
                            pendingDeleteList.forEach(onDeleteRecord)
                        } else {
                            onTrashRecords(pendingDeleteList)
                        }
                        pendingDeleteList = emptyList()
                        selectedIds = emptySet()
                        selectionMode = false
                    },
                    modifier = Modifier.testTag("confirm_delete_record")
                ) {
                    Text(
                        text = if (showTrash) "Delete Forever" else strings.deleteLabel,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteList = emptyList() }) {
                    Text(strings.cancelLabel)
                }
            }
        )
    }

    renameTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Rename record") },
            text = {
                OutlinedTextField(
                    value = renameDraft,
                    onValueChange = { renameDraft = it.take(120) },
                    label = { Text("Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val trimmed = renameDraft.trim()
                        if (trimmed.isNotEmpty()) {
                            onRenameRecord(target, trimmed)
                            renameTarget = null
                        }
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text(strings.cancelLabel) }
            }
        )
    }

    if (moveTargets.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { moveTargets = emptyList() },
            title = { Text("Move to folder") },
            text = {
                OutlinedTextField(
                    value = moveFolderDraft,
                    onValueChange = { moveFolderDraft = it.take(48) },
                    label = { Text("Folder name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onMoveRecords(moveTargets, moveFolderDraft.trim().ifBlank { "General" })
                        moveTargets = emptyList()
                        selectedIds = emptySet()
                        selectionMode = false
                    }
                ) { Text("Move") }
            },
            dismissButton = {
                TextButton(onClick = { moveTargets = emptyList() }) { Text(strings.cancelLabel) }
            }
        )
    }

    notesTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { notesTarget = null },
            title = { Text("Notes & tags") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = tagsDraft,
                        onValueChange = { tagsDraft = it.take(240) },
                        label = { Text("Tags (comma separated)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = notesDraft,
                        onValueChange = { notesDraft = it.take(2000) },
                        label = { Text("Personal notes (excluded from cloud backup)") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onUpdateNotesAndTags(target, notesDraft, tagsDraft)
                        notesTarget = null
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { notesTarget = null }) { Text(strings.cancelLabel) }
            }
        )
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = strings.vaultTitle,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = strings.vaultSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (sourceList.isNotEmpty()) {
                    TextButton(
                        onClick = {
                            selectionMode = !selectionMode
                            if (!selectionMode) selectedIds = emptySet()
                        }
                    ) {
                        Text(if (selectionMode) "Done" else "Select")
                    }
                }
            }

            if (selectionMode && selectedIds.isNotEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${selectedIds.size} selected",
                            style = MaterialTheme.typography.labelLarge
                        )
                        Row {
                            val selectedRecords = displayedRecords.filter { it.id in selectedIds }
                            if (!showTrash) {
                                TextButton(onClick = {
                                    moveFolderDraft = "General"
                                    moveTargets = selectedRecords
                                }) { Text("Move") }
                                TextButton(onClick = { pendingDeleteList = selectedRecords }) {
                                    Text("Trash", color = MaterialTheme.colorScheme.error)
                                }
                            } else {
                                TextButton(onClick = {
                                    onRestoreRecords(selectedRecords)
                                    selectedIds = emptySet()
                                    selectionMode = false
                                }) { Text("Restore") }
                                TextButton(onClick = { pendingDeleteList = selectedRecords }) {
                                    Text("Delete", color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = { Text(strings.searchRecordsPlaceholder) },
                leadingIcon = {
                    Icon(imageVector = Icons.Filled.Search, contentDescription = null)
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchQueryChange("") }) {
                            Icon(imageVector = Icons.Filled.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("vault_search_input")
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = !showTrash,
                    onClick = {
                        showTrash = false
                        selectedIds = emptySet()
                    },
                    label = { Text("Active (${records.size})") }
                )
                FilterChip(
                    selected = showTrash,
                    onClick = {
                        showTrash = true
                        selectedIds = emptySet()
                    },
                    label = { Text("Trash (${trashedRecords.size})") }
                )
                FilterChip(
                    selected = favoritesOnly,
                    onClick = { favoritesOnly = !favoritesOnly },
                    label = { Text("Favorites") }
                )
                FilterChip(
                    selected = false,
                    onClick = {
                        val all = VaultSortOrder.entries
                        sortOrder = all[(all.indexOf(sortOrder) + 1) % all.size]
                    },
                    label = { Text("Sort: ${sortOrder.label}") }
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val filterOptions = listOf(
                    null to strings.filterAll,
                    RecordType.NAKAL to strings.filterNakal,
                    RecordType.MUTATION to strings.filterMutation,
                    RecordType.MAP to strings.filterMap,
                    RecordType.DEED to strings.filterDeed
                )
                filterOptions.forEach { (type, label) ->
                    FilterChip(
                        selected = selectedFilter == type,
                        onClick = { onSelectFilter(type) },
                        label = { Text(label) }
                    )
                }
            }

            if (displayedRecords.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_empty_vault_1797514268130),
                            contentDescription = stringResource(id = R.string.cd_empty_vault),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(width = 220.dp, height = 165.dp)
                                .clip(MaterialTheme.shapes.large)
                        )
                        Text(
                            text = if (showTrash) "Trash is empty" else strings.emptyVaultTitle,
                            style = MaterialTheme.typography.titleLarge,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = if (showTrash) "Deleted records appear here until permanently removed." else strings.emptyVaultSubtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        if (!showTrash) {
                            Button(
                                onClick = onGoToPortal,
                                modifier = Modifier.testTag("empty_vault_portal_button")
                            ) {
                                Text(strings.goToPortalCta)
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(displayedRecords, key = { it.id }) { record ->
                        val isMissingFile = remember(record.localFilePath) {
                            val resolved = PortalPdfEngine.safeResolveRecordFile(context, record.localFilePath)
                            resolved == null || !resolved.exists()
                        }
                        VaultRecordCard(
                            record = record,
                            strings = strings,
                            formattedSize = Formatter.formatShortFileSize(context, record.fileSizeBytes),
                            isTrashed = showTrash,
                            isMissingFile = isMissingFile,
                            selectionMode = selectionMode,
                            isSelected = record.id in selectedIds,
                            onToggleSelected = {
                                selectedIds = if (record.id in selectedIds) {
                                    selectedIds - record.id
                                } else {
                                    selectedIds + record.id
                                }
                            },
                            onOpen = {
                                if (selectionMode) {
                                    selectedIds = if (record.id in selectedIds) selectedIds - record.id else selectedIds + record.id
                                } else {
                                    onOpenRecord(record)
                                }
                            },
                            onToggleFavorite = { onToggleFavorite(record) },
                            onRename = {
                                renameDraft = record.title
                                renameTarget = record
                            },
                            onMove = {
                                moveFolderDraft = record.folder
                                moveTargets = listOf(record)
                            },
                            onEditNotes = {
                                notesDraft = record.notes
                                tagsDraft = record.tags
                                notesTarget = record
                            },
                            onShare = {
                                val ok = PortalPdfEngine.shareSavedFile(
                                    context = context,
                                    filePath = record.localFilePath,
                                    title = record.title
                                )
                                if (!ok) onActionMessage("Unable to share: file missing or unavailable.")
                            },
                            onPrint = {
                                val ok = PortalPdfEngine.printSavedPdf(
                                    context = context,
                                    filePath = record.localFilePath,
                                    jobName = record.title
                                )
                                if (!ok) onActionMessage("Unable to print: file missing or print service unavailable.")
                            },
                            onRestore = { onRestoreRecords(listOf(record)) },
                            onDelete = { pendingDeleteList = listOf(record) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VaultRecordCard(
    record: SavedRecordEntity,
    strings: AppStrings,
    formattedSize: String,
    isTrashed: Boolean,
    isMissingFile: Boolean,
    selectionMode: Boolean,
    isSelected: Boolean,
    onToggleSelected: () -> Unit,
    onOpen: () -> Unit,
    onToggleFavorite: () -> Unit,
    onRename: () -> Unit,
    onMove: () -> Unit,
    onEditNotes: () -> Unit,
    onShare: () -> Unit,
    onPrint: () -> Unit,
    onRestore: () -> Unit,
    onDelete: () -> Unit
) {
    val dateLabel = remember(record.savedAtMillis) {
        SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date(record.savedAtMillis))
    }
    val typeEnum = remember(record.recordType) {
        runCatching { RecordType.valueOf(record.recordType) }.getOrDefault(RecordType.OTHER)
    }
    val typeIcon = when (typeEnum) {
        RecordType.NAKAL -> Icons.Filled.Description
        RecordType.MUTATION -> Icons.Filled.SwapHoriz
        RecordType.MAP -> Icons.Filled.Map
        RecordType.DEED -> Icons.Filled.Gavel
        RecordType.OTHER -> Icons.Filled.PictureAsPdf
    }
    val typeLabel = when (typeEnum) {
        RecordType.NAKAL -> strings.filterNakal
        RecordType.MUTATION -> strings.filterMutation
        RecordType.MAP -> strings.filterMap
        RecordType.DEED -> strings.filterDeed
        RecordType.OTHER -> "PDF"
    }

    OutlinedCard(
        onClick = onOpen,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("vault_record_card_${record.id}"),
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(
            width = if (isSelected) 2.dp else 1.dp,
            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
        ),
        colors = CardDefaults.outlinedCardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top
            ) {
                if (selectionMode) {
                    Checkbox(
                        checked = isSelected,
                        onCheckedChange = { onToggleSelected() }
                    )
                }
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = typeIcon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = typeLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Folder,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = record.folder,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = formattedSize,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = record.title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (isMissingFile) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Warning,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Physical file missing on device",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                    if (record.tags.isNotBlank()) {
                        Text(
                            text = "Tags: ${record.tags}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (record.notes.isNotBlank()) {
                        Text(
                            text = record.notes,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    val locationParts = listOf(record.village, record.tehsil, record.district)
                        .filter { it.isNotBlank() }
                        .joinToString(", ")
                    if (locationParts.isNotBlank()) {
                        Text(
                            text = locationParts,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = "${strings.savedDatePrefix} $dateLabel",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (!isTrashed) {
                    IconButton(onClick = onToggleFavorite) {
                        Icon(
                            imageVector = if (record.isFavorite) Icons.Filled.Star else Icons.Filled.StarOutline,
                            contentDescription = if (record.isFavorite) "Remove favorite" else "Add favorite",
                            tint = if (record.isFavorite) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilledTonalButton(
                    onClick = onOpen,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.PictureAsPdf,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.openRecordAction)
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (!isTrashed) {
                        IconButton(onClick = onRename) {
                            Icon(Icons.Filled.Edit, contentDescription = "Rename")
                        }
                        IconButton(onClick = onMove) {
                            Icon(Icons.Filled.DriveFileMove, contentDescription = "Move folder")
                        }
                        IconButton(onClick = onEditNotes) {
                            Icon(Icons.Filled.Description, contentDescription = "Notes and tags")
                        }
                        IconButton(onClick = onShare) {
                            Icon(
                                imageVector = Icons.Filled.Share,
                                contentDescription = strings.sharePdfAction,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(onClick = onPrint) {
                            Icon(
                                imageVector = Icons.Filled.Print,
                                contentDescription = strings.printAction,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        IconButton(onClick = onRestore) {
                            Icon(Icons.Filled.RestoreFromTrash, contentDescription = "Restore record")
                        }
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Filled.DeleteOutline,
                            contentDescription = strings.deleteLabel,
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}
