package com.example.ui

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Build
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebSettings
import android.webkit.WebView
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.RecordType
import com.example.data.local.SavedRecordEntity
import com.example.data.portal.AspNetPortalClient
import com.example.data.portal.PortalPdfEngine
import com.example.data.portal.PortalSection
import com.example.data.portal.PortalUrlPolicy
import com.example.i18n.stringsFor
import com.example.ui.components.AboutAppDialog
import com.example.ui.components.AppBottomDestination
import com.example.ui.components.AppNotificationItem
import com.example.ui.components.DrawerAction
import com.example.ui.components.JamabandiAppHeader
import com.example.ui.components.JamabandiBottomNav
import com.example.ui.components.JamabandiNavRail
import com.example.ui.components.JamabandiSwipeDrawerOverlay
import com.example.ui.components.NotificationsDialog
import com.example.ui.components.PrivacyPolicyDialog
import com.example.ui.components.FloatingPillToast
import com.example.ui.components.RateAppUnavailableDialog
import com.example.ui.components.SoftBlueTokens
import com.example.ui.components.drawerActionToPortalSection
import com.example.ai.AiConnectionMode
import com.example.ai.AiPersona
import com.example.ai.AiRepository
import com.example.ai.GeminiKeyStore
import com.example.ai.ToolExecutionResult
import com.example.ui.screens.AiAssistantScreen
import com.example.ui.screens.AiFirstHomeScreen
import com.example.ui.screens.GuideScreen
import com.example.ui.screens.NativeLookupScreen
import com.example.ui.screens.PdfReaderScreen
import com.example.ui.screens.PortalBrowserSnapshot
import com.example.ui.screens.PortalScreen
import com.example.ui.screens.SavePortalPdfDialog
import com.example.ui.screens.refreshWebViewCaptcha
import kotlinx.coroutines.launch

