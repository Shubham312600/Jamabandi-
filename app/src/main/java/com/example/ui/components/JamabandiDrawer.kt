package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.data.portal.PortalSection
import com.example.i18n.AppStrings
import com.example.ui.ROUTE_GUIDE
import com.example.ui.ROUTE_PORTAL
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

enum class DrawerAction(
    val id: String,
    val isPrimaryPortalSection: Boolean
) {
    PORTAL_HOME("portal-home", true),
    NAKAL("nakal", true),
    INTKAL("intkal", true),
    NAKSHA("naksha", true),
    REFRESH_SESSION("refresh-session", true),
    DESKTOP_FIT("desktop-fit", true),
    PRINT("print", true),
    PDF("pdf", true),
    ABOUT("about", false),
    RATE("rate", false),
    SHARE("share", false),
    PRIVACY("privacy", false),
    SETTINGS("settings", false)
}

fun drawerOrderedPrimaryActions(): List<DrawerAction> =
    DrawerAction.entries.filter { it.isPrimaryPortalSection }

fun drawerOrderedSecondaryActions(): List<DrawerAction> =
    DrawerAction.entries.filter { !it.isPrimaryPortalSection }

fun drawerActionToPortalSection(action: DrawerAction): PortalSection? = when (action) {
    DrawerAction.PORTAL_HOME -> PortalSection.HOME
    DrawerAction.NAKAL -> PortalSection.NAKAL
    DrawerAction.INTKAL -> PortalSection.MUTATION
    DrawerAction.NAKSHA -> PortalSection.MAP
    else -> null
}

fun isDrawerActionSelected(
    action: DrawerAction,
    currentRoute: String,
    currentSection: PortalSection,
    desktopViewport: Boolean
): Boolean = when (action) {
    DrawerAction.PORTAL_HOME -> currentRoute == ROUTE_PORTAL && currentSection == PortalSection.HOME
    DrawerAction.NAKAL -> currentRoute == ROUTE_PORTAL && currentSection == PortalSection.NAKAL
    DrawerAction.INTKAL -> currentRoute == ROUTE_PORTAL && currentSection == PortalSection.MUTATION
    DrawerAction.NAKSHA -> currentRoute == ROUTE_PORTAL && currentSection == PortalSection.MAP
    DrawerAction.DESKTOP_FIT -> desktopViewport
    DrawerAction.SETTINGS -> currentRoute == ROUTE_GUIDE
    else -> false
}

fun drawerActionLabel(action: DrawerAction, strings: AppStrings): String = when (action) {
    DrawerAction.PORTAL_HOME -> strings.portalHomeShortcut
    DrawerAction.NAKAL -> strings.sectionChipNakal
    DrawerAction.INTKAL -> strings.sectionChipMutation
    DrawerAction.NAKSHA -> strings.sectionChipMap
    DrawerAction.REFRESH_SESSION -> strings.drawerRefreshSessionLabel
    DrawerAction.DESKTOP_FIT -> strings.drawerDesktopFitLabel
    DrawerAction.PRINT -> strings.drawerPrintLabel
    DrawerAction.PDF -> strings.drawerPdfLabel
    DrawerAction.ABOUT -> strings.drawerAboutLabel
    DrawerAction.RATE -> strings.drawerRateLabel
    DrawerAction.SHARE -> strings.drawerShareLabel
    DrawerAction.PRIVACY -> strings.drawerPrivacyLabel
    DrawerAction.SETTINGS -> strings.navSettings
}

fun resolveEdgeSwipeOpenTarget(progress: Float, velocityPxPerSec: Float): Boolean =
    velocityPxPerSec >= 280f || progress >= 0.12f

fun resolvePanelSwipeKeepOpen(progress: Float, velocityPxPerSec: Float): Boolean =
    when {
        velocityPxPerSec <= -350f -> false
        velocityPxPerSec >= 350f -> true
        else -> progress >= 0.72f
    }

