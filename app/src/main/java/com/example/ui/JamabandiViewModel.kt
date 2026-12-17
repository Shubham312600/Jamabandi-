package com.example.ui

import android.content.Context
import android.webkit.WebView
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.JamabandiDatabase
import com.example.data.local.PlotPresetEntity
import com.example.data.local.RecordType
import com.example.data.local.SavedRecordEntity
import com.example.data.portal.AspNetPortalClient
import com.example.data.portal.DiscoveredMenuLink
import com.example.data.portal.FormRadioGroup
import com.example.data.portal.FormRadioOption
import com.example.data.portal.FormSelectField
import com.example.data.portal.FormSubmitButton
import com.example.data.portal.NativePortalPage
import com.example.data.portal.PortalPdfEngine
import com.example.data.portal.PortalSection
import com.example.data.preferences.PreferencesRepository
import com.example.data.repository.JamabandiRepository
import com.example.i18n.AppLanguage
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface UiEvent {
    data class ShowMessage(val message: String, val openVaultAction: Boolean = false) : UiEvent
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
    val isLoading: Boolean = false,
    val isPostingBack: Boolean = false,
    val page: NativePortalPage? = null,
    val selectValues: Map<String, String> = emptyMap(),
    val radioValues: Map<String, String> = emptyMap(),
    val textValues: Map<String, String> = emptyMap(),
    val errorMessage: String? = null
)

