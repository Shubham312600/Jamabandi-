package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.R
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

private val DrawerBgTop = Color(0xFF041C47)
private val DrawerBgMid = Color(0xFF062E70)
private val DrawerBgBottom = Color(0xFF073B82)
private val DrawerTurquoise = Color(0xFF13D9F2)
private val DrawerActiveFill = Color(0xFF13D9F2).copy(alpha = 0.16f)
private val DrawerSectionLabel = Color(0xFF8FB8E8)
private val DrawerIconTileBg = Color(0xFFFFFFFF).copy(alpha = 0.08f)
private val DrawerDividerColor = Color(0xFF1E5399)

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
        val drawerWidth = min(maxWidth * 0.84f, 340.dp)
        val drawerWidthPx = with(density) { drawerWidth.toPx().coerceAtLeast(1f) }

        if (progress.value > 0.005f || isDraggingDrawer || isOpen) {
            // Dimmed background scrim behind the drawer panel
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(1f)
                    .background(Color(0xFF030E21).copy(alpha = 0.56f * progress.value))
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

            // Left drawer panel with swipe-left-to-close support
            Surface(
                modifier = Modifier
                    .width(drawerWidth)
                    .fillMaxHeight()
                    .zIndex(2f)
                    .offset { IntOffset((-drawerWidthPx * (1f - progress.value)).roundToInt(), 0) }
                    .clip(RoundedCornerShape(topEnd = 24.dp, bottomEnd = 24.dp))
                    .border(
                        width = 1.dp,
                        color = DrawerTurquoise.copy(alpha = 0.36f),
                        shape = RoundedCornerShape(topEnd = 24.dp, bottomEnd = 24.dp)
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
                shadowElevation = 14.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(DrawerBgTop, DrawerBgMid, DrawerBgBottom)
                            )
                        )
                        .windowInsetsPadding(
                            WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical + WindowInsetsSides.Start)
                        )
                ) {
                    // Branded Drawer Header matching slim app header
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 8.dp, top = 14.dp, bottom = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.96f))
                                .border(
                                    width = 1.5.dp,
                                    color = DrawerTurquoise.copy(alpha = 0.7f),
                                    shape = CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.ic_jamabandi_emblem_1797514267008),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.headerTitle,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = strings.headerSubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFD5E6FF),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        IconButton(
                            onClick = { onOpenChange(false) },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("drawer_close_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = strings.drawerCloseDesc,
                                tint = Color.White.copy(alpha = 0.9f)
                            )
                        }
                    }

                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        color = DrawerTurquoise.copy(alpha = 0.4f)
                    )

                    // Grouped Scrollable Menu Sections: Portal | Actions | App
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

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        DrawerSectionHeader(title = if (isHindi) "पोर्टल" else "Portal")
                        portalGroup.forEach { action ->
                            val selected = isDrawerActionSelected(
                                action = action,
                                currentRoute = currentRoute,
                                currentSection = currentSection,
                                desktopViewport = desktopViewport
                            )
                            DrawerMenuItemRow(
                                label = drawerActionLabel(action, strings),
                                icon = drawerActionIcon(action),
                                selected = selected,
                                badgeText = null,
                                isBusy = false,
                                testTag = "drawer_item_${action.id}",
                                onClick = {
                                    onOpenChange(false)
                                    onAction(action)
                                }
                            )
                        }

                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
                            color = DrawerDividerColor
                        )

                        DrawerSectionHeader(title = if (isHindi) "क्रियाएं" else "Actions")
                        actionsGroup.forEach { action ->
                            val selected = isDrawerActionSelected(
                                action = action,
                                currentRoute = currentRoute,
                                currentSection = currentSection,
                                desktopViewport = desktopViewport
                            )
                            val badgeText = if (action == DrawerAction.DESKTOP_FIT) {
                                if (desktopViewport) strings.drawerDesktopFitOnState else strings.drawerDesktopFitOffState
                            } else null
                            DrawerMenuItemRow(
                                label = drawerActionLabel(action, strings),
                                icon = drawerActionIcon(action),
                                selected = selected,
                                badgeText = badgeText,
                                isBusy = action == DrawerAction.PDF && isCapturingPdf,
                                testTag = "drawer_item_${action.id}",
                                onClick = {
                                    onOpenChange(false)
                                    onAction(action)
                                }
                            )
                        }

                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
                            color = DrawerDividerColor
                        )

                        DrawerSectionHeader(title = if (isHindi) "ऐप" else "App")
                        appGroup.forEach { action ->
                            val selected = isDrawerActionSelected(
                                action = action,
                                currentRoute = currentRoute,
                                currentSection = currentSection,
                                desktopViewport = desktopViewport
                            )
                            DrawerMenuItemRow(
                                label = drawerActionLabel(action, strings),
                                icon = drawerActionIcon(action),
                                selected = selected,
                                badgeText = null,
                                isBusy = false,
                                testTag = "drawer_item_${action.id}",
                                onClick = {
                                    onOpenChange(false)
                                    onAction(action)
                                }
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                    }

                    // Subtle fixed Drawer Footer separated by divider
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        color = DrawerDividerColor
                    )
                    Text(
                        text = strings.drawerFooterText,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium,
                        color = Color(0xFFB6D2F2),
                        letterSpacing = 0.4.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    )
                }
            }
        }

        // Dedicated 40.dp left-edge touch strip kept above WebView when drawer is closed
        // with systemGestureExclusion + velocity tracking so left-to-right swipes open cleanly
        // without fighting OS edge-back or shutting prematurely on quick flicks.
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
private fun DrawerSectionHeader(title: String) {
    Text(
        text = title.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        color = DrawerSectionLabel,
        letterSpacing = 0.9.sp,
        maxLines = 1,
        modifier = Modifier.padding(start = 10.dp, end = 10.dp, top = 4.dp, bottom = 4.dp)
    )
}

@Composable
private fun DrawerMenuItemRow(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    badgeText: String?,
    isBusy: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(12.dp)
    val bgColor = if (selected) DrawerActiveFill else Color.Transparent
    val iconTint = if (selected) DrawerTurquoise else Color(0xFFDCEBFF)
    val textTint = if (selected) Color.White else Color(0xFFEAF2FF)
    val iconBoxBg = if (selected) DrawerTurquoise.copy(alpha = 0.2f) else DrawerIconTileBg

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(shape)
            .background(bgColor, shape)
            .clickable(onClick = onClick)
            .semantics {
                this.role = Role.Button
                this.selected = selected
                this.contentDescription = if (badgeText != null) "$label ($badgeText)" else label
            }
            .padding(start = 4.dp, end = 10.dp, top = 6.dp, bottom = 6.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Subtle leading cyan marker on selected row only
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(24.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(if (selected) DrawerTurquoise else Color.Transparent)
        )

        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(iconBoxBg),
            contentAlignment = Alignment.Center
        ) {
            if (isBusy) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = iconTint
                )
            } else {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(19.dp)
                )
            }
        }

        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            fontSize = 14.5.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = textTint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )

        if (badgeText != null) {
            Surface(
                shape = CircleShape,
                color = if (selected) DrawerTurquoise.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.1f),
                border = BorderStroke(
                    1.dp,
                    if (selected) DrawerTurquoise.copy(alpha = 0.6f) else Color.White.copy(alpha = 0.22f)
                )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (selected) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = DrawerTurquoise,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (selected) DrawerTurquoise else Color(0xFFDCEBFF)
                    )
                }
            }
        }
    }
}