private fun drawerActionIcon(action: DrawerAction): ImageVector = when (action) {
    DrawerAction.PORTAL_HOME -> Icons.Filled.Home
    DrawerAction.NAKAL -> Icons.Filled.Description
    DrawerAction.INTKAL -> Icons.Filled.SwapHoriz
    DrawerAction.NAKSHA -> Icons.Filled.LocationOn
    DrawerAction.REFRESH_SESSION -> Icons.Filled.Refresh
    DrawerAction.DESKTOP_FIT -> Icons.Filled.DesktopWindows
    DrawerAction.PRINT -> Icons.Filled.Print
    DrawerAction.PDF -> Icons.Filled.PictureAsPdf
    DrawerAction.ABOUT -> Icons.Filled.Info
    DrawerAction.RATE -> Icons.Filled.Star
    DrawerAction.SHARE -> Icons.Filled.Share
    DrawerAction.PRIVACY -> Icons.Filled.VerifiedUser
    DrawerAction.SETTINGS -> Icons.Filled.Settings
}

// Soft-blue / white / turquoise drawer palette aligned to the approved half-screen reference
private val DrawerLightTop = Color(0xFFF3FAFF)
private val DrawerLightMid = Color(0xFFE7F5FE)
private val DrawerLightBottom = Color(0xFFD7EEFC)
private val DrawerDarkTop = Color(0xFF071B36)
private val DrawerDarkMid = Color(0xFF092347)
private val DrawerDarkBottom = Color(0xFF0B2C58)
private val DrawerRoyalBlue = Color(0xFF0055C8)
private val DrawerAzure = Color(0xFF008DF5)
private val DrawerTurquoise = Color(0xFF1CC8F5)
private val DrawerNavyInk = Color(0xFF062C5E)
private val DrawerSubtleInk = Color(0xFF1E4C80)
private val DrawerLightCardBorder = Color(0xFFCDE5F7)
private val DrawerDarkCardBg = Color(0xFF102E56)
private val DrawerDarkCardBorder = Color(0xFF234B7B)

