package com.example.ui

import android.content.Context
import android.net.Uri
import android.webkit.WebView
import java.io.File
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.JamabandiDatabase
import com.example.data.local.PlotPresetEntity
import com.example.data.local.RecordType
import com.example.data.local.SavedRecordEntity
import com.example.data.portal.AspNetPortalClient
import com.example.data.portal.CaptchaState
import com.example.data.portal.CaptchaTokenState
import com.example.data.portal.DiagnosticStageName
import com.example.data.portal.DiscoveredMenuLink
import com.example.data.portal.FetchMode
import com.example.data.portal.FormRadioGroup
import com.example.data.portal.FormRadioOption
import com.example.data.portal.FormSelectField
import com.example.data.portal.FormSubmitButton
import com.example.data.portal.ImportedDocumentResult
import com.example.data.portal.NakalDocumentExporter
import com.example.data.portal.NakalReportParser
import com.example.data.portal.NativePortalPage
import com.example.data.portal.ParsedActionLink
import com.example.data.portal.ParsedResultTable
import com.example.data.portal.PortalDiagnosticsReport
import com.example.data.portal.PortalErrorCode
import com.example.data.portal.PortalPdfEngine
import com.example.data.portal.PortalSection
import com.example.data.portal.SessionStatus
import com.example.data.preferences.AppThemeMode
import com.example.data.preferences.PreferencesRepository
import com.example.data.repository.JamabandiRepository
import org.jsoup.Jsoup
import com.example.i18n.AppLanguage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

sealed interface UiEvent {
    data class ShowMessage(
        val message: String,
        val openVaultAction: Boolean = false,
        val chooseFolderAction: Boolean = false
    ) : UiEvent
    data class OpenSavedRecord(val record: SavedRecordEntity) : UiEvent
}

data class PortalLoadCommand(
    val url: String,
    val section: PortalSection,
    val requestId: Long = System.currentTimeMillis()
)

data class NativeLookupUiState(
    val section: PortalSection = PortalSection.NAKAL,
    val targetUrl: String = PortalSection.NAKAL.defaultUrl,
    val fetchMode: FetchMode = FetchMode.BACKEND_INTEGRATION,
    val sessionStatus: SessionStatus = SessionStatus.NONE,
    val isLoading: Boolean = false,
    val isPostingBack: Boolean = false,
    val page: NativePortalPage? = null,
    val selectValues: Map<String, String> = emptyMap(),
    val radioValues: Map<String, String> = emptyMap(),
    val textValues: Map<String, String> = emptyMap(),
    val errorMessage: String? = null,
    val errorCode: PortalErrorCode? = null,
    val errorStage: DiagnosticStageName? = null,
    val lastLiveSuccessAtMillis: Long? = null,
    val diagnosticsReport: PortalDiagnosticsReport? = null,
    val isRunningDiagnostics: Boolean = false,
    val importedDocument: ImportedDocumentResult? = null,
    val importError: String? = null
)

