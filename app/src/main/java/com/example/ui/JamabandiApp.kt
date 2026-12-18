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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import com.example.i18n.stringsFor
import com.example.ui.screens.GuideScreen
import com.example.ui.screens.PdfReaderScreen
import com.example.ui.screens.PortalScreen
import kotlinx.coroutines.launch

const val ROUTE_PORTAL = "portal"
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
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val desktopViewport by viewModel.desktopViewport.collectAsStateWithLifecycle()
    val presets by viewModel.plotPresets.collectAsStateWithLifecycle()
    val portalCommand by viewModel.portalCommand.collectAsStateWithLifecycle()
    val isCapturingPdf by viewModel.isCapturingPdf.collectAsStateWithLifecycle()
    val captchaTokenState by viewModel.captchaTokenState.collectAsStateWithLifecycle()
    val syncTokenRefreshSeconds by viewModel.syncTokenRefreshSeconds.collectAsStateWithLifecycle()
    val syncTokenRemainingSeconds by viewModel.syncTokenRemainingSeconds.collectAsStateWithLifecycle()
    val showTokenRefreshPrompt by viewModel.showTokenRefreshPrompt.collectAsStateWithLifecycle()

    val strings = remember(language) { stringsFor(language) }
    var activePdfRecord by remember { mutableStateOf<SavedRecordEntity?>(null) }
    var lastLoadedRequestId by remember { mutableLongStateOf(0L) }

    val portalWebView = remember {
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

    DisposableEffect(portalWebView) {
        onDispose {
            portalWebView.destroy()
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
                    snackbarHostState.showSnackbar(
                        message = event.message,
                        duration = SnackbarDuration.Short
                    )
                }
                is UiEvent.OpenSavedRecord -> {
                    activePdfRecord = event.record
                }
            }
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: ROUTE_PORTAL

    LaunchedEffect(currentRoute) {
        viewModel.setFetcherScreenActive(currentRoute == ROUTE_PORTAL)
    }

    val resetTokensEverywhere: () -> Unit = {
        portalWebView.clearCache(false)
        viewModel.resetSessionAndCaptchaToken(strings.sessionTokenResetToast)
        if (currentRoute == ROUTE_PORTAL) {
            portalWebView.reload()
        }
    }

    val destinations = remember(strings) {
        listOf(
            NavDestination(
                route = ROUTE_PORTAL,
                label = strings.navPortal,
                selectedIcon = Icons.Filled.Public,
                unselectedIcon = Icons.Outlined.Public,
                tag = "nav_portal"
            ),
            NavDestination(
                route = ROUTE_GUIDE,
                label = strings.navSettings,
                selectedIcon = Icons.Filled.Settings,
                unselectedIcon = Icons.Outlined.Settings,
                tag = "nav_guide"
            )
        )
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
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 0.dp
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
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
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
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag(dest.tag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    NavHost(
                        navController = navController,
                        startDestination = ROUTE_PORTAL,
                        enterTransition = { EnterTransition.None },
                        exitTransition = { ExitTransition.None },
                        popEnterTransition = { EnterTransition.None },
                        popExitTransition = { ExitTransition.None }
                    ) {
                        composable(ROUTE_PORTAL) {
                            PortalScreen(
                                webView = portalWebView,
                                strings = strings,
                                language = language,
                                portalCommand = portalCommand,
                                captchaTokenState = captchaTokenState,
                                syncTokenRefreshSeconds = syncTokenRefreshSeconds,
                                syncTokenRemainingSeconds = syncTokenRemainingSeconds,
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
                                onOpenExternal = { url ->
                                    val parsed = runCatching { Uri.parse(url) }.getOrNull()
                                    val scheme = parsed?.scheme?.lowercase()
                                    if (parsed != null && (scheme == "https" || scheme == "http")) {
                                        runCatching {
                                            context.startActivity(Intent(Intent.ACTION_VIEW, parsed))
                                        }
                                    }
                                },
                                onShowMessage = { msg ->
                                    scope.launch {
                                        snackbarHostState.showSnackbar(msg)
                                    }
                                }
                            )
                        }

                        composable(ROUTE_GUIDE) {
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
                                onResetSessionToken = resetTokensEverywhere,
                                onResetDefaults = {
                                    viewModel.resetSettingsToDefaults(strings.settingsResetDefaultsToast)
                                }
                            )
                        }
                    }
                }
            }
        }

        if (showTokenRefreshPrompt) {
            AlertDialog(
                onDismissRequest = viewModel::snoozeTokenRefreshPrompt,
                title = { Text(strings.syncTokenPopupTitle) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(strings.syncTokenPopupBody)
                        Text(
                            text = "${strings.captchaTokenLabel}: ${captchaTokenState.token} (#${captchaTokenState.refreshCount})",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            resetTokensEverywhere()
                            viewModel.snoozeTokenRefreshPrompt()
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