@Composable
fun JamabandiSwipeDrawerOverlay(
    isOpen: Boolean,
    onOpenChange: (Boolean) -> Unit,
    strings: AppStrings,
    currentRoute: String,
    currentSection: PortalSection,
    desktopViewport: Boolean,
    isCapturingPdf: Boolean,
    onAction: (DrawerAction) -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val progress = remember { Animatable(0f) }
    var isDraggingDrawer by remember { mutableStateOf(false) }
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.4f

    LaunchedEffect(isOpen, isDraggingDrawer) {
        if (!isDraggingDrawer) {
            progress.animateTo(
                targetValue = if (isOpen) 1f else 0f,
                animationSpec = tween(durationMillis = 220)
            )
        }
    }

    BackHandler(enabled = isOpen) {
        onOpenChange(false)
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        // Compact ~54–56% width on portrait phones so the right side of the app remains recognizable
        val drawerWidth = if (maxWidth >= 600.dp) {
            300.dp
        } else {
            (maxWidth * 0.56f).coerceIn(206.dp, 256.dp).coerceAtMost(maxWidth * 0.85f)
        }
        val drawerWidthPx = with(density) { drawerWidth.toPx().coerceAtLeast(1f) }
        val panelShape = RoundedCornerShape(topEnd = 24.dp, bottomEnd = 24.dp)

        if (progress.value > 0.005f || isDraggingDrawer || isOpen) {
            // Translucent dark scrim over the uncovered right half of the app
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(1f)
                    .background(Color(0xFF03152E).copy(alpha = 0.44f * progress.value))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        enabled = isOpen && !isDraggingDrawer,
                        onClickLabel = strings.drawerCloseDesc
                    ) {
                        onOpenChange(false)
                    }
                    .testTag("drawer_scrim")
            )

            // Left-anchored half-screen drawer with swipe-left-to-close support
            Surface(
                modifier = Modifier
                    .width(drawerWidth)
                    .fillMaxHeight()
                    .zIndex(2f)
                    .offset { IntOffset((-drawerWidthPx * (1f - progress.value)).roundToInt(), 0) }
                    .clip(panelShape)
                    .border(
                        width = 1.dp,
                        color = if (isDark) DrawerTurquoise.copy(alpha = 0.35f) else Color.White.copy(alpha = 0.85f),
                        shape = panelShape
                    )
                    .pointerInput(drawerWidthPx) {
                        val velocityTracker = VelocityTracker()
                        detectHorizontalDragGestures(
                            onDragStart = {
                                isDraggingDrawer = true
                                velocityTracker.resetTracking()
                            },
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                velocityTracker.addPosition(change.uptimeMillis, change.position)
                                scope.launch {
                                    val next = (progress.value + dragAmount / drawerWidthPx).coerceIn(0f, 1f)
                                    progress.snapTo(next)
                                }
                            },
                            onDragEnd = {
                                val velocityX = velocityTracker.calculateVelocity().x
                                val keepOpen = resolvePanelSwipeKeepOpen(progress.value, velocityX)
                                isDraggingDrawer = false
                                onOpenChange(keepOpen)
                                scope.launch {
                                    progress.animateTo(
                                        targetValue = if (keepOpen) 1f else 0f,
                                        animationSpec = tween(durationMillis = 200)
                                    )
                                }
                            },
                            onDragCancel = {
                                isDraggingDrawer = false
                                val keepOpen = isOpen && progress.value >= 0.5f
                                onOpenChange(keepOpen)
                                scope.launch {
                                    progress.animateTo(
                                        targetValue = if (keepOpen) 1f else 0f,
                                        animationSpec = tween(durationMillis = 180)
                                    )
                                }
                            }
                        )
                    }
                    .testTag("navigation_drawer_panel"),
                color = Color.Transparent,
                shadowElevation = 16.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = if (isDark) {
                                    listOf(DrawerDarkTop, DrawerDarkMid, DrawerDarkBottom)
                                } else {
                                    listOf(DrawerLightTop, DrawerLightMid, DrawerLightBottom)
                                }
                            )
                        )
                        .windowInsetsPadding(
                            WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Start)
                        )
                ) {
                    val isHindi = strings.navHomeTab == "होम"
                    val portalGroup = listOf(
                        DrawerAction.PORTAL_HOME,
                        DrawerAction.NAKAL,
                        DrawerAction.INTKAL,
                        DrawerAction.NAKSHA
                    )
                    val actionsGroup = listOf(
                        DrawerAction.REFRESH_SESSION,
                        DrawerAction.DESKTOP_FIT,
                        DrawerAction.PRINT,
                        DrawerAction.PDF
                    )
                    val appGroup = listOf(
                        DrawerAction.SETTINGS,
                        DrawerAction.ABOUT,
                        DrawerAction.RATE,
                        DrawerAction.SHARE,
                        DrawerAction.PRIVACY
                    )

                    // 1. Curved soft-blue branded header with crest, title & close button
                    DrawerWaveHeader(
                        title = strings.headerTitle,
                        subtitle = strings.headerSubtitle,
                        closeContentDescription = strings.drawerCloseDesc,
                        isDark = isDark,
                        onCloseClick = { onOpenChange(false) }
                    )

                    // Vertically scrollable body inside compact half-screen drawer
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        // 2. Smart Fetch Welcome Card
                        DrawerWelcomeCard(
                            title = if (isHindi) "स्मार्ट फ़ेच ऐप" else "Smart Fetch App",
                            subtitle = if (isHindi) "हरियाणा भू-अभिलेख सेवाएं" else "Access Haryana Land Records",
                            isDark = isDark
                        )

                        Spacer(modifier = Modifier.height(2.dp))

                        // 3. Portal Section
                        DrawerSectionPillHeader(
                            title = if (isHindi) "पोर्टल" else "Portal",
                            icon = Icons.Filled.GridView,
                            isDark = isDark
                        )
                        portalGroup.forEach { action ->
                            val selected = isDrawerActionSelected(
                                action = action,
                                currentRoute = currentRoute,
                                currentSection = currentSection,
                                desktopViewport = desktopViewport
                            )
                            DrawerMenuCardRow(
                                label = drawerActionLabel(action, strings),
                                icon = drawerActionIcon(action),
                                selected = selected,
                                isDark = isDark,
                                isBusy = false,
                                toggleStateText = null,
                                toggleActive = null,
                                testTag = "drawer_item_${action.id}",
                                onClick = {
                                    onOpenChange(false)
                                    onAction(action)
                                }
                            )
                        }

                        Spacer(modifier = Modifier.height(3.dp))

                        // 4. Actions Section
                        DrawerSectionPillHeader(
                            title = if (isHindi) "क्रियाएं" else "Actions",
                            icon = Icons.Filled.Bolt,
                            isDark = isDark
                        )
                        actionsGroup.forEach { action ->
                            val isDesktopFit = action == DrawerAction.DESKTOP_FIT
                            val selected = isDrawerActionSelected(
                                action = action,
                                currentRoute = currentRoute,
                                currentSection = currentSection,
                                desktopViewport = desktopViewport
                            )
                            DrawerMenuCardRow(
                                label = drawerActionLabel(action, strings),
                                icon = drawerActionIcon(action),
                                selected = selected,
                                isDark = isDark,
                                isBusy = action == DrawerAction.PDF && isCapturingPdf,
                                toggleStateText = if (isDesktopFit) {
                                    if (desktopViewport) strings.drawerDesktopFitOnState else strings.drawerDesktopFitOffState
                                } else {
                                    null
                                },
                                toggleActive = if (isDesktopFit) desktopViewport else null,
                                testTag = "drawer_item_${action.id}",
                                onClick = {
                                    onOpenChange(false)
                                    onAction(action)
                                }
                            )
                        }

                        Spacer(modifier = Modifier.height(3.dp))

                        // 5. App Section (Settings & About App first, preserving all existing actions)
                        DrawerSectionPillHeader(
                            title = if (isHindi) "ऐप" else "App",
                            icon = Icons.Filled.GridView,
                            isDark = isDark
                        )
                        appGroup.forEach { action ->
                            val selected = isDrawerActionSelected(
                                action = action,
                                currentRoute = currentRoute,
                                currentSection = currentSection,
                                desktopViewport = desktopViewport
                            )
                            DrawerMenuCardRow(
                                label = drawerActionLabel(action, strings),
                                icon = drawerActionIcon(action),
                                selected = selected,
                                isDark = isDark,
                                isBusy = false,
                                toggleStateText = null,
                                toggleActive = null,
                                testTag = "drawer_item_${action.id}",
                                onClick = {
                                    onOpenChange(false)
                                    onAction(action)
                                }
                            )
                        }

                        Spacer(modifier = Modifier.height(6.dp))
                    }

                    // 6. Soft-blue Footer with Haryana silhouette & neutral label
                    DrawerFooterWaveCard(
                        text = strings.drawerFooterText,
                        isDark = isDark
                    )
                }
            }
        }

        // Dedicated 40.dp left-edge touch strip kept above WebView when drawer is closed
        if (!isOpen) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxHeight()
                    .width(40.dp)
                    .zIndex(3f)
                    .systemGestureExclusion()
                    .testTag("drawer_edge_swipe_strip")
                    .pointerInput(drawerWidthPx) {
                        val velocityTracker = VelocityTracker()
                        detectHorizontalDragGestures(
                            onDragStart = {
                                isDraggingDrawer = true
                                velocityTracker.resetTracking()
                            },
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                velocityTracker.addPosition(change.uptimeMillis, change.position)
                                scope.launch {
                                    val next = (progress.value + dragAmount / drawerWidthPx).coerceIn(0f, 1f)
                                    progress.snapTo(next)
                                }
                            },
                            onDragEnd = {
                                val velocityX = velocityTracker.calculateVelocity().x
                                val shouldOpen = resolveEdgeSwipeOpenTarget(progress.value, velocityX)
                                isDraggingDrawer = false
                                onOpenChange(shouldOpen)
                                scope.launch {
                                    progress.animateTo(
                                        targetValue = if (shouldOpen) 1f else 0f,
                                        animationSpec = tween(durationMillis = 200)
                                    )
                                }
                            },
                            onDragCancel = {
                                val velocityX = velocityTracker.calculateVelocity().x
                                val shouldOpen = resolveEdgeSwipeOpenTarget(progress.value, velocityX)
                                isDraggingDrawer = false
                                onOpenChange(shouldOpen)
                                scope.launch {
                                    progress.animateTo(
                                        targetValue = if (shouldOpen) 1f else 0f,
                                        animationSpec = tween(durationMillis = 180)
                                    )
                                }
                            }
                        )
                    }
            )
        }
    }
}

