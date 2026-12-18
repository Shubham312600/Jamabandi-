package com.example.ui

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebSettings
import android.webkit.WebView
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.FolderCopy
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.ManageSearch
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.outlined.FolderCopy
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.ManageSearch
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.local.SavedRecordEntity
import com.example.data.portal.PortalSection
import com.example.i18n.stringsFor
import com.example.ui.screens.GuideScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.NativeLookupScreen
import com.example.ui.screens.PdfReaderScreen
import com.example.ui.screens.PortalScreen
import com.example.ui.screens.StampDutyCalculatorScreen
import com.example.ui.screens.VaultScreen
import kotlinx.coroutines.launch

const val ROUTE_HOME = "home"
const val ROUTE_LOOKUP = "lookup"
const val ROUTE_PORTAL = "portal"
const val ROUTE_VAULT = "vault"
const val ROUTE_GUIDE = "guide"

private data class NavDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
)

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun JamabandiApp(viewModel: JamabandiViewModel) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val language by viewModel.language.collectAsStateWithLifecycle()
    val desktopViewport by viewModel.desktopViewport.collectAsStateWithLifecycle()
    val webPortalEnabled by viewModel.webPortalEnabled.collectAsStateWithLifecycle()
    val allRecords by viewModel.allRecords.collectAsStateWithLifecycle()
    val filteredRecords by viewModel.filteredRecords.collectAsStateWithLifecycle()
    val presets by viewModel.plotPresets.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedFilter by viewModel.selectedFilter.collectAsStateWithLifecycle()
    val portalCommand by viewModel.portalCommand.collectAsStateWithLifecycle()
    val discoveredMenu by viewModel.discoveredMenu.collectAsStateWithLifecycle()
    val isMenuLoading by viewModel.isMenuLoading.collectAsStateWithLifecycle()
    val menuError by viewModel.menuError.collectAsStateWithLifecycle()
    val nativeLookupState by viewModel.nativeLookupState.collectAsStateWithLifecycle()
    val isCapturingPdf by viewModel.isCapturingPdf.collectAsStateWithLifecycle()
    val captchaTokenState by viewModel.captchaTokenState.collectAsStateWithLifecycle()
    val syncTokenRefreshSeconds by viewModel.syncTokenRefreshSeconds.collectAsStateWithLifecycle()
    val syncTokenRemainingSeconds by viewModel.syncTokenRemainingSeconds.collectAsStateWithLifecycle()
    val showTokenRefreshPrompt by viewModel.showTokenRefreshPrompt.collectAsStateWithLifecycle()

    val strings = remember(language) { stringsFor(language) }
    var activePdfRecord by remember { mutableStateOf<SavedRecordEntity?>(null) }
    var showStampCalculator by remember { mutableStateOf(false) }
    var lastLoadedRequestId by remember { mutableLongStateOf(0L) }

    val portalWebView = remember(webPortalEnabled) {
        if (!webPortalEnabled) {
            null
        } else {
            WebView(context).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                val webViewRef = this
                CookieManager.getInstance().apply {
                    setAcceptCookie(true)
                    setAcceptThirdPartyCookies(webViewRef, true)
                }
                setBackgroundColor(AndroidColor.WHITE)
                settings.apply {
                    javaScriptEnabled = true
                    javaScriptCanOpenWindowsAutomatically = true
                    domStorageEnabled = true
                    builtInZoomControls = true
                    displayZoomControls = false
                    setSupportZoom(true)
                    useWideViewPort = desktopViewport
                    loadWithOverviewMode = desktopViewport
                    mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                }
            }
        }
    }

    DisposableEffect(portalWebView) {
        onDispose {
            portalWebView?.destroy()
        }
    }

    val navigateToRoute: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is UiEvent.ShowMessage -> {
                    val result = snackbarHostState.showSnackbar(
                        message = event.message,
                        actionLabel = if (event.openVaultAction) strings.navVault else null,
                        duration = SnackbarDuration.Short
                    )
                    if (result == SnackbarResult.ActionPerformed && event.openVaultAction) {
                        navigateToRoute(ROUTE_VAULT)
                    }
                }
                is UiEvent.OpenSavedRecord -> {
                    activePdfRecord = event.record
                }
            }
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: ROUTE_HOME

    val openPortalOrExternal: (PortalSection, String?) -> Unit = { section, explicitUrl ->
        if (webPortalEnabled) {
            viewModel.launchPortalSection(section, explicitUrl = explicitUrl)
            navigateToRoute(ROUTE_PORTAL)
        } else {
            val targetUrl = explicitUrl ?: section.resolveUrl(discoveredMenu)
            scope.launch {
                snackbarHostState.showSnackbar(strings.webPortalDisabledToast)
            }
            val parsed = runCatching { Uri.parse(targetUrl) }.getOrNull()
            val scheme = parsed?.scheme?.lowercase()
            if (parsed != null && (scheme == "https" || scheme == "http")) {
                runCatching {
                    context.startActivity(Intent(Intent.ACTION_VIEW, parsed))
                }
            }
        }
    }

    LaunchedEffect(webPortalEnabled, currentRoute) {
        if (!webPortalEnabled && currentRoute == ROUTE_PORTAL) {
            navigateToRoute(ROUTE_LOOKUP)
        }
        viewModel.setFetcherScreenActive(currentRoute == ROUTE_LOOKUP || currentRoute == ROUTE_PORTAL)
    }

    val resetTokensEverywhere: () -> Unit = {
        portalWebView?.clearCache(false)
        viewModel.resetSessionAndCaptchaToken(strings.sessionTokenResetToast)
        if (currentRoute == ROUTE_PORTAL) {
            portalWebView?.reload()
        }
    }

    val destinations = remember(webPortalEnabled, strings) {
        buildList {
            add(
                NavDestination(
                    route = ROUTE_HOME,
                    label = strings.navHome,
                    selectedIcon = Icons.Filled.Home,
                    unselectedIcon = Icons.Outlined.Home,
                    tag = "nav_home"
                )
            )
            add(
                NavDestination(
                    route = ROUTE_LOOKUP,
                    label = strings.navLookup,
                    selectedIcon = Icons.Filled.ManageSearch,
                    unselectedIcon = Icons.Outlined.ManageSearch,
                    tag = "nav_lookup"
                )
            )
            if (webPortalEnabled) {
                add(
                    NavDestination(
                        route = ROUTE_PORTAL,
                        label = strings.navPortal,
                        selectedIcon = Icons.Filled.Public,
                        unselectedIcon = Icons.Outlined.Public,
                        tag = "nav_portal"
                    )
                )
            }
            add(
                NavDestination(
                    route = ROUTE_VAULT,
                    label = strings.navVault,
                    selectedIcon = Icons.Filled.FolderCopy,
                    unselectedIcon = Icons.Outlined.FolderCopy,
                    tag = "nav_vault"
                )
            )
            add(
                NavDestination(
                    route = ROUTE_GUIDE,
                    label = strings.navGuide,
                    selectedIcon = Icons.AutoMirrored.Filled.MenuBook,
                    unselectedIcon = Icons.AutoMirrored.Outlined.MenuBook,
                    tag = "nav_guide"
                )
            )
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useNavigationRail) {
                    NavigationBar(
                        windowInsets = WindowInsets.navigationBars,
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        destinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToRoute(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = {
                                    Text(
                                        text = dest.label,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                modifier = Modifier.testTag(dest.tag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavigationRail) {
                    NavigationRail(
                        modifier = Modifier
                            .fillMaxHeight()
                            .windowInsetsPadding(WindowInsets.statusBars),
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        destinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToRoute(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = {
                                    Text(
                                        text = dest.label,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                modifier = Modifier.testTag(dest.tag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    NavHost(
                        navController = navController,
                        startDestination = ROUTE_HOME,
                        enterTransition = { EnterTransition.None },
                        exitTransition = { ExitTransition.None },
                        popEnterTransition = { EnterTransition.None },
                        popExitTransition = { ExitTransition.None }
                    ) {
                        composable(ROUTE_HOME) {
                            HomeScreen(
                                strings = strings,
                                webPortalEnabled = webPortalEnabled,
                                captchaTokenState = captchaTokenState,
                                presets = presets,
                                recentRecords = allRecords,
                                discoveredMenu = discoveredMenu,
                                isMenuLoading = isMenuLoading,
                                menuError = menuError,
                                onToggleLanguage = viewModel::toggleLanguage,
                                onOpenModule = { section ->
                                    if (section.supportsNativeFetcher) {
                                        viewModel.openNativeLookup(section)
                                        navigateToRoute(ROUTE_LOOKUP)
                                    } else {
                                        openPortalOrExternal(section, null)
                                    }
                                },
                                onOpenPortalUrl = { url, section ->
                                    openPortalOrExternal(section, url)
                                },
                                onOpenStampCalculator = { showStampCalculator = true },
                                onRefreshLiveMenu = viewModel::refreshLivePortalMenu,
                                onResetSessionToken = resetTokensEverywhere,
                                onAddPreset = viewModel::addPlotPreset,
                                onDeletePreset = viewModel::deletePlotPreset,
                                onOpenRecord = { activePdfRecord = it },
                                onViewAllVault = { navigateToRoute(ROUTE_VAULT) },
                                onShowMessage = { msg ->
                                    scope.launch {
                                        snackbarHostState.showSnackbar(msg)
                                    }
                                }
                            )
                        }

                        composable(ROUTE_LOOKUP) {
                            NativeLookupScreen(
                                strings = strings,
                                uiState = nativeLookupState,
                                captchaTokenState = captchaTokenState,
                                syncTokenRemainingSeconds = syncTokenRemainingSeconds,
                                presets = presets,
                                isExportingPdf = isCapturingPdf,
                                onEnsureLoaded = viewModel::ensureNativeLookupLoaded,
                                onSelectModule = { section ->
                                    viewModel.openNativeLookup(section)
                                },
                                onReloadPage = {
                                    viewModel.openNativeLookup(
                                        nativeLookupState.section,
                                        nativeLookupState.targetUrl
                                    )
                                },
                                onSelectDropdownOption = viewModel::onNativeSelectChanged,
                                onSelectRadioOption = viewModel::onNativeRadioChanged,
                                onTextValueChanged = viewModel::onNativeTextChanged,
                                onRefreshCaptcha = {
                                    viewModel.refreshNativeCaptcha(strings.captchaTokenRefreshedToast)
                                },
                                onResetSessionToken = resetTokensEverywhere,
                                onResyncApi = {
                                    viewModel.resyncActiveModule(strings.resyncApiSuccessToast)
                                },
                                onClearDropdownCache = viewModel::clearDropdownCacheAndReload,
                                onSubmitForm = viewModel::submitNativeForm,
                                onExportPdf = {
                                    viewModel.exportNativeTablesToPdf(
                                        context = context,
                                        successMessage = strings.savedSnapshotToast,
                                        errorMessage = strings.saveErrorToast
                                    )
                                },
                                onOpenInWebView = { url, section ->
                                    openPortalOrExternal(section, url)
                                },
                                onShowMessage = { msg ->
                                    scope.launch {
                                        snackbarHostState.showSnackbar(msg)
                                    }
                                }
                            )
                        }

                        composable(ROUTE_PORTAL) {
                            val activeWebView = portalWebView
                            if (webPortalEnabled && activeWebView != null) {
                                PortalScreen(
                                    webView = activeWebView,
                                    strings = strings,
                                    language = language,
                                    portalCommand = portalCommand,
                                    captchaTokenState = captchaTokenState,
                                    desktopViewport = desktopViewport,
                                    presets = presets,
                                    isCapturingPdf = isCapturingPdf,
                                    lastLoadedRequestId = lastLoadedRequestId,
                                    onMarkRequestHandled = { lastLoadedRequestId = it },
                                    onToggleDesktopViewport = viewModel::setDesktopViewport,
                                    onSelectSection = { section ->
                                        viewModel.launchPortalSection(section)
                                    },
                                    onCaptchaTokenRefreshed = { token ->
                                        viewModel.notifyCaptchaTokenRefreshed(
                                            token = token,
                                            toastMessage = strings.captchaTokenRefreshedToast
                                        )
                                    },
                                    onResetSessionToken = resetTokensEverywhere,
                                    onCapturePdf = { webView, title, type, district, tehsil, village, khewat, khasra, owner, sourceUrl ->
                                        viewModel.captureCurrentPageToPdf(
                                            context = context,
                                            webView = webView,
                                            title = title,
                                            recordType = type,
                                            district = district,
                                            tehsil = tehsil,
                                            village = village,
                                            khewat = khewat,
                                            khasra = khasra,
                                            owner = owner,
                                            sourceUrl = sourceUrl,
                                            successMessage = strings.savedSnapshotToast,
                                            errorMessage = strings.saveErrorToast
                                        )
                                    },
                                    onPortalDownload = { url, userAgent, contentDisposition, mimeType, section ->
                                        viewModel.handlePortalFileDownload(
                                            context = context,
                                            url = url,
                                            userAgent = userAgent,
                                            contentDisposition = contentDisposition,
                                            mimeType = mimeType,
                                            section = section,
                                            toastPrefix = strings.downloadedFromPortalToast,
                                            errorToast = strings.saveErrorToast
                                        )
                                    },
                                    onOpenVault = { navigateToRoute(ROUTE_VAULT) },
                                    onShowMessage = { msg ->
                                        scope.launch {
                                            snackbarHostState.showSnackbar(msg)
                                        }
                                    }
                                )
                            }
                        }

                        composable(ROUTE_VAULT) {
                            VaultScreen(
                                strings = strings,
                                records = filteredRecords,
                                searchQuery = searchQuery,
                                selectedFilter = selectedFilter,
                                onSearchQueryChange = viewModel::updateSearchQuery,
                                onSelectFilter = viewModel::setRecordFilter,
                                onOpenRecord = { activePdfRecord = it },
                                onDeleteRecord = viewModel::deleteRecord,
                                onGoToPortal = { navigateToRoute(ROUTE_LOOKUP) }
                            )
                        }

                        composable(ROUTE_GUIDE) {
                            GuideScreen(
                                strings = strings,
                                language = language,
                                desktopViewport = desktopViewport,
                                webPortalEnabled = webPortalEnabled,
                                syncTokenRefreshSeconds = syncTokenRefreshSeconds,
                                captchaTokenState = captchaTokenState,
                                onSelectLanguage = viewModel::setLanguage,
                                onToggleDesktopViewport = viewModel::setDesktopViewport,
                                onToggleWebPortalEnabled = viewModel::setWebPortalEnabled,
                                onUpdateSyncTokenTimer = viewModel::setSyncTokenRefreshSeconds,
                                onResetSessionToken = resetTokensEverywhere
                            )
                        }
                    }
                }
            }
        }

        if (showTokenRefreshPrompt) {
            androidx.compose.material3.AlertDialog(
                onDismissRequest = viewModel::snoozeTokenRefreshPrompt,
                title = { androidx.compose.material3.Text(strings.syncTokenPopupTitle) },
                text = {
                    androidx.compose.foundation.layout.Column(
                        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp)
                    ) {
                        androidx.compose.material3.Text(strings.syncTokenPopupBody)
                        androidx.compose.material3.Text(
                            text = "${strings.captchaTokenLabel}: ${captchaTokenState.token} (#${captchaTokenState.refreshCount})",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                confirmButton = {
                    androidx.compose.material3.Button(
                        onClick = {
                            resetTokensEverywhere()
                            viewModel.snoozeTokenRefreshPrompt()
                        }
                    ) {
                        androidx.compose.material3.Text(strings.syncTokenPopupRefreshNow)
                    }
                },
                dismissButton = {
                    androidx.compose.material3.TextButton(
                        onClick = viewModel::snoozeTokenRefreshPrompt
                    ) {
                        androidx.compose.material3.Text(strings.syncTokenPopupSnooze)
                    }
                }
            )
        }

        if (showStampCalculator) {
            StampDutyCalculatorScreen(
                strings = strings,
                onClose = { showStampCalculator = false },
                onLookupCollectorRates = {
                    showStampCalculator = false
                    viewModel.openNativeLookup(PortalSection.COLLECTOR_RATES)
                    navigateToRoute(ROUTE_LOOKUP)
                }
            )
        }

        activePdfRecord?.let { record ->
            PdfReaderScreen(
                record = record,
                strings = strings,
                onClose = { activePdfRecord = null }
            )
        }
    }
}
