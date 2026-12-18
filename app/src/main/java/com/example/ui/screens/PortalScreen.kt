package com.example.ui.screens

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.local.PlotPresetEntity
import com.example.data.local.RecordType
import com.example.data.portal.AspNetPortalClient
import com.example.data.portal.CaptchaTokenState
import com.example.data.portal.PortalPdfEngine
import com.example.data.portal.PortalSection
import com.example.i18n.AppLanguage
import com.example.i18n.AppStrings
import com.example.ui.PortalLoadCommand

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun PortalScreen(
    webView: WebView,
    strings: AppStrings,
    language: AppLanguage,
    portalCommand: PortalLoadCommand,
    captchaTokenState: CaptchaTokenState,
    syncTokenRefreshSeconds: Int,
    syncTokenRemainingSeconds: Int?,
    desktopViewport: Boolean,
    presets: List<PlotPresetEntity>,
    isCapturingPdf: Boolean,
    lastLoadedRequestId: Long,
    onMarkRequestHandled: (Long) -> Unit,
    onToggleDesktopViewport: (Boolean) -> Unit,
    onSelectSection: (PortalSection) -> Unit,
    onCaptchaTokenRefreshed: (String) -> Unit,
    onResetSessionToken: () -> Unit,
    onCapturePdf: (
        webView: WebView,
        title: String,
        recordType: RecordType,
        district: String,
        tehsil: String,
        village: String,
        khewat: String,
        khasra: String,
        owner: String,
        sourceUrl: String
    ) -> Unit,
    onPortalDownload: (
        url: String,
        userAgent: String,
        contentDisposition: String?,
        mimeType: String?,
        section: PortalSection
    ) -> Unit,
    onOpenExternal: (String) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    var currentUrl by remember { mutableStateOf(webView.url ?: portalCommand.url) }
    var pageTitle by remember { mutableStateOf(webView.title?.takeIf { it.isNotBlank() } ?: "Jamabandi Haryana") }
    var loadProgress by remember { mutableIntStateOf(if (webView.url != null) webView.progress else 0) }
    var isLoading by remember { mutableStateOf(webView.url == null || webView.progress < 100) }
    var hasLoadError by remember { mutableStateOf(false) }
    var canGoBack by remember { mutableStateOf(webView.canGoBack()) }
    var canGoForward by remember { mutableStateOf(webView.canGoForward()) }
    var showQuickTools by rememberSaveable { mutableStateOf(true) }
    var showSaveDialog by remember { mutableStateOf(false) }

    var viewAttached by remember { mutableStateOf(false) }

    LaunchedEffect(desktopViewport) {
        val changed = webView.settings.useWideViewPort != desktopViewport
        webView.settings.apply {
            useWideViewPort = desktopViewport
            loadWithOverviewMode = desktopViewport
            javaScriptCanOpenWindowsAutomatically = true
            userAgentString = if (desktopViewport) {
                "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"
            } else {
                WebSettings.getDefaultUserAgent(context)
            }
        }
        if (changed && webView.url != null) {
            webView.reload()
        }
    }

    LaunchedEffect(viewAttached, portalCommand.requestId) {
        if (!viewAttached) return@LaunchedEffect
        if (portalCommand.requestId != lastLoadedRequestId || webView.url == null) {
            onMarkRequestHandled(portalCommand.requestId)
            hasLoadError = false
            webView.post {
                webView.loadUrl(portalCommand.url)
            }
        }
    }

    DisposableEffect(webView, portalCommand.section) {
        webView.onResume()
        webView.resumeTimers()
        webView.setBackgroundColor(AndroidColor.WHITE)

        CookieManager.getInstance().apply {
            setAcceptCookie(true)
            setAcceptThirdPartyCookies(webView, true)
        }
        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                val uri = request.url
                val host = uri.host?.lowercase().orEmpty()
                val scheme = uri.scheme?.lowercase().orEmpty()
                if (scheme == "about" || scheme == "data" || scheme == "blob") {
                    return false
                }
                if (scheme == "http" || scheme == "https") {
                    if (host.endsWith("jamabandi.nic.in") ||
                        host.endsWith("nic.in") ||
                        host.endsWith("haryana.gov.in")
                    ) {
                        return false
                    }
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, uri))
                    }
                    return true
                }
                return true
            }

            override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
                hasLoadError = false
                isLoading = true
                if (!url.isNullOrBlank()) currentUrl = url
                canGoBack = view.canGoBack()
                canGoForward = view.canGoForward()
            }

            override fun onPageFinished(view: WebView, url: String?) {
                isLoading = false
                loadProgress = 100
                if (!url.isNullOrBlank()) currentUrl = url
                pageTitle = view.title?.takeIf { it.isNotBlank() } ?: "Jamabandi Haryana"
                canGoBack = view.canGoBack()
                canGoForward = view.canGoForward()
            }

            override fun onReceivedError(
                view: WebView,
                request: WebResourceRequest,
                error: WebResourceError
            ) {
                if (request.isForMainFrame) {
                    isLoading = false
                    hasLoadError = true
                }
            }
        }

        webView.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                loadProgress = newProgress
                isLoading = newProgress < 100
            }
        }

        webView.setDownloadListener { url, userAgent, contentDisposition, mimetype, _ ->
            onPortalDownload(url, userAgent, contentDisposition, mimetype, portalCommand.section)
        }

        onDispose {
            webView.onPause()
        }
    }

    BackHandler(enabled = canGoBack) {
        webView.goBack()
    }

    if (showSaveDialog) {
        SavePortalPdfDialog(
            strings = strings,
            defaultTitle = pageTitle.take(40),
            defaultType = portalCommand.section.recordType,
            onDismiss = { showSaveDialog = false },
            onSave = { title, type, district, tehsil, village, khewat, khasra, owner ->
                showSaveDialog = false
                onCapturePdf(
                    webView,
                    title,
                    type,
                    district,
                    tehsil,
                    village,
                    khewat,
                    khasra,
                    owner,
                    currentUrl
                )
            }
        )
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Unified Civic Browser Header
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { if (webView.canGoBack()) webView.goBack() },
                        enabled = canGoBack,
                        modifier = Modifier
                            .size(38.dp)
                            .testTag("portal_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = strings.portalBackDesc,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    IconButton(
                        onClick = { if (webView.canGoForward()) webView.goForward() },
                        enabled = canGoForward,
                        modifier = Modifier
                            .size(38.dp)
                            .testTag("portal_forward_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = strings.portalForwardDesc,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    IconButton(
                        onClick = {
                            hasLoadError = false
                            webView.reload()
                        },
                        modifier = Modifier
                            .size(38.dp)
                            .testTag("portal_refresh_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = strings.portalRefreshDesc,
                            modifier = Modifier.size(19.dp)
                        )
                    }

                    // Clean HTTPS Address Omnibox
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 6.dp),
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.background,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Lock,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = currentUrl,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    IconButton(
                        onClick = { onOpenExternal(currentUrl) },
                        modifier = Modifier
                            .size(38.dp)
                            .testTag("portal_open_external_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = strings.portalOpenExternal,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(19.dp)
                        )
                    }

                    IconButton(
                        onClick = { showQuickTools = !showQuickTools },
                        modifier = Modifier
                            .size(38.dp)
                            .testTag("portal_tools_toggle")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Tune,
                            contentDescription = strings.quickToolsToggle,
                            tint = if (showQuickTools) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }

                // Collapsible Civic Quick-Jump & Session Strip
                AnimatedVisibility(visible = showQuickTools) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f))
                            .padding(vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Unboxed Session Metadata Strip
                        val remainingSeconds = syncTokenRemainingSeconds
                        val timerText = if (syncTokenRefreshSeconds > 0 && remainingSeconds != null) {
                            val mins = remainingSeconds / 60
                            val secs = remainingSeconds % 60
                            "  •  ${strings.syncTokenTimerNextPrefix}: ${mins.toString().padStart(2, '0')}:${secs.toString().padStart(2, '0')}"
                        } else {
                            ""
                        }
                        Text(
                            text = "${strings.captchaTokenLabel}: ${captchaTokenState.token} (#${captchaTokenState.refreshCount})$timerText",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 14.dp)
                        )

                        // Portal Section Shortcuts
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilterChip(
                                selected = portalCommand.section == PortalSection.HOME,
                                onClick = { onSelectSection(PortalSection.HOME) },
                                label = { Text(strings.portalHomeShortcut) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Filled.Home,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            )
                            FilterChip(
                                selected = portalCommand.section == PortalSection.NAKAL,
                                onClick = { onSelectSection(PortalSection.NAKAL) },
                                label = { Text(strings.sectionChipNakal) }
                            )
                            FilterChip(
                                selected = portalCommand.section == PortalSection.MUTATION,
                                onClick = { onSelectSection(PortalSection.MUTATION) },
                                label = { Text(strings.sectionChipMutation) }
                            )
                            FilterChip(
                                selected = portalCommand.section == PortalSection.MAP,
                                onClick = { onSelectSection(PortalSection.MAP) },
                                label = { Text(strings.sectionChipMap) }
                            )
                            FilterChip(
                                selected = portalCommand.section == PortalSection.DEED,
                                onClick = { onSelectSection(PortalSection.DEED) },
                                label = { Text(strings.sectionChipDeed) }
                            )
                            FilterChip(
                                selected = portalCommand.section == PortalSection.COLLECTOR_RATES,
                                onClick = { onSelectSection(PortalSection.COLLECTOR_RATES) },
                                label = { Text(strings.serviceCollectorRatesTitle) }
                            )
                            FilterChip(
                                selected = portalCommand.section == PortalSection.COURT_CASES,
                                onClick = { onSelectSection(PortalSection.COURT_CASES) },
                                label = { Text(strings.serviceCourtCasesTitle) }
                            )
                        }

                        // Action Controls Row
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AssistChip(
                                onClick = {
                                    val token = AspNetPortalClient.nextCaptchaToken()
                                    refreshWebViewCaptcha(webView, token)
                                    onCaptchaTokenRefreshed(token)
                                },
                                label = { Text(strings.portalRefreshCaptchaChip) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Filled.Refresh,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                modifier = Modifier.testTag("portal_refresh_captcha_chip")
                            )
                            AssistChip(
                                onClick = onResetSessionToken,
                                label = { Text(strings.resetSessionTokenAction) },
                                modifier = Modifier.testTag("portal_reset_token_chip")
                            )
                            FilterChip(
                                selected = desktopViewport,
                                onClick = { onToggleDesktopViewport(!desktopViewport) },
                                label = {
                                    Text(if (desktopViewport) strings.desktopViewOn else strings.desktopViewOff)
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Filled.DesktopWindows,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            )
                            AssistChip(
                                onClick = {
                                    PortalPdfEngine.printLiveWebView(
                                        context = context,
                                        webView = webView,
                                        jobName = pageTitle
                                    )
                                },
                                label = { Text(strings.printAction) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Filled.Print,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            )
                            AssistChip(
                                onClick = { showSaveDialog = true },
                                enabled = !hasLoadError && !isCapturingPdf,
                                label = { Text(strings.savePdfAction) },
                                leadingIcon = {
                                    if (isCapturingPdf) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(14.dp),
                                            strokeWidth = 2.dp
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Filled.PictureAsPdf,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                },
                                modifier = Modifier.testTag("portal_save_pdf_button")
                            )
                        }

                        if (presets.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(horizontal = 12.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = strings.copyToPasteHint,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                presets.forEach { preset ->
                                    val token = preset.primaryCopyToken()
                                    AssistChip(
                                        onClick = {
                                            clipboard.setText(AnnotatedString(token))
                                            onShowMessage("${strings.copiedToastPrefix} $token")
                                        },
                                        label = { Text("${preset.label}: $token") },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Filled.ContentCopy,
                                                contentDescription = null,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                if (isLoading && !hasLoadError) {
                    LinearProgressIndicator(
                        progress = { (loadProgress / 100f).coerceIn(0.05f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.5.dp),
                        color = MaterialTheme.colorScheme.primary
                    )
                } else {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                }
            }
        }

        // Live WebView Content or Clean Offline Fallback
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clipToBounds()
        ) {
            AndroidView(
                factory = {
                    (webView.parent as? ViewGroup)?.removeView(webView)
                    webView.layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    viewAttached = true
                    webView
                },
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("portal_webview")
            )

            if (hasLoadError) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CloudOff,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(56.dp)
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = strings.portalOfflineTitle,
                            style = MaterialTheme.typography.headlineSmall
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = strings.portalOfflineBody,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Button(
                                onClick = {
                                    hasLoadError = false
                                    webView.loadUrl(currentUrl)
                                },
                                modifier = Modifier.testTag("portal_retry_button")
                            ) {
                                Text(strings.retryConnection)
                            }
                            OutlinedButton(
                                onClick = { onOpenExternal(currentUrl) },
                                modifier = Modifier.testTag("portal_open_external_fallback")
                            ) {
                                Text(strings.portalOpenExternal)
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun refreshWebViewCaptcha(webView: WebView, token: String) {
    val safeToken = token.replace("'", "")
    val script = """
        (function() {
            var refreshBtn = document.querySelector("input[id*='refresh' i], input[name*='refresh' i], img[id*='refresh' i], img[alt*='refresh' i], a[id*='refresh' i], button[id*='refresh' i], a[onclick*='captcha' i], img[onclick*='captcha' i]");
            if (refreshBtn) {
                try { refreshBtn.click(); } catch (e) {}
            }
            var imgs = document.querySelectorAll("img");
            for (var i = 0; i < imgs.length; i++) {
                var img = imgs[i];
                var meta = ((img.id || '') + ' ' + (img.src || '') + ' ' + (img.alt || '') + ' ' + (img.className || '')).toLowerCase();
                if (meta.indexOf('captcha') !== -1 || meta.indexOf('cimage') !== -1 || meta.indexOf('verify') !== -1 || meta.indexOf('secimg') !== -1 || meta.indexOf('capimg') !== -1 || meta.indexOf('.ashx') !== -1) {
                    if (img.src && img.src.indexOf('http') === 0) {
                        try {
                            var u = new URL(img.src);
                            u.searchParams.delete('_tok');
                            u.searchParams.delete('_t');
                            u.searchParams.set('_tok', '$safeToken');
                            u.searchParams.set('_t', String(Date.now()));
                            img.src = u.toString();
                        } catch (err) {
                            var sep = img.src.indexOf('?') !== -1 ? '&' : '?';
                            img.src = img.src + sep + '_tok=$safeToken&_t=' + Date.now();
                        }
                    }
                }
            }
            var inputs = document.querySelectorAll("input[type='text'], input:not([type])");
            for (var j = 0; j < inputs.length; j++) {
                var inp = inputs[j];
                var imeta = ((inp.id || '') + ' ' + (inp.name || '') + ' ' + (inp.placeholder || '')).toLowerCase();
                if (imeta.indexOf('captcha') !== -1) {
                    inp.value = '';
                }
            }
        })();
    """.trimIndent()
    webView.post {
        webView.evaluateJavascript(script, null)
    }
}

@Composable
private fun SavePortalPdfDialog(
    strings: AppStrings,
    defaultTitle: String,
    defaultType: RecordType,
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        type: RecordType,
        district: String,
        tehsil: String,
        village: String,
        khewat: String,
        khasra: String,
        owner: String
    ) -> Unit
) {
    var title by remember { mutableStateOf(defaultTitle) }
    var selectedType by remember { mutableStateOf(defaultType) }
    var district by remember { mutableStateOf("") }
    var tehsil by remember { mutableStateOf("") }
    var village by remember { mutableStateOf("") }
    var khewat by remember { mutableStateOf("") }
    var khasra by remember { mutableStateOf("") }
    var owner by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = strings.captureDialogTitle,
                style = MaterialTheme.typography.headlineSmall
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = strings.captureDialogSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(strings.recordTitleLabel) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("capture_title_input")
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        RecordType.NAKAL to strings.filterNakal,
                        RecordType.MUTATION to strings.filterMutation,
                        RecordType.MAP to strings.filterMap,
                        RecordType.DEED to strings.filterDeed
                    ).forEach { (type, label) ->
                        FilterChip(
                            selected = selectedType == type,
                            onClick = { selectedType = type },
                            label = { Text(label) }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = district,
                        onValueChange = { district = it },
                        label = { Text(strings.districtLabel) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = tehsil,
                        onValueChange = { tehsil = it },
                        label = { Text(strings.tehsilLabel) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = village,
                    onValueChange = { village = it },
                    label = { Text(strings.villageLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = khewat,
                        onValueChange = { khewat = it },
                        label = { Text(strings.khewatLabel) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = khasra,
                        onValueChange = { khasra = it },
                        label = { Text(strings.khasraLabel) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = owner,
                    onValueChange = { owner = it },
                    label = { Text(strings.ownerNameLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(title, selectedType, district, tehsil, village, khewat, khasra, owner)
                },
                modifier = Modifier.testTag("confirm_save_pdf_button")
            ) {
                Text(strings.saveRecordConfirm)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancelLabel)
            }
        }
    )
}