@Composable
private fun DrawerWaveHeader(
    title: String,
    subtitle: String,
    closeContentDescription: String,
    isDark: Boolean,
    onCloseClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
    ) {
        // Layered sky-to-royal-blue curved wave header backdrop
        Canvas(modifier = Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height

            drawRect(
                brush = Brush.verticalGradient(
                    colors = if (isDark) {
                        listOf(Color(0xFF0A4D9C), Color(0xFF07326C), Color(0xFF04224D))
                    } else {
                        listOf(Color(0xFF008DF5), Color(0xFF0055C8), Color(0xFF0040A3))
                    }
                )
            )

            // Soft cyan upper corner wave
            val topSwoop = Path().apply {
                moveTo(0f, 0f)
                lineTo(w * 0.85f, 0f)
                cubicTo(w * 0.55f, h * 0.36f, w * 0.18f, h * 0.24f, 0f, h * 0.60f)
                close()
            }
            drawPath(
                path = topSwoop,
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFF9BE7FF).copy(alpha = if (isDark) 0.32f else 0.72f), Color(0xFF33B6FC).copy(alpha = 0.26f)),
                    start = Offset(0f, 0f),
                    end = Offset(w * 0.75f, h * 0.45f)
                )
            )

            // Diagonal azure ribbon highlight
            val midWave = Path().apply {
                moveTo(w * 0.22f, h * 0.85f)
                cubicTo(w * 0.52f, h * 0.62f, w * 0.78f, h * 0.36f, w, h * 0.16f)
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }
            drawPath(
                path = midWave,
                color = Color(0xFF009EFB).copy(alpha = 0.24f)
            )

            // Crisp turquoise bottom wave edge separating header from pale sky panel
            val bottomEdge = Path().apply {
                moveTo(0f, h * 0.88f)
                cubicTo(w * 0.32f, h * 0.99f, w * 0.68f, h * 0.94f, w, h * 0.78f)
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }
            drawPath(
                path = bottomEdge,
                color = if (isDark) Color(0xFF1CC8F5).copy(alpha = 0.55f) else Color(0xFF7AD9FF).copy(alpha = 0.88f)
            )

            val bottomCurve = Path().apply {
                moveTo(0f, h * 0.94f)
                cubicTo(w * 0.36f, h * 1.02f, w * 0.72f, h * 0.97f, w, h * 0.84f)
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }
            drawPath(
                path = bottomCurve,
                color = if (isDark) DrawerDarkTop else DrawerLightTop
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))
                .padding(start = 10.dp, end = 6.dp, top = 10.dp, bottom = 18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Circular white emblem badge matching the header crest
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                        .border(1.5.dp, Color.White.copy(alpha = 0.85f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    HaryanaBlueEmblem(
                        modifier = Modifier.size(34.dp),
                        tint = DrawerRoyalBlue,
                        innerFill = Color(0xFFEAF6FF)
                    )
                }

                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(30.dp)
                        .background(Color.White.copy(alpha = 0.55f))
                )

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        fontSize = 14.5.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        fontSize = 9.5.sp,
                        lineHeight = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color(0xFFE3F3FF),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Translucent circular close X button
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.22f))
                        .clickable(
                            role = Role.Button,
                            onClickLabel = closeContentDescription,
                            onClick = onCloseClick
                        )
                        .semantics {
                            contentDescription = closeContentDescription
                        }
                        .testTag("drawer_close_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun DrawerWelcomeCard(
    title: String,
    subtitle: String,
    isDark: Boolean
) {
    val cardShape = RoundedCornerShape(14.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(
                Brush.horizontalGradient(
                    colors = if (isDark) {
                        listOf(Color(0xFF12345E), Color(0xFF0E2C52))
                    } else {
                        listOf(Color(0xFFE1F3FE), Color(0xFFCAE9FC))
                    }
                )
            )
            .border(
                width = 1.dp,
                color = if (isDark) DrawerDarkCardBorder else Color.White.copy(alpha = 0.9f),
                shape = cardShape
            )
    ) {
        // Subtle pale skyline/wave accent on right edge
        Canvas(modifier = Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height
            val silhouetteColor = if (isDark) {
                Color(0xFF3E9BF0).copy(alpha = 0.14f)
            } else {
                Color(0xFF3B9FE8).copy(alpha = 0.18f)
            }
            val skyline = Path().apply {
                moveTo(w * 0.68f, h)
                lineTo(w * 0.68f, h * 0.62f)
                lineTo(w * 0.72f, h * 0.62f)
                lineTo(w * 0.72f, h * 0.48f)
                lineTo(w * 0.77f, h * 0.48f)
                lineTo(w * 0.77f, h * 0.36f)
                quadraticBezierTo(w * 0.81f, h * 0.12f, w * 0.85f, h * 0.36f)
                lineTo(w * 0.85f, h * 0.50f)
                lineTo(w * 0.91f, h * 0.50f)
                lineTo(w * 0.91f, h * 0.40f)
                lineTo(w * 0.96f, h * 0.40f)
                lineTo(w * 0.96f, h * 0.64f)
                lineTo(w, h * 0.64f)
                lineTo(w, h)
                close()
            }
            drawPath(path = skyline, color = silhouetteColor)
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Person,
                contentDescription = null,
                tint = if (isDark) Color(0xFF63C3FF) else DrawerRoyalBlue,
                modifier = Modifier.size(22.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontSize = 11.5.sp,
                    lineHeight = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isDark) Color.White else DrawerNavyInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    fontSize = 9.sp,
                    lineHeight = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (isDark) Color(0xFFBCD9F7) else DrawerSubtleInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun DrawerSectionPillHeader(
    title: String,
    icon: ImageVector,
    isDark: Boolean
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Surface(
            shape = CircleShape,
            color = if (isDark) Color(0xFF153B6B) else Color(0xFFD0ECFE),
            border = BorderStroke(
                width = 0.8.dp,
                color = if (isDark) Color(0xFF2E639F) else Color(0xFFB3DCF8)
            )
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (isDark) Color(0xFF6EC8FF) else DrawerRoyalBlue,
                    modifier = Modifier.size(12.dp)
                )
                Text(
                    text = title,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isDark) Color(0xFFE9F5FF) else DrawerNavyInk,
                    maxLines = 1
                )
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .height(1.dp)
                .background(if (isDark) Color(0xFF265387) else Color(0xFFAAD7F8))
        )
    }
}