class JamabandiViewModel(
    private val repository: JamabandiRepository,
    private val preferences: PreferencesRepository
) : ViewModel() {

    val language: StateFlow<AppLanguage> = preferences.languageFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppLanguage.ENGLISH)

    val themeMode: StateFlow<AppThemeMode> = preferences.themeModeFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppThemeMode.SYSTEM)

    val desktopViewport: StateFlow<Boolean> = preferences.desktopViewportFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    val webPortalEnabled: StateFlow<Boolean> = preferences.webPortalEnabledFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    val syncTokenRefreshSeconds: StateFlow<Int> = preferences.syncTokenRefreshSecondsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    val saveFolderUri: StateFlow<String?> = preferences.saveFolderUriFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val saveFolderPath: StateFlow<String?> = preferences.saveFolderPathFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val aiBackendUrl: StateFlow<String> = preferences.aiBackendUrlFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, "")

    val aiConnectionMode: StateFlow<String> = preferences.aiConnectionModeFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, "direct_gemini")

    val aiModelId: StateFlow<String> = preferences.aiModelIdFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, "gemini-2.5-flash")

    private var lastFallbackExport: Triple<File, String, String>? = null

    val allRecords: StateFlow<List<SavedRecordEntity>> = repository.allRecords
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val plotPresets: StateFlow<List<PlotPresetEntity>> = repository.allPresets
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedFilter = MutableStateFlow<RecordType?>(null)
    val selectedFilter: StateFlow<RecordType?> = _selectedFilter.asStateFlow()

    val filteredRecords: StateFlow<List<SavedRecordEntity>> = combine(
        allRecords,
        _searchQuery,
        _selectedFilter
    ) { records, query, filter ->
        val normalizedQuery = query.trim().lowercase()
        records.filter { item ->
            val matchesFilter = filter == null || item.recordType == filter.name
            val matchesQuery = normalizedQuery.isEmpty() || listOf(
                item.title,
                item.district,
                item.tehsil,
                item.village,
                item.khewatNumber,
                item.khasraNumber,
                item.ownerName
            ).any { it.lowercase().contains(normalizedQuery) }
            matchesFilter && matchesQuery
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _portalCommand = MutableStateFlow(
        PortalLoadCommand(
            url = PortalSection.HOME.defaultUrl,
            section = PortalSection.HOME
        )
    )
    val portalCommand: StateFlow<PortalLoadCommand> = _portalCommand.asStateFlow()

    private val _discoveredMenu = MutableStateFlow<List<DiscoveredMenuLink>>(emptyList())
    val discoveredMenu: StateFlow<List<DiscoveredMenuLink>> = _discoveredMenu.asStateFlow()

    private val _isMenuLoading = MutableStateFlow(false)
    val isMenuLoading: StateFlow<Boolean> = _isMenuLoading.asStateFlow()

    private val _menuError = MutableStateFlow<String?>(null)
    val menuError: StateFlow<String?> = _menuError.asStateFlow()

    private val _nativeLookupState = MutableStateFlow(NativeLookupUiState())
    val nativeLookupState: StateFlow<NativeLookupUiState> = _nativeLookupState.asStateFlow()

    private val _isCapturingPdf = MutableStateFlow(false)
    val isCapturingPdf: StateFlow<Boolean> = _isCapturingPdf.asStateFlow()

    private val _captchaTokenState = MutableStateFlow(AspNetPortalClient.currentCaptchaTokenState())
    val captchaTokenState: StateFlow<CaptchaTokenState> = _captchaTokenState.asStateFlow()

    private val _showTokenRefreshPrompt = MutableStateFlow(false)
    val showTokenRefreshPrompt: StateFlow<Boolean> = _showTokenRefreshPrompt.asStateFlow()

    private val _syncTokenRemainingSeconds = MutableStateFlow<Int?>(null)
    val syncTokenRemainingSeconds: StateFlow<Int?> = _syncTokenRemainingSeconds.asStateFlow()

    private val _isFetcherScreenActive = MutableStateFlow(false)
    private var timerAnchorMillis: Long = System.currentTimeMillis()

    private val _events = MutableSharedFlow<UiEvent>()
    val events = _events.asSharedFlow()

    private var activeLookupJob: Job? = null
    private var warmupNakalJob: Job? = null

    init {
        viewModelScope.launch {
            while (isActive) {
                delay(1_000L)
                val intervalSec = syncTokenRefreshSeconds.value
                if (intervalSec <= 0 || !_isFetcherScreenActive.value) {
                    _syncTokenRemainingSeconds.value = if (intervalSec > 0) intervalSec else null
                    continue
                }
                val elapsedSec = ((System.currentTimeMillis() - timerAnchorMillis) / 1000L).toInt().coerceAtLeast(0)
                val remaining = (intervalSec - elapsedSec).coerceAtLeast(0)
                _syncTokenRemainingSeconds.value = remaining
                val state = _nativeLookupState.value
                if (remaining == 0 && !_showTokenRefreshPrompt.value && !state.isLoading && !state.isPostingBack) {
                    _showTokenRefreshPrompt.value = true
                }
            }
        }
    }

    private fun sanitizeModuleUrl(section: PortalSection, candidateUrl: String?): String {
        val trimmed = candidateUrl?.trim().orEmpty()
        return if (trimmed.isBlank() || PortalSection.isErrorPageUrl(trimmed)) {
            section.resolveUrl(_discoveredMenu.value)
        } else {
            trimmed
        }
    }

    fun refreshLivePortalMenu() {
        if (_isMenuLoading.value) return
        viewModelScope.launch {
            _isMenuLoading.value = true
            _menuError.value = null
            val result = AspNetPortalClient.fetchLivePortalMenu()
            result.fold(
                onSuccess = { links ->
                    _discoveredMenu.value = links
                },
                onFailure = { err ->
                    _menuError.value = err.message ?: "Network error"
                }
            )
            _isMenuLoading.value = false
        }
    }

    fun toggleLanguage() {
        val next = if (language.value == AppLanguage.ENGLISH) AppLanguage.HINDI else AppLanguage.ENGLISH
        viewModelScope.launch {
            preferences.setLanguage(next)
        }
    }

    fun setLanguage(target: AppLanguage) {
        viewModelScope.launch {
            preferences.setLanguage(target)
        }
    }

    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch {
            preferences.setThemeMode(mode)
        }
    }

    fun resetSettingsToDefaults(toastMessage: String) {
        timerAnchorMillis = System.currentTimeMillis()
        _showTokenRefreshPrompt.value = false
        viewModelScope.launch {
            preferences.resetToDefaults()
            _events.emit(UiEvent.ShowMessage(toastMessage))
        }
    }

    fun setDesktopViewport(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setDesktopViewport(enabled)
        }
    }

    fun setWebPortalEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setWebPortalEnabled(enabled)
        }
    }

    fun setSyncTokenRefreshSeconds(seconds: Int) {
        timerAnchorMillis = System.currentTimeMillis()
        _showTokenRefreshPrompt.value = false
        viewModelScope.launch {
            preferences.setSyncTokenRefreshSeconds(seconds)
        }
    }

    fun setAiBackendUrl(url: String) {
        viewModelScope.launch {
            preferences.setAiBackendUrl(url)
        }
    }

    fun setAiConnectionMode(mode: String) {
        viewModelScope.launch {
            preferences.setAiConnectionMode(mode)
        }
    }

    fun setAiModelId(modelId: String) {
        viewModelScope.launch {
            preferences.setAiModelId(modelId)
        }
    }

    fun setCustomSaveFolder(
        context: Context,
        treeUri: Uri,
        displayPath: String,
        folderSetToastFormat: String,
        savedToFolderFormat: String? = null
    ) {
        viewModelScope.launch {
            preferences.setSaveFolder(treeUri.toString(), displayPath)
            val pending = lastFallbackExport
            lastFallbackExport = null
            if (pending != null && pending.first.exists() && pending.first.length() > 0L) {
                val copyRes = PortalPdfEngine.exportFileToPublicStorage(
                    context = context,
                    sourceFile = pending.first,
                    displayFileName = pending.second,
                    mimeType = pending.third,
                    customTreeUriString = treeUri.toString()
                )
                val msg = copyRes.fold(
                    onSuccess = { out ->
                        if (!savedToFolderFormat.isNullOrBlank()) {
                            String.format(savedToFolderFormat, out.displayPath)
                        } else {
                            String.format(folderSetToastFormat, displayPath)
                        }
                    },
                    onFailure = {
                        String.format(folderSetToastFormat, displayPath)
                    }
                )
                _events.emit(UiEvent.ShowMessage(msg, openVaultAction = true))
            } else {
                _events.emit(UiEvent.ShowMessage(String.format(folderSetToastFormat, displayPath)))
            }
        }
    }

    fun clearCustomSaveFolder(toastMessage: String) {
        viewModelScope.launch {
            preferences.clearSaveFolder()
            _events.emit(UiEvent.ShowMessage(toastMessage))
        }
    }

    fun setFetcherScreenActive(active: Boolean) {
        val wasActive = _isFetcherScreenActive.value
        _isFetcherScreenActive.value = active
        if (active && !wasActive) {
            val interval = syncTokenRefreshSeconds.value
            val elapsed = ((System.currentTimeMillis() - timerAnchorMillis) / 1000L).toInt()
            if (interval > 0 && elapsed >= interval) {
                // Avoid firing immediately on tab switch if user wasn't even on the screen; reset anchor cleanly
                timerAnchorMillis = System.currentTimeMillis()
            }
        } else if (!active) {
            _showTokenRefreshPrompt.value = false
        }
    }

    fun snoozeTokenRefreshPrompt() {
        timerAnchorMillis = System.currentTimeMillis()
        _showTokenRefreshPrompt.value = false
    }

    fun launchPortalSection(section: PortalSection, explicitUrl: String? = null) {
        val resolved = explicitUrl ?: section.resolveUrl(_discoveredMenu.value)
        _portalCommand.value = PortalLoadCommand(
            url = resolved,
            section = section,
            requestId = System.currentTimeMillis()
        )
    }

    private inline fun <T> runSuspendSafe(block: () -> T): Result<T> {
        return try {
            Result.success(block())
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    fun openNativeLookup(
        section: PortalSection,
        explicitUrl: String? = null,
        forceFresh: Boolean = false
    ) {
        val resolved = sanitizeModuleUrl(section, explicitUrl)
        if (!section.isHighestPriority || forceFresh) {
            warmupNakalJob?.cancel()
        }
        activeLookupJob?.cancel()
        activeLookupJob = viewModelScope.launch {
            val (cachedBootstrap, cachedOldestAt) = runSuspendSafe {
                repository.getCachedBootstrapFieldsWithMeta(section.id)
            }.getOrDefault(emptyList<FormSelectField>() to null)

            val bootstrapPage = if (cachedBootstrap.isNotEmpty()) {
                NativePortalPage(
                    currentUrl = resolved,
                    formActionUrl = resolved,
                    pageTitle = "Jamabandi ${section.name}",
                    hiddenFields = emptyMap(),
                    selectFields = cachedBootstrap,
                    radioGroups = emptyList(),
                    textFields = emptyList(),
                    submitButtons = emptyList(),
                    captchaImageBytes = null,
                    captchaImageUrl = null,
                    cachedDropdownCount = cachedBootstrap.size,
                    oldestCachedAtMillis = cachedOldestAt,
                    tables = emptyList(),
                    actionLinks = emptyList(),
                    serverNotice = null
                )
            } else {
                null
            }

            val prev = _nativeLookupState.value
            _nativeLookupState.value = prev.copy(
                section = section,
                targetUrl = resolved,
                isLoading = true,
                isPostingBack = false,
                page = bootstrapPage,
                selectValues = bootstrapPage?.selectFields?.associate { it.name to it.selectedValue }.orEmpty(),
                radioValues = emptyMap(),
                textValues = emptyMap(),
                errorMessage = null,
                errorCode = null,
                errorStage = null
            )

            try {
                val result = AspNetPortalClient.loadFormPage(
                    url = resolved,
                    fetchCaptchaImage = true,
                    forceFresh = forceFresh
                )
                applyPageResult(section, resolved, result, fallbackBootstrap = bootstrapPage)
            } catch (ce: CancellationException) {
                _nativeLookupState.update { it.copy(isLoading = false, isPostingBack = false) }
                throw ce
            }
        }
    }

    fun resyncActiveModule(toastMessage: String) {
        warmupNakalJob?.cancel()
        activeLookupJob?.cancel()
        val current = _nativeLookupState.value
        val freshState = AspNetPortalClient.forceHardResync()
        _captchaTokenState.value = freshState
        timerAnchorMillis = System.currentTimeMillis()
        _showTokenRefreshPrompt.value = false
        val canonicalUrl = sanitizeModuleUrl(current.section, null)
        _nativeLookupState.update { prev ->
            prev.copy(
                targetUrl = canonicalUrl,
                isLoading = true,
                isPostingBack = false,
                page = null,
                selectValues = emptyMap(),
                radioValues = emptyMap(),
                textValues = emptyMap(),
                errorMessage = null,
                errorCode = null,
                errorStage = null,
                sessionStatus = SessionStatus.NONE
            )
        }
        viewModelScope.launch {
            _events.emit(UiEvent.ShowMessage(toastMessage))
        }
        openNativeLookup(current.section, canonicalUrl, forceFresh = true)
    }

    fun selectFetchMode(mode: FetchMode) {
        _nativeLookupState.update { it.copy(fetchMode = mode) }
    }

    fun runDiagnostics() {
        val current = _nativeLookupState.value
        if (current.isRunningDiagnostics) return
        val target = sanitizeModuleUrl(current.section, current.targetUrl)
        viewModelScope.launch {
            _nativeLookupState.update { it.copy(isRunningDiagnostics = true) }
            val report = AspNetPortalClient.runPortalDiagnostics(target)
            _nativeLookupState.update { prev ->
                prev.copy(
                    isRunningDiagnostics = false,
                    diagnosticsReport = report,
                    errorCode = report.primaryErrorCode ?: prev.errorCode,
                    errorStage = report.failingStage ?: prev.errorStage,
                    sessionStatus = if (report.overallOk) {
                        prev.sessionStatus
                    } else if (report.primaryErrorCode == PortalErrorCode.SESSION_EXPIRED) {
                        SessionStatus.EXPIRED
                    } else {
                        SessionStatus.UNREACHABLE
                    }
                )
            }
        }
    }

    fun clearImportedDocument() {
        _nativeLookupState.update { it.copy(importedDocument = null, importError = null) }
    }

    fun importLocalDocument(fileName: String, content: String, sizeBytes: Long) {
        val lower = fileName.lowercase()
        val ext = lower.substringAfterLast('.', "")
        if (ext !in setOf("html", "htm", "csv", "txt")) {
            _nativeLookupState.update {
                it.copy(
                    importedDocument = null,
                    importError = "Unsupported file type. Import a downloaded .html, .htm, .csv, or .txt record."
                )
            }
            return
        }
        if (sizeBytes > 2L * 1024L * 1024L) {
            _nativeLookupState.update {
                it.copy(
                    importedDocument = null,
                    importError = "File exceeds the 2 MB local import limit."
                )
            }
            return
        }
        if (content.isBlank() || content.contains('\u0000')) {
            _nativeLookupState.update {
                it.copy(
                    importedDocument = null,
                    importError = "The selected file is empty or appears to be binary."
                )
            }
            return
        }
        val tables = mutableListOf<ParsedResultTable>()
        val warnings = mutableListOf<String>()
        var title = fileName.substringBeforeLast('.').ifBlank { "Imported Record" }
        var preview = content.take(4_000)

        if (ext == "html" || ext == "htm") {
            val doc = Jsoup.parse(content)
            doc.select("script, style, noscript, iframe, object, embed").remove()
            title = doc.title().trim().ifBlank { title }
            doc.select("table").forEach { table ->
                if (table.select("table").any { it !== table }) return@forEach
                val rows = table.select("tr")
                if (rows.size < 2) return@forEach
                val headers = rows.firstOrNull()?.select("th, td")?.map {
                    it.text().replace(Regex("\\s+"), " ").trim()
                }.orEmpty()
                if (headers.isEmpty() || headers.all { it.isBlank() }) return@forEach
                val dataRows = rows.drop(1).mapNotNull { tr ->
                    val cells = tr.select("td, th").map { it.text().replace(Regex("\\s+"), " ").trim() }
                    cells.takeIf { c -> c.any { it.isNotBlank() } }
                }
                if (dataRows.isNotEmpty()) {
                    tables.add(
                        ParsedResultTable(
                            title = table.selectFirst("caption")?.text()?.trim().orEmpty().ifBlank { "Table ${tables.size + 1}" },
                            headers = headers,
                            rows = dataRows.take(250)
                        )
                    )
                }
            }
            preview = doc.body()?.text()?.replace(Regex("\\s+"), " ")?.trim()?.take(4_000).orEmpty()
            if (tables.isEmpty()) {
                warnings.add("No structured tables were found in this HTML file; showing text preview.")
            }
        } else if (ext == "csv") {
            val lines = content.split(Regex("\\r?\\n")).map { it.trim() }.filter { it.isNotEmpty() }
            if (lines.size >= 2) {
                val headers = splitSimpleCsv(lines.first())
                val rows = lines.drop(1).take(250).map { splitSimpleCsv(it) }
                if (headers.isNotEmpty() && rows.isNotEmpty()) {
                    tables.add(
                        ParsedResultTable(
                            title = title,
                            headers = headers,
                            rows = rows
                        )
                    )
                }
            }
            if (tables.isEmpty()) {
                warnings.add("Could not detect CSV header and data rows; showing text preview.")
            }
        } else {
            warnings.add("Plain text imported locally on this device.")
        }

        _nativeLookupState.update {
            it.copy(
                fetchMode = FetchMode.BROWSER_ASSISTED,
                importError = null,
                importedDocument = ImportedDocumentResult(
                    fileName = fileName,
                    fileType = ext,
                    fileSizeBytes = sizeBytes,
                    title = title,
                    tables = tables,
                    textPreview = preview,
                    warnings = warnings
                )
            )
        }
    }

    private fun splitSimpleCsv(line: String): List<String> {
        val cells = mutableListOf<String>()
        val sb = StringBuilder()
        var inQuotes = false
        for (ch in line) {
            when {
                ch == '"' -> inQuotes = !inQuotes
                ch == ',' && !inQuotes -> {
                    cells.add(sb.toString().trim())
                    sb.clear()
                }
                else -> sb.append(ch)
            }
        }
        cells.add(sb.toString().trim())
        return cells
    }

    fun ensureNativeLookupLoaded() {
        val current = _nativeLookupState.value
        if (current.page == null && !current.isLoading) {
            openNativeLookup(current.section, current.targetUrl)
        }
    }

    fun clearDropdownCacheAndReload() {
        val current = _nativeLookupState.value
        viewModelScope.launch {
            repository.clearDropdownCache(current.section.id)
            openNativeLookup(current.section, sanitizeModuleUrl(current.section, null), forceFresh = true)
        }
    }

    private fun isLanguageSelectField(field: FormSelectField): Boolean {
        val hay = "${field.label} ${field.id} ${field.name}".lowercase()
        return hay.contains("language") || hay.contains("lang") || hay.contains("भाषा")
    }

    fun onNativeSelectChanged(field: FormSelectField, newValue: String) {
        val current = _nativeLookupState.value
        val page = current.page
        val isLang = isLanguageSelectField(field)
        val updatedSelects = current.selectValues.toMutableMap().apply {
            put(field.name, newValue)
            if (page != null && !isLang) {
                val changedIdx = page.selectFields.indexOfFirst { it.name == field.name }
                if (changedIdx >= 0) {
                    for (i in (changedIdx + 1) until page.selectFields.size) {
                        val child = page.selectFields[i]
                        if (!isLanguageSelectField(child)) {
                            remove(child.name)
                        }
                    }
                }
            }
        }
        val resetPage = if (page != null && !isLang) {
            val changedIdx = page.selectFields.indexOfFirst { it.name == field.name }
            var clearedChild = false
            val nextFields = if (changedIdx >= 0) {
                page.selectFields.mapIndexed { idx, f ->
                    if (idx <= changedIdx || isLanguageSelectField(f)) {
                        f
                    } else {
                        clearedChild = true
                        val placeholder = f.options.firstOrNull()
                        f.copy(
                            options = if (placeholder != null) listOf(placeholder.copy(selected = true)) else emptyList(),
                            selectedValue = placeholder?.value.orEmpty()
                        )
                    }
                }
            } else {
                page.selectFields
            }
            page.copy(
                selectFields = nextFields,
                tables = emptyList(),
                actionLinks = emptyList(),
                captchaImageBytes = if (clearedChild) null else page.captchaImageBytes,
                captchaImageUrl = if (clearedChild) null else page.captchaImageUrl,
                captchaTextPrompt = if (clearedChild) null else page.captchaTextPrompt
            )
        } else {
            page
        }
        _nativeLookupState.update { it.copy(selectValues = updatedSelects, page = resetPage) }

        if (resetPage == null) return

        activeLookupJob?.cancel()
        _nativeLookupState.update { it.copy(isPostingBack = false) }
        activeLookupJob = viewModelScope.launch {
            val (hydratedFields, cacheHits, oldestCacheTs) = runSuspendSafe {
                repository.hydrateSelectFieldsFromCacheWithMeta(
                    sectionId = current.section.id,
                    selectFields = resetPage.selectFields,
                    selectedValues = updatedSelects,
                    preferCacheWhenLarger = false
                )
            }.getOrDefault(Triple(resetPage.selectFields, 0, null))

            if (cacheHits > 0) {
                _nativeLookupState.update { state ->
                    val currentPage = state.page ?: return@update state
                    state.copy(
                        page = currentPage.copy(
                            selectFields = hydratedFields,
                            cachedDropdownCount = cacheHits,
                            oldestCachedAtMillis = oldestCacheTs
                        )
                    )
                }
            }

            if (field.triggersPostBack) {
                val latestState = _nativeLookupState.value
                // Do not send a doomed ASP.NET postback when showing offline cached bootstrap without __VIEWSTATE
                if (resetPage.hiddenFields.isEmpty()) {
                    openNativeLookup(
                        section = current.section,
                        explicitUrl = sanitizeModuleUrl(current.section, current.targetUrl),
                        forceFresh = true
                    )
                    return@launch
                }
                _nativeLookupState.update { it.copy(isPostingBack = true, errorMessage = null) }
                try {
                    val result = AspNetPortalClient.submitPostBack(
                        page = resetPage,
                        eventTarget = field.postBackTarget.ifBlank { field.name },
                        eventArgument = field.postBackArgument,
                        selectValues = updatedSelects,
                        radioValues = latestState.radioValues,
                        textValues = latestState.textValues,
                        fetchCaptchaImage = true,
                        sourceModuleUrl = sanitizeModuleUrl(current.section, current.targetUrl),
                        allowSafeLookupRetry = true
                    )
                    applyPostBackResult(result, previousPage = resetPage, lookupLabel = field.label)
                } catch (ce: CancellationException) {
                    _nativeLookupState.update { it.copy(isPostingBack = false) }
                    throw ce
                }
            }
        }
    }

    fun onNativeRadioChanged(group: FormRadioGroup, option: FormRadioOption) {
        val current = _nativeLookupState.value
        val updatedRadios = current.radioValues.toMutableMap().apply {
            put(group.name, option.value)
        }
        _nativeLookupState.update { it.copy(radioValues = updatedRadios) }

        val page = current.page ?: return
        if (option.triggersPostBack) {
            activeLookupJob?.cancel()
            activeLookupJob = viewModelScope.launch {
                if (page.hiddenFields.isEmpty()) {
                    openNativeLookup(
                        section = current.section,
                        explicitUrl = sanitizeModuleUrl(current.section, current.targetUrl),
                        forceFresh = true
                    )
                    return@launch
                }
                val mergedSelects = linkedMapOf<String, String>().apply {
                    page.selectFields.forEach { sf ->
                        if (sf.selectedValue.isNotBlank()) put(sf.name, sf.selectedValue)
                    }
                    putAll(current.selectValues)
                }
                _nativeLookupState.update { it.copy(isPostingBack = true, errorMessage = null) }
                val target = option.postBackTarget.ifBlank { group.name }
                try {
                    val result = AspNetPortalClient.submitPostBack(
                        page = page,
                        eventTarget = target,
                        eventArgument = option.postBackArgument,
                        selectValues = mergedSelects,
                        radioValues = updatedRadios,
                        textValues = current.textValues,
                        fetchCaptchaImage = true,
                        sourceModuleUrl = sanitizeModuleUrl(current.section, current.targetUrl),
                        allowSafeLookupRetry = true
                    )
                    applyPostBackResult(result, previousPage = page, lookupLabel = group.label)
                } catch (ce: CancellationException) {
                    _nativeLookupState.update { it.copy(isPostingBack = false) }
                    throw ce
                }
            }
        }
    }

    fun onNativeTextChanged(fieldName: String, value: String) {
        _nativeLookupState.update { state ->
            val updated = state.textValues.toMutableMap().apply { put(fieldName, value) }
            state.copy(textValues = updated)
        }
    }

    fun submitNativeForm(button: FormSubmitButton) {
        val current = _nativeLookupState.value
        val page = current.page ?: return
        activeLookupJob?.cancel()
        activeLookupJob = viewModelScope.launch {
            _nativeLookupState.update { it.copy(isPostingBack = true, errorMessage = null) }
            try {
                val result = AspNetPortalClient.submitPostBack(
                    page = page,
                    eventTarget = if (button.isPostBackLink) button.postBackTarget else "",
                    eventArgument = if (button.isPostBackLink) button.postBackArgument else "",
                    selectValues = current.selectValues,
                    radioValues = current.radioValues,
                    textValues = current.textValues,
                    submitButton = button,
                    fetchCaptchaImage = true,
                    sourceModuleUrl = sanitizeModuleUrl(current.section, current.targetUrl)
                )
                applyPostBackResult(result, previousPage = page)
            } catch (ce: CancellationException) {
                _nativeLookupState.update { it.copy(isPostingBack = false) }
                throw ce
            }
        }
    }

    fun submitNativeActionLink(link: ParsedActionLink, onOpenUrl: (String, PortalSection) -> Unit) {
        val current = _nativeLookupState.value
        val page = current.page
        if (!link.isPostBack || page == null) {
            onOpenUrl(link.url, current.section)
            return
        }
        activeLookupJob?.cancel()
        activeLookupJob = viewModelScope.launch {
            _nativeLookupState.update { it.copy(isPostingBack = true, errorMessage = null) }
            try {
                val submitBtn = if (link.isSubmitInput) {
                    FormSubmitButton(
                        name = link.postBackTarget,
                        value = link.submitValue.ifBlank { link.label },
                        label = link.label
                    )
                } else null
                val result = AspNetPortalClient.submitPostBack(
                    page = page,
                    eventTarget = if (link.isSubmitInput) "" else link.postBackTarget,
                    eventArgument = if (link.isSubmitInput) "" else link.postBackArgument,
                    selectValues = current.selectValues,
                    radioValues = current.radioValues,
                    textValues = current.textValues,
                    submitButton = submitBtn,
                    fetchCaptchaImage = true,
                    sourceModuleUrl = sanitizeModuleUrl(current.section, current.targetUrl)
                )
                val loadedPage = result.getOrNull()
                val loadedFullNakal = loadedPage != null && !isIndexOnlyNakalTable(
                    loadedPage,
                    buildLookupMetadataHints(loadedPage, current.selectValues)
                ) && loadedPage.tables.isNotEmpty()
                applyPostBackResult(
                    result = result,
                    previousPage = page,
                    captchaRefreshedToast = if (loadedFullNakal && link.label.contains("nakal", ignoreCase = true)) {
                        "Full Nakal loaded! Tap Save Result PDF to view and save."
                    } else null
                )
            } catch (ce: CancellationException) {
                _nativeLookupState.update { it.copy(isPostingBack = false) }
                throw ce
            }
        }
    }

    fun refreshNativeCaptcha(toastMessage: String? = null) {
        val current = _nativeLookupState.value
        val page = current.page ?: return
        val refreshTarget = page.captchaRefreshTarget
        if (!refreshTarget.isNullOrBlank()) {
            activeLookupJob?.cancel()
            activeLookupJob = viewModelScope.launch {
                _nativeLookupState.update { it.copy(isPostingBack = true, errorMessage = null) }
                val cleanedTexts = current.textValues.toMutableMap().apply {
                    page.textFields.filter { it.isCaptchaField }.forEach { put(it.name, "") }
                }
                try {
                    val result = AspNetPortalClient.submitPostBack(
                        page = page,
                        eventTarget = refreshTarget,
                        eventArgument = page.captchaRefreshArgument,
                        selectValues = current.selectValues,
                        radioValues = current.radioValues,
                        textValues = cleanedTexts,
                        fetchCaptchaImage = true,
                        sourceModuleUrl = sanitizeModuleUrl(current.section, current.targetUrl)
                    )
                    applyPostBackResult(result, previousPage = page, captchaRefreshedToast = toastMessage)
                } catch (ce: CancellationException) {
                    _nativeLookupState.update { it.copy(isPostingBack = false) }
                    throw ce
                }
            }
            return
        }

        val captchaUrl = page.captchaImageUrl
        if (captchaUrl.isNullOrBlank() || captchaUrl.startsWith("data:", ignoreCase = true)) {
            if (page.hiddenFields.isNotEmpty()) {
                val activeRadioTarget: Pair<String, String>? = page.radioGroups.firstNotNullOfOrNull { grp ->
                    val chosenVal = (current.radioValues[grp.name] ?: grp.selectedValue).trim()
                    val opt = grp.options.firstOrNull { it.value == chosenVal && it.triggersPostBack }
                    opt?.let { (it.postBackTarget.ifBlank { grp.name }) to it.postBackArgument }
                }
                val fallbackSelectTarget: Pair<String, String>? = page.selectFields.lastOrNull { sf ->
                    val chosenVal = (current.selectValues[sf.name] ?: sf.selectedValue).trim()
                    sf.triggersPostBack && chosenVal.isNotBlank() && chosenVal != "-1" && chosenVal != "0" && chosenVal != "00"
                }?.let { (it.postBackTarget.ifBlank { it.name }) to it.postBackArgument }
                val retryTarget = activeRadioTarget ?: fallbackSelectTarget
                if (retryTarget != null) {
                    val mergedSelects = linkedMapOf<String, String>().apply {
                        page.selectFields.forEach { sf ->
                            if (sf.selectedValue.isNotBlank()) put(sf.name, sf.selectedValue)
                        }
                        putAll(current.selectValues)
                    }
                    activeLookupJob?.cancel()
                    activeLookupJob = viewModelScope.launch {
                        _nativeLookupState.update { it.copy(isPostingBack = true, errorMessage = null) }
                        try {
                            val result = AspNetPortalClient.submitPostBack(
                                page = page,
                                eventTarget = retryTarget.first,
                                eventArgument = retryTarget.second,
                                selectValues = mergedSelects,
                                radioValues = current.radioValues,
                                textValues = current.textValues,
                                fetchCaptchaImage = true,
                                sourceModuleUrl = sanitizeModuleUrl(current.section, current.targetUrl),
                                allowSafeLookupRetry = true
                            )
                            applyPostBackResult(result, previousPage = page, captchaRefreshedToast = toastMessage)
                        } catch (ce: CancellationException) {
                            _nativeLookupState.update { it.copy(isPostingBack = false) }
                            throw ce
                        }
                    }
                    return
                }
            }
            openNativeLookup(current.section, sanitizeModuleUrl(current.section, page.currentUrl), forceFresh = true)
            return
        }

        activeLookupJob?.cancel()
        activeLookupJob = viewModelScope.launch {
            _nativeLookupState.update { it.copy(isPostingBack = true) }
            try {
                val bytesResult = AspNetPortalClient.fetchImageBytesWithSession(
                    imageUrl = captchaUrl,
                    refererUrl = sanitizeModuleUrl(current.section, page.currentUrl)
                )
                bytesResult.fold(
                    onSuccess = { bytes ->
                        syncCaptchaTokenState(
                            captchaState = CaptchaState.CHALLENGE_AVAILABLE,
                            challengePresent = true
                        )
                        _nativeLookupState.update { state ->
                            val cleanedTexts = state.textValues.toMutableMap().apply {
                                state.page?.textFields?.filter { it.isCaptchaField }?.forEach { put(it.name, "") }
                            }
                            state.copy(
                                isPostingBack = false,
                                textValues = cleanedTexts,
                                page = state.page?.copy(
                                    captchaImageBytes = bytes,
                                    captchaRefreshToken = _captchaTokenState.value.refreshCount.toString()
                                )
                            )
                        }
                        if (!toastMessage.isNullOrBlank()) {
                            _events.emit(UiEvent.ShowMessage(toastMessage))
                        }
                    },
                    onFailure = { err ->
                        val (code, stage) = AspNetPortalClient.classifyPortalError(err)
                        syncCaptchaTokenState(
                            captchaState = if (code == PortalErrorCode.SESSION_EXPIRED) CaptchaState.EXPIRED else CaptchaState.USER_INPUT_REQUIRED,
                            challengePresent = false,
                            incrementCount = false
                        )
                        _nativeLookupState.update { state ->
                            state.copy(
                                isPostingBack = false,
                                errorMessage = "Unable to load live CAPTCHA image from jamabandi.nic.in. Your selected District/Tehsil/Village/Year are kept — tap Retry or open Web Portal.",
                                errorCode = code,
                                errorStage = stage
                            )
                        }
                    }
                )
            } catch (ce: CancellationException) {
                _nativeLookupState.update { it.copy(isPostingBack = false) }
                throw ce
            }
        }
    }

    fun notifyCaptchaTokenRefreshed(toastMessage: String) {
        val updated = AspNetPortalClient.recordTokenRefresh(
            captchaState = CaptchaState.UNKNOWN,
            challengePresent = false
        )
        _captchaTokenState.value = updated
        timerAnchorMillis = System.currentTimeMillis()
        _showTokenRefreshPrompt.value = false
        viewModelScope.launch {
            _events.emit(UiEvent.ShowMessage(toastMessage))
        }
    }

    fun resetSessionAndCaptchaToken(toastMessage: String, onCookiesCleared: (() -> Unit)? = null) {
        warmupNakalJob?.cancel()
        activeLookupJob?.cancel()
        val freshState = AspNetPortalClient.forceHardResync(onCookiesCleared)
        _captchaTokenState.value = freshState
        timerAnchorMillis = System.currentTimeMillis()
        _showTokenRefreshPrompt.value = false
        val current = _nativeLookupState.value
        val shouldReload = current.page != null || current.errorMessage != null
        val canonicalUrl = sanitizeModuleUrl(current.section, current.targetUrl)
        _nativeLookupState.update { prev ->
            prev.copy(
                targetUrl = canonicalUrl,
                sessionStatus = SessionStatus.NONE,
                page = null,
                selectValues = emptyMap(),
                radioValues = emptyMap(),
                textValues = emptyMap(),
                errorMessage = null,
                errorCode = null,
                errorStage = null
            )
        }
        viewModelScope.launch {
            _events.emit(UiEvent.ShowMessage(toastMessage))
        }
        if (shouldReload) {
            openNativeLookup(current.section, canonicalUrl, forceFresh = true)
        }
    }

    private fun syncCaptchaTokenState(
        captchaState: CaptchaState = CaptchaState.UNKNOWN,
        challengePresent: Boolean = false,
        incrementCount: Boolean = true
    ) {
        if (incrementCount) {
            timerAnchorMillis = System.currentTimeMillis()
            _showTokenRefreshPrompt.value = false
        }
        _captchaTokenState.value = if (incrementCount) {
            AspNetPortalClient.recordTokenRefresh(
                captchaState = captchaState,
                challengePresent = challengePresent
            )
        } else {
            AspNetPortalClient.currentCaptchaTokenState(
                captchaState = captchaState,
                challengePresent = challengePresent
            )
        }
    }

    fun exportNativeTablesToPdf(
        context: Context,
        successMessage: String,
        errorMessage: String,
        publicSavedMessageFormat: String? = null,
        vaultOnlyMessageFormat: String? = null,
        chooseFolderHintSuffix: String? = null
    ) {
        val current = _nativeLookupState.value
        val page = current.page ?: return
        if (page.tables.isEmpty() || _isCapturingPdf.value) return
        viewModelScope.launch {
            _isCapturingPdf.value = true
            try {
                var targetPage = page
                val hints = buildLookupMetadataHints(targetPage, current.selectValues)

                // If the current page is only the compact search index table (e.g. Col 1 | Khewat | Khatoni),
                // automatically follow the Nakal detail link OR the Nakal button below Search so the PDF has full land details.
                if (isIndexOnlyNakalTable(targetPage, hints)) {
                    var lastFollowError: String? = null
                    val detailLink = findNakalDetailLink(targetPage)
                    val nakalButton = findNakalSubmitButton(targetPage)

                    val attempts = mutableListOf<suspend () -> Result<NativePortalPage>>()
                    if (detailLink != null) {
                        attempts.add {
                            if (detailLink.isPostBack) {
                                val detailSubmit = if (detailLink.isSubmitInput) {
                                    FormSubmitButton(
                                        name = detailLink.postBackTarget,
                                        value = detailLink.submitValue.ifBlank { detailLink.label },
                                        label = detailLink.label
                                    )
                                } else null
                                AspNetPortalClient.submitPostBack(
                                    page = targetPage,
                                    eventTarget = if (detailLink.isSubmitInput) "" else detailLink.postBackTarget,
                                    eventArgument = if (detailLink.isSubmitInput) "" else detailLink.postBackArgument,
                                    selectValues = current.selectValues,
                                    radioValues = current.radioValues,
                                    textValues = current.textValues,
                                    submitButton = detailSubmit,
                                    fetchCaptchaImage = false,
                                    sourceModuleUrl = sanitizeModuleUrl(current.section, current.targetUrl)
                                )
                            } else if (detailLink.url.startsWith("https://", ignoreCase = true)) {
                                AspNetPortalClient.loadFormPage(
                                    url = detailLink.url,
                                    fetchCaptchaImage = false,
                                    forceFresh = true
                                )
                            } else {
                                Result.failure(IllegalArgumentException("Unsupported Nakal link"))
                            }
                        }
                    }
                    if (nakalButton != null) {
                        attempts.add {
                            AspNetPortalClient.submitPostBack(
                                page = targetPage,
                                eventTarget = if (nakalButton.isPostBackLink) nakalButton.postBackTarget else "",
                                eventArgument = if (nakalButton.isPostBackLink) nakalButton.postBackArgument else "",
                                selectValues = current.selectValues,
                                radioValues = current.radioValues,
                                textValues = current.textValues,
                                submitButton = if (nakalButton.isPostBackLink) null else nakalButton,
                                fetchCaptchaImage = false,
                                sourceModuleUrl = sanitizeModuleUrl(current.section, current.targetUrl)
                            )
                        }
                    }

                    for (attempt in attempts) {
                        val fetchedResult = attempt()
                        fetchedResult.onFailure { err ->
                            lastFollowError = err.message
                        }
                        val fetchedPage = fetchedResult.getOrNull() ?: continue
                        if (fetchedPage.tables.isNotEmpty() || fetchedPage.rawHtml.isNotBlank()) {
                            val fetchedHints = buildLookupMetadataHints(fetchedPage, current.selectValues)
                            if (!isIndexOnlyNakalTable(fetchedPage, fetchedHints)) {
                                targetPage = fetchedPage
                                applyPostBackResult(Result.success(fetchedPage), previousPage = page)
                                break
                            }
                        }
                    }

                    // Guard against exporting a misleading 1-row index table as a complete Nakal PDF.
                    if (isIndexOnlyNakalTable(targetPage, buildLookupMetadataHints(targetPage, current.selectValues))) {
                        val detailMsg = if (!lastFollowError.isNullOrBlank()) {
                            "Could not load the full Nakal record ($lastFollowError). Try tapping the 'Nakal' button directly or use Open in Web Portal."
                        } else {
                            "This is only the search summary row (Khewat/Khatoni). Tap the 'Nakal' button below Search or use Open in Web Portal to load the full record before saving."
                        }
                        _events.emit(UiEvent.ShowMessage(message = detailMsg, openVaultAction = false))
                        return@launch
                    }
                }

                val finalHints = buildLookupMetadataHints(targetPage, current.selectValues)
                val title = targetPage.pageTitle.ifBlank { "Jamabandi ${current.section.name}" }
                val result = PortalPdfEngine.renderNativeTablesToPdf(
                    context = context,
                    title = title,
                    sourceUrl = targetPage.currentUrl,
                    tables = targetPage.tables,
                    serverNotice = targetPage.serverNotice,
                    metadataHints = finalHints,
                    rawHtml = targetPage.rawHtml
                )
                result.fold(
                    onSuccess = { (file, sizeBytes, report) ->
                        val sectionLabel = if (current.section.recordType == RecordType.NAKAL || report.mainRows.isNotEmpty()) {
                            "Jamabandi Nakal"
                        } else {
                            "Jamabandi ${current.section.name}"
                        }
                        val recordTitle = report.metadata.village.takeIf { it.isNotBlank() }?.let {
                            "$sectionLabel - $it" + (report.primaryKhewat.takeIf { k -> k.isNotBlank() }?.let { k -> " ($k)" } ?: "")
                        } ?: title
                        val savedEntity = SavedRecordEntity(
                            title = recordTitle,
                            recordType = current.section.recordType.name,
                            district = report.metadata.district,
                            tehsil = report.metadata.tehsil,
                            village = report.metadata.village,
                            khewatNumber = report.primaryKhewat,
                            khasraNumber = report.primaryKhasra,
                            ownerName = report.primaryOwner,
                            sourceUrl = targetPage.currentUrl,
                            localFilePath = file.absolutePath,
                            fileSizeBytes = sizeBytes
                        )
                        val insertedId = repository.saveRecord(savedEntity)
                        val publicExport = PortalPdfEngine.exportFileToPublicStorage(
                            context = context,
                            sourceFile = file,
                            displayFileName = file.name,
                            mimeType = "application/pdf",
                            customTreeUriString = saveFolderUri.value
                        )
                        var offerFolderPicker = false
                        val toastText = publicExport.fold(
                            onSuccess = { outcome ->
                                if (!outcome.usedTargetFolder) {
                                    offerFolderPicker = true
                                    lastFallbackExport = Triple(file, file.name, "application/pdf")
                                } else {
                                    lastFallbackExport = null
                                }
                                val base = if (!publicSavedMessageFormat.isNullOrBlank()) {
                                    String.format(publicSavedMessageFormat, outcome.displayPath)
                                } else {
                                    successMessage
                                }
                                if (offerFolderPicker && !chooseFolderHintSuffix.isNullOrBlank()) {
                                    base + chooseFolderHintSuffix
                                } else {
                                    base
                                }
                            },
                            onFailure = {
                                if (!vaultOnlyMessageFormat.isNullOrBlank()) {
                                    String.format(vaultOnlyMessageFormat, file.name)
                                } else {
                                    successMessage
                                }
                            }
                        )
                        _events.emit(UiEvent.OpenSavedRecord(savedEntity.copy(id = insertedId)))
                        _events.emit(
                            UiEvent.ShowMessage(
                                message = toastText,
                                openVaultAction = true,
                                chooseFolderAction = offerFolderPicker
                            )
                        )
                    },
                    onFailure = {
                        _events.emit(UiEvent.ShowMessage(errorMessage, openVaultAction = false))
                    }
                )
            } finally {
                _isCapturingPdf.value = false
            }
        }
    }

    /**
     * Exports the active Smart Fetch Nakal tables as a real OOXML Word (.docx) or Excel (.xlsx) file,
     * saves a copy into Vault records + public Downloads/Jamabandi, and optionally launches the
     * Android Direct Share sheet (Bluetooth, WhatsApp, Quick Share, Gmail, etc.).
     */
    fun exportNativeTablesAsDocument(
        context: Context,
        format: String,
        shareImmediately: Boolean = false
    ) {
        val current = _nativeLookupState.value
        val page = current.page ?: return
        if (page.tables.isEmpty() || _isCapturingPdf.value) return
        val normalizedExt = if (format.equals("xlsx", ignoreCase = true)) "xlsx" else "docx"
        val mime = if (normalizedExt == "xlsx") {
            NakalDocumentExporter.XLSX_MIME
        } else {
            NakalDocumentExporter.DOCX_MIME
        }
        viewModelScope.launch {
            _isCapturingPdf.value = true
            try {
                val hints = buildLookupMetadataHints(page, current.selectValues)
                val title = page.pageTitle.ifBlank { "Jamabandi ${current.section.name}" }
                val metadataLine = hints.entries.joinToString(" | ") { "${it.key}: ${it.value}" }.takeIf { it.isNotBlank() }
                val bytes = if (normalizedExt == "xlsx") {
                    NakalDocumentExporter.buildXlsxBytes(
                        title = title,
                        sourceUrl = page.currentUrl.ifBlank { "https://jamabandi.nic.in/" },
                        metadataLine = metadataLine,
                        serverNotice = page.serverNotice,
                        tables = page.tables
                    )
                } else {
                    NakalDocumentExporter.buildDocxBytes(
                        title = title,
                        sourceUrl = page.currentUrl.ifBlank { "https://jamabandi.nic.in/" },
                        metadataLine = metadataLine,
                        serverNotice = page.serverNotice,
                        tables = page.tables
                    )
                }
                val fileResult = NakalDocumentExporter.saveExportFile(
                    context = context,
                    bytes = bytes,
                    titleHint = title,
                    ext = normalizedExt
                )
                fileResult.fold(
                    onSuccess = { file ->
                        val publicExport = PortalPdfEngine.exportFileToPublicStorage(
                            context = context,
                            sourceFile = file,
                            displayFileName = file.name,
                            mimeType = mime,
                            customTreeUriString = saveFolderUri.value
                        )
                        val label = normalizedExt.uppercase()
                        if (shareImmediately) {
                            val shared = NakalDocumentExporter.shareDocumentFile(
                                context = context,
                                file = file,
                                mimeType = mime,
                                title = "$title ($label)"
                            )
                            _events.emit(
                                UiEvent.ShowMessage(
                                    message = if (shared) "Opening share sheet for ${file.name}" else "Saved ${file.name}",
                                    openVaultAction = false
                                )
                            )
                        } else {
                            val msg = publicExport.fold(
                                onSuccess = { "Saved $label to ${it.displayPath}" },
                                onFailure = { "Saved $label copy: ${file.name}" }
                            )
                            _events.emit(UiEvent.ShowMessage(message = msg, openVaultAction = false))
                        }
                    },
                    onFailure = { err ->
                        _events.emit(
                            UiEvent.ShowMessage(
                                message = "Could not export ${normalizedExt.uppercase()}: ${err.message ?: "unknown error"}",
                                openVaultAction = false
                            )
                        )
                    }
                )
            } finally {
                _isCapturingPdf.value = false
            }
        }
    }

    private fun isIndexOnlyNakalTable(
        page: NativePortalPage,
        metadataHints: Map<String, String>
    ): Boolean {
        if (page.tables.isEmpty()) return false
        if (page.rawHtml.isNotBlank()) {
            val parsed = NakalReportParser.parseHtml(
                html = page.rawHtml,
                sourceUrl = page.currentUrl.ifBlank { "https://jamabandi.nic.in/" },
                fallbackTitle = page.pageTitle,
                metadataHints = metadataHints
            )
            if (parsed != null && parsed.isStructuredNakal && (parsed.mainRows.isNotEmpty() || parsed.landDetails.isNotEmpty())) {
                return false
            }
        }
        val allCompact = page.tables.all { it.headers.size <= 4 }
        val mentionsIndexColumns = page.tables.any { table ->
            val joinedHeaders = table.headers.joinToString(" ").lowercase()
            joinedHeaders.contains("khewat") || joinedHeaders.contains("khatoni") ||
                joinedHeaders.contains("khatauni") || joinedHeaders.contains("खेवट") ||
                joinedHeaders.contains("खतौनी")
        }
        val hasNakalAction = findNakalDetailLink(page) != null || findNakalSubmitButton(page) != null
        return allCompact && mentionsIndexColumns && hasNakalAction
    }

    private fun findNakalDetailLink(page: NativePortalPage): ParsedActionLink? {
        val candidates = page.tables.flatMap { it.rowLinks } + page.actionLinks
        return candidates.firstOrNull { link ->
            val lbl = link.label.trim().lowercase()
            lbl == "nakal" || lbl.contains("nakal") || lbl.contains("नकल") ||
                lbl.contains("view") || lbl.contains("print") || lbl.contains("देखें")
        }
    }

    private fun findNakalSubmitButton(page: NativePortalPage): FormSubmitButton? {
        return page.submitButtons.firstOrNull { btn ->
            val lbl = btn.label.trim().lowercase()
            lbl == "nakal" || lbl.contains("nakal") || lbl.contains("नकल") ||
                lbl.contains("view nakal") || lbl.contains("print nakal")
        }
    }

    private fun buildLookupMetadataHints(
        page: NativePortalPage,
        selectValues: Map<String, String>
    ): Map<String, String> {
        val hints = linkedMapOf<String, String>()
        page.selectFields.forEach { field ->
            val selectedVal = selectValues[field.name] ?: field.selectedValue
            val label = field.options.firstOrNull { it.value == selectedVal }?.label?.trim().orEmpty()
            if (label.isBlank() || label.startsWith("Select", ignoreCase = true) || label.startsWith("--")) {
                return@forEach
            }
            val hay = "${field.label} ${field.name} ${field.id}".lowercase()
            when {
                hay.contains("district") || hay.contains("dist") || hay.contains("dname") || hay.contains("जिला") -> hints["district"] = label
                hay.contains("tehsil") || hay.contains("teh") || hay.contains("tname") || hay.contains("तहसील") -> hints["tehsil"] = label
                hay.contains("village") || hay.contains("vill") || hay.contains("mauza") || hay.contains("vname") || hay.contains("गांव") || hay.contains("ग्राम") -> hints["village"] = label
                hay.contains("year") || hay.contains("period") || hay.contains("yr") || hay.contains("साल") || hay.contains("वर्ष") -> hints["year"] = label
                hay.contains("khewat") || hay.contains("खेवट") -> hints["khewatNo"] = label
            }
        }
        return hints
    }

    private suspend fun applyPageResult(
        section: PortalSection,
        targetUrl: String,
        result: Result<NativePortalPage>,
        fallbackBootstrap: NativePortalPage? = null
    ) {
        result.fold(
            onSuccess = { rawPage ->
                val hasRealChallenge = rawPage.captchaImageBytes != null || !rawPage.captchaTextPrompt.isNullOrBlank()
                syncCaptchaTokenState(
                    captchaState = when {
                        hasRealChallenge -> CaptchaState.CHALLENGE_AVAILABLE
                        rawPage.textFields.any { it.isCaptchaField } -> CaptchaState.USER_INPUT_REQUIRED
                        else -> CaptchaState.NOT_REQUESTED
                    },
                    challengePresent = hasRealChallenge
                )
                val initialSelects = rawPage.selectFields.associate { it.name to it.selectedValue }
                runSuspendSafe {
                    repository.cachePageDropdowns(section.id, rawPage.selectFields, initialSelects)
                }
                val (hydratedFields, cacheHits, oldestCacheTs) = runSuspendSafe {
                    repository.hydrateSelectFieldsFromCacheWithMeta(section.id, rawPage.selectFields, initialSelects)
                }.getOrDefault(Triple(rawPage.selectFields, 0, null))
                val finalPage = rawPage.copy(
                    selectFields = hydratedFields,
                    cachedDropdownCount = cacheHits,
                    oldestCachedAtMillis = oldestCacheTs
                )
                val finalSelects = finalPage.selectFields.associate { it.name to it.selectedValue }

                val prev = _nativeLookupState.value
                _nativeLookupState.value = prev.copy(
                    section = section,
                    targetUrl = targetUrl,
                    sessionStatus = AspNetPortalClient.sessionStatus,
                    isLoading = false,
                    isPostingBack = false,
                    page = finalPage,
                    selectValues = finalSelects,
                    radioValues = finalPage.radioGroups.associate { it.name to it.selectedValue },
                    textValues = finalPage.textFields.associate { it.name to it.value },
                    errorMessage = null,
                    errorCode = null,
                    errorStage = null,
                    lastLiveSuccessAtMillis = AspNetPortalClient.lastLiveSuccessAtMillis
                )
            },
            onFailure = { err ->
                val (code, stage) = AspNetPortalClient.classifyPortalError(err)
                syncCaptchaTokenState(
                    captchaState = if (code == PortalErrorCode.SESSION_EXPIRED) CaptchaState.EXPIRED else CaptchaState.UNKNOWN,
                    challengePresent = false,
                    incrementCount = false
                )
                val prev = _nativeLookupState.value
                _nativeLookupState.value = prev.copy(
                    section = section,
                    targetUrl = targetUrl,
                    sessionStatus = if (code == PortalErrorCode.SESSION_EXPIRED) SessionStatus.EXPIRED else SessionStatus.UNREACHABLE,
                    isLoading = false,
                    isPostingBack = false,
                    page = fallbackBootstrap,
                    selectValues = fallbackBootstrap?.selectFields?.associate { it.name to it.selectedValue }.orEmpty(),
                    errorMessage = formatPortalError(err, code, "Unable to connect to jamabandi.nic.in"),
                    errorCode = code,
                    errorStage = stage,
                    lastLiveSuccessAtMillis = AspNetPortalClient.lastLiveSuccessAtMillis
                )
            }
        )
    }

    private suspend fun applyPostBackResult(
        result: Result<NativePortalPage>,
        previousPage: NativePortalPage? = null,
        captchaRefreshedToast: String? = null,
        lookupLabel: String? = null
    ) {
        result.fold(
            onSuccess = { rawUpdated ->
                val currentSectionId = _nativeLookupState.value.section.id
                val prevSelects = _nativeLookupState.value.selectValues
                val serverSelects = rawUpdated.selectFields.associate { field ->
                    val fallbackPrev = prevSelects[field.name]
                    val resolved = field.selectedValue.ifBlank {
                        if (fallbackPrev != null && field.options.any { it.value == fallbackPrev }) {
                            fallbackPrev
                        } else {
                            ""
                        }
                    }
                    field.name to resolved
                }

                runSuspendSafe {
                    repository.cachePageDropdowns(currentSectionId, rawUpdated.selectFields, serverSelects)
                }
                val (hydratedFields, cacheHits, oldestCacheTs) = runSuspendSafe {
                    repository.hydrateSelectFieldsFromCacheWithMeta(
                        sectionId = currentSectionId,
                        selectFields = rawUpdated.selectFields,
                        selectedValues = serverSelects
                    )
                }.getOrDefault(Triple(rawUpdated.selectFields, 0, null))

                val captchaRejected = AspNetPortalClient.isCaptchaRejectedNotice(rawUpdated.serverNotice)
                val preservedBytes = when {
                    rawUpdated.captchaImageBytes != null -> rawUpdated.captchaImageBytes
                    !captchaRejected && previousPage?.captchaImageBytes != null -> previousPage.captchaImageBytes
                    else -> null
                }
                val preservedToken = if (rawUpdated.captchaImageBytes == null && preservedBytes != null && previousPage != null) {
                    previousPage.captchaRefreshToken
                } else {
                    rawUpdated.captchaRefreshToken
                }
                val preservedUrl = rawUpdated.captchaImageUrl ?: previousPage?.captchaImageUrl

                val finalPage = rawUpdated.copy(
                    selectFields = hydratedFields,
                    captchaImageBytes = preservedBytes,
                    captchaImageUrl = preservedUrl,
                    captchaRefreshToken = preservedToken,
                    cachedDropdownCount = cacheHits,
                    oldestCachedAtMillis = oldestCacheTs
                )

                val hasRealChallenge = finalPage.captchaImageBytes != null || !finalPage.captchaTextPrompt.isNullOrBlank()
                syncCaptchaTokenState(
                    captchaState = when {
                        captchaRejected -> CaptchaState.REJECTED
                        hasRealChallenge -> CaptchaState.CHALLENGE_AVAILABLE
                        finalPage.textFields.any { it.isCaptchaField } -> CaptchaState.USER_INPUT_REQUIRED
                        else -> CaptchaState.NOT_REQUESTED
                    },
                    challengePresent = hasRealChallenge,
                    incrementCount = rawUpdated.captchaImageBytes != null
                )

                val resolvedSelects = finalPage.selectFields.associate { field ->
                    val serverChosen = serverSelects[field.name].orEmpty()
                    val finalVal = when {
                        serverChosen.isNotBlank() && field.options.any { it.value == serverChosen } -> serverChosen
                        else -> field.selectedValue
                    }
                    field.name to finalVal
                }

                _nativeLookupState.update { prev ->
                    prev.copy(
                        isLoading = false,
                        isPostingBack = false,
                        page = finalPage,
                        selectValues = resolvedSelects,
                        radioValues = finalPage.radioGroups.associate { grp ->
                            val prevVal = prev.radioValues[grp.name].orEmpty()
                            val hasExplicitChecked = grp.options.any { it.checked }
                            val resolved = when {
                                hasExplicitChecked && grp.selectedValue.isNotBlank() -> grp.selectedValue
                                prevVal.isNotBlank() && grp.options.any { it.value == prevVal } -> prevVal
                                else -> grp.selectedValue
                            }
                            grp.name to resolved
                        },
                        textValues = finalPage.textFields.associate { field ->
                            val existing = if (field.isCaptchaField && captchaRejected) "" else prev.textValues[field.name]
                            field.name to (field.value.ifBlank { existing.orEmpty() })
                        },
                        errorMessage = null,
                        errorCode = null,
                        errorStage = null,
                        sessionStatus = AspNetPortalClient.sessionStatus,
                        lastLiveSuccessAtMillis = AspNetPortalClient.lastLiveSuccessAtMillis
                    )
                }
                if (!captchaRefreshedToast.isNullOrBlank()) {
                    _events.emit(UiEvent.ShowMessage(captchaRefreshedToast))
                }
                val imgUrl = finalPage.captchaImageUrl
                if (captchaRejected &&
                    finalPage.captchaImageBytes == null &&
                    !imgUrl.isNullOrBlank() &&
                    !imgUrl.startsWith("data:", ignoreCase = true)
                ) {
                    refreshNativeCaptcha()
                }
            },
            onFailure = { err ->
                val (code, stage) = AspNetPortalClient.classifyPortalError(err)
                syncCaptchaTokenState(
                    captchaState = if (code == PortalErrorCode.SESSION_EXPIRED) CaptchaState.EXPIRED else CaptchaState.UNKNOWN,
                    challengePresent = false,
                    incrementCount = false
                )
                val errorText = if (!lookupLabel.isNullOrBlank() &&
                    code != PortalErrorCode.UNSAFE_DESTINATION &&
                    code != PortalErrorCode.REDIRECT_REJECTED &&
                    code != PortalErrorCode.SESSION_EXPIRED
                ) {
                    val reason = when (code) {
                        PortalErrorCode.REQUEST_TIMEOUT -> "timed out"
                        PortalErrorCode.CONNECTION_RESET -> "connection reset"
                        PortalErrorCode.HTTP_SERVER_ERROR -> "portal server error"
                        PortalErrorCode.HTTP_ACCESS_DENIED -> "access denied"
                        PortalErrorCode.HTTP_RATE_LIMITED -> "rate limited"
                        PortalErrorCode.DNS_FAILURE -> "DNS failed"
                        PortalErrorCode.TCP_CONNECTION_FAILED -> "connection failed"
                        PortalErrorCode.TLS_HANDSHAKE_FAILED -> "TLS error"
                        else -> code.name.lowercase().replace('_', ' ')
                    }
                    "Could not load options after selecting $lookupLabel ($reason). Tap Resync API or Retry, or continue in the Web Portal."
                } else {
                    formatPortalError(err, code, "Server postback failed")
                }
                _nativeLookupState.update { prev ->
                    prev.copy(
                        isLoading = false,
                        isPostingBack = false,
                        sessionStatus = if (code == PortalErrorCode.SESSION_EXPIRED) SessionStatus.EXPIRED else SessionStatus.UNREACHABLE,
                        errorMessage = errorText,
                        errorCode = code,
                        errorStage = stage,
                        lastLiveSuccessAtMillis = AspNetPortalClient.lastLiveSuccessAtMillis
                    )
                }
            }
        )
    }

    private fun formatPortalError(err: Throwable, code: PortalErrorCode, fallback: String): String {
        val raw = err.message.orEmpty()
        return when (code) {
            PortalErrorCode.DNS_FAILURE -> "DNS lookup failed for jamabandi.nic.in. Check your network DNS settings."
            PortalErrorCode.TCP_CONNECTION_FAILED -> "TCP connection to jamabandi.nic.in failed. The server or network firewall may be blocking port 443."
            PortalErrorCode.TLS_HANDSHAKE_FAILED -> "TLS certificate verification failed for jamabandi.nic.in. Connection cancelled for your security."
            PortalErrorCode.CONNECTION_RESET -> "The remote host closed or reset the connection before sending a response."
            PortalErrorCode.REQUEST_TIMEOUT -> "jamabandi.nic.in did not respond before the timeout expired. Run Diagnostics or try again."
            PortalErrorCode.HTTP_ACCESS_DENIED -> "The portal denied access to this request (HTTP 401/403)."
            PortalErrorCode.HTTP_RATE_LIMITED -> "The portal rate-limited requests (HTTP 429). Wait before retrying."
            PortalErrorCode.HTTP_SERVER_ERROR -> "The government portal returned a server error (HTTP 5xx)."
            PortalErrorCode.REDIRECT_REJECTED -> "Portal redirect was rejected because it looped, downgraded to HTTP, or targeted an unapproved host."
            PortalErrorCode.UNSAFE_DESTINATION -> raw.ifBlank {
                "Blocked an unapproved or insecure portal destination. Only official HTTPS Haryana Jamabandi hosts are allowed."
            }
            PortalErrorCode.SUBMISSION_UNCERTAIN ->
                "The portal connection was interrupted. We cannot confirm whether the request was processed. Return to the portal page and check its current state before submitting again."
            PortalErrorCode.SESSION_EXPIRED -> raw.ifBlank {
                "Your portal session expired or returned an error page. Tap Reset Session or Open Official Portal."
            }
            PortalErrorCode.CAPTCHA_REQUIRED -> "CAPTCHA verification is required by jamabandi.nic.in before proceeding."
            PortalErrorCode.CAPTCHA_REJECTED -> "The portal rejected the CAPTCHA entry. Refresh the image and enter the new code."
            PortalErrorCode.PORTAL_MAINTENANCE -> "The official portal appears to be temporarily undergoing maintenance."
            PortalErrorCode.UNKNOWN_NETWORK_ERROR -> raw.ifBlank { "An unclassified network error occurred while contacting the portal." }
            PortalErrorCode.UNSUPPORTED_PORTAL_RESPONSE -> raw.ifBlank { "The portal returned an unsupported response type or blocked redirect." }
            PortalErrorCode.INVALID_PORTAL_RESPONSE -> raw.ifBlank { fallback }
        }
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setRecordFilter(type: RecordType?) {
        _selectedFilter.value = type
    }

    fun addPlotPreset(
        label: String,
        district: String,
        tehsil: String,
        village: String,
        khewat: String,
        khasra: String,
        owner: String
    ) {
        viewModelScope.launch {
            repository.savePreset(
                PlotPresetEntity(
                    label = label.trim().ifBlank { village.trim().ifBlank { "My Plot" } },
                    district = district.trim(),
                    tehsil = tehsil.trim(),
                    village = village.trim(),
                    khewatNumber = khewat.trim(),
                    khasraNumber = khasra.trim(),
                    ownerName = owner.trim()
                )
            )
        }
    }

    fun deletePlotPreset(id: Long) {
        viewModelScope.launch {
            repository.deletePreset(id)
        }
    }

    fun deleteRecord(record: SavedRecordEntity) {
        viewModelScope.launch {
            repository.deleteRecord(record)
        }
    }

    fun captureCurrentPageToPdf(
        context: Context,
        webView: WebView,
        title: String,
        recordType: RecordType,
        district: String,
        tehsil: String,
        village: String,
        khewat: String,
        khasra: String,
        owner: String,
        sourceUrl: String,
        successMessage: String,
        errorMessage: String,
        publicSavedMessageFormat: String? = null,
        vaultOnlyMessageFormat: String? = null,
        chooseFolderHintSuffix: String? = null
    ) {
        if (_isCapturingPdf.value) return
        viewModelScope.launch {
            _isCapturingPdf.value = true
            try {
                val hints = linkedMapOf<String, String>().apply {
                    if (district.isNotBlank()) put("district", district.trim())
                    if (tehsil.isNotBlank()) put("tehsil", tehsil.trim())
                    if (village.isNotBlank()) put("village", village.trim())
                    if (khewat.isNotBlank()) put("khewatNo", khewat.trim())
                }
                val result = PortalPdfEngine.captureStructuredNakalOrWebViewPdf(
                    context = context,
                    webView = webView,
                    titleHint = title.ifBlank { village.ifBlank { "jamabandi_${recordType.name.lowercase()}" } },
                    sourceUrl = sourceUrl,
                    metadataHints = hints
                )
                result.fold(
                    onSuccess = { (file, sizeBytes, report) ->
                        val resolvedDistrict = district.trim().ifBlank { report?.metadata?.district.orEmpty() }
                        val resolvedTehsil = tehsil.trim().ifBlank { report?.metadata?.tehsil.orEmpty() }
                        val resolvedVillage = village.trim().ifBlank { report?.metadata?.village.orEmpty() }
                        val resolvedKhewat = khewat.trim().ifBlank { report?.primaryKhewat.orEmpty() }
                        val resolvedKhasra = khasra.trim().ifBlank { report?.primaryKhasra.orEmpty() }
                        val resolvedOwner = owner.trim().ifBlank { report?.primaryOwner.orEmpty() }
                        val resolvedTitle = title.trim().ifBlank {
                            if (resolvedVillage.isNotBlank()) "Jamabandi Nakal - $resolvedVillage" else "Jamabandi ${recordType.name}"
                        }
                        val record = SavedRecordEntity(
                            title = resolvedTitle,
                            recordType = recordType.name,
                            district = resolvedDistrict,
                            tehsil = resolvedTehsil,
                            village = resolvedVillage,
                            khewatNumber = resolvedKhewat,
                            khasraNumber = resolvedKhasra,
                            ownerName = resolvedOwner,
                            sourceUrl = sourceUrl,
                            localFilePath = file.absolutePath,
                            fileSizeBytes = sizeBytes
                        )
                        repository.saveRecord(record)
                        val publicExport = PortalPdfEngine.exportFileToPublicStorage(
                            context = context,
                            sourceFile = file,
                            displayFileName = file.name,
                            mimeType = "application/pdf",
                            customTreeUriString = saveFolderUri.value
                        )
                        var offerFolderPicker = false
                        val toastText = publicExport.fold(
                            onSuccess = { outcome ->
                                if (!outcome.usedTargetFolder) {
                                    offerFolderPicker = true
                                    lastFallbackExport = Triple(file, file.name, "application/pdf")
                                } else {
                                    lastFallbackExport = null
                                }
                                val base = if (!publicSavedMessageFormat.isNullOrBlank()) {
                                    String.format(publicSavedMessageFormat, outcome.displayPath)
                                } else {
                                    successMessage
                                }
                                if (offerFolderPicker && !chooseFolderHintSuffix.isNullOrBlank()) {
                                    base + chooseFolderHintSuffix
                                } else {
                                    base
                                }
                            },
                            onFailure = {
                                if (!vaultOnlyMessageFormat.isNullOrBlank()) {
                                    String.format(vaultOnlyMessageFormat, file.name)
                                } else {
                                    successMessage
                                }
                            }
                        )
                        _events.emit(
                            UiEvent.ShowMessage(
                                message = toastText,
                                openVaultAction = true,
                                chooseFolderAction = offerFolderPicker
                            )
                        )
                    },
                    onFailure = {
                        _events.emit(UiEvent.ShowMessage(errorMessage, openVaultAction = false))
                    }
                )
            } finally {
                _isCapturingPdf.value = false
            }
        }
    }

    fun handlePortalFileDownload(
        context: Context,
        url: String,
        userAgent: String,
        contentDisposition: String?,
        mimeType: String?,
        section: PortalSection,
        toastPrefix: String,
        errorToast: String,
        publicSavedMessageFormat: String? = null,
        vaultOnlyMessageFormat: String? = null,
        chooseFolderHintSuffix: String? = null
    ) {
        viewModelScope.launch {
            val result = PortalPdfEngine.downloadPortalFile(
                context = context,
                url = url,
                userAgent = userAgent,
                contentDisposition = contentDisposition,
                mimeType = mimeType
            )
            result.fold(
                onSuccess = { (file, displayName, sizeBytes) ->
                    val record = SavedRecordEntity(
                        title = displayName.substringBeforeLast('.').ifBlank { "Jamabandi Download" },
                        recordType = section.recordType.name,
                        sourceUrl = url,
                        localFilePath = file.absolutePath,
                        fileSizeBytes = sizeBytes
                    )
                    repository.saveRecord(record)
                    val resolvedMime = mimeType ?: PortalPdfEngine.mimeTypeForFile(file)
                    val publicExport = PortalPdfEngine.exportFileToPublicStorage(
                        context = context,
                        sourceFile = file,
                        displayFileName = displayName,
                        mimeType = resolvedMime,
                        customTreeUriString = saveFolderUri.value
                    )
                    var offerFolderPicker = false
                    val toastText = publicExport.fold(
                        onSuccess = { outcome ->
                            if (!outcome.usedTargetFolder) {
                                offerFolderPicker = true
                                lastFallbackExport = Triple(file, displayName, resolvedMime)
                            } else {
                                lastFallbackExport = null
                            }
                            val base = if (!publicSavedMessageFormat.isNullOrBlank()) {
                                String.format(publicSavedMessageFormat, outcome.displayPath)
                            } else {
                                "$toastPrefix $displayName"
                            }
                            if (offerFolderPicker && !chooseFolderHintSuffix.isNullOrBlank()) {
                                base + chooseFolderHintSuffix
                            } else {
                                base
                            }
                        },
                        onFailure = {
                            if (!vaultOnlyMessageFormat.isNullOrBlank()) {
                                String.format(vaultOnlyMessageFormat, displayName)
                            } else {
                                "$toastPrefix $displayName"
                            }
                        }
                    )
                    _events.emit(
                        UiEvent.ShowMessage(
                            message = toastText,
                            openVaultAction = true,
                            chooseFolderAction = offerFolderPicker
                        )
                    )
                },
                onFailure = {
                    _events.emit(UiEvent.ShowMessage(errorToast, openVaultAction = false))
                }
            )
        }
    }

    companion object {
        fun factory(context: Context): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                val appContext = context.applicationContext
                val db = JamabandiDatabase.getInstance(appContext)
                val repo = JamabandiRepository(db.jamabandiDao())
                val prefs = PreferencesRepository(appContext)
                return JamabandiViewModel(repo, prefs) as T
            }
        }
    }
}