class JamabandiViewModel(
    private val repository: JamabandiRepository,
    private val preferences: PreferencesRepository
) : ViewModel() {

    val language: StateFlow<AppLanguage> = preferences.languageFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppLanguage.ENGLISH)

    val desktopViewport: StateFlow<Boolean> = preferences.desktopViewportFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    val webPortalEnabled: StateFlow<Boolean> = preferences.webPortalEnabledFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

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

    private val _events = MutableSharedFlow<UiEvent>()
    val events = _events.asSharedFlow()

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

    fun launchPortalSection(section: PortalSection, explicitUrl: String? = null) {
        val resolved = explicitUrl ?: section.resolveUrl(_discoveredMenu.value)
        AspNetPortalClient.syncCookiesToWebView(resolved)
        _portalCommand.value = PortalLoadCommand(
            url = resolved,
            section = section,
            requestId = System.currentTimeMillis()
        )
    }

    fun openNativeLookup(section: PortalSection, explicitUrl: String? = null) {
        val resolved = explicitUrl ?: section.resolveUrl(_discoveredMenu.value)
        viewModelScope.launch {
            _nativeLookupState.value = NativeLookupUiState(
                section = section,
                targetUrl = resolved,
                isLoading = true
            )
            val result = AspNetPortalClient.loadFormPage(resolved)
            applyPageResult(section, resolved, result)
        }
    }

    fun ensureNativeLookupLoaded() {
        val current = _nativeLookupState.value
        if (current.page == null && !current.isLoading) {
            openNativeLookup(current.section, current.targetUrl)
        }
    }

    fun onNativeSelectChanged(field: FormSelectField, newValue: String) {
        val current = _nativeLookupState.value
        val updatedSelects = current.selectValues.toMutableMap().apply {
            put(field.name, newValue)
        }
        _nativeLookupState.update { it.copy(selectValues = updatedSelects) }

        val page = current.page ?: return
        if (field.triggersPostBack) {
            viewModelScope.launch {
                _nativeLookupState.update { it.copy(isPostingBack = true, errorMessage = null) }
                val result = AspNetPortalClient.submitPostBack(
                    page = page,
                    eventTarget = field.name,
                    eventArgument = "",
                    selectValues = updatedSelects,
                    radioValues = current.radioValues,
                    textValues = current.textValues
                )
                applyPostBackResult(result)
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
            viewModelScope.launch {
                _nativeLookupState.update { it.copy(isPostingBack = true, errorMessage = null) }
                val target = option.postBackTarget.ifBlank { group.name }
                val result = AspNetPortalClient.submitPostBack(
                    page = page,
                    eventTarget = target,
                    eventArgument = "",
                    selectValues = current.selectValues,
                    radioValues = updatedRadios,
                    textValues = current.textValues
                )
                applyPostBackResult(result)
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
        viewModelScope.launch {
            _nativeLookupState.update { it.copy(isPostingBack = true, errorMessage = null) }
            val result = AspNetPortalClient.submitPostBack(
                page = page,
                eventTarget = if (button.isPostBackLink) button.postBackTarget else "",
                eventArgument = if (button.isPostBackLink) button.postBackArgument else "",
                selectValues = current.selectValues,
                radioValues = current.radioValues,
                textValues = current.textValues,
                submitButton = button
            )
            applyPostBackResult(result)
        }
    }

    fun refreshNativeCaptcha() {
        val current = _nativeLookupState.value
        val page = current.page ?: return
        val captchaUrl = page.captchaImageUrl
        if (captchaUrl.isNullOrBlank() || captchaUrl.startsWith("data:", ignoreCase = true)) {
            openNativeLookup(current.section, page.currentUrl.ifBlank { current.targetUrl })
            return
        }
        viewModelScope.launch {
            _nativeLookupState.update { it.copy(isPostingBack = true) }
            val bytesResult = AspNetPortalClient.fetchImageBytesWithSession(captchaUrl, page.currentUrl)
            bytesResult.fold(
                onSuccess = { bytes ->
                    _nativeLookupState.update { state ->
                        state.copy(
                            isPostingBack = false,
                            page = state.page?.copy(captchaImageBytes = bytes)
                        )
                    }
                },
                onFailure = {
                    openNativeLookup(current.section, page.currentUrl.ifBlank { current.targetUrl })
                }
            )
        }
    }

    fun exportNativeTablesToPdf(
        context: Context,
        successMessage: String,
        errorMessage: String
    ) {
        val current = _nativeLookupState.value
        val page = current.page ?: return
        if (page.tables.isEmpty() || _isCapturingPdf.value) return
        viewModelScope.launch {
            _isCapturingPdf.value = true
            val title = page.pageTitle.ifBlank { "Jamabandi ${current.section.name}" }
            val result = PortalPdfEngine.renderNativeTablesToPdf(
                context = context,
                title = title,
                sourceUrl = page.currentUrl,
                tables = page.tables,
                serverNotice = page.serverNotice
            )
            result.fold(
                onSuccess = { (file, sizeBytes) ->
                    repository.saveRecord(
                        SavedRecordEntity(
                            title = title,
                            recordType = current.section.recordType.name,
                            sourceUrl = page.currentUrl,
                            localFilePath = file.absolutePath,
                            fileSizeBytes = sizeBytes
                        )
                    )
                    _events.emit(UiEvent.ShowMessage(successMessage, openVaultAction = true))
                },
                onFailure = {
                    _events.emit(UiEvent.ShowMessage(errorMessage, openVaultAction = false))
                }
            )
            _isCapturingPdf.value = false
        }
    }

    private fun applyPageResult(
        section: PortalSection,
        targetUrl: String,
        result: Result<NativePortalPage>
    ) {
        result.fold(
            onSuccess = { page ->
                _nativeLookupState.value = NativeLookupUiState(
                    section = section,
                    targetUrl = targetUrl,
                    isLoading = false,
                    isPostingBack = false,
                    page = page,
                    selectValues = page.selectFields.associate { it.name to it.selectedValue },
                    radioValues = page.radioGroups.associate { it.name to it.selectedValue },
                    textValues = page.textFields.associate { it.name to it.value },
                    errorMessage = null
                )
            },
            onFailure = { err ->
                _nativeLookupState.value = NativeLookupUiState(
                    section = section,
                    targetUrl = targetUrl,
                    isLoading = false,
                    isPostingBack = false,
                    page = null,
                    errorMessage = formatPortalError(err, "Unable to connect to jamabandi.nic.in")
                )
            }
        )
    }

    private fun applyPostBackResult(result: Result<NativePortalPage>) {
        result.fold(
            onSuccess = { updatedPage ->
                _nativeLookupState.update { prev ->
                    prev.copy(
                        isLoading = false,
                        isPostingBack = false,
                        page = updatedPage,
                        selectValues = updatedPage.selectFields.associate { it.name to it.selectedValue },
                        radioValues = updatedPage.radioGroups.associate { it.name to it.selectedValue },
                        textValues = updatedPage.textFields.associate { field ->
                            val existing = if (field.isCaptchaField) "" else prev.textValues[field.name]
                            field.name to (field.value.ifBlank { existing.orEmpty() })
                        },
                        errorMessage = null
                    )
                }
            },
            onFailure = { err ->
                _nativeLookupState.update { prev ->
                    prev.copy(
                        isLoading = false,
                        isPostingBack = false,
                        errorMessage = formatPortalError(err, "Server postback failed")
                    )
                }
            }
        )
    }

    private fun formatPortalError(err: Throwable, fallback: String): String {
        val raw = err.message.orEmpty()
        return if (raw.contains("timeout", ignoreCase = true) ||
            err is java.net.SocketTimeoutException
        ) {
            "jamabandi.nic.in took too long to respond. Please tap Reload or select the option again."
        } else {
            raw.ifBlank { fallback }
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
        errorMessage: String
    ) {
        if (_isCapturingPdf.value) return
        viewModelScope.launch {
            _isCapturingPdf.value = true
            val result = PortalPdfEngine.captureWebViewToPdf(
                context = context,
                webView = webView,
                titleHint = title.ifBlank { village.ifBlank { "jamabandi_${recordType.name.lowercase()}" } }
            )
            result.fold(
                onSuccess = { (file, sizeBytes) ->
                    val record = SavedRecordEntity(
                        title = title.trim().ifBlank { "Jamabandi ${recordType.name}" },
                        recordType = recordType.name,
                        district = district.trim(),
                        tehsil = tehsil.trim(),
                        village = village.trim(),
                        khewatNumber = khewat.trim(),
                        khasraNumber = khasra.trim(),
                        ownerName = owner.trim(),
                        sourceUrl = sourceUrl,
                        localFilePath = file.absolutePath,
                        fileSizeBytes = sizeBytes
                    )
                    repository.saveRecord(record)
                    _events.emit(UiEvent.ShowMessage(successMessage, openVaultAction = true))
                },
                onFailure = {
                    _events.emit(UiEvent.ShowMessage(errorMessage, openVaultAction = false))
                }
            )
            _isCapturingPdf.value = false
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
        errorToast: String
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
                    _events.emit(UiEvent.ShowMessage("$toastPrefix $displayName", openVaultAction = true))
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