@Composable
private fun DrawerMenuCardRow(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    isDark: Boolean,
    isBusy: Boolean,
    toggleStateText: String?,
    toggleActive: Boolean?,
    testTag: String,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(11.dp)
    val bgBrush = when {
        selected && isDark -> Brush.horizontalGradient(listOf(Color(0xFF17497F), Color(0xFF123B69)))
        selected -> Brush.horizontalGradient(listOf(Color(0xFFBAE5FC), Color(0xFF9DD7FB)))
        isDark -> Brush.horizontalGradient(listOf(DrawerDarkCardBg, DrawerDarkCardBg))
        else -> Brush.horizontalGradient(listOf(Color.White.copy(alpha = 0.96f), Color(0xFFF4FAFF)))
    }
    val borderColor = when {
        selected && isDark -> DrawerTurquoise.copy(alpha = 0.65f)
        selected -> Color(0xFF79C2F6)
        isDark -> DrawerDarkCardBorder
        else -> DrawerLightCardBorder
    }
    val iconTint = when {
        isDark -> if (selected) DrawerTurquoise else Color(0xFF6CC5FF)
        selected -> DrawerRoyalBlue
        else -> DrawerRoyalBlue
    }
    val textTint = if (isDark) Color(0xFFF0F7FF) else DrawerNavyInk

    Surface(
        shape = shape,
        color = Color.Transparent,
        border = BorderStroke(if (selected) 1.dp else 0.8.dp, borderColor),
        shadowElevation = if (selected) 2.dp else 0.5.dp,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 40.dp)
            .clip(shape)
            .background(bgBrush, shape)
            .clickable(onClick = onClick)
            .semantics {
                this.role = Role.Button
                this.selected = selected
                this.contentDescription = if (toggleStateText != null) "$label ($toggleStateText)" else label
            }
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = if (selected) 0.dp else 8.dp,
                    end = 7.dp,
                    top = 6.dp,
                    bottom = 6.dp
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            // Slim left blue/turquoise indicator bar on selected row
            if (selected) {
                Box(
                    modifier = Modifier
                        .width(3.5.dp)
                        .height(24.dp)
                        .clip(RoundedCornerShape(topEnd = 3.dp, bottomEnd = 3.dp))
                        .background(
                            Brush.verticalGradient(
                                listOf(DrawerTurquoise, DrawerAzure, DrawerRoyalBlue)
                            )
                        )
                )
            }

            if (isBusy) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = iconTint
                )
            } else {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(17.dp)
                )
            }

            Text(
                text = label,
                fontSize = 11.2.sp,
                lineHeight = 13.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                color = textTint,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            if (toggleStateText != null && toggleActive != null) {
                DrawerCompactTogglePill(
                    stateText = toggleStateText,
                    active = toggleActive,
                    isDark = isDark
                )
            } else {
                Icon(
                    imageVector = Icons.Filled.ChevronRight,
                    contentDescription = null,
                    tint = if (isDark) Color(0xFF7CB8EB) else Color(0xFF3E78AD),
                    modifier = Modifier.size(15.dp)
                )
            }
        }
    }
}