const val ROUTE_HOME = "home"
const val ROUTE_PORTAL = "portal"
const val ROUTE_LOOKUP = "lookup"
const val ROUTE_AI = "ai"
const val ROUTE_GUIDE = "guide"

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun JamabandiApp(viewModel: JamabandiViewModel) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val language by viewModel.language.collectAsStateWithLifecycle()
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val desktopViewport by viewModel.desktopViewport.collectAsStateWithLifecycle()
    val portalCommand by viewModel.portalCommand.collectAsStateWithLifecycle()
    val isCapturingPdf by viewModel.isCapturingPdf.collectAsStateWithLifecycle()
    val captchaTokenState by viewModel.captchaTokenState.collectAsStateWithLifecycle()
    val syncTokenRefreshSeconds by viewModel.syncTokenRefreshSeconds.collectAsStateWithLifecycle()
    val saveFolderPath by viewModel.saveFolderPath.collectAsStateWithLifecycle()
    val aiBackendUrl by viewModel.aiBackendUrl.collectAsStateWithLifecycle()
    val aiConnectionModeRaw by viewModel.aiConnectionMode.collectAsStateWithLifecycle()
    val aiModelId by viewModel.aiModelId.collectAsStateWithLifecycle()
    val aiConnectionMode = remember(aiConnectionModeRaw) {
        if (aiConnectionModeRaw == "companion_server") AiConnectionMode.COMPANION_SERVER
        else AiConnectionMode.DIRECT_GEMINI
    }
    val syncTokenRemainingSeconds by viewModel.syncTokenRemainingSeconds.collectAsStateWithLifecycle()
    val showTokenRefreshPrompt by viewModel.showTokenRefreshPrompt.collectAsStateWithLifecycle()
    val nativeLookupState by viewModel.nativeLookupState.collectAsStateWithLifecycle()
    val plotPresets by viewModel.plotPresets.collectAsStateWithLifecycle()
    val allRecords by viewModel.allRecords.collectAsStateWithLifecycle()

    val strings = remember(language) { stringsFor(language) }
    val geminiKeyStore = remember { GeminiKeyStore(context) }
    val latestBackendUrl by rememberUpdatedState(aiBackendUrl)
    val latestConnectionMode by rememberUpdatedState(aiConnectionMode)
    val aiRepository = remember {
        AiRepository(
            baseUrlProvider = { latestBackendUrl },
            connectionModeProvider = { latestConnectionMode },
            apiKeyProvider = { geminiKeyStore.getKey() }
        )
    }
    var currentRoute by rememberSaveable { mutableStateOf(ROUTE_HOME) }
    var aiLaunchSubTab by remember { mutableStateOf("chat") }
    var aiLaunchDraft by remember { mutableStateOf("") }
    var aiLaunchPersona by remember { mutableStateOf<AiPersona?>(null) }
    var aiLaunchNonce by remember { mutableLongStateOf(0L) }
    var isDrawerOpen by remember { mutableStateOf(false) }
    var showSavePdfDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }
    var showRateUnavailableDialog by remember { mutableStateOf(false) }
    var showPrivacyDialog by remember { mutableStateOf(false) }
    var showNotificationsDialog by remember { mutableStateOf(false) }
    var appNotifications by remember { mutableStateOf<List<AppNotificationItem>>(emptyList()) }
    var headerEasterToast by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(headerEasterToast) {
        if (headerEasterToast != null) {
            kotlinx.coroutines.delay(2400)
            headerEasterToast = null
        }
    }
    var activePdfRecord by remember { mutableStateOf<SavedRecordEntity?>(null) }
    var lastLoadedRequestId by remember { mutableLongStateOf(0L) }
    var reloadNonce by remember { mutableLongStateOf(0L) }
    var popupCloseNonce by remember { mutableLongStateOf(0L) }
    var browserState by remember { mutableStateOf(PortalBrowserSnapshot()) }

    val recordAppNotification: (String, String) -> Unit = { title, message ->
        val timeLabel = java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault())
            .format(java.util.Date())
        appNotifications = (listOf(
            AppNotificationItem(
                id = "${System.currentTimeMillis()}-${appNotifications.size}",
                title = title,
                message = message,
                timeLabel = timeLabel,
                isRead = showNotificationsDialog
            )
        ) + appNotifications).take(20)
    }

    val portalWebView = remember {
        WebView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO
            }
            val webViewRef = this
            CookieManager.getInstance().apply {
                setAcceptCookie(true)
                setAcceptThirdPartyCookies(webViewRef, false)
            }
            setBackgroundColor(AndroidColor.WHITE)
            settings.apply {
                javaScriptEnabled = true
                javaScriptCanOpenWindowsAutomatically = true
                setSupportMultipleWindows(true)
                domStorageEnabled = true
                databaseEnabled = true
                cacheMode = WebSettings.LOAD_DEFAULT
                @Suppress("DEPRECATION")
                saveFormData = false
                builtInZoomControls = true
                displayZoomControls = false
                setSupportZoom(true)
                allowFileAccess = false
                allowContentAccess = false
                @Suppress("DEPRECATION")
                allowFileAccessFromFileURLs = false
                @Suppress("DEPRECATION")
                allowUniversalAccessFromFileURLs = false
                useWideViewPort = desktopViewport
                loadWithOverviewMode = desktopViewport
                mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    safeBrowsingEnabled = true
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    isAlgorithmicDarkeningAllowed = false
                }
                userAgentString = WebSettings.getDefaultUserAgent(context)
            }
        }
    }
    var activePortalWebView by remember { mutableStateOf(portalWebView) }

    DisposableEffect(portalWebView) {
        onDispose {
            portalWebView.destroy()
        }
    }

    val navigateToRoute: (String) -> Unit = { route ->
        currentRoute = route
    }

    val pickSaveFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri: Uri? ->
        if (treeUri == null) return@rememberLauncherForActivityResult
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        val persisted = runCatching {
            context.contentResolver.takePersistableUriPermission(treeUri, flags)
            true
        }.getOrDefault(false)
        if (!persisted && !PortalPdfEngine.hasPersistedTreeWritePermission(context, treeUri)) {
            scope.launch {
                snackbarHostState.showSnackbar(strings.saveFolderAccessDeniedToast)
            }
            return@rememberLauncherForActivityResult
        }
        val displayPath = PortalPdfEngine.formatTreeUriDisplayPath(treeUri)
        viewModel.setCustomSaveFolder(
            context = context,
            treeUri = treeUri,
            displayPath = displayPath,
            folderSetToastFormat = strings.saveFolderSetToastFormat,
            savedToFolderFormat = strings.savedToDownloadsFormat
        )
    }

    val launchSaveFolderPicker: () -> Unit = {
        pickSaveFolderLauncher.launch(PortalPdfEngine.buildInitialJamabandiTreeUri())
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is UiEvent.ShowMessage -> {
                    if (event.openVaultAction) {
                        recordAppNotification(strings.headerTitle, event.message)
                    }
                    val action = when {
                        event.chooseFolderAction -> strings.saveFolderChooseAction
                        event.openVaultAction -> "Open"
                        else -> null
                    }
                    val result = snackbarHostState.showSnackbar(
                        message = event.message,
                        actionLabel = action,
                        duration = if (action != null) SnackbarDuration.Long else SnackbarDuration.Short
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        if (event.chooseFolderAction) {
                            launchSaveFolderPicker()
                        } else if (event.openVaultAction) {
                            viewModel.allRecords.value.firstOrNull()?.let { latest ->
                                activePdfRecord = latest
                            }
                        }
                    }
                }
                is UiEvent.OpenSavedRecord -> {
                    recordAppNotification(strings.headerTitle, event.record.title)
                    activePdfRecord = event.record
                }
            }
        }
    }

    LaunchedEffect(currentRoute) {
        viewModel.setFetcherScreenActive(currentRoute == ROUTE_PORTAL || currentRoute == ROUTE_LOOKUP)
    }

    val resetTokensEverywhere: () -> Unit = {
        val currentUrl = browserState.currentUrl
        val targetUrl = when {
            currentUrl.isBlank() || PortalSection.isErrorPageUrl(currentUrl) ->
                PortalUrlPolicy.validatePortalUrl(portalCommand.url) ?: PortalSection.PORTAL_HOME_URL
            else ->
                PortalUrlPolicy.validatePortalUrl(currentUrl) ?: PortalSection.PORTAL_HOME_URL
        }
        reloadNonce = System.currentTimeMillis()
        portalWebView.stopLoading()
        portalWebView.clearCache(true)
        viewModel.resetSessionAndCaptchaToken(strings.sessionTokenResetToast) {
            portalWebView.post {
                CookieManager.getInstance().setAcceptCookie(true)
                CookieManager.getInstance().setAcceptThirdPartyCookies(portalWebView, false)
                portalWebView.loadUrl(targetUrl)
            }
        }
    }

    val shareAppViaSystemSheet: () -> Unit = {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, strings.headerTitle)
            putExtra(Intent.EXTRA_TEXT, strings.shareAppMessage)
        }
        val chooser = Intent.createChooser(shareIntent, strings.shareAppChooserTitle)
        runCatching {
            context.startActivity(chooser)
        }.onFailure {
            scope.launch {
                snackbarHostState.showSnackbar(strings.shareUnavailableToast)
            }
        }
    }

    // Centralized drawer & header action handler
    val handleDrawerAction: (DrawerAction) -> Unit = { action ->
        val targetSection = drawerActionToPortalSection(action)
        if (targetSection != null) {
            navigateToRoute(ROUTE_PORTAL)
            viewModel.launchPortalSection(targetSection)
        } else {
            when (action) {
                DrawerAction.REFRESH_SESSION -> {
                    navigateToRoute(ROUTE_PORTAL)
                    resetTokensEverywhere()
                }
                DrawerAction.DESKTOP_FIT -> {
                    val next = !desktopViewport
                    viewModel.setDesktopViewport(next)
                    scope.launch {
                        snackbarHostState.showSnackbar(
                            if (next) strings.desktopFitEnabledToast else strings.desktopFitDisabledToast
                        )
                    }
                }
                DrawerAction.PRINT -> {
                    if (browserState.hasLoadError || activePortalWebView.url.isNullOrBlank()) {
                        scope.launch {
                            snackbarHostState.showSnackbar(strings.portalPageNotReadyToast)
                        }
                    } else {
                        navigateToRoute(ROUTE_PORTAL)
                        PortalPdfEngine.printLiveWebView(
                            context = context,
                            webView = activePortalWebView,
                            jobName = browserState.pageTitle.ifBlank { strings.headerTitle }
                        )
                    }
                }
                DrawerAction.PDF -> {
                    if (browserState.hasLoadError || activePortalWebView.url.isNullOrBlank()) {
                        scope.launch {
                            snackbarHostState.showSnackbar(strings.portalPageNotReadyToast)
                        }
                    } else {
                        navigateToRoute(ROUTE_PORTAL)
                        showSavePdfDialog = true
                    }
                }
                DrawerAction.ABOUT -> showAboutDialog = true
                DrawerAction.RATE -> showRateUnavailableDialog = true
                DrawerAction.SHARE -> shareAppViaSystemSheet()
                DrawerAction.PRIVACY -> showPrivacyDialog = true
                DrawerAction.SETTINGS -> navigateToRoute(ROUTE_GUIDE)
                DrawerAction.PORTAL_HOME,
                DrawerAction.NAKAL,
                DrawerAction.INTKAL,
                DrawerAction.NAKSHA -> Unit
            }
        }
    }

    val destinations = remember(strings) {
        listOf(
            AppBottomDestination(
                route = ROUTE_HOME,
                label = strings.navHomeTab,
                selectedIcon = Icons.Filled.Home,
                unselectedIcon = Icons.Outlined.Home,
                tag = "nav_home"
            ),
            AppBottomDestination(
                route = ROUTE_LOOKUP,
                label = strings.navLookup,
                selectedIcon = Icons.Filled.Bolt,
                unselectedIcon = Icons.Outlined.Bolt,
                tag = "nav_lookup"
            ),
            AppBottomDestination(
                route = ROUTE_PORTAL,
                label = strings.navPortal,
                selectedIcon = Icons.Filled.Public,
                unselectedIcon = Icons.Outlined.Public,
                tag = "nav_portal"
            ),
            AppBottomDestination(
                route = ROUTE_GUIDE,
                label = strings.navSettings,
                selectedIcon = Icons.Filled.Settings,
                unselectedIcon = Icons.Outlined.Settings,
                tag = "nav_guide"
            )
        )
    }

    // Back button priority (drawer BackHandler inside JamabandiSwipeDrawerOverlay runs first):
    // Portal with history -> portalWebView.goBack(); secondary screens -> return to AI-first Home
    BackHandler(
        enabled = !isDrawerOpen &&
            !showSavePdfDialog &&
            !showAboutDialog &&
            !showRateUnavailableDialog &&
            !showPrivacyDialog &&
            !showNotificationsDialog &&
            activePdfRecord == null &&
            currentRoute != ROUTE_HOME
    ) {
        if (currentRoute == ROUTE_PORTAL && browserState.hasPopupOpen) {
            popupCloseNonce = System.currentTimeMillis()
        } else if (currentRoute == ROUTE_PORTAL && portalWebView.canGoBack()) {
            portalWebView.goBack()
        } else {
            navigateToRoute(ROUTE_HOME)
        }
    }

    val canHeaderNavigateBack = currentRoute != ROUTE_HOME || browserState.canGoBack || browserState.hasPopupOpen

    val isDarkTheme = MaterialTheme.colorScheme.background.luminance() < 0.4f

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            containerColor = if (isDarkTheme) SoftBlueTokens.DarkSkyTop else SoftBlueTokens.SkyTop,
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier.windowInsetsPadding(
                        WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)
                    )
                )
            },
            topBar = {
                val unreadNotificationsCount = appNotifications.count { !it.isRead }
                JamabandiAppHeader(
                    title = strings.headerTitle,
                    subtitle = strings.headerSubtitle,
                    canNavigateBack = canHeaderNavigateBack,
                    backContentDescription = strings.headerBackDesc,
                    homeContentDescription = strings.headerHomeDesc,
                    menuContentDescription = strings.headerMenuDesc,
                    notificationsContentDescription = strings.headerNotificationsDesc,
                    unreadNotificationsCount = unreadNotificationsCount,
                    onBackClick = {
                        if (currentRoute == ROUTE_PORTAL && browserState.hasPopupOpen) {
                            popupCloseNonce = System.currentTimeMillis()
                        } else if (currentRoute == ROUTE_PORTAL && portalWebView.canGoBack()) {
                            portalWebView.goBack()
                        } else {
                            navigateToRoute(ROUTE_HOME)
                        }
                    },
                    onHomeClick = { navigateToRoute(ROUTE_HOME) },
                    onMenuClick = { isDrawerOpen = true },
                    onNotificationsClick = {
                        appNotifications = appNotifications.map { it.copy(isRead = true) }
                        showNotificationsDialog = true
                    },
                    onShowEasterMessage = { msg ->
                        headerEasterToast = msg
                    }
                )
            },
            bottomBar = {
                if (!useNavigationRail) {
                    JamabandiBottomNav(
                        destinations = destinations,
                        currentRoute = currentRoute,
                        onSelectDestination = navigateToRoute
                    )
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavigationRail) {
                    JamabandiNavRail(
                        destinations = destinations,
                        currentRoute = currentRoute,
                        onSelectDestination = navigateToRoute
                    )
                }

                // Keep PortalScreen & single WebView mounted across destination switches so active
                // Haryana Jamabandi forms, CAPTCHA, cookies, and scroll state remain 100% intact.
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    PortalScreen(
                        webView = portalWebView,
                        strings = strings,
                        portalCommand = portalCommand,
                        reloadNonce = reloadNonce,
                        desktopViewport = desktopViewport,
                        isPortalVisible = currentRoute == ROUTE_PORTAL,
                        lastLoadedRequestId = lastLoadedRequestId,
                        popupCloseNonce = popupCloseNonce,
                        onMarkRequestHandled = { lastLoadedRequestId = it },
                        onBrowserStateChanged = { browserState = it },
                        onActiveWebViewChanged = { activePortalWebView = it },
                        onPortalDownload = { url, userAgent, contentDisposition, mimeType, section ->
                            viewModel.handlePortalFileDownload(
                                context = context,
                                url = url,
                                userAgent = userAgent,
                                contentDisposition = contentDisposition,
                                mimeType = mimeType,
                                section = section,
                                toastPrefix = strings.downloadedFromPortalToast,
                                errorToast = strings.saveErrorToast,
                                publicSavedMessageFormat = strings.downloadedToDownloadsFormat,
                                vaultOnlyMessageFormat = strings.savedToVaultOnlyFormat,
                                chooseFolderHintSuffix = strings.saveFolderFallbackHintSuffix
                            )
                        },
                        onOpenExternal = { url ->
                            if (PortalUrlPolicy.isSafeExternalUrl(url)) {
                                val parsed = runCatching { Uri.parse(url) }.getOrNull()
                                if (parsed != null) {
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, parsed))
                                    }
                                }
                            } else {
                                scope.launch {
                                    snackbarHostState.showSnackbar("Blocked unsafe external destination.")
                                }
                            }
                        },
                        isCapturingPdf = isCapturingPdf,
                        onDownloadNakalPdf = { targetWebView, title, sourceUrl ->
                            val inferredType = if (sourceUrl.contains("nakal", ignoreCase = true) ||
                                title.contains("nakal", ignoreCase = true)
                            ) {
                                RecordType.NAKAL
                            } else {
                                portalCommand.section.recordType
                            }
                            viewModel.captureCurrentPageToPdf(
                                context = context,
                                webView = targetWebView,
                                title = title.ifBlank { "Jamabandi Nakal" }.take(60),
                                recordType = inferredType,
                                district = "",
                                tehsil = "",
                                village = "",
                                khewat = "",
                                khasra = "",
                                owner = "",
                                sourceUrl = sourceUrl,
                                successMessage = strings.savedSnapshotToast,
                                errorMessage = strings.saveErrorToast,
                                publicSavedMessageFormat = strings.savedToDownloadsFormat,
                                vaultOnlyMessageFormat = strings.savedToVaultOnlyFormat,
                                chooseFolderHintSuffix = strings.saveFolderFallbackHintSuffix
                            )
                        }
                    )

                    SafeAnimatedVisibility(
                        visible = currentRoute == ROUTE_HOME,
                        enter = fadeIn(tween(220)) + slideInVertically(tween(240)) { it / 18 },
                        exit = fadeOut(tween(150))
                    ) {
                        val isHindi = language.code == "hi"
                        val aiKeyConfigured = geminiKeyStore.hasKey()
                        val aiStatusLabel = when {
                            aiConnectionMode == AiConnectionMode.DIRECT_GEMINI && aiKeyConfigured ->
                                if (isHindi) "ऑनलाइन" else "Online"
                            aiConnectionMode == AiConnectionMode.COMPANION_SERVER && aiBackendUrl.isNotBlank() ->
                                if (isHindi) "सर्वर मोड" else "Server"
                            else -> if (isHindi) "सेटअप करें" else "Setup AI"
                        }
                        val launchAi: (String, String, AiPersona?) -> Unit = { tab, prompt, persona ->
                            aiLaunchSubTab = tab
                            aiLaunchDraft = prompt
                            aiLaunchPersona = persona
                            aiLaunchNonce = System.currentTimeMillis()
                            navigateToRoute(ROUTE_AI)
                        }
                        AiFirstHomeScreen(
                            isHindi = isHindi,
                            aiStatusLabel = aiStatusLabel,
                            aiStatusReady = (aiConnectionMode == AiConnectionMode.DIRECT_GEMINI && aiKeyConfigured) ||
                                (aiConnectionMode == AiConnectionMode.COMPANION_SERVER && aiBackendUrl.isNotBlank()),
                            recentRecords = allRecords,
                            onOpenAiChat = { prefill -> launchAi("chat", prefill.orEmpty(), null) },
                            onOpenAiNakal = { launchAi("nakal", "", null) },
                            onOpenAiTools = { launchAi("tools", "", null) },
                            onOpenAiSimpleCitizen = { launchAi("chat", "", AiPersona.SIMPLE_CITIZEN) },
                            onOpenSmartFetch = { section ->
                                navigateToRoute(ROUTE_LOOKUP)
                                viewModel.openNativeLookup(section)
                            },
                            onOpenWebPortal = { navigateToRoute(ROUTE_PORTAL) },
                            onOpenRecord = { rec -> activePdfRecord = rec },
                            onOpenAttachmentInAi = { launchAi("chat", "", null) }
                        )
                    }

                    SafeAnimatedVisibility(
                        visible = currentRoute == ROUTE_LOOKUP,
                        enter = fadeIn(tween(220)) + slideInVertically(tween(240)) { it / 18 },
                        exit = fadeOut(tween(150))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(MaterialTheme.colorScheme.background)
                        ) {
                            NativeLookupScreen(
                                strings = strings,
                                uiState = nativeLookupState,
                                captchaTokenState = captchaTokenState,
                                syncTokenRemainingSeconds = syncTokenRemainingSeconds,
                                presets = plotPresets,
                                isExportingPdf = isCapturingPdf,
                                onEnsureLoaded = viewModel::ensureNativeLookupLoaded,
                                onSelectModule = { section ->
                                    viewModel.openNativeLookup(section)
                                },
                                onReloadPage = {
                                    viewModel.openNativeLookup(
                                        section = nativeLookupState.section,
                                        explicitUrl = nativeLookupState.targetUrl,
                                        forceFresh = true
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
                                        errorMessage = strings.saveErrorToast,
                                        publicSavedMessageFormat = strings.savedToDownloadsFormat,
                                        vaultOnlyMessageFormat = strings.savedToVaultOnlyFormat,
                                        chooseFolderHintSuffix = strings.saveFolderFallbackHintSuffix
                                    )
                                },
                                onOpenInWebView = { url, section ->
                                    val safeUrl = PortalUrlPolicy.validatePortalUrl(url)
                                    if (safeUrl != null) {
                                        AspNetPortalClient.syncCookiesToWebView(safeUrl)
                                        navigateToRoute(ROUTE_PORTAL)
                                        viewModel.launchPortalSection(section, explicitUrl = safeUrl)
                                    } else {
                                        scope.launch {
                                            snackbarHostState.showSnackbar("Blocked unsafe portal link.")
                                        }
                                    }
                                },
                                onOpenActionLink = { link ->
                                    viewModel.submitNativeActionLink(link) { url, section ->
                                        val safeUrl = PortalUrlPolicy.validatePortalUrl(url)
                                        if (safeUrl != null) {
                                            AspNetPortalClient.syncCookiesToWebView(safeUrl)
                                            navigateToRoute(ROUTE_PORTAL)
                                            viewModel.launchPortalSection(section, explicitUrl = safeUrl)
                                        } else {
                                            scope.launch {
                                                snackbarHostState.showSnackbar("Blocked unsafe portal link.")
                                            }
                                        }
                                    }
                                },
                                onSelectFetchMode = viewModel::selectFetchMode,
                                onRunDiagnostics = viewModel::runDiagnostics,
                                onImportDocument = viewModel::importLocalDocument,
                                onClearImportedDocument = viewModel::clearImportedDocument,
                                onShowMessage = { msg ->
                                    scope.launch {
                                        snackbarHostState.showSnackbar(msg)
                                    }
                                }
                            )
                        }
                    }

                    SafeAnimatedVisibility(
                        visible = currentRoute == ROUTE_AI,
                        enter = fadeIn(tween(220)) + slideInVertically(tween(240)) { it / 18 },
                        exit = fadeOut(tween(150))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    if (isDarkTheme) SoftBlueTokens.DarkSkyTop else SoftBlueTokens.SkyTop
                                )
                        ) {
                            AiAssistantScreen(
                                aiRepository = aiRepository,
                                geminiKeyStore = geminiKeyStore,
                                connectionMode = aiConnectionMode,
                                backendUrl = aiBackendUrl,
                                selectedModelId = aiModelId,
                                onSelectConnectionMode = { mode ->
                                    viewModel.setAiConnectionMode(mode.id)
                                },
                                onSaveBackendUrl = { url ->
                                    viewModel.setAiBackendUrl(url)
                                },
                                onSelectModel = { model ->
                                    viewModel.setAiModelId(model.id)
                                },
                                languageCode = language.code,
                                currentPageRevision = nativeLookupState.lastLiveSuccessAtMillis ?: 0L,
                                onOpenSmartFetchNakal = {
                                    navigateToRoute(ROUTE_LOOKUP)
                                    viewModel.openNativeLookup(PortalSection.NAKAL)
                                },
                                onOpenWebPortal = {
                                    navigateToRoute(ROUTE_PORTAL)
                                },
                                onShowMessage = { msg ->
                                    scope.launch {
                                        snackbarHostState.showSnackbar(msg)
                                    }
                                },
                                onExecuteLocalTool = { toolName, args, callId ->
                                    when (toolName) {
                                        "navigate_to_screen" -> {
                                            when (args.optString("screen")) {
                                                "portal" -> navigateToRoute(ROUTE_PORTAL)
                                                "lookup" -> navigateToRoute(ROUTE_LOOKUP)
                                                "settings" -> navigateToRoute(ROUTE_GUIDE)
                                                else -> navigateToRoute(ROUTE_AI)
                                            }
                                            ToolExecutionResult(callId, true, toolName, "Navigated to ${args.optString("screen")}.")
                                        }
                                        "request_captcha_from_user",
                                        "fetch_jamabandi_nakal",
                                        "submit_portal_lookup" -> {
                                            navigateToRoute(ROUTE_LOOKUP)
                                            viewModel.openNativeLookup(PortalSection.NAKAL)
                                            ToolExecutionResult(callId, true, toolName, "Opened Smart Fetch for manual user confirmation and CAPTCHA.", requiresUserAction = true)
                                        }
                                        else -> ToolExecutionResult(callId, false, toolName, "This tool requires running inside the companion web app or approved local bridge.", errorCode = "UNSUPPORTED_LOCAL")
                                    }
                                },
                                initialSubTabKey = aiLaunchSubTab,
                                initialDraft = aiLaunchDraft,
                                initialPersona = aiLaunchPersona,
                                launchNonce = aiLaunchNonce
                            )
                        }
                    }

                    SafeAnimatedVisibility(
                        visible = currentRoute == ROUTE_GUIDE,
                        enter = fadeIn(tween(220)) + slideInVertically(tween(240)) { it / 18 },
                        exit = fadeOut(tween(150))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(MaterialTheme.colorScheme.background)
                        ) {
                            GuideScreen(
                                strings = strings,
                                language = language,
                                themeMode = themeMode,
                                desktopViewport = desktopViewport,
                                syncTokenRefreshSeconds = syncTokenRefreshSeconds,
                                captchaTokenState = captchaTokenState,
                                onSelectLanguage = viewModel::setLanguage,
                                onSelectThemeMode = viewModel::setThemeMode,
                                onToggleDesktopViewport = viewModel::setDesktopViewport,
                                onUpdateSyncTokenTimer = viewModel::setSyncTokenRefreshSeconds,
                                saveFolderPath = saveFolderPath,
                                onChooseSaveFolder = launchSaveFolderPicker,
                                onResetSaveFolder = {
                                    viewModel.clearCustomSaveFolder(strings.saveFolderResetToast)
                                },
                                onResetSessionToken = resetTokensEverywhere,
                                onResetDefaults = {
                                    viewModel.resetSettingsToDefaults(strings.settingsResetDefaultsToast)
                                },
                                geminiKeyStore = geminiKeyStore,
                                aiRepository = aiRepository,
                                aiConnectionMode = aiConnectionMode,
                                aiBackendUrl = aiBackendUrl,
                                onSelectAiConnectionMode = { mode ->
                                    viewModel.setAiConnectionMode(mode.id)
                                },
                                onSaveAiBackendUrl = { url ->
                                    viewModel.setAiBackendUrl(url)
                                }
                            )
                        }
                    }
                }
            }
        }

        FloatingPillToast(
            message = headerEasterToast,
            isDark = isDarkTheme,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))
                .padding(top = 72.dp)
        )

        // Swipeable Left Navigation Drawer Overlay
        JamabandiSwipeDrawerOverlay(
            isOpen = isDrawerOpen,
            onOpenChange = { isDrawerOpen = it },
            strings = strings,
            currentRoute = currentRoute,
            currentSection = portalCommand.section,
            desktopViewport = desktopViewport,
            isCapturingPdf = isCapturingPdf,
            onAction = handleDrawerAction
        )

        if (showSavePdfDialog) {
            SavePortalPdfDialog(
                strings = strings,
                defaultTitle = browserState.pageTitle.take(40),
                defaultType = portalCommand.section.recordType,
                onDismiss = { showSavePdfDialog = false },
                onSave = { title, type, district, tehsil, village, khewat, khasra, owner ->
                    showSavePdfDialog = false
                    viewModel.captureCurrentPageToPdf(
                        context = context,
                        webView = activePortalWebView,
                        title = title,
                        recordType = type,
                        district = district,
                        tehsil = tehsil,
                        village = village,
                        khewat = khewat,
                        khasra = khasra,
                        owner = owner,
                        sourceUrl = browserState.currentUrl,
                        successMessage = strings.savedSnapshotToast,
                        errorMessage = strings.saveErrorToast,
                        publicSavedMessageFormat = strings.savedToDownloadsFormat,
                        vaultOnlyMessageFormat = strings.savedToVaultOnlyFormat,
                        chooseFolderHintSuffix = strings.saveFolderFallbackHintSuffix
                    )
                }
            )
        }

        if (showAboutDialog) {
            AboutAppDialog(
                strings = strings,
                onDismiss = { showAboutDialog = false }
            )
        }

        if (showRateUnavailableDialog) {
            RateAppUnavailableDialog(
                strings = strings,
                onDismiss = { showRateUnavailableDialog = false }
            )
        }

        if (showPrivacyDialog) {
            PrivacyPolicyDialog(
                strings = strings,
                onDismiss = { showPrivacyDialog = false }
            )
        }

        if (showNotificationsDialog) {
            NotificationsDialog(
                strings = strings,
                notifications = appNotifications,
                onClearAll = { appNotifications = emptyList() },
                onDismiss = { showNotificationsDialog = false }
            )
        }

        if (showTokenRefreshPrompt) {
            AlertDialog(
                onDismissRequest = viewModel::snoozeTokenRefreshPrompt,
                title = { Text(strings.syncTokenPopupTitle) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(strings.syncTokenPopupBody)
                        Text(
                            text = if (captchaTokenState.hasActiveSessionCookie) {
                                "Portal session cookie active"
                            } else {
                                "No active session cookie"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            if (currentRoute == ROUTE_LOOKUP) {
                                viewModel.refreshNativeCaptcha(strings.captchaTokenRefreshedToast)
                                viewModel.snoozeTokenRefreshPrompt()
                            } else {
                                if (currentRoute == ROUTE_PORTAL) {
                                    refreshWebViewCaptcha(portalWebView)
                                }
                                viewModel.notifyCaptchaTokenRefreshed(
                                    toastMessage = strings.captchaTokenRefreshedToast
                                )
                                viewModel.snoozeTokenRefreshPrompt()
                            }
                        }
                    ) {
                        Text(strings.syncTokenPopupRefreshNow)
                    }
                },
                dismissButton = {
                    TextButton(onClick = viewModel::snoozeTokenRefreshPrompt) {
                        Text(strings.syncTokenPopupSnooze)
                    }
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


@Composable
private fun SafeAnimatedVisibility(
    visible: Boolean,
    enter: EnterTransition,
    exit: ExitTransition = ExitTransition.None,
    content: @Composable () -> Unit
) {
    AnimatedVisibility(
        visible = visible,
        enter = enter,
        exit = exit
    ) {
        content()
    }
}