@Composable
private fun DrawerCompactTogglePill(
    stateText: String,
    active: Boolean,
    isDark: Boolean
) {
    val pillBg = if (active) {
        Brush.horizontalGradient(listOf(Color(0xFF0093F6), Color(0xFF0064DC)))
    } else if (isDark) {
        Brush.horizontalGradient(listOf(Color(0xFF28486F), Color(0xFF1F3B5C)))
    } else {
        Brush.horizontalGradient(listOf(Color(0xFFBFD3E5), Color(0xFFAAC2D8)))
    }

    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(pillBg, CircleShape)
            .border(
                width = 0.8.dp,
                color = if (active) Color(0xFF7AD6FF) else Color.White.copy(alpha = 0.55f),
                shape = CircleShape
            )
            .padding(horizontal = 3.dp, vertical = 2.5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        if (active) {
            Box(
                modifier = Modifier
                    .size(14.dp)
                    .clip(CircleShape)
                    .background(Color.White),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    tint = DrawerRoyalBlue,
                    modifier = Modifier.size(10.dp)
                )
            }
            Text(
                text = stateText,
                fontSize = 8.5.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
                modifier = Modifier.padding(end = 3.dp)
            )
        } else {
            Text(
                text = stateText,
                fontSize = 8.5.sp,
                fontWeight = FontWeight.Bold,
                color = if (isDark) Color(0xFFE6F1FC) else Color(0xFF234264),
                maxLines = 1,
                modifier = Modifier.padding(start = 3.dp)
            )
            Box(
                modifier = Modifier
                    .size(14.dp)
                    .clip(CircleShape)
                    .background(Color.White)
            )
        }
    }
}

@Composable
private fun DrawerFooterWaveCard(
    text: String,
    isDark: Boolean
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            val upperWave = Path().apply {
                moveTo(0f, h * 0.24f)
                cubicTo(w * 0.28f, h * 0.02f, w * 0.65f, h * 0.34f, w, h * 0.08f)
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }
            drawPath(
                path = upperWave,
                color = if (isDark) Color(0xFF103767).copy(alpha = 0.85f) else Color(0xFFC2E7FD).copy(alpha = 0.75f)
            )

            val lowerWave = Path().apply {
                moveTo(0f, h * 0.74f)
                cubicTo(w * 0.35f, h * 0.96f, w * 0.72f, h * 0.64f, w, h * 0.80f)
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }
            drawPath(
                path = lowerWave,
                color = if (isDark) Color(0xFF145096).copy(alpha = 0.75f) else Color(0xFF5DC4FA).copy(alpha = 0.45f)
            )
        }

        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Compact Haryana state silhouette outline
            Canvas(modifier = Modifier.size(22.dp, 26.dp)) {
                val sx = size.width / 24f
                val sy = size.height / 28f
                val map = Path().apply {
                    moveTo(11.5f * sx, 2f * sy)
                    lineTo(14.5f * sx, 3.2f * sy)
                    lineTo(16.2f * sx, 6f * sy)
                    lineTo(15f * sx, 9f * sy)
                    lineTo(18f * sx, 11.5f * sy)
                    lineTo(20.8f * sx, 13.5f * sy)
                    lineTo(19f * sx, 17f * sy)
                    lineTo(17.5f * sx, 20.5f * sy)
                    lineTo(18.5f * sx, 24.5f * sy)
                    lineTo(14.8f * sx, 25.8f * sy)
                    lineTo(12f * sx, 23f * sy)
                    lineTo(9.2f * sx, 24.2f * sy)
                    lineTo(6.5f * sx, 20.5f * sy)
                    lineTo(4.2f * sx, 17.2f * sy)
                    lineTo(2.5f * sx, 13.8f * sy)
                    lineTo(5.8f * sx, 11.2f * sy)
                    lineTo(7.4f * sx, 8f * sy)
                    lineTo(9f * sx, 4.8f * sy)
                    close()
                }
                drawPath(
                    path = map,
                    color = if (isDark) Color(0xFF5DC1FF) else DrawerRoyalBlue
                )
                drawPath(
                    path = map,
                    color = Color.White.copy(alpha = 0.35f),
                    style = Stroke(width = 0.8f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }

            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(22.dp)
                    .background(if (isDark) Color(0xFF3E78AD) else Color(0xFF2E6DA8).copy(alpha = 0.6f))
            )

            Text(
                text = text,
                fontSize = 10.sp,
                lineHeight = 12.sp,
                fontWeight = FontWeight.Bold,
                color = if (isDark) Color(0xFFE7F4FF) else DrawerNavyInk,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
    }
}
